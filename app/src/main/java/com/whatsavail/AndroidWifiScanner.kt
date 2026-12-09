package com.whatsavail

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.ScanResult
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.Closeable

data class WifiScanOutcome(
    val networks: List<WifiNetwork>,
    val requestAccepted: Boolean,
    val resultsUpdated: Boolean
)

class AndroidWifiScanner(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val wifiManager = appContext.getSystemService(WifiManager::class.java)
    private val identifierHasher = LocalIdentifierHasher()
    private val handler = Handler(Looper.getMainLooper())
    private var receiver: BroadcastReceiver? = null
    private var pendingCallback: ((Result<WifiScanOutcome>) -> Unit)? = null
    private var timeout: Runnable? = null

    fun start(callback: (Result<WifiScanOutcome>) -> Unit) {
        stop()
        if (!wifiManager.isWifiEnabled) {
            callback(Result.failure(IllegalStateException("Wi-Fi is turned off. Turn it on and try again.")))
            return
        }

        pendingCallback = callback
        val scanReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val updated = intent?.getBooleanExtra(
                    WifiManager.EXTRA_RESULTS_UPDATED,
                    false
                ) ?: false
                complete(
                    Result.success(
                        WifiScanOutcome(readResults(), requestAccepted = true, resultsUpdated = updated)
                    )
                )
            }
        }
        receiver = scanReceiver

        try {
            val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            if (Build.VERSION.SDK_INT >= 33) {
                appContext.registerReceiver(scanReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appContext.registerReceiver(scanReceiver, filter)
            }

            val accepted = wifiManager.startScan()
            if (!accepted) {
                complete(
                    Result.success(
                        WifiScanOutcome(
                            networks = readResults(),
                            requestAccepted = false,
                            resultsUpdated = false
                        )
                    )
                )
                return
            }

            val timeoutTask = Runnable {
                complete(
                    Result.success(
                        WifiScanOutcome(
                            networks = readResults(),
                            requestAccepted = true,
                            resultsUpdated = false
                        )
                    )
                )
            }
            timeout = timeoutTask
            handler.postDelayed(timeoutTask, SCAN_TIMEOUT_MILLIS)
        } catch (securityError: SecurityException) {
            complete(Result.failure(securityError))
        } catch (error: RuntimeException) {
            complete(Result.failure(error))
        }
    }

    fun stop() {
        if (pendingCallback != null) {
            complete(
                Result.failure(
                    IllegalStateException("Scan stopped because WhatsAvail left the foreground.")
                )
            )
        } else {
            unregisterReceiver()
        }
    }

    override fun close() {
        stop()
    }

    private fun readResults(): List<WifiNetwork> {
        val nowElapsedMicros = SystemClock.elapsedRealtimeNanos() / 1_000L
        val nowWallMillis = System.currentTimeMillis()
        return wifiManager.scanResults.orEmpty()
            .mapNotNull { result -> result.toWifiNetwork(nowElapsedMicros, nowWallMillis) }
            .sortedByDescending(WifiNetwork::rssiDbm)
    }

    private fun ScanResult.toWifiNetwork(
        nowElapsedMicros: Long,
        nowWallMillis: Long
    ): WifiNetwork? {
        val identifier = try {
            identifierHasher.hashWifiBssid(BSSID ?: return null)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val ageMillis = if (timestamp > 0L && timestamp <= nowElapsedMicros) {
            (nowElapsedMicros - timestamp) / 1_000L
        } else {
            0L
        }
        val name = SSID.takeUnless {
            it.isNullOrBlank() || it == WifiManager.UNKNOWN_SSID
        } ?: "Hidden or unavailable network"

        return WifiNetwork(
            localIdentifier = identifier,
            ssid = name,
            rssiDbm = level,
            frequencyMhz = frequency,
            security = WifiSecurityClassifier.classify(capabilities),
            observedAtMillis = nowWallMillis - ageMillis,
            advertisedCapabilities = capabilities ?: "Not reported by Android"
        )
    }

    private fun complete(result: Result<WifiScanOutcome>) {
        val callback = pendingCallback ?: return
        pendingCallback = null
        unregisterReceiver()
        callback(result)
    }

    private fun unregisterReceiver() {
        timeout?.let(handler::removeCallbacks)
        timeout = null
        receiver?.let {
            try {
                appContext.unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
                // It may already have been unregistered by Android.
            }
        }
        receiver = null
    }

    private companion object {
        const val SCAN_TIMEOUT_MILLIS = 15_000L
    }
}
