package lab.idrive.console.security

/**
 * Pure selection for vehicle SAS wire attempts. [fieldKitMandatory] is a hard contract:
 * only [REQUIRED_KIT_STRATEGY] may be sent, or no wire at all.
 */
object WireQueuePlanner {
    const val REQUIRED_KIT_STRATEGY = "kit_merge_external_app_p7b"

    data class Plan(
        val requiredStrategy: String?,
        val selectedStrategy: String?,
        val selectionStatus: String,
        val strategies: List<CertStrategy>,
    ) {
        val wireAttempt: Boolean get() = strategies.isNotEmpty()
    }

    fun plan(
        deduped: List<CertStrategy>,
        vehicleBmwWire: Boolean,
        carProberWire: Boolean,
        fieldKitMandatory: Boolean,
        oneShot: Boolean,
    ): Plan {
        val sorted = deduped.sortedWith(
            compareBy({ wireSweepPriority(it.strategyId) }, { appNameIndex(it.appName) }),
        )
        val kitExternal = sorted.firstOrNull { it.strategyId == REQUIRED_KIT_STRATEGY }

        if (fieldKitMandatory) {
            return if (kitExternal != null) {
                Plan(
                    requiredStrategy = REQUIRED_KIT_STRATEGY,
                    selectedStrategy = kitExternal.strategyId,
                    selectionStatus = "REQUIRED_MATCH",
                    strategies = listOf(kitExternal),
                )
            } else {
                Plan(
                    requiredStrategy = REQUIRED_KIT_STRATEGY,
                    selectedStrategy = null,
                    selectionStatus = "REQUIRED_MISSING",
                    strategies = emptyList(),
                )
            }
        }

        if (!oneShot) {
            return Plan(
                requiredStrategy = null,
                selectedStrategy = null,
                selectionStatus = "FULL_SWEEP",
                strategies = sorted,
            )
        }

        val kitPreferred = carProberWire || vehicleBmwWire
        val pick = when {
            kitExternal != null -> kitExternal
            kitPreferred ->
                sorted.firstOrNull { it.strategyId.startsWith("oem_merge") }
                    ?: sorted.firstOrNull { it.strategyId != "oem_getCertificates" }
                    ?: sorted.firstOrNull()
            else ->
                sorted.firstOrNull { it.strategyId != "oem_getCertificates" }
                    ?: sorted.firstOrNull()
        }
        return Plan(
            requiredStrategy = null,
            selectedStrategy = pick?.strategyId,
            selectionStatus = if (pick == null) "ONE_SHOT_EMPTY" else "ONE_SHOT_PRIORITY",
            strategies = listOfNotNull(pick),
        )
    }

    private fun wireSweepPriority(strategyId: String): Int = when (strategyId) {
        REQUIRED_KIT_STRATEGY -> 0
        "oem_merge_bmw_cert" -> 1
        "oem_merge_split_get_cert" -> 2
        "oem_loadAppCert" -> 3
        "oem_merge_bmw_cert_rev" -> 4
        "oem_getCertificates" -> 5
        else -> 9
    }

    private fun appNameIndex(appName: String): Int {
        val idx = OemSecurityBridge.VEHICLE_APP_NAME_ORDER.indexOf(appName)
        return if (idx >= 0) idx else 999
    }
}