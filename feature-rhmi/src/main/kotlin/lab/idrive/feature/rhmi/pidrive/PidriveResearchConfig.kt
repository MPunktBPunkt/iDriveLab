package lab.idrive.feature.rhmi.pidrive

import lab.idrive.feature.rhmi.RhmiPidriveLab

/**
 * DESCRIPTION-FACT + A-2026-196 mission ids — no F20 claims.
 */
object PidriveResearchConfig {
    const val MISSION_ACK_TARGET = "E22-ACK-TARGET-STATE"
    const val MISSION_VISIBLE = "E22-VISIBLE-001"
    const val MISSION_LISTINDEX = "RHMI-LISTINDEX-001"
    const val MISSION_FOCUS = "RHMI-FOCUS-001"
    const val MISSION_POPUP_13 = "E22-POPUP-001"
    const val MISSION_POPUP_19 = "E22-POPUP-002"
    const val MISSION_STATUSBAR = "E22-STATUSBAR-001"
    const val MISSION_MULTIMEDIA = "E22-MULTIMEDIA-001"
    const val MISSION_IC_A = "E22-IC-A-001"
    const val MISSION_IC_B = "E22-IC-B-001"
    const val MISSION_IC_ENT = "E22-IC-ENT-001"
    const val MISSION_LIST_570 = "RHMI-LIST-570-001"
    const val MISSION_FS_IMAGE_001 = "FS-IMAGE-001"
    const val MISSION_FS_FRAME_001 = "FS-FRAME-001"
    const val MISSION_FS_STREAM_001 = "FS-STREAM-001"
    const val MISSION_FS_0 = "FS-0"
    const val MISSION_SETSTATE_VERIFY = "SETSTATE-VERIFY"
    const val MISSION_MAP = "MAP-001"

    /** BCA / Spotify DESCRIPTION example on list 570 region — desk only. */
    val ackTargetStateStep = PidriveCombinedActionStep(
        actionId = 382,
        targetModelId = 384,
        targetStateId = 16,
        confirmId = 1,
    )

    data class DiagnosticLabEntry(
        val id: String,
        val userLabel: String,
        val technique: ResearchTechnique,
        val missionId: String?,
        val toggles: (PidriveExperimentalFlags.() -> PidriveExperimentalFlags)? = null,
    )

    data class AdvancedLabEntry(
        val id: String,
        val userLabel: String,
        val technique: ResearchTechnique,
        val missionId: String,
        val evidenceDefault: PidriveEvidenceTier = PidriveEvidenceTier.UNKNOWN,
    )

    val screenPrimaryTechnique: Map<RhmiPidriveLab.Screen, ResearchTechnique> = mapOf(
        RhmiPidriveLab.Screen.SOURCES to ResearchTechnique.LIST_APP_SWITCHER,
        RhmiPidriveLab.Screen.MEDIA to ResearchTechnique.IMAGEID,
        RhmiPidriveLab.Screen.ACTIONS to ResearchTechnique.ACK_TARGET_STATE,
        RhmiPidriveLab.Screen.NOW_PLAYING to ResearchTechnique.DEMO_ONLY,
        RhmiPidriveLab.Screen.DIAGNOSTICS to ResearchTechnique.EVENT_EXPLORER,
        RhmiPidriveLab.Screen.SETTINGS to ResearchTechnique.FULLSCREEN_IMAGE,
    )

    val screenTechniques: Map<RhmiPidriveLab.Screen, List<ResearchTechnique>> = mapOf(
        RhmiPidriveLab.Screen.SOURCES to listOf(
            ResearchTechnique.LIST_APP_SWITCHER,
            ResearchTechnique.LISTINDEX,
            ResearchTechnique.FOCUS,
        ),
        RhmiPidriveLab.Screen.MEDIA to listOf(
            ResearchTechnique.IMAGEID,
            ResearchTechnique.IMAGEDATA,
            ResearchTechnique.LIST_PHONE_MENU,
        ),
        RhmiPidriveLab.Screen.ACTIONS to listOf(
            ResearchTechnique.LIST_CUSTOM_ACTIONS,
            ResearchTechnique.ACTION,
            ResearchTechnique.ACK_TARGET_STATE,
            ResearchTechnique.POPUP,
            ResearchTechnique.VISIBLE,
        ),
        RhmiPidriveLab.Screen.NOW_PLAYING to listOf(
            ResearchTechnique.DEMO_ONLY,
            ResearchTechnique.IMAGEDATA,
        ),
        RhmiPidriveLab.Screen.DIAGNOSTICS to listOf(
            ResearchTechnique.EVENT_EXPLORER,
            ResearchTechnique.VISIBLE,
            ResearchTechnique.STATUSBAR,
            ResearchTechnique.MULTIMEDIA_INFO,
            ResearchTechnique.INSTRUMENT_CLUSTER_DIRECT,
            ResearchTechnique.INSTRUMENT_CLUSTER_MULTIMEDIA,
        ),
        RhmiPidriveLab.Screen.SETTINGS to listOf(
            ResearchTechnique.FULLSCREEN_IMAGE,
            ResearchTechnique.FRAME_UPDATE,
            ResearchTechnique.STREAM,
            ResearchTechnique.INSTRUMENT_CLUSTER_DIRECT,
            ResearchTechnique.MAP,
        ),
    )

    val actionResearchMode: Map<String, ActionResearchMode> = mapOf(
        "fm_scan" to ActionResearchMode.ACK_TARGET_STATE,
        "dab_scan" to ActionResearchMode.DEMO_ONLY,
        "web_genre" to ActionResearchMode.DEMO_ONLY,
        "mp3_shuffle" to ActionResearchMode.DEMO_ONLY,
        "airband_search" to ActionResearchMode.FOCUS,
        "scanner_start" to ActionResearchMode.LISTINDEX,
        "scanner_stop" to ActionResearchMode.DEMO_ONLY,
        "popup_a" to ActionResearchMode.POPUP_A,
        "popup_b" to ActionResearchMode.POPUP_B,
        "visible_probe" to ActionResearchMode.VISIBLE,
        "statusbar_probe" to ActionResearchMode.STATUSBAR,
        "mm_info_probe" to ActionResearchMode.MULTIMEDIA_INFO,
        "ic_a_probe" to ActionResearchMode.INSTRUMENT_CLUSTER_A,
        "ic_b_probe" to ActionResearchMode.INSTRUMENT_CLUSTER_B,
    )

    val diagnosticEntries: List<DiagnosticLabEntry> = listOf(
        DiagnosticLabEntry("diag_ready", "RHMI READY / State", ResearchTechnique.EVENT_EXPLORER, null),
        DiagnosticLabEntry(
            "diag_setstate",
            "SETSTATE A/B (vs Focus 6)",
            ResearchTechnique.EVENT_EXPLORER,
            MISSION_SETSTATE_VERIFY,
        ),
        DiagnosticLabEntry("diag_visible", "VISIBLE (Event 11)", ResearchTechnique.VISIBLE, MISSION_VISIBLE),
        DiagnosticLabEntry("diag_listindex", "LISTINDEX", ResearchTechnique.LISTINDEX, MISSION_LISTINDEX),
        DiagnosticLabEntry("diag_ack", "Selection / ACK", ResearchTechnique.ACK_TARGET_STATE, MISSION_ACK_TARGET),
        DiagnosticLabEntry(
            "diag_popup_a",
            "Popup A (Event 1 → 13)",
            ResearchTechnique.POPUP,
            MISSION_POPUP_13,
        ) { copy(popupA = true) },
        DiagnosticLabEntry(
            "diag_popup_b",
            "Popup B (Event 5 → 19)",
            ResearchTechnique.POPUP,
            MISSION_POPUP_19,
        ) { copy(popupB = true) },
        DiagnosticLabEntry(
            "diag_focus",
            "Focus",
            ResearchTechnique.FOCUS,
            MISSION_FOCUS,
        ) { copy(focusProgrammatic = true) },
        DiagnosticLabEntry(
            "diag_statusbar",
            "Statusbar (8 / 638)",
            ResearchTechnique.STATUSBAR,
            MISSION_STATUSBAR,
        ) { copy(statusbar = true) },
        DiagnosticLabEntry(
            "diag_mm",
            "MultimediaInfo (7 / 636-637)",
            ResearchTechnique.MULTIMEDIA_INFO,
            MISSION_MULTIMEDIA,
        ) { copy(multimediaInfo = true) },
        DiagnosticLabEntry(
            "diag_ic_a",
            "Instrument Cluster A (539/540)",
            ResearchTechnique.INSTRUMENT_CLUSTER_DIRECT,
            MISSION_IC_A,
        ) { copy(icPathA = true) },
        DiagnosticLabEntry(
            "diag_ic_b",
            "Instrument Cluster B (636/637 + 7)",
            ResearchTechnique.INSTRUMENT_CLUSTER_MULTIMEDIA,
            MISSION_IC_B,
        ) { copy(icPathB = true) },
    )

    val advancedLabEntries: List<AdvancedLabEntry> = listOf(
        AdvancedLabEntry("adv_fs1", "Fullscreen Image", ResearchTechnique.FULLSCREEN_IMAGE, MISSION_FS_IMAGE_001),
        AdvancedLabEntry("adv_fs2", "Fullscreen Frame Update", ResearchTechnique.FRAME_UPDATE, MISSION_FS_FRAME_001),
        AdvancedLabEntry("adv_stream", "Stream Test", ResearchTechnique.STREAM, MISSION_FS_STREAM_001),
        AdvancedLabEntry("adv_ic", "Instrument Cluster", ResearchTechnique.INSTRUMENT_CLUSTER_DIRECT, MISSION_IC_A),
        AdvancedLabEntry("adv_map", "Map", ResearchTechnique.MAP, MISSION_MAP),
        AdvancedLabEntry("adv_cap", "Capability Summary", ResearchTechnique.EVENT_EXPLORER, "CAPABILITY-SUMMARY"),
    )

    fun popupWire(eventId: Int, show: Boolean): PidriveTriggerEventWire = PidriveTriggerEventWire(
        eventId = eventId,
        argsSummary = "{0:$show}",
        targetStateId = when (eventId) {
            PidriveDescriptionIds.Events.POPUP_STATE_13 -> 13
            PidriveDescriptionIds.Events.POPUP_STATE_19 -> 19
            else -> null
        },
        args = mapOf(0 to PidriveWireArg.Bool(show)),
    )

    fun modelsAreDistinct(): Map<String, Boolean> = mapOf(
        "636_637_vs_539_540" to (
            PidriveDescriptionIds.MultimediaInfoPath.TEXT1 != PidriveDescriptionIds.InstrumentCluster.TEXT
            ),
        "638_vs_461" to (
            PidriveDescriptionIds.StatusbarPath.TEXT != PidriveDescriptionIds.ShellNowPlaying.STATUS_BAR_IMAGE_IN_SHELL
            ),
        "state18_vs_24" to true,
        "model570_vs_playlist458" to (570 != PidriveDescriptionIds.ShellNowPlaying.PLAYLIST),
    )
}

data class PidriveTriggerEventWire(
    val eventId: Int,
    val argsSummary: String,
    val targetStateId: Int? = null,
    val args: Map<Int, PidriveWireArg>? = null,
)

/** Planned wire steps for research — IMPLEMENTED/WIRE CAPABLE ≠ F20 MEASURED. */
data class PidriveResearchWirePlan(
    val opId: String,
    val missionId: String?,
    val technique: ResearchTechnique,
    val evidenceTier: PidriveEvidenceTier,
    val setData: List<Pair<Int, String>> = emptyList(),
    val setStates: List<Int> = emptyList(),
    val triggerEvents: List<PidriveTriggerEventWire> = emptyList(),
    val ackStep: PidriveCombinedActionStep? = null,
    val notes: String = "",
)

object PidriveResearchOperations {
    fun planForAction(mode: ActionResearchMode, title: String): PidriveResearchWirePlan? = when (mode) {
        ActionResearchMode.ACK_TARGET_STATE -> PidriveResearchWirePlan(
            opId = "action_ack_target",
            missionId = PidriveResearchConfig.MISSION_ACK_TARGET,
            technique = ResearchTechnique.ACK_TARGET_STATE,
            evidenceTier = PidriveEvidenceTier.UNKNOWN,
            setData = listOf(
                PidriveResearchConfig.ackTargetStateStep.targetModelId!! to
                    PidriveResearchConfig.ackTargetStateStep.targetStateId.toString(),
            ),
            ackStep = PidriveResearchConfig.ackTargetStateStep,
            notes = "ACK_SENT ≠ ACK_ACCEPTED; confirmId desk default 1",
        )
        ActionResearchMode.POPUP_A -> popupPlan(PidriveResearchConfig.MISSION_POPUP_13, 1, 13)
        ActionResearchMode.POPUP_B -> popupPlan(PidriveResearchConfig.MISSION_POPUP_19, 5, 19)
        ActionResearchMode.VISIBLE -> PidriveResearchWirePlan(
            opId = "action_visible",
            missionId = PidriveResearchConfig.MISSION_VISIBLE,
            technique = ResearchTechnique.VISIBLE,
            evidenceTier = PidriveEvidenceTier.UNKNOWN,
            triggerEvents = listOf(
                PidriveTriggerEventWire(
                    PidriveDescriptionIds.Events.HMI_VISIBLE,
                    "{23:true}",
                    args = mapOf(23 to PidriveWireArg.Bool(true)),
                ),
            ),
            notes = "Observe rhmi_onHmiEvent id 11 param 23",
        )
        ActionResearchMode.STATUSBAR -> statusbarPlan()
        ActionResearchMode.MULTIMEDIA_INFO -> multimediaPlan()
        ActionResearchMode.INSTRUMENT_CLUSTER_A -> icDirectPlan()
        ActionResearchMode.INSTRUMENT_CLUSTER_B -> icMultimediaPlan()
        ActionResearchMode.FOCUS -> PidriveResearchWirePlan(
            opId = "action_focus",
            missionId = PidriveResearchConfig.MISSION_FOCUS,
            technique = ResearchTechnique.FOCUS,
            evidenceTier = PidriveEvidenceTier.UNKNOWN,
            triggerEvents = listOf(
                PidriveTriggerEventWire(
                    PidriveDescriptionIds.Events.FOCUS,
                    "{0:[listId], 41:[index]}",
                ),
            ),
        )
        ActionResearchMode.LISTINDEX -> PidriveResearchWirePlan(
            opId = "action_listindex",
            missionId = PidriveResearchConfig.MISSION_LISTINDEX,
            technique = ResearchTechnique.LISTINDEX,
            evidenceTier = PidriveEvidenceTier.UNKNOWN,
            notes = "RA param ACTION_PARAM_LISTINDEX=1",
        )
        ActionResearchMode.DEMO_ONLY -> null
    }

    fun planForDiagnostic(entry: PidriveResearchConfig.DiagnosticLabEntry): PidriveResearchWirePlan =
        PidriveResearchWirePlan(
            opId = entry.id,
            missionId = entry.missionId,
            technique = entry.technique,
            evidenceTier = PidriveEvidenceTier.UNKNOWN,
            notes = entry.userLabel,
        )

    internal fun popupPlan(mission: String, eventId: Int, stateId: Int) = PidriveResearchWirePlan(
        opId = "popup_$stateId",
        missionId = mission,
        technique = ResearchTechnique.POPUP,
        evidenceTier = PidriveEvidenceTier.UNKNOWN,
        triggerEvents = listOf(PidriveResearchConfig.popupWire(eventId, show = true)),
        notes = "Overlay state $stateId — not mirror fullscreen",
    )

    internal fun statusbarPlan() = PidriveResearchWirePlan(
        opId = "statusbar_8",
        missionId = PidriveResearchConfig.MISSION_STATUSBAR,
        technique = ResearchTechnique.STATUSBAR,
        evidenceTier = PidriveEvidenceTier.UNKNOWN,
        setData = listOf(PidriveDescriptionIds.StatusbarPath.TEXT to "PiDrive statusbar probe"),
        triggerEvents = listOf(
            PidriveTriggerEventWire(
                PidriveDescriptionIds.Events.STATUSBAR,
                "{0:null}",
                args = mapOf(0 to PidriveWireArg.Null),
            ),
        ),
        notes = "638 ≠ 461 shell status image",
    )

    internal fun multimediaPlan() = PidriveResearchWirePlan(
        opId = "multimedia_7",
        missionId = PidriveResearchConfig.MISSION_MULTIMEDIA,
        technique = ResearchTechnique.MULTIMEDIA_INFO,
        evidenceTier = PidriveEvidenceTier.UNKNOWN,
        setData = listOf(
            PidriveDescriptionIds.MultimediaInfoPath.TEXT1 to "PiDrive title",
            PidriveDescriptionIds.MultimediaInfoPath.TEXT2 to "PiDrive artist",
        ),
        triggerEvents = listOf(
            PidriveTriggerEventWire(
                PidriveDescriptionIds.Events.MULTIMEDIA_INFO,
                "{0:null}",
                args = mapOf(0 to PidriveWireArg.Null),
            ),
        ),
        notes = "636/637 ≠ 447/445 Path A",
    )

    internal fun icDirectPlan() = PidriveResearchWirePlan(
        opId = "ic_direct",
        missionId = PidriveResearchConfig.MISSION_IC_A,
        technique = ResearchTechnique.INSTRUMENT_CLUSTER_DIRECT,
        evidenceTier = PidriveEvidenceTier.UNKNOWN,
        setData = listOf(
            PidriveDescriptionIds.InstrumentCluster.TEXT to "IC title",
            PidriveDescriptionIds.InstrumentCluster.ADDITIONAL_TEXT to "IC artist",
        ),
        notes = "No event — 540/539 path",
    )

    internal fun icMultimediaPlan() = PidriveResearchWirePlan(
        opId = "ic_multimedia",
        missionId = PidriveResearchConfig.MISSION_IC_B,
        technique = ResearchTechnique.INSTRUMENT_CLUSTER_MULTIMEDIA,
        evidenceTier = PidriveEvidenceTier.UNKNOWN,
        setData = listOf(
            PidriveDescriptionIds.MultimediaInfoPath.TEXT1 to "IC-B title",
            PidriveDescriptionIds.MultimediaInfoPath.TEXT2 to "IC-B artist",
        ),
        triggerEvents = listOf(
            PidriveTriggerEventWire(
                PidriveDescriptionIds.Events.MULTIMEDIA_INFO,
                "{0:null}",
                args = mapOf(0 to PidriveWireArg.Null),
            ),
        ),
        notes = "IC-B uses event 7 — not IC-A",
    )
}