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
    private var appNameUsed: String? = null
    private var lastContextAttempts: List<String> = emptyList()

    var lastDiagnostics: SasOemDiagnostics? = null
        private set

    var lastCertProbes: List<CertProbeRow> = emptyList()
        private set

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

    fun prepareCertificate(sweepVehicleAppNames: Boolean = false): Result<ByteArray> {
        val clientPackage = context.packageName
        lastCertProbes = emptyList()
        if (bundleFile.isFile && bundleFile.length() > 0) {
            val bytes = bundleFile.readBytes()
            lastDiagnostics = SasOemDiagnostics(
                certSource = "sas-bundle.p7b",
                certByteLength = bytes.size,
                certSha256Prefix = sha256Prefix(bytes),
                clientPackage = clientPackage,
            )
            return Result.success(bytes)
        }
        return runCatching {
            if (sweepVehicleAppNames) {
                prepareWithVehicleSweep(clientPackage)
            } else {
                prepareWithSingleContext(clientPackage)
            }
        }.onFailure {
            lastDiagnostics = SasOemDiagnostics(
                oemPackage = oemPackage.orEmpty(),
                clientPackage = clientPackage,
                contextAttempts = lastContextAttempts,
                certSource = "failed",
                certProbes = lastCertProbes,
            )
        }
    }

    private fun prepareWithSingleContext(clientPackage: String): ByteArray {
        val handle = connectModule().getOrThrow()
        return loadCertificateBytes(handle, clientPackage, emptyList())
    }

    private fun prepareWithVehicleSweep(clientPackage: String): ByteArray {
        ensureModuleLoaded(clientPackage).getOrThrow()
        val probes = LinkedHashMap<String, CertProbeRow>()
        val attempts = mutableListOf<String>()
        val appNames = VEHICLE_APP_NAME_ORDER
            .plus(APP_NAME_CANDIDATES)
            .plus(clientPackage)
            .distinct()
        for (appName in appNames) {
            releaseSecurityContextOnly()
            val handle = invokeIntOn(
                moduleClass!!,
                module!!,
                "createSecurityContext",
                clientPackage,
                appName,
            )
            attempts += "$clientPackage+$appName=${handle ?: 0}"
            if (handle == null || handle <= 0) {
                continue
            }
            val bytes = invokeBytes("getCertificates", handle)
            if (bytes == null || bytes.isEmpty()) {
                releaseSecurityContextOnly()
                continue
            }
            val row = CertProbeRow(
                appName = appName,
                handle = handle,
                certByteLength = bytes.size,
                certSha256Prefix = sha256Prefix(bytes),
            )
            probes[appName] = row
            releaseSecurityContextOnly()
        }
        lastContextAttempts = attempts
        lastCertProbes = probes.values.toList()
        if (lastCertProbes.isEmpty()) {
            error(
                "Kein myBMW-Zertifikat für einen der App-Namen. Versuche: " +
                    attempts.joinToString(", ").take(200),
            )
        }
        val pick = selectVehicleCertificate(lastCertProbes)
        val marked = lastCertProbes.map { row ->
            row.copy(selected = row.appName == pick.appName)
        }
        lastCertProbes = marked
        releaseSecurityContextOnly()
        val activeHandle = invokeIntOn(
            moduleClass!!,
            module!!,
            "createSecurityContext",
            clientPackage,
            pick.appName,
        ) ?: error("createSecurityContext für ${pick.appName} nach Sweep fehlgeschlagen.")
        securityHandle = activeHandle
        appNameUsed = pick.appName
        val bytes = invokeBytes("getCertificates", activeHandle)
            ?: error("getCertificates für ${pick.appName} fehlgeschlagen.")
        lastDiagnostics = SasOemDiagnostics(
            oemPackage = oemPackage.orEmpty(),
            securityClass = moduleClass?.name.orEmpty(),
            securityHandle = pick.handle,
            appNameUsed = pick.appName,
            clientPackage = clientPackage,
            contextAttempts = lastContextAttempts,
            certSource = "oem_getCertificates_vehicle_sweep",
            certByteLength = bytes.size,
            certSha256Prefix = sha256Prefix(bytes),
            certProbes = marked,
        )
        return bytes
    }

    private fun selectVehicleCertificate(probes: List<CertProbeRow>): CertProbeRow {
        for (preferred in VEHICLE_APP_NAME_ORDER) {
            val row = probes.firstOrNull { it.appName == preferred }
            if (row != null) {
                return row
            }
        }
        return probes.first()
    }

    private fun loadCertificateBytes(
        handle: Int,
        clientPackage: String,
        probes: List<CertProbeRow>,
    ): ByteArray {
        val bytes = invokeBytes("getCertificates", handle) ?: error(
            "myBMW lieferte kein Zertifikatsbündel. Lege optional PKCS#7 unter ${bundleFile.path}.",
        )
        lastDiagnostics = SasOemDiagnostics(
            oemPackage = oemPackage.orEmpty(),
            securityClass = moduleClass?.name.orEmpty(),
            securityHandle = handle,
            appNameUsed = appNameUsed.orEmpty(),
            clientPackage = clientPackage,
            contextAttempts = lastContextAttempts,
            certSource = "oem_getCertificates",
            certByteLength = bytes.size,
            certSha256Prefix = sha256Prefix(bytes),
            certProbes = probes,
        )
        return bytes
    }

    fun signChallenge(challenge: ByteArray): Result<ByteArray> {
        require(challenge.size == 16) { "Challenge muss 16 Byte haben, war ${challenge.size}." }
        return runCatching {
            val handle = connectModule().getOrThrow()
            val signature = invokeBytes("signChallenge", handle, challenge)
                ?: error("myBMW hat keine Signatur geliefert.")
            val prior = lastDiagnostics ?: SasOemDiagnostics()
            lastDiagnostics = prior.copy(signatureByteLength = signature.size)
            signature
        }
    }

    fun release() {
        releaseSecurityContextOnly()
        runCatching { invokeVoid("deInit") }
        module = null
        moduleClass = null
        oemPackage = null
        lastCertProbes = emptyList()
    }

    private fun releaseSecurityContextOnly() {
        val handle = securityHandle
        val clazz = moduleClass
        val instance = module
        if (handle != null && clazz != null && instance != null) {
            runCatching { invokeVoidOn(clazz, instance, "releaseSecurityContext", handle) }
            runCatching { invokeVoidOn(clazz, instance, "destroy", handle) }
        }
        securityHandle = null
        appNameUsed = null
    }

    private fun connectModule(): Result<Int> {
        securityHandle?.let { return Result.success(it) }
        val clientPackage = context.packageName
        return ensureModuleLoaded(clientPackage).mapCatching {
            createSecurityHandle(moduleClass!!, module!!, clientPackage)
                ?: error(
                    "createSecurityContext für $clientPackage fehlgeschlagen " +
                        "(myBMW-Paket ${oemPackage}; Versuche: " +
                        lastContextAttempts.joinToString(", ").take(200),
                )
        }
    }

    private fun ensureModuleLoaded(clientPackage: String): Result<Unit> {
        if (module != null && moduleClass != null) {
            return Result.success(Unit)
        }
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
            oemPackage = pkg
            module = instance
            moduleClass = clazz
        }
    }

    private fun createSecurityHandle(clazz: Class<*>, instance: Any, clientPackage: String): Int? {
        val attempts = mutableListOf<String>()
        val appNames = (listOf(clientPackage) + APP_NAME_CANDIDATES).distinct()
        for (appName in appNames) {
            releaseSecurityContextOnly()
            val handle = invokeIntOn(clazz, instance, "createSecurityContext", clientPackage, appName)
            attempts += "$clientPackage+$appName=${handle ?: 0}"
            if (handle != null && handle > 0) {
                lastContextAttempts = attempts
                appNameUsed = appName
                securityHandle = handle
                return handle
            }
        }
        lastContextAttempts = attempts
        return null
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

        /**
         * Second argument to OEM `createSecurityContext`. AAIdrive uses its own registered
         * app id inside myBMW (package it.smart12…); these names are desk guesses for F20 tuning.
         */
        /** B3 APP_AUTH CN order — tried first on `vehicle-bmw` sweeps. */
        val VEHICLE_APP_NAME_ORDER = listOf(
            "a4a_app_BMWTouchCommand_Connection_00.00.10",
            "BMWTouchCommand",
            "AndroidAutoIdrive",
            "AAIdrive",
            "it.smart12.android.aap.aap_service",
            "iDriveLab",
            "lab.idrive.console",
        )

        private val APP_NAME_CANDIDATES = listOf(
            "iDriveLab",
            "lab.idrive.console",
            "BMWTouchCommand",
            "AndroidAutoIdrive",
            "AAIdrive",
            "it.smart12.android.aap.aap_service",
            "a4a_app_BMWTouchCommand_Connection_00.00.10",
        )
    }
}