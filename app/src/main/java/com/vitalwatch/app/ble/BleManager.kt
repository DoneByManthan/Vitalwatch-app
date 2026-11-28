package com.vitalwatch.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@SuppressLint("MissingPermission")
class BleManager @Inject constructor(
    private val context: Context,
    private val bluetoothManager: BluetoothManager
) {
    private val tag = "BleManager"

    private val _state = MutableStateFlow<BleState>(BleState.Disconnected)
    val state: StateFlow<BleState> = _state.asStateFlow()

    private var gattClient: VitalWatchGatt? = null
    private var scanCallback: ScanCallback? = null

    private val scanner get() = bluetoothManager.adapter?.bluetoothLeScanner

    fun startScan() {
        if (_state.value is BleState.Scanning) return
        if (!BlePermissions.areGranted(context)) {
            _state.value = BleState.Error("Bluetooth permissions are required to scan for devices")
            return
        }
        val bleScanner = scanner
        if (bleScanner == null) {
            _state.value = BleState.Error("Bluetooth LE scanning is unavailable on this device")
            return
        }

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(VitalWatchUUIDs.SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                Log.d(tag, "Found device: ${result.device.name}")
                stopScan()
                connectToDevice(result.device)
            }
            override fun onScanFailed(errorCode: Int) {
                _state.value = BleState.Error("Scan failed: $errorCode")
            }
        }
        try {
            bleScanner.startScan(listOf(filter), settings, scanCallback)
            _state.value = BleState.Scanning
        } catch (e: SecurityException) {
            scanCallback = null
            _state.value = BleState.Error("Bluetooth scan permission was denied or revoked")
            Log.e(tag, "Unable to start BLE scan", e)
        }
    }

    fun stopScan() {
        val callback = scanCallback ?: return
        try {
            scanner?.stopScan(callback)
        } catch (e: SecurityException) {
            Log.e(tag, "Unable to stop BLE scan", e)
        } finally {
            scanCallback = null
            if (_state.value is BleState.Scanning) {
                _state.value = BleState.Disconnected
            }
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        if (!BlePermissions.areGranted(context)) {
            _state.value = BleState.Error("Bluetooth permissions are required to connect")
            return
        }
        try {
            gattClient?.disconnect()
            gattClient = VitalWatchGatt(
                context = context,
                device = device,
                stateFlow = _state,
                onMeasurementComplete = { features ->
                    _state.value = BleState.MeasurementComplete(features)
                }
            )
            gattClient?.connect()
        } catch (e: SecurityException) {
            gattClient = null
            _state.value = BleState.Error("Bluetooth connection permission was denied or revoked")
            Log.e(tag, "Unable to connect to BLE device", e)
        }
    }

    fun startMeasurement() {
        if (!BlePermissions.areGranted(context)) {
            _state.value = BleState.Error("Bluetooth permissions are required to measure")
            return
        }
        if (_state.value !is BleState.Connected) {
            _state.value = BleState.Error("Device not connected")
            return
        }
        try {
            gattClient?.startMeasurement()
        } catch (e: SecurityException) {
            _state.value = BleState.Error("Bluetooth permission was denied or revoked")
            Log.e(tag, "Unable to start BLE measurement", e)
        }
    }

    fun disconnect() {
        stopScan()
        gattClient?.disconnect()
        gattClient = null
        _state.value = BleState.Disconnected
    }

    fun isBluetoothEnabled(): Boolean {
        return bluetoothManager.adapter?.isEnabled == true
    }
}
