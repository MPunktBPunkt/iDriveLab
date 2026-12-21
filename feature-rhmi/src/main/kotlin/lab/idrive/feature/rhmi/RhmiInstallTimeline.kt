package lab.idrive.feature.rhmi

/** One RHMI bootstrap step for the menu tab. */
data class RhmiInstallStepUi(
    val id: String,
    val label: String,
    val status: RhmiInstallStepStatus,
    val detail: String = "",
)

enum class RhmiInstallStepStatus { PENDING, ACTIVE, DONE, SKIPPED, FAILED }

/**
 * Derives a fixed-step install card from [HuMenuState.log] and RHMI phase.
 * `setResource` is marked SKIPPED when checkResource reported CACHED and no set was sent.
 */
fun HuMenuState.rhmiInstallSteps(): List<RhmiInstallStepUi> {
    if (rhmiPhase == RhmiExperimentPhase.OFF &&
        log.none { it.name.startsWith("rhmi_") || it.name.startsWith("_result_rhmi_") }
    ) {
        return emptyList()
    }
    val outgoing = log.filter { it.outgoing }.map { it.name }
    val lastOutgoing = outgoing.lastOrNull()
    val failed = rhmiPhase == RhmiExperimentPhase.FAILED
    val failedOp = errors.lastOrNull { it.name.startsWith("rhmi") || it.name.startsWith("_result_rhmi") }?.name
    val checkCached = lastRhmiResourceCheck?.contains("cached", ignoreCase = true) == true
    val setSent = outgoing.any { it.startsWith("rhmi_setResource") }

    fun statusFor(opPrefix: String, skipped: Boolean = false): RhmiInstallStepStatus = when {
        skipped -> RhmiInstallStepStatus.SKIPPED
        failed && (failedOp?.contains(opPrefix.substringAfter("rhmi_").substringBefore('(')) == true ||
            lastOutgoing?.startsWith(opPrefix) == true) -> RhmiInstallStepStatus.FAILED
        lastOutgoing?.startsWith(opPrefix) == true && !failed && rhmiPhase == RhmiExperimentPhase.BOOTSTRAPPING ->
            RhmiInstallStepStatus.ACTIVE
        outgoing.any { it.startsWith(opPrefix) } -> {
            if (failed && lastOutgoing?.startsWith(opPrefix) == true) RhmiInstallStepStatus.FAILED
            else RhmiInstallStepStatus.DONE
        }
        else -> RhmiInstallStepStatus.PENDING
    }

    val setSkipped = checkCached && !setSent && outgoing.any { it.startsWith("rhmi_checkResource") }

    return listOf(
        RhmiInstallStepUi("create", "rhmi_create", statusFor("rhmi_create")),
        RhmiInstallStepUi(
            "check",
            "rhmi_checkResource",
            statusFor("rhmi_checkResource"),
            lastRhmiResourceCheck.orEmpty(),
        ),
        RhmiInstallStepUi(
            "set",
            "rhmi_setResource",
            statusFor("rhmi_setResource", setSkipped),
            if (setSkipped) "übersprungen (HU-Cache)" else "",
        ),
        RhmiInstallStepUi("init", "rhmi_initialize", statusFor("rhmi_initialize")),
        RhmiInstallStepUi("hmi", "rhmi_addHmiEventHandler", statusFor("rhmi_addHmiEventHandler")),
        RhmiInstallStepUi("action", "rhmi_addActionEventHandler", statusFor("rhmi_addActionEventHandler")),
    ).map { step ->
        if (rhmiPhase == RhmiExperimentPhase.READY && step.status == RhmiInstallStepStatus.PENDING) {
            step.copy(status = RhmiInstallStepStatus.DONE)
        } else step
    }
}