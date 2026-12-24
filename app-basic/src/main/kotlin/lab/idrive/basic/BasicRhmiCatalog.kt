package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.BasicRhmiMinimal
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.protocol.etch.RhmiResourceType
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

object BasicRhmiCatalog {
    const val PROFILE_AM_ONLY = "am-only"
    const val PROFILE_AM_CUSTOM_ICON = "am-custom-icon"
    const val PROFILE_AM_ALTERNATIVE_CATEGORY = "am-alternative-category"
    const val PROFILE_MINIMAL = "basic-minimal"
    const val PROFILE_STATIC = "basic-static"
    const val PROFILE_FOCUS_ONLY = "basic-focus-only"
    const val PROFILE_VEHICLE = "basic-vehicle"
    const val PROFILE_REFERENCE = "multimedia-reference"
    const val PROFILE_ID5_SPOTIFY_BASIC = "id5-spotify-basic-rhmi"
    const val PROFILE_ID5_SPOTIFY = "id5-spotify"
    const val PROFILE_ID5_SPOTIFY_MUSIC_AM = "id5-spotify-music-am"
    const val PROFILE_ID5_SMARTTHINGS_CONTROL = "id5-smartthings-control"
    private const val RHMI_DIR = "basic-rhmi"
    /** Built-in ids must not be overwritten by SFTP sync. */
    val PROTECTED_BUILTIN_IDS = setOf(
        PROFILE_AM_ONLY,
        PROFILE_AM_CUSTOM_ICON,
        PROFILE_AM_ALTERNATIVE_CATEGORY,
        PROFILE_MINIMAL,
        PROFILE_STATIC,
        PROFILE_FOCUS_ONLY,
        PROFILE_VEHICLE,
        PROFILE_REFERENCE,
        PROFILE_ID5_SPOTIFY_BASIC,
        PROFILE_ID5_SPOTIFY,
        PROFILE_ID5_SPOTIFY_MUSIC_AM,
        PROFILE_ID5_SMARTTHINGS_CONTROL,
    )

    /** Profile requires operator confirmation before RHMI on a real HU (not iDriveSim). */
    val FIELD_RUN_PROFILE_IDS = setOf(
        PROFILE_VEHICLE,
        PROFILE_REFERENCE,
        PROFILE_ID5_SPOTIFY_BASIC,
        PROFILE_ID5_SPOTIFY,
        PROFILE_ID5_SPOTIFY_MUSIC_AM,
        PROFILE_ID5_SMARTTHINGS_CONTROL,
    )
    const val MAX_RESOURCE_BYTES = 512 * 1024

    fun allProfiles(context: Context): List<RhmiMenuProfile> {
        val app = context.applicationContext as BasicApplication
        val profiles = profilesForLaunch(
            context = context,
            launch = app.menuLaunch,
            reference = app.multimediaReference,
            text = context::getString,
            description = { filename -> context.assets.open("rhmi/$filename").use { it.readBytes() } },
            synced = { loadSyncedProfiles(context) },
        )
        if (!BuildConfig.DEBUG) return profiles
        return profiles.map { profile ->
            when (profile.id) {
                PROFILE_REFERENCE, PROFILE_VEHICLE -> phoneFieldProfile(context, profile) ?: profile
                else -> profile
            }
        }
    }

    /** Keep locked entries selectable for import, but never fall back to a bundled layout. */
    internal fun phoneCatalog(
        profiles: List<RhmiMenuProfile>,
        resolvePackage: (RhmiMenuProfile) -> RhmiMenuProfile?,
    ): List<RhmiMenuProfile> = profiles.mapNotNull { profile ->
        when (profile.id) {
            PROFILE_AM_ONLY, PROFILE_AM_CUSTOM_ICON, PROFILE_AM_ALTERNATIVE_CATEGORY -> profile
            PROFILE_ID5_SPOTIFY_BASIC,
            PROFILE_ID5_SPOTIFY,
            PROFILE_ID5_SPOTIFY_MUSIC_AM,
            PROFILE_ID5_SMARTTHINGS_CONTROL,
            -> resolvePackage(profile) ?: profile
            PROFILE_REFERENCE, PROFILE_VEHICLE -> resolvePackage(profile) ?: profile.copy(
                resources = emptyMap(),
                sha256Hex = emptyMap(),
                openBehavior = null,
                source = RhmiMenuProfileSource.F20_EXPERIMENT,
            )
            else -> null
        }
    }

    internal fun profilesForLaunch(
        context: Context?,
        launch: MenuLaunch,
        reference: RhmiMenuProfile?,
        text: (Int) -> String,
        description: (String) -> ByteArray,
        synced: () -> List<RhmiMenuProfile>,
    ): List<RhmiMenuProfile> {
        val builtins = builtinProfiles(context, launch, reference, text, description)
        if (launch != MenuLaunch.NORMAL) return builtins
        val byId = linkedMapOf<String, RhmiMenuProfile>()
        for (profile in builtins + synced()) {
            byId[profile.id] = profile
        }
        return byId.values.toList()
    }

    fun resolve(context: Context, id: String): RhmiMenuProfile? =
        allProfiles(context).firstOrNull { it.id == id }

    fun profileAmOnly(): RhmiMenuProfile = RhmiMenuProfile(
        id = PROFILE_AM_ONLY,
        title = "AM nur (Stufe 1)",
        version = "1",
        mode = RhmiMenuMode.AM_ONLY,
        source = RhmiMenuProfileSource.BUILTIN,
    )

    private fun builtinProfiles(
        context: Context?,
        launch: MenuLaunch,
        reference: RhmiMenuProfile?,
        text: (Int) -> String,
        description: (String) -> ByteArray,
    ): List<RhmiMenuProfile> = buildList {
        val experiments = BuildConfig.DEBUG
        val am = profileAmOnly()
        add(am)
        if (experiments) {
            add(am.copy(id = PROFILE_AM_CUSTOM_ICON, title = text(R.string.menu_custom_icon_title)))
            add(am.copy(id = PROFILE_AM_ALTERNATIVE_CATEGORY, title = text(R.string.menu_alternative_category_title)))
        }
        val minimal = assetProfile(
            PROFILE_MINIMAL,
            "Basic minimal (DESCRIPTION)",
            description("rhmi_basic_minimal_description.xml"),
            BasicRhmiMinimal.OPEN_BEHAVIOR,
        )
        add(minimal)
        if (experiments) {
            add(
                assetProfile(
                    PROFILE_STATIC,
                    text(R.string.menu_static_title),
                    description("rhmi_basic_static_description.xml"),
                    RhmiOpenBehavior(
                        focusEventId = 1,
                        stateId = 2,
                        labelModelId = 20,
                        labelText = text(R.string.menu_static_label),
                    ),
                ),
            )
            // Hold the DESCRIPTION (including its cache digest) constant; omit only setData.
            add(
                minimal.copy(
                    id = PROFILE_FOCUS_ONLY,
                    title = text(R.string.menu_focus_only_title),
                    openBehavior = RhmiOpenBehavior(BasicRhmiMinimal.FOCUS_EVENT_ID, BasicRhmiMinimal.STATE_MENU),
                ),
            )
        }
        add(
            assetProfile(
                PROFILE_VEHICLE,
                text(R.string.menu_vehicle_title),
                description("rhmi_basic_vehicle_description.xml"),
                BasicRhmiMinimal.OPEN_BEHAVIOR.copy(labelText = text(R.string.menu_vehicle_refresh)),
            ),
        )
        reference?.let { add(it) }
        if (experiments && context != null) {
            id5ExperimentProfiles(context, launch, text).forEach { add(it) }
        }
    }

    private fun id5ExperimentProfiles(
        context: Context,
        launch: MenuLaunch,
        text: (Int) -> String,
    ): List<RhmiMenuProfile> = listOf(
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_SPOTIFY_BASIC,
                text(R.string.menu_id5_spotify_basic_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.BASIC,
                vehicleFieldRun = true,
                shellBindings = false,
            ),
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_SPOTIFY,
                text(R.string.menu_id5_spotify_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.AAIDRIVE_MUSIC,
                vehicleFieldRun = true,
                shellBindings = true,
            ),
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_SPOTIFY_MUSIC_AM,
                text(R.string.menu_id5_spotify_music_am_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.AAIDRIVE_MUSIC,
                vehicleFieldRun = true,
                shellBindings = true,
            )?.copy(aaidriveMusicAm = true),
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_SMARTTHINGS_CONTROL,
                text(R.string.menu_id5_smartthings_control_title),
                sasAppAsset = RhmiMenuProfile.DEFAULT_SAS_APP_ASSET,
                rhmiMeta = RhmiMeta.AAIDRIVE_MUSIC,
                vehicleFieldRun = true,
                shellBindings = false,
            ),
        ).mapNotNull { it }

    private fun assetProfile(
        id: String,
        title: String,
        bytes: ByteArray,
        behavior: RhmiOpenBehavior,
    ): RhmiMenuProfile {
        val sha = sha256Hex(bytes)
        return RhmiMenuProfile(
            id = id,
            title = title,
            version = "1",
            mode = RhmiMenuMode.RHMI_MINIMAL,
            resources = mapOf(RhmiResourceType.DESCRIPTION to bytes),
            openBehavior = behavior,
            source = RhmiMenuProfileSource.ASSET,
            sha256Hex = mapOf(RhmiResourceType.DESCRIPTION to sha),
        )
    }

    fun rhmiRoot(context: Context): File =
        File(context.applicationContext.filesDir, RHMI_DIR)

    private fun loadSyncedProfiles(context: Context): List<RhmiMenuProfile> {
        val root = rhmiRoot(context)
        if (!root.isDirectory) return emptyList()
        return root.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith('.') }
            ?.mapNotNull { dir -> loadProfileDir(dir) }
            .orEmpty()
    }

    internal fun loadProfileDir(dir: File): RhmiMenuProfile? =
        validateProfileDir(dir).getOrNull()

    /** Validates manifest, sizes and SHA-256 before exposing a synced profile. */
    fun validateProfileDir(dir: File): Result<RhmiMenuProfile> = runCatching {
        val root = dir.canonicalFile
        val manifest = File(root, "menu.json")
        if (!manifest.isFile) error("menu.json fehlt")
        val json = JSONObject(manifest.readText())
        val id = json.getString("id")
        require(id !in PROTECTED_BUILTIN_IDS) { "Profil-ID „$id“ ist geschützt (Builtin)" }
        val title = json.getString("title")
        val version = json.optString("version", "0")
        val mode = when (json.optString("mode", "rhmi_minimal").lowercase()) {
            "am_only", "am-only" -> RhmiMenuMode.AM_ONLY
            else -> RhmiMenuMode.RHMI_MINIMAL
        }
        val resourcesJson = json.optJSONObject("resources") ?: JSONObject()
        val shaJson = json.optJSONObject("sha256") ?: JSONObject()
        val resources = linkedMapOf<RhmiResourceType, ByteArray>()
        val sha = linkedMapOf<RhmiResourceType, String>()
        for (key in resourcesJson.keys()) {
            val type = RhmiResourceType.entries.firstOrNull { it.name == key.uppercase() }
                ?: error("unbekannter Ressourcentyp: $key")
            val bytes = readResource(root, resourcesJson.getString(key))
            resources[type] = bytes
            val expected = shaJson.optString(key).takeIf { it.isNotBlank() }
            val actual = sha256Hex(bytes)
            if (expected != null && !expected.equals(actual, ignoreCase = true)) {
                error("SHA-256 für $key stimmt nicht (manifest vs Datei)")
            }
            sha[type] = actual
        }
        if (mode == RhmiMenuMode.RHMI_MINIMAL && resources.isEmpty()) {
            error("rhmi_minimal braucht mindestens eine Ressource")
        }
        val openBehavior = parseOpenBehavior(json)
            ?: BasicRhmiMinimal.OPEN_BEHAVIOR.takeIf { mode == RhmiMenuMode.RHMI_MINIMAL }
        RhmiMenuProfile(
            id = id,
            title = title,
            version = version,
            mode = mode,
            resources = resources,
            openBehavior = openBehavior,
            source = RhmiMenuProfileSource.SFTP,
            sha256Hex = sha,
            storageDirName = root.name,
        )
    }

    private fun readResource(root: File, fileName: String): ByteArray {
        require(!fileName.contains("..") && !fileName.contains('/')) { "unsicherer Dateiname: $fileName" }
        val file = File(root, fileName).canonicalFile
        require(file.parentFile?.canonicalPath == root.canonicalPath) { "Pfad außerhalb des Profils: $fileName" }
        if (!file.isFile) error("Ressource fehlt: $fileName")
        val bytes = file.readBytes()
        require(bytes.size <= MAX_RESOURCE_BYTES) { "$fileName zu groß (${bytes.size} > $MAX_RESOURCE_BYTES)" }
        return bytes
    }

    internal fun parseOpenBehavior(json: JSONObject): RhmiOpenBehavior? {
        val ob = json.optJSONObject("openBehavior") ?: return null
        return RhmiOpenBehavior(
            focusEventId = ob.getInt("focusEventId"),
            stateId = ob.getInt("stateId"),
            labelModelId = ob.getInt("labelModelId"),
            labelText = ob.getString("labelText"),
        )
    }

    internal fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}