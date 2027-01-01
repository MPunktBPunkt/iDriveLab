package lab.idrive.basic.debug

import lab.idrive.domain.RhmiDebugCommand
import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.feature.rhmi.RhmiDebugPort
import lab.idrive.protocol.etch.RhmiTriggerArg

/** Allowlisted RPC mapping — no generic Etch proxy (use raw mode for that). */
internal object RhmiDebugCommandRouter {
    val allowedRpc = setOf(
        "rhmi_ack_action",
        "rhmi_trigger_event",
        "rhmi_set_state",
        "rhmi_set_data",
        "rhmi_set_data_image",
        "rhmi_set_property",
        "rhmi_shell_apply",
        "rhmi_shell_publish",
        "rhmi_set_phone_menu",
        "rhmi_reregister_handlers",
        "rhmi_diagnose",
    )

    val labRpc = setOf(
        "lab_profile_list",
        "lab_profile_select",
        "lab_profile_sync",
        "lab_menu_register",
        "lab_logs_snapshot",
        "fullscreen_send",
        "lab_rhmi_diagnose",
        "lab_driver_trips_dump",
    )

    val rawOnly = setOf("raw_etch_send")

    private val rpcModes = setOf(RhmiDebugChannelMode.RPC, RhmiDebugChannelMode.RAW_ETCH)

    suspend fun dispatch(
        mode: RhmiDebugChannelMode,
        port: RhmiDebugPort?,
        message: RhmiDebugCommand,
    ): RhmiDebugOpResult {
        val cmd = message.command
        if (mode !in rpcModes) {
            return RhmiDebugOpResult(false, "rpc_disabled")
        }
        if (cmd in labRpc) {
            val host = RhmiDebugLabHosts.current
                ?: return RhmiDebugOpResult(false, "lab_host_unavailable")
            return dispatchLab(host, cmd, message.args)
        }
        if (cmd !in allowedRpc && cmd !in rawOnly) {
            return RhmiDebugOpResult(false, "command_not_allowed")
        }
        val sink = port ?: return RhmiDebugOpResult(false, "rhmi_session_inactive")
        return when (cmd) {
            "rhmi_ack_action" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val actionId = message.args.int("actionId") ?: return missing("actionId")
                val success = message.args.boolean("success") ?: true
                val confirmId = message.args.int("confirmId")
                sink.execute(
                    RhmiDebugOp.AckActionEvent(
                        handle = handle,
                        actionId = actionId,
                        success = success,
                        confirmId = confirmId,
                        targetModelId = message.args.int("targetModelId"),
                        targetStateId = message.args.int("targetStateId"),
                        provenance = message.source,
                    ),
                )
            }
            "rhmi_trigger_event" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val eventId = message.args.int("eventId") ?: return missing("eventId")
                val stateId = message.args.int("targetStateId") ?: message.args.int("stateId")
                val args = parseTriggerArgs(message.args)
                if (args == null && stateId == null) return missing("stateId")
                sink.execute(
                    RhmiDebugOp.TriggerEvent(
                        handle = handle,
                        eventId = eventId,
                        targetStateId = stateId ?: 0,
                        args = args,
                        provenance = message.source,
                    ),
                )
            }
            "rhmi_set_state" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val stateId = message.args.int("stateId") ?: return missing("stateId")
                sink.execute(RhmiDebugOp.SetState(handle, stateId, message.source))
            }
            "rhmi_set_data" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val modelId = message.args.int("modelId") ?: return missing("modelId")
                val text = message.args["text"] ?: return missing("text")
                sink.execute(RhmiDebugOp.SetDataString(handle, modelId, text, message.source))
            }
            "rhmi_set_data_image" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val modelId = message.args.int("modelId") ?: return missing("modelId")
                val raw = message.args["imageBase64"] ?: return missing("imageBase64")
                val bytes = decodeBase64(raw) ?: return RhmiDebugOpResult(false, "invalid_image_base64")
                sink.execute(RhmiDebugOp.SetDataImage(handle, modelId, bytes, message.source))
            }
            "rhmi_set_property" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val componentId = message.args.int("componentId")
                    ?: message.args.int("modelId")
                    ?: return missing("componentId")
                val propertyId = message.args.int("propertyId") ?: return missing("propertyId")
                val value = message.args["value"] ?: message.args["propertyValue"] ?: return missing("value")
                sink.execute(
                    RhmiDebugOp.SetProperty(handle, componentId, propertyId, value, message.source),
                )
            }
            "rhmi_shell_apply" -> {
                val trackIndex = message.args.int("trackIndex")
                val title = message.args["title"]
                val artist = message.args["artist"]
                val image = message.args["imageBase64"]?.let { decodeBase64(it) }
                sink.execute(
                    RhmiDebugOp.ShellApply(
                        trackIndex = trackIndex,
                        title = title,
                        artist = artist,
                        imageJpeg = image,
                        provenance = message.source,
                    ),
                )
            }
            "rhmi_shell_publish" -> sink.execute(RhmiDebugOp.ShellPublish(message.source))
            "rhmi_set_phone_menu" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val modelId = message.args.int("modelId") ?: return missing("modelId")
                val raw = message.args["labels"] ?: message.args["text"] ?: return missing("labels")
                val labels = raw.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                if (labels.isEmpty()) return RhmiDebugOpResult(false, "playlist_empty")
                sink.execute(
                    RhmiDebugOp.SetPhonePlaylist(
                        handle = handle,
                        listModelId = modelId,
                        rowLabels = labels,
                        provenance = message.source,
                    ),
                )
            }
            "rhmi_reregister_handlers" -> {
                val handle = message.args.int("handle") ?: return missing("handle")
                val ident = message.args["eventIdent"] ?: message.args["ident"] ?: return missing("eventIdent")
                val actionId = message.args.int("actionId") ?: lab.idrive.protocol.etch.RhmiCalls.RHMI_ACTION_HANDLER_WILDCARD
                sink.execute(RhmiDebugOp.ReregisterHandlers(handle, actionId, ident, message.source))
            }
            "rhmi_diagnose" -> sink.execute(RhmiDebugOp.Diagnose(message.source))
            "raw_etch_send" -> {
                val payload = message.args["frameBase64"] ?: return missing("frameBase64")
                sink.execute(RhmiDebugOp.RawEtchSend(payload, message.source))
            }
            else -> RhmiDebugOpResult(false, "command_not_allowed")
        }
    }

    private suspend fun dispatchLab(
        host: RhmiDebugLabHost,
        cmd: String,
        args: Map<String, String>,
    ): RhmiDebugOpResult = when (cmd) {
        "lab_profile_list" -> host.profileList()
        "lab_profile_select" -> {
            val id = args["profileId"] ?: return missing("profileId")
            host.profileSelect(id)
        }
        "lab_profile_sync" -> host.profileSyncSftp()
        "lab_menu_register" -> {
            val confirm = args.boolean("confirmFieldRun") ?: false
            host.menuRegister(args["profileId"], confirm)
        }
        "lab_logs_snapshot" -> {
            val max = args.int("maxImageJournal") ?: 20
            host.logsSnapshot(max)
        }
        "fullscreen_send" -> {
            val modelId = args.int("modelId") ?: 456
            host.fullscreenSend(args["profile"], args["imageBase64"], modelId)
        }
        "lab_rhmi_diagnose" -> host.rhmiDiagnose()
        "lab_driver_trips_dump" -> host.driverTripsDump()
        else -> RhmiDebugOpResult(false, "command_not_allowed")
    }

    private fun missing(field: String) = RhmiDebugOpResult(false, "missing_$field")

    private fun Map<String, String>.int(key: String): Int? = this[key]?.toIntOrNull()

    private fun Map<String, String>.boolean(key: String): Boolean? = this[key]?.toBooleanStrictOrNull()

    private fun decodeBase64(raw: String): ByteArray? =
        runCatching { java.util.Base64.getDecoder().decode(raw.trim()) }.getOrNull()

    private fun parseTriggerArgs(args: Map<String, String>): Map<Int, RhmiTriggerArg>? {
        val explicit = args.filterKeys { it.startsWith("param") || it.startsWith("arg") }
            .mapNotNull { (key, raw) ->
                val index = key.removePrefix("param").removePrefix("arg").toIntOrNull() ?: return@mapNotNull null
                index to parseTriggerValue(raw)
            }.toMap()
        if (explicit.isNotEmpty()) return explicit
        if (args["param0"] != null || args["arg0"] != null) return explicit
        val visible = args["param23"] ?: args["visible"]
        if (visible != null) {
            return mapOf(23 to RhmiTriggerArg.BoolValue(visible.toBooleanStrictOrNull() ?: true))
        }
        if (args["param0"] == "null") return mapOf(0 to RhmiTriggerArg.NullArg)
        if (args["popup"] != null) {
            val show = args.boolean("popup") ?: true
            return mapOf(0 to RhmiTriggerArg.BoolValue(show))
        }
        return null
    }

    private fun parseTriggerValue(raw: String): RhmiTriggerArg = when {
        raw.equals("null", ignoreCase = true) -> RhmiTriggerArg.NullArg
        raw.equals("true", ignoreCase = true) -> RhmiTriggerArg.BoolValue(true)
        raw.equals("false", ignoreCase = true) -> RhmiTriggerArg.BoolValue(false)
        raw.toIntOrNull() != null -> RhmiTriggerArg.Index(raw.toInt())
        else -> RhmiTriggerArg.State(0)
    }
}