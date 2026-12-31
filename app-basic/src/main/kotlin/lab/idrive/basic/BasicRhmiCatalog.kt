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
    /** Retired from menu (E21 #33 FIELD); id stays protected for exports and SFTP. */
    const val PROFILE_ID5_SPOTIFY_MUSIC_AM = "id5-spotify-music-am"
    /** E22+ F20 reference profile (#34 frozen; #35+ trace/ACK). */
    const val E22_FIELD_PROFILE_ID = PROFILE_ID5_SPOTIFY_BASIC
    /** ID5 shell lab console — same RHMI bytes as E22, separate field/E22 runs. */
    const val PROFILE_ID5_BASIC_LAB = "id5-basic-lab"
    /** PiDrive UI lab — same ID5 SAS as E22, custom shell (`RhmiPidriveLab`). */
    const val PROFILE_ID5_PIDRIVE_BASIC_RHMI = "id5-pidrive-basic-rhmi"
    const val PROFILE_FAHRERPROFIL = "id5-fahrerprofil-basic-rhmi"
    /** Vollbild-Tab — eigener AM-/RHMI-Pfad (`RhmiMeta.MIRROR`). */
    const val PROFILE_ID5_MIRROR_LAB = "id5-mirror-lab"
    /** Retired builtins (0.2.10); ids stay protected so SFTP cannot reuse them. */
    private const val PROFILE_ID5_SPOTIFY_LEGACY = "id5-spotify"
    private const val PROFILE_ID5_SMARTTHINGS_LEGACY = "id5-smartthings-control"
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
        PROFILE_ID5_BASIC_LAB,
        PROFILE_ID5_PIDRIVE_BASIC_RHMI,
        PROFILE_FAHRERPROFIL,
        PROFILE_ID5_MIRROR_LAB,
        PROFILE_ID5_SPOTIFY_MUSIC_AM,
        PROFILE_ID5_SPOTIFY_LEGACY,
        PROFILE_ID5_SMARTTHINGS_LEGACY,
    )

    /** Parked F20: confirmation gate — E22 runs use [E22_FIELD_PROFILE_ID] only. */
    val FIELD_RUN_PROFILE_IDS = setOf(E22_FIELD_PROFILE_ID)

    /**
     * Shown in the Menü tab on the phone (`MenuLaunch.NORMAL`).
     * Regression profiles (`basic-minimal`, …) stay on [MenuLaunch.SIMULATOR] only.
     */
    private val MENU_TAB_PRIMARY_IDS = setOf(
        PROFILE_AM_ONLY,
        E22_FIELD_PROFILE_ID,
        PROFILE_ID5_BASIC_LAB,
        PROFILE_ID5_PIDRIVE_BASIC_RHMI,
        PROFILE_FAHRERPROFIL,
    )

    const val MAX_RESOURCE_BYTES = 512 * 1024

    /** Profiles for the Menü-tab dropdown (E22-focused on vehicle; full matrix on iDriveSim). */
    fun menuTabProfiles(context: Context): List<RhmiMenuProfile> {
        val app = context.applicationContext as BasicApplication
        val launch = app.menuLaunch
        val all = allProfiles(context)
        if (!BuildConfig.DEBUG) return all
        return when (launch) {
            MenuLaunch.SIMULATOR -> all
            MenuLaunch.F20 -> all.filter {
                it.id == E22_FIELD_PROFILE_ID ||
                    it.id == PROFILE_ID5_BASIC_LAB ||
                    it.id == PROFILE_ID5_PIDRIVE_BASIC_RHMI ||
                    it.id == PROFILE_FAHRERPROFIL
            }
            else -> all.filter { profile ->
                profile.id in MENU_TAB_PRIMARY_IDS || profile.source == RhmiMenuProfileSource.SFTP
            }
        }
    }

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
            PROFILE_ID5_SPOTIFY_BASIC,             PROFILE_ID5_BASIC_LAB, PROFILE_ID5_PIDRIVE_BASIC_RHMI, PROFILE_FAHRERPROFIL,
            PROFILE_ID5_MIRROR_LAB,
            ->
                resolvePackage(profile) ?: profile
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
        val simLab = experiments && launch == MenuLaunch.SIMULATOR
        if (simLab) {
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
        if (simLab) {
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
            ).copy(vehicleFieldRun = false),
        )
        if (launch == MenuLaunch.SIMULATOR) {
            reference?.let { add(it.copy(vehicleFieldRun = false)) }
        }
        if (experiments && context != null) {
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_FAHRERPROFIL,
                text(R.string.menu_fahrerprofil_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.BASIC,
                vehicleFieldRun = false,
                shellBindings = false,
            )?.copy(cdsLiveOnId5Shell = true)?.let { add(it) }
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_SPOTIFY_BASIC,
                text(R.string.menu_id5_spotify_basic_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.BASIC,
                vehicleFieldRun = true,
                shellBindings = true,
            )?.let { add(it) }
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_BASIC_LAB,
                text(R.string.menu_id5_basic_lab_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.BASIC,
                vehicleFieldRun = false,
                shellBindings = true,
            )?.let { add(it) }
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_PIDRIVE_BASIC_RHMI,
                text(R.string.menu_id5_pidrive_basic_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.BASIC,
                vehicleFieldRun = false,
                shellBindings = true,
                shellBindingsAsset = "multimedia-shell-bindings-pidrive.json",
            )?.let { add(it) }
            loadId5MenuBundle(
                context,
                launch,
                PROFILE_ID5_MIRROR_LAB,
                text(R.string.menu_id5_mirror_lab_title),
                sasAppAsset = "secrets/sas-app-spotify.p7b",
                rhmiMeta = RhmiMeta.MIRROR,
                vehicleFieldRun = false,
                shellBindings = false,
            )?.let { add(it) }
        } else {
            add(
                assetProfile(
                    PROFILE_FAHRERPROFIL,
                    text(R.string.menu_fahrerprofil_title),
                    description("rhmi_basic_vehicle_description.xml"),
                    BasicRhmiMinimal.OPEN_BEHAVIOR.copy(labelText = text(R.string.menu_fahrerprofil_refresh)),
                ).copy(vehicleFieldRun = false),
            )
        }
    }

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