package lab.idrive.basic.debug

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lab.idrive.basic.BasicApplication
import lab.idrive.basic.BasicRhmiCatalog
import lab.idrive.basic.MenuLaunch
import lab.idrive.basic.FieldConfirmation
import lab.idrive.basic.FullScreenImageRequest
import lab.idrive.basic.FullScreenImageSource
import lab.idrive.feature.rhmi.id5.Id5RaImageSlot
import lab.idrive.basic.FullScreenTestProfileId
import lab.idrive.basic.Id5LabImageJournal
import lab.idrive.basic.Id5MirrorWireJournal
import lab.idrive.basic.navi.NaviGpsExportStats
import lab.idrive.basic.navi.NaviGpsTestExport
import lab.idrive.basic.Id5State12ProbeJournal
import lab.idrive.basic.Id5LabTestPattern
import lab.idrive.basic.ServerStore
import lab.idrive.basic.BasicViewModel
import lab.idrive.basic.driver.DriverProfileTripStore
import lab.idrive.basic.menuLogText
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import lab.idrive.basic.syncRhmiProfilesFromSftp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.feature.rhmi.e22.RhmiObservedSession
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import org.json.JSONArray
import org.json.JSONObject

internal class RhmiDebugLabHostImpl(
    private val context: Context,
    private val model: BasicViewModel,
) : RhmiDebugLabHost {
    private val app get() = context.applicationContext as BasicApplication

    override suspend fun profileList(): RhmiDebugOpResult = withContext(Dispatchers.Main) {
        model.refreshMenuProfiles(context)
        val profiles = model.menuProfilesState.value
        val selected = model.menuProfileIdState.value
        RhmiDebugOpResult(
            ok = true,
            detail = buildMap {
                put("selectedProfileId", selected)
                put("count", profiles.size.toString())
                profiles.forEachIndexed { index, p ->
                    put("profile_${index}_id", p.id)
                    put("profile_${index}_title", p.title)
                    put("profile_${index}_mode", p.mode.name)
                }
            },
        )
    }

    override suspend fun profileSelect(profileId: String): RhmiDebugOpResult = withContext(Dispatchers.Main) {
        if (BasicRhmiCatalog.resolve(app, profileId) == null) {
            return@withContext RhmiDebugOpResult(false, "unknown_profile")
        }
        model.setMenuProfileId(context, profileId)
        RhmiDebugOpResult(ok = true, detail = mapOf("selectedProfileId" to profileId))
    }

    override suspend fun profileSyncSftp(): RhmiDebugOpResult = withContext(Dispatchers.IO) {
        val store = ServerStore(context)
        val server = runCatching { store.read().preparedForSftp() }.getOrElse {
            return@withContext RhmiDebugOpResult(false, "sftp_config_invalid")
        }
        val secret = runCatching { store.resolvePassword("") }.getOrNull().orEmpty()
        if (secret.isEmpty()) {
            return@withContext RhmiDebugOpResult(false, "sftp_password_missing")
        }
        val count = runCatching { syncRhmiProfilesFromSftp(context, server, secret) }.getOrElse { err ->
            return@withContext RhmiDebugOpResult(false, err.message ?: "sync_failed")
        }
        withContext(Dispatchers.Main) { model.refreshMenuProfiles(context) }
        RhmiDebugOpResult(ok = true, detail = mapOf("profilesSynced" to count.toString()))
    }

    override suspend fun menuRegister(profileId: String?, confirmFieldRun: Boolean): RhmiDebugOpResult =
        withContext(Dispatchers.Main) {
            if (profileId != null) {
                val resolved = BasicRhmiCatalog.resolve(app, profileId)
                    ?: return@withContext RhmiDebugOpResult(false, "unknown_profile")
                model.setMenuProfileId(context, profileId)
                val needsConfirm = resolved.vehicleFieldRun || profileId in BasicRhmiCatalog.FIELD_RUN_PROFILE_IDS
                if (needsConfirm && confirmFieldRun) {
                    model.nextFieldRun()
                }
            }
            val id = model.menuProfileIdState.value
            val profile = BasicRhmiCatalog.resolve(app, id)
                ?: return@withContext RhmiDebugOpResult(false, "no_profile")
            var ticket = model.fieldTicket.value
            val needsFieldTicket = profile.vehicleFieldRun || id in BasicRhmiCatalog.FIELD_RUN_PROFILE_IDS
            if (needsFieldTicket && ticket == null && app.menuLaunch != MenuLaunch.F20) {
                model.nextFieldRun()
                ticket = model.fieldTicket.value
            }
            val confirmation = when {
                needsFieldTicket -> ticket?.let { FieldConfirmation(id, it) }
                else -> null
            }
            if (needsFieldTicket && confirmation == null) {
                return@withContext RhmiDebugOpResult(false, "field_run_ticket_missing")
            }
            model.registerHuMenu(confirmation)
            val menu = model.awaitMenuRhmiOutcome()
            val rhmiReady = menu.rhmiPhase == RhmiExperimentPhase.READY
            RhmiDebugOpResult(
                ok = rhmiReady,
                error = when {
                    rhmiReady -> null
                    menu.rhmiPhase == RhmiExperimentPhase.FAILED -> "rhmi_failed"
                    menu.phase == MenuPhase.FAILED -> "menu_failed"
                    else -> "registration_timeout"
                },
                detail = mapOf(
                    "registeredProfileId" to id,
                    "fieldConfirmation" to (confirmation != null).toString(),
                    "menuPhase" to menu.phase.name,
                    "rhmiPhase" to menu.rhmiPhase.name,
                    "rhmiHandle" to (menu.rhmiHandle?.toString() ?: "-"),
                    "rhmiFailure" to (menu.rhmiFailure ?: "-"),
                ),
            )
        }

    override suspend fun driverTripsDump(): RhmiDebugOpResult = withContext(Dispatchers.IO) {
        val store = DriverProfileTripStore(context)
        val history = store.load()
        val encoded = tripExportJson.encodeToString(history)
        RhmiDebugOpResult(
            ok = true,
            detail = mapOf(
                "tripCount" to history.trips.size.toString(),
                "tripsJson" to encoded,
            ),
        )
    }

    override suspend fun rhmiDiagnose(): RhmiDebugOpResult = withContext(Dispatchers.Main) {
        val menu = model.menuState.value
        val profileId = model.menuProfileIdState.value
        RhmiDebugOpResult(
            ok = menu.rhmiPhase == RhmiExperimentPhase.READY,
            detail = buildMap {
                put("menuPhase", menu.phase.name)
                put("rhmiPhase", menu.rhmiPhase.name)
                put("rhmiHandle", menu.rhmiHandle?.toString() ?: "-")
                put("rhmiFailure", menu.rhmiFailure ?: "-")
                put("menuProfileId", profileId)
                put("pressCount", menu.pressCount.toString())
                if (RhmiObservedSession.isE22ObservationProfile(profileId)) {
                    putAll(RhmiObservedSession.detailMap())
                }
            },
        )
    }

    override suspend fun logsSnapshot(maxImageJournal: Int): RhmiDebugOpResult = withContext(Dispatchers.IO) {
        val menu = model.menuState.value
        val launch = app.menuLaunch
        val menuLog = menuLogText(menu, launch)
        val runs = app.fieldJournal.state.value.runs.takeLast(5)
        val runsJson = JSONArray()
        runs.forEach { run ->
            runsJson.put(
                JSONObject()
                    .put("number", run.number)
                    .put("profile", run.profile)
                    .put("rhmiPhase", run.rhmiPhase)
                    .put("failure", run.failure ?: ""),
            )
        }
        val images = JSONArray()
        Id5LabImageJournal.entries.value.takeLast(maxImageJournal.coerceIn(1, 50)).forEach { e ->
            images.put(
                JSONObject()
                    .put("frameId", e.frameId)
                    .put("modelId", e.modelId)
                    .put("jpegBytes", e.jpegBytes)
                    .put("setDataOk", e.setDataOk)
                    .put("sendDurationMs", e.sendDurationMs),
            )
        }
        RhmiDebugOpResult(
            ok = true,
            detail = mapOf(
                "menuPhase" to menu.phase.name,
                "rhmiPhase" to menu.rhmiPhase.name,
                "rhmiHandle" to (menu.rhmiHandle?.toString() ?: "-"),
                "menuProfileId" to (menu.menuProfileId ?: "-"),
                "menuLogChars" to menuLog.length.toString(),
                "menuLogTail" to menuLog.takeLast(3500),
                "fieldRunsJson" to runsJson.toString(),
                "state12ProbeJournal" to Id5State12ProbeJournal.toJsonArray().toString(),
                "mirrorWireJournal" to Id5MirrorWireJournal.toJsonArray().toString(),
                "naviGpsStats" to NaviGpsExportStats.toJson().toString(),
                "naviGpsTestReport" to (NaviGpsTestExport.lastReportJson ?: "null"),
                "imageJournalJson" to images.toString(),
            ),
        )
    }

    override suspend fun fullscreenSend(profile: String?, imageBase64: String?, modelId: Int): RhmiDebugOpResult =
        withContext(Dispatchers.IO) {
            val target = Id5RaImageSlot.fromModelId(modelId) ?: Id5RaImageSlot.CoverState24
            val bytes = when {
                !imageBase64.isNullOrBlank() -> runCatching {
                    java.util.Base64.getDecoder().decode(imageBase64.trim())
                }.getOrElse { return@withContext RhmiDebugOpResult(false, "invalid_image_base64") }
                !profile.isNullOrBlank() -> {
                    val testProfile = parseTestProfile(profile)
                        ?: return@withContext RhmiDebugOpResult(false, "unknown_test_profile")
                    Id5LabTestPattern.jpeg(
                        frame = (System.currentTimeMillis() % 10_000).toInt(),
                        width = testProfile.width,
                        height = testProfile.height,
                        modelId = target.modelId,
                    )
                }
                else -> return@withContext RhmiDebugOpResult(false, "need_profile_or_imageBase64")
            }
            val testProfile = profile?.let { parseTestProfile(it) }
            val result = model.sendFullScreenImage(
                FullScreenImageRequest(
                    source = if (testProfile != null) FullScreenImageSource.TEST_PATTERN else FullScreenImageSource.FILE,
                    payload = bytes,
                    target = target,
                    profile = testProfile,
                ),
            )
            RhmiDebugOpResult(
                ok = result.ok,
                error = result.error,
                detail = buildMap {
                    put("jpegBytes", result.jpegBytes.toString())
                    put("sendDurationMs", result.sendDurationMs.toString())
                    result.wireRequestId?.let { put("wireRequestId", it.toString()) }
                },
            )
        }

    private companion object {
        private val tripExportJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }

    private fun parseTestProfile(raw: String): FullScreenTestProfileId? {
        val key = raw.trim().lowercase().replace('×', 'x').replace(" ", "_")
        return when (key) {
            "standard", "standard_512_288", "512x288" -> FullScreenTestProfileId.STANDARD_512_288
            "display", "display_800_480", "800x480" -> FullScreenTestProfileId.DISPLAY_800_480
            "small", "small_256_144", "256x144" -> FullScreenTestProfileId.SMALL_256_144
            "minimal", "minimal_128_72", "128x72" -> FullScreenTestProfileId.MINIMAL_128_72
            else -> FullScreenTestProfileId.entries.find { it.name.equals(raw, ignoreCase = true) }
        }
    }
}