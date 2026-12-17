package lab.idrive.domain

import kotlinx.serialization.Serializable

@Serializable
data class ProbeFile(
    val schema: String,
    val version: Int,
    val label: String? = null,
    val minAppVersion: String? = null,
    val lines: List<ProbeLine> = emptyList(),
    val registers: List<String> = emptyList(),
    /** CDS property name → ident string (AAIdrive / IDriveConnectKit idents). */
    val registerIdents: Map<String, String> = emptyMap(),
    /** Expand empty registers/idents from bundled [CdsPropertyCatalog] (Kit / AAIdrive). */
    val cdsUseFullCatalog: Boolean = false,
    val cdsSubscribeIntervalMs: Int? = null,
    /** Faster `intervalLimit` for speed/RPM-style properties when cadence tier is FAST. */
    val cdsSubscribeFastIntervalMs: Int? = null,
    val cdsStaggerMs: Int? = null,
    val cdsPropertyWaitMs: Int? = null,
)

@Serializable
data class ProbeLine(
    val modelId: Int,
    val text: String,
)

/**
 * Optional replacement for the built-in menu lines and register names.
 * Empty lists mean the caller keeps its built-in values.
 * `vehicle.VIN` is rejected so a pulled file cannot add that read.
 */
data class ProbePlan(
    val label: String = "",
    val minAppVersion: String? = null,
    val lines: List<Pair<Int, String>>,
    val registers: List<String>,
    val registerIdents: Map<String, String> = emptyMap(),
    val cdsUseFullCatalog: Boolean = false,
    val cdsSubscribeIntervalMs: Int? = null,
    /** Faster `intervalLimit` for speed/RPM-style properties when cadence tier is FAST. */
    val cdsSubscribeFastIntervalMs: Int? = null,
    val cdsStaggerMs: Int? = null,
    val cdsPropertyWaitMs: Int? = null,
) {
    companion object {
        val EMPTY = ProbePlan(lines = emptyList(), registers = emptyList())

        fun parse(text: String): ProbePlan {
            val file = DomainJson.json.decodeFromString<ProbeFile>(text)
            require(file.schema == Schemas.PROBE) { "unexpected probe schema" }
            require(file.version == Schemas.VERSION) { "unsupported probe version" }
            file.label?.let { label ->
                require(label.isNotBlank() && label.length <= 80) { "probe label is empty or too long" }
            }
            file.minAppVersion?.let { version ->
                require(version.matches(Regex("\\d+(\\.\\d+){0,2}"))) { "minAppVersion must look like 0.3.1" }
            }
            require(file.lines.size <= 32) { "too many probe lines" }
            require(file.registers.size <= 320 || file.cdsUseFullCatalog) { "too many probe registers" }
            val lines = file.lines.map { line ->
                require(line.modelId in 1..65535) { "modelId out of range" }
                require(line.text.isNotBlank() && line.text.length <= 200) { "probe line text is empty or too long" }
                line.modelId to line.text
            }
            val catalogRegisters = if (file.cdsUseFullCatalog && file.registers.isEmpty()) {
                CdsPropertyCatalog.probeRegisterNames()
            } else {
                emptyList()
            }
            val catalogIdents = if (file.cdsUseFullCatalog && file.registerIdents.isEmpty()) {
                CdsPropertyCatalog.probeRegisterIdents()
            } else {
                emptyMap()
            }
            val registers = (if (file.registers.isNotEmpty()) file.registers else catalogRegisters).map { name ->
                require(name.isNotBlank() && name.length <= 80) { "probe register name is empty or too long" }
                require(name != "vehicle.VIN") { "vehicle.VIN is not a probe register" }
                name
            }
            require(registers.size <= 320) { "too many probe registers after catalog expansion" }
            file.cdsSubscribeIntervalMs?.let { ms ->
                require(ms in 50..60_000) { "cdsSubscribeIntervalMs out of range" }
            }
            file.cdsSubscribeFastIntervalMs?.let { ms ->
                require(ms in 50..10_000) { "cdsSubscribeFastIntervalMs out of range" }
            }
            file.cdsStaggerMs?.let { ms ->
                require(ms in 0..5_000) { "cdsStaggerMs out of range" }
            }
            file.cdsPropertyWaitMs?.let { ms ->
                require(ms in 200..30_000) { "cdsPropertyWaitMs out of range" }
            }
            val mergedIdents = if (file.registerIdents.isNotEmpty()) file.registerIdents else catalogIdents
            mergedIdents.forEach { (name, ident) ->
                require(name.isNotBlank() && name.length <= 80) { "registerIdents key invalid" }
                require(ident.matches(Regex("\\d+"))) { "registerIdents value must be numeric ident" }
                require(name != "vehicle.VIN") { "vehicle.VIN is not a probe register" }
            }
            return ProbePlan(
                label = file.label?.trim().orEmpty(),
                minAppVersion = file.minAppVersion?.trim(),
                lines = lines,
                registers = registers,
                registerIdents = mergedIdents,
                cdsUseFullCatalog = file.cdsUseFullCatalog,
                cdsSubscribeIntervalMs = file.cdsSubscribeIntervalMs,
                cdsSubscribeFastIntervalMs = file.cdsSubscribeFastIntervalMs,
                cdsStaggerMs = file.cdsStaggerMs,
                cdsPropertyWaitMs = file.cdsPropertyWaitMs,
            )
        }
    }

    fun registerIdent(propertyName: String): String? = registerIdents[propertyName]

    fun requireCompatible(appVersion: String) {
        val minimum = minAppVersion ?: return
        require(AppVersion.atLeast(appVersion, minimum)) {
            "probe needs iDriveLab $minimum or newer, installed $appVersion"
        }
    }
}

object AppVersion {
    fun atLeast(current: String, minimum: String): Boolean {
        val left = parts(current)
        val right = parts(minimum)
        val count = maxOf(left.size, right.size)
        for (index in 0 until count) {
            val currentPart = left.getOrElse(index) { 0 }
            val minimumPart = right.getOrElse(index) { 0 }
            if (currentPart != minimumPart) {
                return currentPart > minimumPart
            }
        }
        return true
    }

    private fun parts(version: String): List<Int> {
        return version.split('.').map { segment -> segment.toIntOrNull() ?: 0 }
    }
}
