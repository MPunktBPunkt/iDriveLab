package lab.idrive.security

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
    private val appSideBundleFile = File(context.filesDir, "secrets/sas-app.p7b")
    private val wireOneShotFlag = File(context.filesDir, "secrets/wire-one-shot.flag")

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

    /** True when every enumerated strategy shares the same cert SHA (appName sweep may be pointless). */
    var lastCertProbeUniformSha: Boolean = false
        private set

    var lastGetCertificatesUniformSha: Boolean = false
        private set

    var lastLoadAppCertUniformSha: Boolean = false
        private set

    /** Set when no strategy produced loadAppCert bytes — reflection probe summary. */
    var lastLoadAppCertProbeNote: String = ""
        private set

    var lastMaterialCompare: CertMaterialCompare? = null
        private set

    var lastGetCertificatesValidity: Map<String, String> = emptyMap()
        private set

    var activeStrategy: CertStrategy? = null
        private set

    fun bundlePath(): String = bundleFile.absolutePath

    fun hasManualBundle(): Boolean = bundleFile.isFile && bundleFile.length() > 0L

    fun hasExternalAppBundle(): Boolean = appSideBundleFile.isFile && appSideBundleFile.length() > 0L

    fun externalAppBundlePath(): String = appSideBundleFile.absolutePath

    /** Copy host-pulled PKCS#7 into internal storage (F20 Kit-Merge APP side). */
    fun installSasAppP7bFrom(source: File): Result<Long> = runCatching {
        check(source.isFile && source.length() > 0L) { "sas-app.p7b Quelle fehlt oder leer" }
        appSideBundleFile.parentFile?.mkdirs()
        source.inputStream().use { input ->
            appSideBundleFile.outputStream().use { output -> input.copyTo(output) }
        }
        if (!wireOneShotFlag.isFile) {
            wireOneShotFlag.parentFile?.mkdirs()
            wireOneShotFlag.createNewFile()
        }
        appSideBundleFile.length()
    }

    /** Replace the merge-side APP-P7B from a named APK asset (profile-specific SAS). */
    fun installBundledSasAppAsset(assetPath: String): Result<Long> = runCatching {
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        check(bytes.isNotEmpty()) { "Asset leer: $assetPath" }
        appSideBundleFile.parentFile?.mkdirs()
        appSideBundleFile.writeBytes(bytes)
        if (!wireOneShotFlag.isFile) {
            wireOneShotFlag.parentFile?.mkdirs()
            wireOneShotFlag.createNewFile()
        }
        appSideBundleFile.length()
    }

    /** Debug APK ships smartthings APP-P7B from the lab build host (`~/idrive-lab/dist`). */
    fun ensureBundledSasAppIfMissing(): Result<String> = runCatching {
        if (hasExternalAppBundle()) {
            return@runCatching "bereits vorhanden (${appSideBundleFile.length()} B)"
        }
        val bytes = context.assets.open(BUNDLED_SAS_APP_ASSET).use { it.readBytes() }
        check(bytes.isNotEmpty()) { "Asset leer" }
        appSideBundleFile.parentFile?.mkdirs()
        appSideBundleFile.writeBytes(bytes)
        if (!wireOneShotFlag.isFile) {
            wireOneShotFlag.parentFile?.mkdirs()
            wireOneShotFlag.createNewFile()
        }
        "gebündelt installiert (${appSideBundleFile.length()} B)"
    }

    fun bundledSasAppAssetPresent(): Boolean = runCatching {
        context.assets.open(BUNDLED_SAS_APP_ASSET).close()
        true
    }.getOrDefault(false)

    fun hasWireOneShot(): Boolean = wireOneShotFlag.isFile

    /** Operator hint for Einstellungen / pre-drive (no secrets, filenames only). */
    fun secretsOperatorSummary(): String = buildList {
        if (hasManualBundle()) add("sas-bundle.p7b")
        if (hasExternalAppBundle()) add("sas-app.p7b")
        if (hasWireOneShot()) add("wire-one-shot")
        if (File(context.filesDir, "secrets/wire-multi-sweep.flag").isFile) add("wire-multi-sweep")
        if (File(context.filesDir, "secrets/sas-reference.p7b").isFile) add("sas-reference.p7b")
    }.joinToString(", ").ifBlank { "F20: sas-app.p7b + myBMW-Tunnel + Kit-Merge" }

    /**
     * Vehicle wire order: Kit-merge first (AAIdrive/Kit parity); F20 default **one** HU attempt.
     * Raw `oem_getCertificates` is Sim-only — not the preferred F20 wire path when Kit merge exists.
     */
    fun planWireQueuePlan(
        deduped: List<CertStrategy>,
        vehicleBmwWire: Boolean = false,
        carProberWire: Boolean = false,
        fieldKitMandatory: Boolean = false,
    ): WireQueuePlanner.Plan {
        val hasKit = deduped.any { it.strategyId == WireQueuePlanner.REQUIRED_KIT_STRATEGY }
        val multiSweepFlag = File(context.filesDir, "secrets/wire-multi-sweep.flag").isFile
        val oneShot = hasWireOneShot() || hasKit ||
            (vehicleBmwWire && !multiSweepFlag) ||
            carProberWire
        return WireQueuePlanner.plan(
            deduped,
            vehicleBmwWire,
            carProberWire,
            fieldKitMandatory,
            oneShot,
        )
    }

    fun planWireQueue(
        deduped: List<CertStrategy>,
        vehicleBmwWire: Boolean = false,
        carProberWire: Boolean = false,
        fieldKitMandatory: Boolean = false,
    ): List<CertStrategy> = planWireQueuePlan(
        deduped,
        vehicleBmwWire,
        carProberWire,
        fieldKitMandatory,
    ).strategies

    fun wireQueueOneShotReason(
        vehicleBmwWire: Boolean,
        carProberWire: Boolean = false,
        fieldKitMandatory: Boolean = false,
    ): String = when {
        carProberWire -> "mybmw_tunnel_kit_one_shot"
        fieldKitMandatory && hasExternalAppBundle() -> "vehicle_bmw_kit_merge_one_shot"
        hasWireOneShot() -> "wire-one-shot.flag"
        hasExternalAppBundle() -> "sas-app.p7b_present"
        vehicleBmwWire && !File(context.filesDir, "secrets/wire-multi-sweep.flag").isFile ->
            "vehicle_bmw_kit_priority_one_shot"
        else -> "priority_pick"
    }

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

    /**
     * Preferred OEM PKCS#7 for display/compare — no [sas_certificate] write to the HU.
     */
    fun prepareLocalTestCertificate(): Result<CertStrategy> {
        val clientPackage = context.packageName
        if (bundleFile.isFile && bundleFile.length() > 0) {
            val bytes = bundleFile.readBytes()
            val strategy = CertStrategy("sas-bundle.p7b", clientPackage, 0, bytes)
            activeStrategy = strategy
            lastDiagnostics = SasOemDiagnostics(
                certSource = "sas-bundle.p7b",
                certByteLength = bytes.size,
                certSha256Prefix = sha256Prefix(bytes),
                clientPackage = clientPackage,
            )
            return Result.success(strategy)
        }
        if (installedOemPackages().isEmpty()) {
            return Result.failure(IllegalStateException("Keine myBMW-App in der Paket-Sichtbarkeit."))
        }
        return buildVehicleCertStrategies().mapCatching { strategies ->
            val pick = selectPreferredStrategy(strategies) ?: error("Keine SAS-Zertifikatsstrategie nach OEM-Sweep.")
            activateStrategy(pick)
            pick
        }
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
                val strategies = buildVehicleCertStrategies().getOrThrow()
                val pick = selectPreferredStrategy(strategies)
                    ?: error("Keine SAS-Zertifikatsstrategie nach OEM-Sweep.")
                activateStrategy(pick)
                pick.certBytes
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

    /**
     * Enumerates Kit-audit certificate paths per appName: getCertificates, loadAppCert, mergeBMWCert.
     * Does not contact the HU; wire proof remains a 16-byte challenge per strategy.
     */
    fun buildVehicleCertStrategies(fieldSingleContext: Boolean = false): Result<List<CertStrategy>> {
        val clientPackage = context.packageName
        return runCatching {
            ensureModuleLoaded(clientPackage).getOrThrow()
            lastMaterialCompare = null
            lastGetCertificatesValidity = emptyMap()
            lastLoadAppCertOrderNote = ""
            val strategies = mutableListOf<CertStrategy>()
            val attempts = mutableListOf<String>()
            val appNames = if (fieldSingleContext) {
                listOf(clientPackage)
            } else {
                VEHICLE_APP_NAME_ORDER
                    .plus(APP_NAME_CANDIDATES)
                    .plus(clientPackage)
                    .distinct()
            }
            val clazz = moduleClass ?: error("Security-Modul nicht geladen.")
            val instance = module ?: error("Security-Modul nicht geladen.")
            for (appName in appNames) {
                releaseSecurityContextOnly()
                val handle = invokeIntOn(clazz, instance, "createSecurityContext", clientPackage, appName)
                attempts += "$clientPackage+$appName=${handle ?: 0}"
                if (handle == null || handle <= 0) {
                    continue
                }
                strategies += strategiesForHandle(clientPackage, appName, handle)
                releaseSecurityContextOnly()
            }
            lastContextAttempts = attempts
            if (strategies.isEmpty()) {
                error(
                    "Keine Zertifikatsstrategie (getCertificates/loadAppCert/merge). Versuche: " +
                        attempts.joinToString(", ").take(240),
                )
            }
            lastCertProbes = strategies.map { strategy -> probeRowFrom(strategy) }
            noteUniformSha(strategies)
            if (strategies.none { it.strategyId == "oem_loadAppCert" }) {
                lastLoadAppCertProbeNote = lastLoadAppCertProbeDetail.ifBlank {
                    "no_nonempty_bytes_from_loadAppCert_reflection"
                }
            } else {
                lastLoadAppCertProbeNote = ""
            }
            strategies.sortedWith(compareBy({ wireSweepPriority(it.strategyId) }, { appNameIndex(it.appName) }))
        }
    }

    /** Wire queue: one probe per distinct cert SHA (sorted strategies keep Kit-merge priority). */
    fun dedupeStrategiesForWire(strategies: List<CertStrategy>): Pair<List<CertStrategy>, Int> {
        val seen = LinkedHashSet<String>()
        val out = mutableListOf<CertStrategy>()
        for (strategy in strategies) {
            if (seen.add(strategy.certSha256Prefix)) {
                out += strategy
            }
        }
        return out to (strategies.size - out.size)
    }

    private fun probeRowFrom(strategy: CertStrategy): CertProbeRow {
        val inv = strategy.inventory
        return CertProbeRow(
            appName = strategy.appName,
            handle = strategy.handle,
            certByteLength = strategy.certByteLength,
            certSha256Prefix = strategy.certSha256Prefix,
            strategyId = strategy.strategyId,
            strategyRole = CertBundleInventory.strategyRoleHint(strategy.strategyId),
            certificateCount = inv.certificateCount,
            commonNames = inv.commonNames,
            sasCertificateTypes = inv.sasCertificateTypes,
            subjectDns = inv.subjectDns,
            issuerDns = inv.issuerDns,
        )
    }

    private fun wireSweepPriority(strategyId: String): Int = when (strategyId) {
        "kit_merge_external_app_p7b" -> 0
        "oem_merge_bmw_cert" -> 1
        "oem_merge_split_get_cert" -> 2
        "oem_loadAppCert" -> 3
        "oem_merge_bmw_cert_rev" -> 4
        "oem_getCertificates" -> 5
        else -> 9
    }

    private fun appNameIndex(appName: String): Int {
        val idx = VEHICLE_APP_NAME_ORDER.indexOf(appName)
        return if (idx >= 0) idx else 999
    }

    fun activateStrategy(strategy: CertStrategy) {
        val clientPackage = context.packageName
        ensureModuleLoaded(clientPackage).getOrThrow()
        releaseSecurityContextOnly()
        val clazz = moduleClass ?: error("Security-Modul nicht geladen.")
        val instance = module ?: error("Security-Modul nicht geladen.")
        val handle = invokeIntOn(clazz, instance, "createSecurityContext", clientPackage, strategy.appName)
            ?: error("createSecurityContext für ${strategy.appName} fehlgeschlagen.")
        securityHandle = handle
        appNameUsed = strategy.appName
        activeStrategy = strategy
        lastDiagnostics = SasOemDiagnostics(
            oemPackage = oemPackage.orEmpty(),
            securityClass = clazz.name,
            securityHandle = handle,
            appNameUsed = strategy.appName,
            clientPackage = clientPackage,
            contextAttempts = lastContextAttempts,
            certSource = strategy.strategyId,
            certByteLength = strategy.certByteLength,
            certSha256Prefix = strategy.certSha256Prefix,
            certProbes = lastCertProbes,
        )
    }

    private fun strategiesForHandle(
        clientPackage: String,
        appName: String,
        handle: Int,
    ): List<CertStrategy> {
        val list = mutableListOf<CertStrategy>()
        val loadBefore = invokeLoadAppCertBytes(handle)
        val fromGet = invokeCertificateBytes("getCertificates", handle)
        val loadAfter = if (loadBefore == null) invokeLoadAppCertBytes(handle) else null
        val fromLoad = loadBefore ?: loadAfter
        if (fromGet != null && lastMaterialCompare == null) {
            when {
                loadBefore != null ->
                    lastLoadAppCertOrderNote = "before_get:${lastLoadAppCertProbeDetail.ifBlank { "ok" }}"
                loadAfter != null ->
                    lastLoadAppCertOrderNote = "after_get:${lastLoadAppCertProbeDetail.ifBlank { "ok" }}"
                else -> lastLoadAppCertOrderNote = "load_unavailable"
            }
            lastMaterialCompare = buildMaterialCompare(fromGet, fromLoad)
            lastGetCertificatesValidity = CertBundleInventory.validitySemantic(fromGet)
        }
        list += externalAppKitStrategies(appName, handle, fromGet, fromLoad)
        if (fromGet != null) {
            list += CertStrategy("oem_getCertificates", appName, handle, fromGet)
            PemCertMerge.splitKitMergeFromGet(fromGet)?.let { repacked ->
                val sha = sha256Prefix(repacked)
                if (sha != sha256Prefix(fromGet)) {
                    list += CertStrategy("oem_merge_split_get_cert", appName, handle, repacked)
                }
            }
        }
        if (fromLoad != null) {
            list += CertStrategy("oem_loadAppCert", appName, handle, fromLoad)
        }
        if (fromGet != null && fromLoad != null) {
            val forward = PemCertMerge.mergeBmwCert(fromGet, fromLoad)
            forward?.let { merged ->
                list += CertStrategy("oem_merge_bmw_cert", appName, handle, merged)
            }
            val forwardSha = forward?.let { sha256Prefix(it) }
            PemCertMerge.mergeBmwCert(fromLoad, fromGet)?.let { merged ->
                val revSha = sha256Prefix(merged)
                if (forwardSha != null && revSha != forwardSha) {
                    list += CertStrategy("oem_merge_bmw_cert_rev", appName, handle, merged)
                }
            }
        }
        return list
    }

    private var lastLoadAppCertOrderNote: String = ""

    private fun externalAppKitStrategies(
        appName: String,
        handle: Int,
        fromGet: ByteArray?,
        fromLoad: ByteArray?,
    ): List<CertStrategy> {
        if (!hasExternalAppBundle() || fromGet == null) {
            return emptyList()
        }
        val appBytes = runCatching { appSideBundleFile.readBytes() }.getOrNull()
            ?: return emptyList()
        // AAIdrive CarProber: merge full APP asset (6177 B) + full OEM getCertificates (3252 B) → ~6774 B.
        val bmwSide = fromLoad?.takeIf { it.isNotEmpty() }
            ?: fromGet
        val merged = PemCertMerge.mergeBmwCert(appBytes, bmwSide) ?: return emptyList()
        return listOf(CertStrategy("kit_merge_external_app_p7b", appName, handle, merged))
    }

    private fun buildMaterialCompare(fromGet: ByteArray, fromLoad: ByteArray?): CertMaterialCompare {
        val outcome = when {
            fromLoad == null || fromLoad.isEmpty() -> {
                if (lastLoadAppCertProbeDetail.contains("miss", ignoreCase = true)) {
                    "METHOD_MISS_OR_EMPTY"
                } else {
                    "EMPTY"
                }
            }
            else -> "MATERIAL"
        }
        return CertMaterialCompare(
            loadAppCertOutcome = outcome,
            loadOrderNote = lastLoadAppCertOrderNote,
            getCertSha256Prefix = sha256Prefix(fromGet),
            loadCertSha256Prefix = fromLoad?.let { sha256Prefix(it) }.orEmpty(),
            relationship = CertMaterialRelations.relate(fromGet, fromLoad),
        )
    }

    private var lastLoadAppCertProbeDetail: String = ""

    private fun invokeCertificateBytes(method: String, handle: Int): ByteArray? {
        val bytes = invokeBytes(method, handle) ?: return null
        return bytes.takeIf { it.isNotEmpty() }
    }

    private fun invokeLoadAppCertBytes(handle: Int): ByteArray? {
        val clazz = moduleClass ?: return null
        val instance = module ?: return null
        val attempts = mutableListOf<String>()
        for (name in LOAD_APP_CERT_METHOD_NAMES) {
            invokeBytes(name, handle)?.takeIf { it.isNotEmpty() }?.let { bytes ->
                lastLoadAppCertProbeDetail = "$name(int)=${bytes.size}B"
                return bytes
            }
            attempts += "$name(int)=miss"
        }
        for (name in LOAD_APP_CERT_METHOD_NAMES) {
            for (brand in BRAND_HINTS) {
                val bytes = invokeBytes(name, brand) ?: invokeBytes(name, brand, handle)
                if (bytes != null && bytes.isNotEmpty()) {
                    lastLoadAppCertProbeDetail = "$name(brand=$brand)=${bytes.size}B"
                    return bytes
                }
                attempts += "$name($brand)=miss"
            }
        }
        for (method in clazz.methods) {
            if (method.returnType != ByteArray::class.java || method.parameterTypes.size != 1) {
                continue
            }
            if (method.name in SKIP_BYTE_PROBE_METHODS) {
                continue
            }
            val param = method.parameterTypes[0]
            val arg: Any? = when (param) {
                java.lang.Integer.TYPE, Integer::class.java -> handle
                java.lang.Long.TYPE, Long::class.java -> handle.toLong()
                String::class.java -> "bmw"
                else -> continue
            }
            val bytes = runCatching { method.invoke(instance, arg) as? ByteArray }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                lastLoadAppCertProbeDetail = "${method.name}(${param.simpleName})=${bytes.size}B"
                return bytes
            }
            attempts += "${method.name}=empty"
        }
        lastLoadAppCertProbeDetail = attempts.joinToString("; ").take(400)
        return null
    }

    private fun selectPreferredStrategy(strategies: List<CertStrategy>): CertStrategy? {
        val strategyOrder = listOf(
            "kit_merge_external_app_p7b",
            "oem_merge_bmw_cert",
            "oem_merge_split_get_cert",
            "oem_loadAppCert",
            "oem_merge_bmw_cert_rev",
            "oem_getCertificates",
        )
        for (appName in VEHICLE_APP_NAME_ORDER) {
            for (strategyId in strategyOrder) {
                val found = strategies.firstOrNull {
                    it.appName == appName && it.strategyId == strategyId
                }
                if (found != null) {
                    return found
                }
            }
        }
        return strategies.firstOrNull()
    }

    private fun noteUniformSha(strategies: List<CertStrategy>) {
        val distinct = strategies.map { it.certSha256Prefix }.distinct()
        lastCertProbeUniformSha = distinct.size == 1 && strategies.size > 1
        lastGetCertificatesUniformSha = uniformShaAmong(strategies, "oem_getCertificates")
        lastLoadAppCertUniformSha = uniformShaAmong(strategies, "oem_loadAppCert")
        if (lastCertProbeUniformSha) {
            lastCertProbes = lastCertProbes.map { row ->
                row.copy(selected = row.strategyId == strategies.first().strategyId)
            }
        }
    }

    private fun uniformShaAmong(strategies: List<CertStrategy>, strategyId: String): Boolean {
        val subset = strategies.filter { it.strategyId == strategyId }
        return subset.size > 1 && subset.map { it.certSha256Prefix }.distinct().size == 1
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
        lastCertProbeUniformSha = false
        lastGetCertificatesUniformSha = false
        lastLoadAppCertUniformSha = false
        lastLoadAppCertProbeNote = ""
        lastLoadAppCertProbeDetail = ""
        lastLoadAppCertOrderNote = ""
        lastMaterialCompare = null
        lastGetCertificatesValidity = emptyMap()
        activeStrategy = null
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
            candidate.name == name && candidate.parameterTypes.size == args.size &&
                parametersCompatible(candidate.parameterTypes, args)
        } ?: return null
        return runCatching { method.invoke(instance, *args) }.getOrNull() as? ByteArray
    }

    private fun parametersCompatible(paramTypes: Array<Class<*>>, args: Array<out Any?>): Boolean {
        if (paramTypes.size != args.size) {
            return false
        }
        for (i in paramTypes.indices) {
            val arg = args[i] ?: continue
            val param = paramTypes[i]
            when (param) {
                java.lang.Integer.TYPE, Integer::class.java ->
                    if (arg !is Int && arg !is Integer) return false
                java.lang.Long.TYPE, Long::class.java ->
                    if (arg !is Long && arg !is Int) return false
                String::class.java -> if (arg !is String) return false
            }
        }
        return true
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
        const val BUNDLED_SAS_APP_ASSET = "secrets/sas-app.p7b"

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

        private val LOAD_APP_CERT_METHOD_NAMES = listOf(
            "loadAppCert",
            "loadApplicationCert",
            "loadBMWCert",
            "loadBmwCert",
            "fetchBMWCerts",
            "getBMWCerts",
        )

        private val BRAND_HINTS = listOf("bmw", "BMW", "mini", "MINI")

        private val SKIP_BYTE_PROBE_METHODS = setOf(
            "getCertificates",
            "signChallenge",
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