package lab.idrive.console.security

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.io.File

/**
 * Signs SAS challenges through the installed myBMW / Connected security module.
 * No private keys in this app; reflection targets the same OEM entry points
 * IDriveConnectKitAndroid documents. Evidence: desk audit, not yet measured on the OnePlus.
 */
class OemSecurityBridge(private val context: Context) {
    private val bundleFile = File(context.filesDir, "secrets/sas-bundle.p7b")

    private var oemPackage: String? = null
    private var module: Any? = null
    private var moduleClass: Class<*>? = null
    private var securityHandle: Int? = null

    fun bundlePath(): String = bundleFile.absolutePath

    fun installedOemPackages(): List<String> {
        val pm = context.packageManager
        val found = LinkedHashSet<String>()
        for (packageName in OEM_PACKAGES) {
            if (pm.canSeePackage(packageName)) {
                found.add(packageName)
            }
        }
        for (packageName in discoverClassicSecurityPackages(pm)) {
            found.add(packageName)
        }
        return found.toList()
    }

    fun prepareCertificate(): Result<ByteArray> {
        if (bundleFile.isFile && bundleFile.length() > 0) {
            return Result.success(bundleFile.readBytes())
        }
        return runCatching {
            val handle = connectModule().getOrThrow()
            invokeBytes("getCertificates", handle) ?: error(
                "myBMW lieferte kein Zertifikatsbündel. Lege optional PKCS#7 unter ${bundleFile.path}.",
            )
        }
    }

    fun signChallenge(challenge: ByteArray): Result<ByteArray> {
        require(challenge.size == 16) { "Challenge muss 16 Byte haben, war ${challenge.size}." }
        return runCatching {
            val handle = connectModule().getOrThrow()
            invokeBytes("signChallenge", handle, challenge)
                ?: error("myBMW hat keine Signatur geliefert.")
        }
    }

    fun release() {
        val handle = securityHandle
        val clazz = moduleClass
        val instance = module
        if (handle != null && clazz != null && instance != null) {
            runCatching { invokeVoid("releaseSecurityContext", handle) }
            runCatching { invokeVoid("destroy", handle) }
        }
        securityHandle = null
        runCatching { invokeVoid("deInit") }
        module = null
        moduleClass = null
        oemPackage = null
    }

    private fun connectModule(): Result<Int> {
        securityHandle?.let { return Result.success(it) }
        val pkg = installedOemPackages().firstOrNull()
            ?: return Result.failure(
                IllegalStateException("Keine myBMW-/Connected-App gefunden. Vor der Fahrt myBMW installieren und einloggen."),
            )
        return runCatching {
            val foreign = context.createPackageContext(
                pkg,
                Context.CONTEXT_INCLUDE_CODE or Context.CONTEXT_IGNORE_SECURITY,
            )
            val loader = foreign.classLoader
            val clazz = loadSecurityClass(loader)
                ?: error("Security-Modul in $pkg nicht gefunden.")
            val instance = clazz.getDeclaredConstructor().newInstance()
            invokeVoidOn(clazz, instance, "init", "bmw")
            val handle = createSecurityHandle(clazz, instance, context.packageName)
                ?: error(
                    "createSecurityContext für ${context.packageName} fehlgeschlagen " +
                        "(myBMW-Paket $pkg; OEM erwartet pkg+appName).",
                )
            oemPackage = pkg
            module = instance
            moduleClass = clazz
            securityHandle = handle
            handle
        }
    }

    private fun createSecurityHandle(clazz: Class<*>, instance: Any, clientPackage: String): Int? {
        val appNames = listOf(clientPackage, "iDriveLab", "lab.idrive.console")
        for (appName in appNames.distinct()) {
            val handle = invokeIntOn(clazz, instance, "createSecurityContext", clientPackage, appName)
            if (handle != null && handle > 0) {
                return handle
            }
        }
        return invokeIntOn(clazz, instance, "createSecurityContext", clientPackage, clientPackage)
    }

    fun lastOemPackage(): String? = oemPackage

    private fun loadSecurityClass(loader: ClassLoader): Class<*>? {
        val names = listOf(
            "com.bmwgroup.connected.core.security.SecurityModule",
            "com.bmwgroup.connected.core.security.audio.AudioModule",
        )
        for (name in names) {
            val found = runCatching { loader.loadClass(name) }.getOrNull()
            if (found != null) {
                return found
            }
        }
        return null
    }

    private fun invokeVoid(name: String, vararg args: Any?) {
        val clazz = moduleClass ?: return
        val instance = module ?: return
        invokeVoidOn(clazz, instance, name, *args)
    }

    private fun invokeVoidOn(clazz: Class<*>, instance: Any, name: String, vararg args: Any?) {
        val method = clazz.methods.firstOrNull { candidate ->
            candidate.name == name && candidate.parameterTypes.size == args.size
        } ?: clazz.getMethod(name, *args.map { it?.javaClass ?: Any::class.java }.toTypedArray())
        method.invoke(instance, *args)
    }

    private fun invokeInt(name: String, vararg args: Any?): Int? {
        val clazz = moduleClass ?: return null
        val instance = module ?: return null
        return invokeIntOn(clazz, instance, name, *args)
    }

    private fun invokeIntOn(clazz: Class<*>, instance: Any, name: String, vararg args: Any?): Int? {
        val method = clazz.methods.firstOrNull { candidate ->
            candidate.name == name && candidate.parameterTypes.size == args.size
        } ?: return null
        val value = method.invoke(instance, *args) ?: return null
        return when (value) {
            is Int -> value
            is Integer -> value.toInt()
            is Long -> value.toInt()
            else -> null
        }
    }

    private fun invokeBytes(name: String, vararg args: Any?): ByteArray? {
        val clazz = moduleClass ?: return null
        val instance = module ?: return null
        val method = clazz.methods.firstOrNull { candidate ->
            candidate.name == name && candidate.parameterTypes.size == args.size
        } ?: return null
        return method.invoke(instance, *args) as? ByteArray
    }

    private fun PackageManager.canSeePackage(packageName: String): Boolean {
        return runCatching {
            getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    private fun discoverClassicSecurityPackages(pm: PackageManager): List<String> {
        val found = LinkedHashSet<String>()
        for (action in SECURITY_SERVICE_ACTIONS) {
            val intent = Intent(action)
            val services = pm.queryIntentServices(intent, PackageManager.MATCH_DEFAULT_ONLY)
            for (resolve in services) {
                val packageName = resolve.serviceInfo?.packageName
                if (!packageName.isNullOrBlank()) {
                    found.add(packageName)
                }
            }
        }
        return found.toList()
    }

    companion object {
        val OEM_PACKAGES = listOf(
            "de.bmw.connected.mobile20.row",
            "de.bmw.connected.mobile20.eu",
            "de.bmw.connected.mobile20.na",
            "de.bmw.connected.mobile20.hm",
            "de.bmw.connected.mobile20.kr",
            "de.bmw.connected.mobile20.cn",
            "de.mini.connected.mobile20.row",
            "de.mini.connected.mobile20.eu",
            "de.mini.connected.mobile20.na",
            "de.mini.connected.mobile20.hm",
            "de.mini.connected.mobile20.kr",
            "de.mini.connected.mobile20.cn",
            "de.j29.connected.mobile20.row",
            "de.j29.connected.mobile20.eu",
            "de.j29.connected.mobile20.na",
            "de.bmw.connected",
            "de.bmw.connected.na",
            "de.mini.connected",
            "de.mini.connected.na",
            "com.bmwgroup.connected.bmw",
            "com.bmwgroup.connected.bmw.usa",
            "com.bmwgroup.connected.mini",
            "com.bmwgroup.connected.mini.usa",
        )

        private val SECURITY_SERVICE_ACTIONS = listOf(
            "com.bmwgroup.connected.bmw.SECURITY_SERVICE",
            "com.bmwgroup.connected.mini.SECURITY_SERVICE",
        )
    }
}