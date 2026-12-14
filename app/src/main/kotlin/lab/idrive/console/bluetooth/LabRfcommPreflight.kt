package lab.idrive.console.bluetooth

import lab.idrive.console.labagent.LabAgentClient
import lab.idrive.console.link.MyBmwTunnelPorts
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager

/** Lab findings (7T A/B Dec 2026): myBMW and AAIdrive can hold RFCOMM channel 6. */
object LabRfcommPreflight {
    const val MYBMW_PACKAGE = "de.bmw.connected.mobile20.row"
    const val AAIDRIVE_LABDBG_PACKAGE = "me.hufman.androidautoidrive.labdbg"

    val SPP_COMPETITOR_PACKAGES = listOf(MYBMW_PACKAGE, AAIDRIVE_LABDBG_PACKAGE)

    fun hasBluetoothRuntimePermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= 31) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun competitorPackagesRunning(context: Context): List<String> {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return emptyList()
        val processes = manager.runningAppProcesses ?: return emptyList()
        val running = processes.flatMap { proc ->
            buildList {
                add(proc.processName)
                proc.pkgList?.forEach { add(it) }
            }
        }.toSet()
        return SPP_COMPETITOR_PACKAGES.filter { pkg ->
            running.any { it == pkg || it.startsWith("$pkg:") }
        }
    }

    fun sppConflictMessage(running: List<String>): String? {
        if (running.isEmpty()) {
            return null
        }
        val labels = running.map { pkg ->
            when (pkg) {
                MYBMW_PACKAGE -> "myBMW/Connected"
                AAIDRIVE_LABDBG_PACKAGE -> "AAIdrive labdbg"
                else -> pkg
            }
        }
        return "SPP-Konflikt: ${labels.joinToString(", ")} läuft — vor RFCOMM Kanal 6 beenden " +
            "(myBMW hält oft Kanal 6; für signChallenge danach myBMW wieder starten)."
    }

    fun isIdriveSimHu(address: String): Boolean =
        address.equals(LabAgentClient.HU_MAC_BMW_38304, ignoreCase = true)

    fun isMyBmwInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(MYBMW_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    /** Blocks connect when myBMW missing or no localhost proxy port is open. */
    fun myBmwTunnelBlockReason(
        context: Context,
        host: String,
        port: Int,
        portReachable: Boolean,
    ): String? {
        if (!isMyBmwInstalled(context)) {
            return "myBMW/Connected fehlt ($MYBMW_PACKAGE) — Tunnel und signChallenge brauchen die App."
        }
        if (!portReachable) {
            val ports = MyBmwTunnelPorts.PROBE_ORDER.joinToString()
            return "Kein Tunnel auf $host:$port. myBMW am Fahrzeug verbunden? Ports $ports scannen."
        }
        return null
    }

    fun myBmwTunnelSoftHint(context: Context): String? {
        val running = competitorPackagesRunning(context)
        if (MYBMW_PACKAGE !in running) {
            return "myBMW-Prozess nicht in der Vordergrundliste — wenn Connected trotzdem proxyt, Tunnel kann gehen."
        }
        return null
    }
}