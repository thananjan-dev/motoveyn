package com.motoveyn.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import com.motoveyn.app.model.DiscoveredBike
import com.motoveyn.app.model.Maneuver
import com.motoveyn.app.model.PacketLogEntry
import com.motoveyn.app.protocol.AlertType
import com.motoveyn.app.protocol.CallState
import com.motoveyn.app.protocol.OtcPacketBuilder
import com.motoveyn.app.service.BikeBleForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

enum class BleLinkState { DISCONNECTED, SCANNING, CONNECTING, CONNECTED }

@SuppressLint("MissingPermission")
class MotoveynBleManager private constructor(private val context: Context) {

    companion object {
        val OTC_SERVICE_UUID: UUID = UUID.fromString("0010676e-6972-6565-6e69-676e4543544f")
        val TBT_NAV_CHAR_UUID: UUID = UUID.fromString("0110676e-6972-6565-6e69-676e4543544f")
        val GENERAL_CHAR_UUID: UUID = UUID.fromString("0210676e-6972-6565-6e69-676e4543544f")
        val ALERTS_CHAR_UUID: UUID = UUID.fromString("0410676e-6972-6565-6e69-676e4543544f")
        val BUTTON_CONTROL_CHAR_UUID: UUID = UUID.fromString("0a10676e-6972-6565-6e69-676e4543544f")

        @Volatile
        private var instance: MotoveynBleManager? = null

        fun getInstance(context: Context): MotoveynBleManager =
            instance ?: synchronized(this) {
                instance ?: MotoveynBleManager(context.applicationContext).also { instance = it }
            }
    }

    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val adapter: BluetoothAdapter? get() = btManager?.adapter
    private val prefs = context.getSharedPreferences("motoveyn_ble", Context.MODE_PRIVATE)

    private var activeGatt: BluetoothGatt? = null
    private val discoveredMap = LinkedHashMap<String, DiscoveredBike>()
    private val logSeq = AtomicLong(0L)

    // ZERO fake connected state — always starts genuinely DISCONNECTED
    private val _linkState = MutableStateFlow(BleLinkState.DISCONNECTED)
    val linkState: StateFlow<BleLinkState> = _linkState.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow("")
    val connectedDeviceName: StateFlow<String> = _connectedDeviceName.asStateFlow()

    // ZERO fake bikes — populated strictly from real BluetoothLeScanner results
    private val _discoveredBikes = MutableStateFlow<List<DiscoveredBike>>(emptyList())
    val discoveredBikes: StateFlow<List<DiscoveredBike>> = _discoveredBikes.asStateFlow()

    private val _packetLogs = MutableStateFlow<List<PacketLogEntry>>(emptyList())
    val packetLogs: StateFlow<List<PacketLogEntry>> = _packetLogs.asStateFlow()

    val isBluetoothEnabled: Boolean get() = adapter?.isEnabled == true
    val savedBikeAddress: String? get() = prefs.getString("saved_mac", null)

    fun readPhoneBatteryPct(): Int {
        return batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val dev = result.device ?: return
            val name = try {
                dev.name ?: result.scanRecord?.deviceName
            } catch (_: SecurityException) {
                result.scanRecord?.deviceName
            } ?: return
            if (name.isBlank()) return

            val isOtc = name.contains("BAJAJ", true) ||
                name.contains("PULSAR", true) ||
                name.contains("NS200", true) ||
                name.contains("OTC", true) ||
                result.scanRecord?.serviceUuids?.any { it.uuid == OTC_SERVICE_UUID } == true

            discoveredMap[dev.address] = DiscoveredBike(
                name = name,
                address = dev.address,
                rssi = result.rssi,
                isSaved = dev.address == savedBikeAddress,
                clusterHint = if (isOtc) "OTC Cluster" else "BLE Device"
            )
            // Sort Bajaj/OTC clusters and saved bike to the top, then strongest RSSI
            _discoveredBikes.value = discoveredMap.values.sortedWith(
                compareByDescending<DiscoveredBike> { it.isSaved }
                    .thenByDescending { it.clusterHint == "OTC Cluster" }
                    .thenByDescending { it.rssi }
            )
        }

        override fun onScanFailed(errorCode: Int) {
            _linkState.value = BleLinkState.DISCONNECTED
            logPacket("RX", "ERR", "BLE SCAN FAILED (code=$errorCode)", true)
        }
    }

    fun startScan(): Boolean {
        if (!isBluetoothEnabled) {
            logPacket("RX", "BT", "BLUETOOTH IS OFF — ENABLE BT FIRST", true)
            return false
        }
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            logPacket("RX", "BT", "BLE SCANNER UNAVAILABLE", true)
            return false
        }
        discoveredMap.clear()
        _discoveredBikes.value = emptyList()
        return try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, scanCallback)
            _linkState.value = BleLinkState.SCANNING
            logPacket("RX", "SCAN", "SCANNING NEARBY BLE DEVICES...", false)
            true
        } catch (_: SecurityException) {
            _linkState.value = BleLinkState.DISCONNECTED
            logPacket("RX", "PERM", "GRANT BLUETOOTH_SCAN PERMISSION", true)
            false
        }
    }

    fun stopScan() {
        try {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {
        }
        if (_linkState.value == BleLinkState.SCANNING) {
            _linkState.value = BleLinkState.DISCONNECTED
        }
    }

    fun connectToBike(bike: DiscoveredBike) {
        stopScan()
        if (!isBluetoothEnabled) {
            logPacket("RX", "BT", "CANNOT CONNECT — BLUETOOTH OFF", true)
            return
        }
        val btDevice: BluetoothDevice = try {
            adapter?.getRemoteDevice(bike.address)
        } catch (_: Exception) {
            null
        } ?: return

        prefs.edit().putString("saved_mac", bike.address).putString("saved_name", bike.name).apply()
        _connectedDeviceName.value = bike.name
        _linkState.value = BleLinkState.CONNECTING
        logPacket("TX", "GATT", "CONNECTING ${bike.name} (${bike.rssi} dBm)", false)

        try {
            activeGatt?.close()
            activeGatt = btDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            val svcIntent = Intent(context, BikeBleForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(svcIntent)
            } else {
                context.startService(svcIntent)
            }
        } catch (_: SecurityException) {
            _linkState.value = BleLinkState.DISCONNECTED
            logPacket("RX", "PERM", "GRANT BLUETOOTH_CONNECT PERMISSION", true)
        }
    }

    fun disconnect() {
        stopScan()
        try {
            activeGatt?.disconnect()
            activeGatt?.close()
        } catch (_: Exception) {
        }
        activeGatt = null
        _linkState.value = BleLinkState.DISCONNECTED
        _connectedDeviceName.value = ""
        try {
            context.stopService(Intent(context, BikeBleForegroundService::class.java))
        } catch (_: Exception) {
        }
        logPacket("RX", "GATT", "DISCONNECTED", false)
    }

    fun sendTurnByTurn(
        maneuver: Maneuver,
        distanceMeters: Int,
        streetName: String,
        roundaboutExit: Int = 0,
        enableBlink: Boolean = true
    ) {
        val packet = OtcPacketBuilder.buildTbtPacket(
            maneuver = maneuver,
            distanceMeters = distanceMeters,
            totalDistanceKm = 0.0,
            etaHour12 = 12,
            etaMinute = 0,
            isPm = false,
            streetName = streetName,
            roundaboutExit = roundaboutExit,
            enableBlinkUnder100m = enableBlink
        )
        val sent = writeCharacteristic(TBT_NAV_CHAR_UUID, packet)
        val blinkFlag = if (enableBlink && distanceMeters in 1..99) 1 else 0
        val status = if (sent) "SENT" else "QUEUED(NO BLE)"
        logPacket("TX", "0x0110", "$status ${maneuver.name} ${distanceMeters}m [BLINK=$blinkFlag]", blinkFlag == 1)
    }

    fun sendCallToCluster(state: CallState, callerName: String?, isWhatsApp: Boolean) {
        val formatted = if (!callerName.isNullOrBlank() && isWhatsApp) {
            "${callerName.substringBefore(" ").uppercase().take(10)} (WA)"
        } else {
            callerName
        }
        val packet = OtcPacketBuilder.buildGeneralCallPacket(
            callState = state,
            callerDisplayName = formatted,
            phoneBatteryPct = readPhoneBatteryPct(),
            signalBars = 4
        )
        writeCharacteristic(GENERAL_CHAR_UUID, packet)
        val masked = OtcPacketBuilder.redactName(callerName ?: "NONE")
        val tag = if (isWhatsApp) " (WA)" else ""
        logPacket("TX", "0x0210", "CALL $masked$tag [${state.name}]", state == CallState.INCOMING_CALL)
    }

    fun sendMessageAlert(sender: String, type: AlertType) {
        val packet = OtcPacketBuilder.buildAlertPacket(sender, type)
        writeCharacteristic(ALERTS_CHAR_UUID, packet)
        logPacket("TX", "0x0410", "${type.name} MSG ${OtcPacketBuilder.redactName(sender)}", false)
    }

    private fun writeCharacteristic(charUuid: UUID, payload: ByteArray): Boolean {
        val gatt = activeGatt ?: return false
        val service = gatt.getService(OTC_SERVICE_UUID) ?: return false
        val ch = service.getCharacteristic(charUuid) ?: return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(ch, payload, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == 0
            } else {
                @Suppress("DEPRECATION")
                ch.value = payload
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(ch)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun logPacket(dir: String, opcode: String, summary: String, accent: Boolean) {
        val next = PacketLogEntry(logSeq.incrementAndGet(), dir, opcode, summary, accent)
        _packetLogs.value = (listOf(next) + _packetLogs.value).take(30)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _linkState.value = BleLinkState.CONNECTED
                logPacket("RX", "0x0101", "GATT CONNECTED · DISCOVERING OTC", false)
                try {
                    gatt.discoverServices()
                } catch (_: SecurityException) {
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _linkState.value = BleLinkState.DISCONNECTED
                logPacket("RX", "GATT", "DISCONNECTED (status=$status)", true)
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val hasOtc = gatt.getService(OTC_SERVICE_UUID) != null
            logPacket(
                "RX",
                "GATT",
                if (hasOtc) "OTC SERVICE 0010676e FOUND" else "NO OTC SERVICE ON DEVICE",
                !hasOtc
            )
        }
    }
}
