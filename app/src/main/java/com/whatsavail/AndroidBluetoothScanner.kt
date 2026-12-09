package com.whatsavail

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.Closeable

enum class BluetoothRadioKind(val label: String) {
    BLE("Bluetooth LE"),
    CLASSIC("Bluetooth Classic")
}

enum class BluetoothConnectability(val label: String) {
    CONNECTABLE("Connectable · pairing/authentication may still be required"),
    NOT_CONNECTABLE("Not connectable"),
    DISCOVERABLE("Discoverable · connection requirements unknown"),
    UNKNOWN("Connection availability unknown")
}

data class BluetoothObservation(
    val localIdentifier: String,
    val displayName: String,
    val kind: BluetoothRadioKind,
    val rssiDbm: Int?,
    val serviceUuids: List<String>,
    val connectability: BluetoothConnectability,
    val observedAtMillis: Long,
    val manufacturerIds: List<Int> = emptyList()
)

data class BluetoothScanOutcome(
    val observations: List<BluetoothObservation>,
    val bleAvailable: Boolean,
    val classicAvailable: Boolean,
    val message: String
)

/**
 * Foreground-only Bluetooth discovery. It reads advertisements/discovery broadcasts
 * and never pairs, bonds, connects, or reads remote services.
 */
class AndroidBluetoothScanner(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = manager?.adapter
    private val hasher = LocalIdentifierHasher()
    private val handler = Handler(Looper.getMainLooper())
    private val observations = linkedMapOf<String, BluetoothObservation>()
    private var bleScanner: BluetoothLeScanner? = null
    private var bleCallback: ScanCallback? = null
    private var classicReceiver: BroadcastReceiver? = null
    private var completion: ((Result<BluetoothScanOutcome>) -> Unit)? = null
    private var timeout: Runnable? = null
    private var bleAvailable = false
    private var classicAvailable = false

    fun start(callback: (Result<BluetoothScanOutcome>) -> Unit) {
        stop()
        observations.clear()
        bleAvailable = false
        classicAvailable = false
        completion = callback

        if (adapter == null) {
            finish(Result.success(outcome("This device does not support Bluetooth.")))
            return
        }
        if (adapter?.isEnabled != true) {
            finish(Result.success(outcome("Bluetooth is turned off. Turn it on and scan again.")))
            return
        }

        try {
            startBle()
            startClassic()
            timeout = Runnable {
                stopRadios()
                finish(Result.success(outcome(
                    when {
                        bleAvailable && classicAvailable -> "Bluetooth discovery finished."
                        bleAvailable -> "BLE discovery finished; Classic discovery was unavailable."
                        classicAvailable -> "Classic discovery finished; BLE scanning was unavailable."
                        else -> "Android could not start Bluetooth discovery."
                    }
                )))
            }.also { handler.postDelayed(it, SCAN_DURATION_MILLIS) }
        } catch (error: SecurityException) {
            stopRadios()
            finish(Result.failure(error))
        } catch (error: RuntimeException) {
            stopRadios()
            finish(Result.failure(error))
        }
    }

    fun stop() {
        timeout?.let(handler::removeCallbacks)
        timeout = null
        stopRadios()
        completion?.let {
            completion = null
            it(Result.failure(IllegalStateException("Bluetooth scan stopped because WhatsAvail left the foreground.")))
        }
    }

    override fun close() = stop()

    private fun startBle() {
        val scanner = adapter?.bluetoothLeScanner ?: return
        bleScanner = scanner
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return
                val address = runCatching { device.address }.getOrNull() ?: return
                addObservation(
                    address = address,
                    name = result.scanRecord?.deviceName,
                    kind = BluetoothRadioKind.BLE,
                    rssi = result.rssi,
                    uuids = result.scanRecord?.serviceUuids.orEmpty().map { it.uuid.toString() },
                    connectability = if (result.isConnectable) BluetoothConnectability.CONNECTABLE
                        else BluetoothConnectability.NOT_CONNECTABLE,
                    manufacturerIds = result.scanRecord?.manufacturerSpecificData?.let { data ->
                        (0 until data.size()).map { index -> data.keyAt(index) }
                    }.orEmpty()
                )
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { onScanResult(0, it) }
            }

            override fun onScanFailed(errorCode: Int) {
                bleAvailable = false
            }
        }
        bleCallback = callback
        scanner.startScan(callback)
        bleAvailable = true
    }

    @Suppress("DEPRECATION")
    private fun startClassic() {
        val currentAdapter = adapter ?: return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != BluetoothDevice.ACTION_FOUND) return
                val device = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    ?: return
                val address = runCatching { device.address }.getOrNull() ?: return
                val deviceName = runCatching { device.name }.getOrNull()
                val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                    .takeUnless { it == Short.MIN_VALUE }?.toInt()
                addObservation(
                    address = address,
                    name = deviceName,
                    kind = BluetoothRadioKind.CLASSIC,
                    rssi = rssi,
                    uuids = emptyList(),
                    connectability = BluetoothConnectability.DISCOVERABLE,
                    manufacturerIds = emptyList()
                )
            }
        }
        classicReceiver = receiver
        val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
        if (Build.VERSION.SDK_INT >= 33) {
            appContext.registerReceiver(
                receiver,
                filter,
                Manifest.permission.BLUETOOTH_SCAN,
                null,
                Context.RECEIVER_EXPORTED
            )
        } else {
            appContext.registerReceiver(receiver, filter)
        }
        classicAvailable = currentAdapter.startDiscovery()
    }

    private fun addObservation(
        address: String,
        name: String?,
        kind: BluetoothRadioKind,
        rssi: Int?,
        uuids: List<String>,
        connectability: BluetoothConnectability,
        manufacturerIds: List<Int>
    ) {
        val identifier = runCatching { hasher.hashRadioAddress(address) }.getOrNull() ?: return
        val key = "${kind.name}:$identifier"
        val previous = observations[key]
        observations[key] = BluetoothObservation(
            localIdentifier = identifier,
            displayName = name?.takeIf { it.isNotBlank() } ?: previous?.displayName
                ?: if (kind == BluetoothRadioKind.BLE) "Unnamed BLE device" else "Bluetooth device",
            kind = kind,
            rssiDbm = rssi ?: previous?.rssiDbm,
            serviceUuids = (uuids + previous?.serviceUuids.orEmpty()).distinct().take(MAX_SERVICE_UUIDS),
            connectability = connectability,
            observedAtMillis = System.currentTimeMillis(),
            manufacturerIds = (manufacturerIds + previous?.manufacturerIds.orEmpty()).distinct().take(MAX_MANUFACTURER_IDS)
        )
    }

    private fun outcome(message: String) = BluetoothScanOutcome(
        observations = observations.values.sortedByDescending { it.rssiDbm ?: Int.MIN_VALUE },
        bleAvailable = bleAvailable,
        classicAvailable = classicAvailable,
        message = message
    )

    private fun stopRadios() {
        bleCallback?.let { callback ->
            runCatching { bleScanner?.stopScan(callback) }
        }
        bleCallback = null
        bleScanner = null
        if (classicReceiver != null) {
            runCatching { appContext.unregisterReceiver(classicReceiver) }
            classicReceiver = null
        }
        runCatching { adapter?.cancelDiscovery() }
    }

    private fun finish(result: Result<BluetoothScanOutcome>) {
        val callback = completion ?: return
        completion = null
        timeout?.let(handler::removeCallbacks)
        timeout = null
        callback(result)
    }

    private companion object {
        const val SCAN_DURATION_MILLIS = 12_000L
        const val MAX_SERVICE_UUIDS = 16
        const val MAX_MANUFACTURER_IDS = 16
    }
}
