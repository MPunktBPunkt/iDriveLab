package lab.idrive.feature.rhmi.pidrive

/** Protocol constant — not F20-measured callback delivery. */
const val ACTION_PARAM_LISTINDEX = 1

data class PidriveListSelection(
    val listModelId: Int,
    val rowIndex: Int,
    val descriptionHmiStateId: Int?,
    val listIndexParam: Int = ACTION_PARAM_LISTINDEX,
)

data class PidriveFocusRequest(
    val listComponentId: Int?,
    val listIndex: Int?,
    val targetStateId: Int?,
)

/**
 * Desk definition for combined-action ACK chain (E22). Execution via debug/research only until F20-MEASURED.
 */
data class PidriveCombinedActionStep(
    val actionId: Int,
    val targetModelId: Int?,
    val targetStateId: Int,
    val confirmId: Int? = 1,
)

data class PidriveDiagnosticsView(
    val activeLogicalScreen: String,
    val descriptionHmiStateForList: Int?,
    val shellStateId: Int = PidriveDescriptionIds.AUDIO_HMI_STATE,
    val lastListSelection: PidriveListSelection?,
    val lastActionId: String?,
    val experimentalFlags: PidriveExperimentalFlags,
    val capabilitySummary: Map<String, PidriveEvidenceTier>,
    val observation: PidriveHuObservation = PidriveHuObservation(),
    val lastWirePlan: PidriveResearchWirePlan? = null,
    val lastActionResearchMode: ActionResearchMode? = null,
    val primaryTechnique: ResearchTechnique? = null,
)