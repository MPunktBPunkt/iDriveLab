package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.hu.HuActionMap
import lab.idrive.feature.rhmi.hu.HuMenuNavigation
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.protocol.etch.RhmiResourceType

/** How the HU menu reacts after AM registration. */
/** How [RhmiMenuMode.RHMI_REFERENCE] may start on simulator vs. real F20 (provenance in field exports). */
enum class RhmiReferencePolicy {
    /** Built-in reference packages (e.g. multimedia-reference on sim). */
    DEFAULT,

    /** E22 field profile (`vehicleFieldRun`): explicit operator confirmation on F20. */
    E22_FIELD,

    /** ID5 Basic Lab console: F20 lab menu or simulator, not `NORMAL` without confirmation. */
    BASIC_LAB,

    /** Vollbild-Tab (`id5-mirror-lab`): eigener AM-/RHMI-Name, kein E22-Feldticket. */
    MIRROR,
}

enum class RhmiMenuMode {
    /** AM only; no RHMI bootstrap. */
    AM_ONLY,

    /** Minimal DESCRIPTION from [resources] plus [openBehavior]. */
    RHMI_MINIMAL,

    /** External layout; no Basic label or action bindings. */
    RHMI_REFERENCE,
}

/** Opens the first hmiState when the user taps the AM entry (after RHMI is ready). */
data class RhmiOpenBehavior(
    val focusEventId: Int,
    val stateId: Int,
    val labelModelId: Int? = null,
    val labelText: String = "",
)

/**
 * Installable HU menu package for Basic. [resources] keys are wire types; values are raw bytes.
 */
data class RhmiMenuProfile(
    val id: String,
    val title: String,
    val version: String,
    val mode: RhmiMenuMode,
    val resources: Map<RhmiResourceType, ByteArray> = emptyMap(),
    val openBehavior: RhmiOpenBehavior? = null,
    val source: RhmiMenuProfileSource = RhmiMenuProfileSource.BUILTIN,
    val sha256Hex: Map<RhmiResourceType, String> = emptyMap(),
    /** Optional ID5 shell bindings for [RhmiMenuMode.RHMI_REFERENCE] interaction tests. */
    val shellBindings: RhmiShellBindings? = null,
    /** Local folder name under `filesDir/basic-rhmi/` for [RhmiMenuProfileSource.SFTP] profiles. */
    val storageDirName: String? = null,
    /** PKCS#7 asset merged to `files/secrets/sas-app.p7b` before SAS login. */
    val sasAppAsset: String = DEFAULT_SAS_APP_ASSET,
    val rhmiMeta: RhmiMeta = RhmiMeta.BASIC,
    /** Parked F20 (nicht Simulator): Feld-Bestätigung im Menü-Tab. */
    val vehicleFieldRun: Boolean = false,
    val referencePolicy: RhmiReferencePolicy = RhmiReferencePolicy.DEFAULT,
    /** `am_registerApp` + Handler wie AAIdrive Musik (`me.hufman.androidautoidrive.music`), nicht nur `rhmi_create`. */
    val aaidriveMusicAm: Boolean = false,
    /** [RhmiMenuMode.RHMI_REFERENCE] may pair with [RhmiLiveModels] (Fahrerprofil CDS on ID5 shell). */
    val cdsLiveOnId5Shell: Boolean = false,
    val huActionMap: HuActionMap? = null,
    val huNavigation: HuMenuNavigation? = null,
) {
    companion object {
        const val DEFAULT_SAS_APP_ASSET = "secrets/sas-app.p7b"
    }

    fun rhmiEnabled(): Boolean = mode != RhmiMenuMode.AM_ONLY && resources.isNotEmpty()

    fun canRegister(): Boolean = when (mode) {
        RhmiMenuMode.AM_ONLY -> true
        RhmiMenuMode.RHMI_MINIMAL -> rhmiEnabled()
        RhmiMenuMode.RHMI_REFERENCE -> openBehavior != null && openBehavior.labelModelId == null &&
            RhmiResourceType.entries.all { resources[it]?.isNotEmpty() == true }
    }

    fun shortSha(): String? = sha256Hex[RhmiResourceType.DESCRIPTION]?.take(12)

    fun descriptionSizeBytes(): Int? = resources[RhmiResourceType.DESCRIPTION]?.size
}

enum class RhmiMenuProfileSource {
    BUILTIN,
    ASSET,
    SFTP,
    SIMULATOR,
    F20_EXPERIMENT,
}

fun RhmiMenuProfile.descriptionBytes(): ByteArray? = resources[RhmiResourceType.DESCRIPTION]