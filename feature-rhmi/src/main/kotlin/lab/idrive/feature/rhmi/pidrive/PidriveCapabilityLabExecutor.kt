package lab.idrive.feature.rhmi.pidrive

import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.feature.rhmi.RhmiPidriveLab
import lab.idrive.protocol.etch.RhmiPropertyId
import lab.idrive.protocol.etch.RhmiTriggerArg
import lab.idrive.protocol.stream.StreamItem

data class PidriveExecutionContext(
    val handle: Int,
    val huActionId: Int? = null,
    val listIndex: Int? = null,
    val listModelId: Int? = null,
    val provenance: String = "PIDRIVE_LAB",
)

data class PidriveExecutionResult(
    val ok: Boolean,
    val stepsCompleted: Int,
    val error: String? = null,
)

/**
 * Runs [PidriveResearchWirePlan] steps via the same primitives as Debug RPC (no raw Etch shortcut).
 * WIRE_SENT ≠ HU_ACCEPTED ≠ VISIBLE — observation updated only from RHMI events / operator input.
 */
object PidriveCapabilityLabExecutor {
  const val PROFILE_ID = "id5-pidrive-basic-rhmi"

  suspend fun execute(
      session: RhmiPidriveLab.SessionState,
      plan: PidriveResearchWirePlan,
      context: PidriveExecutionContext,
      wire: suspend (RhmiDebugOp) -> RhmiDebugOpResult,
  ): PidriveExecutionResult {
      PidriveResearchJournal.commandRequested(
          missionId = plan.missionId,
          experimentId = plan.opId,
          command = plan.technique.name,
          requestedState = session.observation.requestedHmiStateId?.toString(),
      )
      var steps = 0
      val needsState18 = plan.technique == ResearchTechnique.LIST_CUSTOM_ACTIONS ||
          plan.opId.contains("570", ignoreCase = true)
      if (needsState18) {
          val state18 = PidriveDescriptionIds.hmiStateForListModel(570) ?: 18
          session.observation = session.observation.copy(
              requestedVisibleHmiStateId = state18,
              requestedHmiStateId = state18,
          )
          PidriveResearchJournal.stateTransition(
              missionId = plan.missionId,
              kind = "REQUEST_STATE_18",
              requestedState = state18.toString(),
              observedBefore = session.observation.observedHmiStateId?.toString(),
              observedAfter = session.observation.observedHmiStateId?.toString(),
          )
          val r = wire(
              RhmiDebugOp.TriggerEvent(
                  handle = context.handle,
                  eventId = PidriveDescriptionIds.Events.FOCUS,
                  args = mapOf(0 to RhmiTriggerArg.State(state18)),
                  provenance = context.provenance,
              ),
          )
          PidriveResearchJournal.wireTx(
              plan.missionId,
              "rhmi_triggerEvent",
              r.ok,
              mapOf("eventId" to "6", "args" to "{0:$state18}", "path" to "FOCUS_MEASURED_FALLBACK"),
          )
          if (!r.ok) return PidriveExecutionResult(false, steps, r.error ?: "focus_state_18")
          steps++
      }
      if (plan.technique == ResearchTechnique.LIST_CUSTOM_ACTIONS) {
          val r = wire(
              RhmiDebugOp.SetProperty(
                  context.handle,
                  570,
                  RhmiPropertyId.LIST_COLUMNWIDTH,
                  "57,0,*",
                  context.provenance,
              ),
          )
          PidriveResearchJournal.wireTx(plan.missionId, "rhmi_setProperty", r.ok, mapOf("property" to "LIST_COLUMNWIDTH"))
          if (!r.ok) return PidriveExecutionResult(false, steps, r.error)
          steps++
      }
      for (stateId in plan.setStates) {
          session.observation = session.observation.copy(
              requestedVisibleHmiStateId = stateId,
              requestedHmiStateId = stateId,
          )
          PidriveResearchJournal.stateTransition(
              missionId = plan.missionId,
              kind = "SETSTATE_REQUEST",
              requestedState = stateId.toString(),
              observedBefore = session.observation.observedHmiStateId?.toString(),
              observedAfter = session.observation.observedHmiStateId?.toString(),
          )
          val r = wire(RhmiDebugOp.SetState(context.handle, stateId, context.provenance))
          PidriveResearchJournal.wireTx(plan.missionId, "rhmi_setState", r.ok, mapOf("stateId" to stateId.toString()))
          if (!r.ok) return PidriveExecutionResult(false, steps, r.error)
          steps++
      }
      for ((modelId, text) in plan.setData) {
          val r = wire(RhmiDebugOp.SetDataString(context.handle, modelId, text, context.provenance))
          PidriveResearchJournal.wireTx(plan.missionId, "rhmi_setData", r.ok, mapOf("modelId" to modelId.toString()))
          if (!r.ok) return PidriveExecutionResult(false, steps, r.error)
          steps++
      }
      for (trigger in plan.triggerEvents) {
          val args = triggerArgs(trigger)
          val r = wire(
              RhmiDebugOp.TriggerEvent(
                  handle = context.handle,
                  eventId = trigger.eventId,
                  targetStateId = trigger.targetStateId ?: 0,
                  args = args,
                  provenance = context.provenance,
              ),
          )
          PidriveResearchJournal.wireTx(
              plan.missionId,
              "rhmi_triggerEvent",
              r.ok,
              mapOf("eventId" to trigger.eventId.toString(), "args" to trigger.argsSummary),
          )
          if (!r.ok) return PidriveExecutionResult(false, steps, r.error)
          steps++
      }
      plan.ackStep?.let { ack ->
          PidriveResearchJournal.ackPhase(
              PidriveAckPhase.TARGET_RESOLVED,
              plan.missionId,
              ack.actionId,
              "model=${ack.targetModelId} state=${ack.targetStateId}",
          )
          val forceAck = plan.opId == "diag_ack"
          val huMatches = context.huActionId == null || context.huActionId == ack.actionId
          if (!huMatches && !forceAck) {
              PidriveResearchJournal.wireTx(
                  plan.missionId,
                  "rhmi_ackActionEvent",
                  ok = false,
                  mapOf("ackStatus" to "ACK_SKIPPED_ACTION_MISMATCH", "expected" to ack.actionId.toString()),
              )
              return@let
          }
          val actionId = context.huActionId ?: ack.actionId
          if (ack.targetModelId != null) {
              PidriveResearchJournal.ackPhase(
                  PidriveAckPhase.TARGET_DATA_SENT,
                  plan.missionId,
                  actionId,
              )
          }
          val r = wire(
              RhmiDebugOp.AckActionEvent(
                  handle = context.handle,
                  actionId = actionId,
                  confirmId = ack.confirmId,
                  targetModelId = ack.targetModelId,
                  targetStateId = ack.targetStateId,
                  provenance = context.provenance,
              ),
          )
          PidriveResearchJournal.wireTx(
              plan.missionId,
              "rhmi_ackActionEvent",
              r.ok,
              mapOf(
                  "actionId" to actionId.toString(),
                  "ackStatus" to if (r.ok) "ACK_SENT" else "NOT_SENT",
              ),
          )
          if (!r.ok) return PidriveExecutionResult(false, steps, r.error)
          PidriveResearchJournal.ackPhase(PidriveAckPhase.ACK_SENT, plan.missionId, actionId)
          PidriveResearchJournal.ackPhase(
              PidriveAckPhase.ACK_ACCEPTED_UNKNOWN,
              plan.missionId,
              actionId,
              "TARGET_VISIBLE_UNKNOWN",
          )
          steps++
      }
      if (plan.technique == ResearchTechnique.LISTINDEX && context.listIndex != null) {
          PidriveResearchJournal.record(
              PidriveJournalEntry(
                  kind = PidriveJournalKind.OBSERVATION,
                  missionId = plan.missionId,
                  listIndex = context.listIndex,
                  arguments = mapOf("ACTION_PARAM_LISTINDEX" to ACTION_PARAM_LISTINDEX.toString()),
                  evidenceTier = PidriveEvidenceTier.SOURCE_DOCUMENTATION_FACT,
              ),
          )
      }
      session.observation = session.observation.markWireSent()
      return PidriveExecutionResult(true, steps, null)
  }

  fun enrichDiagnosticPlan(entry: PidriveResearchConfig.DiagnosticLabEntry): PidriveResearchWirePlan =
      when (entry.id) {
          "diag_visible" -> PidriveResearchWirePlan(
              opId = entry.id,
              missionId = PidriveResearchConfig.MISSION_VISIBLE,
              technique = ResearchTechnique.VISIBLE,
              evidenceTier = PidriveEvidenceTier.UNKNOWN,
              triggerEvents = listOf(
                  PidriveTriggerEventWire(
                      eventId = PidriveDescriptionIds.Events.HMI_VISIBLE,
                      argsSummary = "{23:true}",
                      args = mapOf(23 to PidriveWireArg.Bool(true)),
                  ),
              ),
              notes = "VISIBLE event — F20 UNKNOWN until field",
          )
          "diag_popup_a" -> PidriveResearchOperations.popupPlan(
              PidriveResearchConfig.MISSION_POPUP_13,
              PidriveDescriptionIds.Events.POPUP_STATE_13,
              13,
          )
          "diag_popup_b" -> PidriveResearchOperations.popupPlan(
              PidriveResearchConfig.MISSION_POPUP_19,
              PidriveDescriptionIds.Events.POPUP_STATE_19,
              19,
          )
          "diag_statusbar" -> PidriveResearchOperations.statusbarPlan()
          "diag_mm" -> PidriveResearchOperations.multimediaPlan()
          "diag_ic_a" -> PidriveResearchOperations.icDirectPlan()
          "diag_ic_b" -> PidriveResearchOperations.icMultimediaPlan()
          "diag_focus" -> focusPlan(entry)
          "diag_ack" -> PidriveResearchOperations.planForAction(ActionResearchMode.ACK_TARGET_STATE, "ACK")!!
          "diag_setstate" -> PidriveResearchWirePlan(
              opId = entry.id,
              missionId = PidriveResearchConfig.MISSION_SETSTATE_VERIFY,
              technique = ResearchTechnique.EVENT_EXPLORER,
              evidenceTier = PidriveEvidenceTier.UNKNOWN,
              setStates = listOf(10, 24),
              notes = "A/B: compare to triggerEvent(6,{0:state}); operator primary evidence",
          )
          else -> PidriveResearchOperations.planForDiagnostic(entry)
      }

  private fun focusPlan(entry: PidriveResearchConfig.DiagnosticLabEntry) = PidriveResearchWirePlan(
      opId = entry.id,
      missionId = PidriveResearchConfig.MISSION_FOCUS,
      technique = ResearchTechnique.FOCUS,
      evidenceTier = PidriveEvidenceTier.UNKNOWN,
      triggerEvents = listOf(
          PidriveTriggerEventWire(
              eventId = PidriveDescriptionIds.Events.FOCUS,
              argsSummary = "{0:listId, 41:index}",
              args = mapOf(
                  0 to PidriveWireArg.Component(570),
                  41 to PidriveWireArg.Index(0),
              ),
          ),
      ),
  )

  fun ingestWireItem(session: RhmiPidriveLab.SessionState, item: StreamItem) {
      if (!item.name.startsWith("rhmi_on")) return
      val mission = session.observation.lastMissionId
      PidriveResearchJournal.rhmiEvent(item, mission)
      if (item.name != "rhmi_onHmiEvent") return
      val eventId = item.semantic["eventId"]?.toIntOrNull() ?: return
      val stateId = item.semantic["state"]?.toIntOrNull()
      when (eventId) {
          PidriveDescriptionIds.Events.HMI_VISIBLE -> {
              val visible = item.semantic["visible"]?.toBooleanStrictOrNull()
                  ?: parseVisibleParam(item.semantic["hmiEventDetail"])
              session.observation = session.observation.withObserved(
                  screen = session.observation.requestedLogicalScreen,
                  stateId = stateId,
                  visible = visible,
              )
          }
          PidriveDescriptionIds.Events.FOCUS,
          PidriveDescriptionIds.Events.POPUP_STATE_13,
          PidriveDescriptionIds.Events.POPUP_STATE_19,
          -> {
              session.observation = session.observation.copy(
                  observedHmiStateId = stateId,
                  lastWirePhase = PidriveWirePhase.OBSERVED,
              )
          }
      }
  }

  fun ingestActionEvent(
      session: RhmiPidriveLab.SessionState,
      actionId: Int,
      semantic: Map<String, String>,
  ) {
      PidriveResearchJournal.ackPhase(
          PidriveAckPhase.ACTION_RECEIVED,
          session.observation.lastMissionId,
          actionId,
      )
      val listIndex = semantic["listIndex"]?.toIntOrNull()
          ?: semantic["param1"]?.toIntOrNull()
      if (listIndex != null) {
          PidriveResearchJournal.record(
              PidriveJournalEntry(
                  kind = PidriveJournalKind.RHMI_EVENT,
                  missionId = session.observation.lastMissionId,
                  actionId = actionId,
                  listIndex = listIndex,
                  arguments = mapOf("LISTINDEX_PARAM" to ACTION_PARAM_LISTINDEX.toString()),
              ),
          )
      }
  }

  fun onReconnect(session: RhmiPidriveLab.SessionState) {
      PidriveResearchJournal.reconnect(session.observation.lastMissionId)
      session.observation = session.observation.resetObserved()
  }

  fun recordOperator(
      session: RhmiPidriveLab.SessionState,
      observation: PidriveHumanObservation,
      comment: String?,
  ) {
      PidriveResearchJournal.operatorResponse(observation, comment, session.observation.lastMissionId)
      session.observation = session.observation.copy(humanNote = "${observation.name}${comment?.let { ": $it" } ?: ""}")
  }

  private fun triggerArgs(trigger: PidriveTriggerEventWire): Map<Int, RhmiTriggerArg>? {
      val fromPlan = trigger.args ?: return trigger.targetStateId?.let {
          mapOf(0 to RhmiTriggerArg.State(it))
      }
      return fromPlan.mapValues { (_, v) -> v.toRhmi() }
  }

  private fun parseVisibleParam(detail: String?): Boolean? {
      if (detail.isNullOrBlank()) return null
      val m = Regex("""\b23[=:](true|false)\b""", RegexOption.IGNORE_CASE).find(detail) ?: return null
      return m.groupValues[1].equals("true", ignoreCase = true)
  }
}

/** Wire-plan arg encoding before Etch (mirrors [RhmiTriggerArg]). */
sealed class PidriveWireArg {
    data class State(val value: Int) : PidriveWireArg()
    data class Component(val value: Int) : PidriveWireArg()
    data class Index(val value: Int) : PidriveWireArg()
    data class Bool(val value: Boolean) : PidriveWireArg()
    data object Null : PidriveWireArg()

    fun toRhmi(): RhmiTriggerArg = when (this) {
        is State -> RhmiTriggerArg.State(value)
        is Component -> RhmiTriggerArg.Component(value)
        is Index -> RhmiTriggerArg.Index(value)
        is Bool -> RhmiTriggerArg.BoolValue(value)
        Null -> RhmiTriggerArg.NullArg
    }
}