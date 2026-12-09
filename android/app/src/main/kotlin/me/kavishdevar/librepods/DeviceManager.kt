package me.kavishdevar.librepods

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.kavishdevar.librepods.core.bluetooth.MacAddress
import me.kavishdevar.librepods.core.devices.AppleDevice
import me.kavishdevar.librepods.core.devices.AppleState
import me.kavishdevar.librepods.core.devices.ConnectionState
import me.kavishdevar.librepods.core.devices.Device
import me.kavishdevar.librepods.core.utils.redactMac
import me.kavishdevar.librepods.repository.AppDataRepository
import me.kavishdevar.librepods.repository.AppleRepository

private const val TAG = "DeviceManager"

@SuppressLint("MissingPermission")
class DeviceManager(
    private val context: Context,
    private val appleRepository: AppleRepository,
    private val appDataRepository: AppDataRepository,
) {
    private val _devices = MutableStateFlow<Map<MacAddress, Device<*, *, *>>>(emptyMap())
    val devices = _devices.asStateFlow()

    private var scope: CoroutineScope? = null
    private var isStarted = false

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent) {
            val bluetoothDevice = intent.getParcelableExtra(
                BluetoothDevice.EXTRA_DEVICE,
                BluetoothDevice::class.java
            ) ?: return

            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    if (bluetoothDevice.uuids == null) {
                        bluetoothDevice.fetchUuidsWithSdp()
                    } else {
                        onDeviceConnected(bluetoothDevice)
                    }
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    onDeviceDisconnected(MacAddress(bluetoothDevice.address))
                }
                BluetoothDevice.ACTION_UUID -> {
                    onDeviceConnected(bluetoothDevice)
                }
            }
        }
    }

    fun start() {
        if (isStarted) return
        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "BLUETOOTH_CONNECT permission not granted, not starting DeviceManager")
            return
        }

        isStarted = true
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        val intentFilter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_UUID)
        }
        context.registerReceiver(bluetoothReceiver, intentFilter, Context.RECEIVER_EXPORTED)

        scope?.launch {
            loadDevices()
        }
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false

        try {
            context.unregisterReceiver(bluetoothReceiver)
        } catch (e: Exception) {
            Log.w(TAG, "Error unregistering bluetoothReceiver: $e")
        }

        val devicesToClose = _devices.value.values.filterIsInstance<AppleDevice>()
        _devices.value = emptyMap()

        scope?.cancel("DeviceManager stopped")
        scope = null

        if (devicesToClose.isNotEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                devicesToClose.forEach { it.closeSocket() }
            }
        }
    }

    private fun loadDevices() {
        val bluetoothAdapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return
        val bondedDevices = bluetoothAdapter.bondedDevices ?: return

        bondedDevices.forEach { bluetoothDevice ->
            val mac = MacAddress(bluetoothDevice.address)
            if (_devices.value.containsKey(mac)) return@forEach
            val device = createDevice(bluetoothDevice)
            if (device != null) {
                _devices.update { it + (device.macAddress to device) }
            }
        }
    }

    private fun onDeviceConnected(bluetoothDevice: BluetoothDevice) {
        scope?.launch {
            val mac = MacAddress(bluetoothDevice.address)
            if (_devices.value[mac]?.connectionState?.value == ConnectionState.CONNECTED) {
                return@launch
            }

            val device = _devices.value[mac] ?: createDevice(bluetoothDevice) ?: return@launch
            device.connect()
            _devices.update { it + (device.macAddress to device) }
        }
    }

    private fun onDeviceDisconnected(mac: MacAddress) {
        val device = _devices.value[mac] ?: return
        if (device is AppleDevice) {
            device.closeSocket()
        }
    }

    private fun createDevice(bluetoothDevice: BluetoothDevice): Device<*, *, *>? {
        val aacpUuid = ParcelUuid.fromString("74ec2172-0bad-4d01-8f77-997b2be0722a")
        val bluetoothAdapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return null

        val isConnected = try {
            val isConnectedMethod = BluetoothDevice::class.java.getMethod("isConnected")
            isConnectedMethod.isAccessible = true
            isConnectedMethod.invoke(bluetoothDevice) as Boolean
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check isConnected: $e")
            false
        }

        val device = if (bluetoothDevice.uuids?.contains(aacpUuid) == true) {
            Log.i(TAG, "Apple device detected: ${bluetoothDevice.address.redactMac()}")
            AppleDevice(
                context = context,
                bluetoothAdapter = bluetoothAdapter,
                bluetoothDevice = bluetoothDevice,
                currentState = if (isConnected) ConnectionState.AVAILABLE else ConnectionState.DISCONNECTED
            )
        } else {
            null
        }

        if (device is AppleDevice) {
            scope?.launch {
                appleRepository.load(device.macAddress)?.let { entity ->
                    if (device.state.value.aacpPackets.isEmpty() && device.state.value.battery.isEmpty()) {
                        device.loadInitialState(
                            state = AppleState().copy(
                                capabilities = entity.cache.capabilities,
                                magicKeys = entity.cache.magicKeys,
                                controlStates = entity.cache.controlStates,
                            ),
                            settings = entity.settings,
                            metadata = entity.metadata
                        )
                    }
                }

                observeAppleState(device)
                observeAppleSettings(device)
                observeAppleMetadata(device)
            }
        }

        return device
    }

    private fun observeAppleState(device: AppleDevice) {
        scope?.launch {
            var previousState = device.state.value
            device.state.collect { state ->
                if (state.aacpPackets != previousState.aacpPackets) {
                    if (!appDataRepository.state.value.hasConnectedToAACP) {
                        appDataRepository.updateState { it.copy(hasConnectedToAACP = true) }
                    }
                }
                val capabilitiesChanged = state.capabilities != previousState.capabilities && state.capabilities.isNotEmpty()
                val controlStatesChanged = state.controlStates != previousState.controlStates && state.controlStates.isNotEmpty()
                if (capabilitiesChanged || controlStatesChanged) {
                    appleRepository.saveCacheFromState(device.macAddress, state)
                }
                previousState = state
            }
        }
    }

    private fun observeAppleSettings(device: AppleDevice) {
        scope?.launch {
            var previousSettings = device.settings.value
            device.settings.collect { settings ->
                if (settings != previousSettings) {
                    appleRepository.saveSettings(device.macAddress, settings)
                    previousSettings = settings
                }
            }
        }
    }

    private fun observeAppleMetadata(device: AppleDevice) {
        scope?.launch {
            var previousMetadata = device.metadata.value
            device.metadata.collect { metadata ->
                if (metadata != previousMetadata) {
                    appleRepository.saveMetadata(device.macAddress, metadata)
                    previousMetadata = metadata
                }
            }
        }
    }
}
