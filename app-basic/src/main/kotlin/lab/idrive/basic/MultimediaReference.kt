package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.feature.rhmi.RhmiShellBindings
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.runtime.ConnectionDiagLog
import org.json.JSONObject
import java.io.File

internal enum class MenuLaunch { NORMAL, SIMULATOR, F20 }

/** Private, one-process opt-in. A simulator marker always keeps the route isolated. */
internal fun consumeMenuLaunch(
    dir: File,
    debug: Boolean,
): MenuLaunch {
    if (!debug) return MenuLaunch.NORMAL
    val sim = dir.resolve("launch")
    val field = dir.resolve("launch-f20")
    val simulator = sim.exists()
    val f20 = field.isFile && field.delete()
    if (simulator) {
        sim.delete()
        return MenuLaunch.SIMULATOR
    }
    return if (f20) MenuLaunch.F20 else MenuLaunch.NORMAL
}

internal fun multimediaReferenceProfile(
    context: Context,
    launch: MenuLaunch,
): RhmiMenuProfile {
    val placeholder = RhmiMenuProfile(
        id = BasicRhmiCatalog.PROFILE_REFERENCE,
        title = context.getString(R.string.menu_reference_title),
        version = "ID5 v3",
        mode = RhmiMenuMode.RHMI_REFERENCE,
        source = if (launch == MenuLaunch.F20) RhmiMenuProfileSource.F20_EXPERIMENT else RhmiMenuProfileSource.SIMULATOR,
        vehicleFieldRun = false,
    )
    loadId5MenuBundle(
        context = context,
        launch = launch,
        id = BasicRhmiCatalog.PROFILE_REFERENCE,
        title = context.getString(R.string.menu_reference_title),
        sasAppAsset = RhmiMenuProfile.DEFAULT_SAS_APP_ASSET,
        rhmiMeta = RhmiMeta.BASIC,
        vehicleFieldRun = false,
        shellBindings = true,
    )?.let { return it }
    return runCatching {
        val inventory = context.assets.open("multimedia-reference.json").bufferedReader().use { JSONObject(it.readText()) }
        loadReferenceBundle(context.cacheDir.resolve("rhmi-reference"), inventory, placeholder, context)
    }.getOrElse {
        ConnectionDiagLog.event("rhmi", "reference_invalid", mapOf("error" to it.javaClass.simpleName))
        placeholder
    }
}

/** Both import paths use the APK's inventory, never a digest supplied by the package. */
internal fun referenceHashes(
    resources: Map<RhmiResourceType, ByteArray>,
    inventory: JSONObject,
): Map<RhmiResourceType, String> = RhmiResourceType.entries.associateWith { type ->
    val expected = inventory.getJSONObject(type.name)
    val bytes = resources.getValue(type)
    require(bytes.size == expected.getInt("size"))
    BasicRhmiCatalog.sha256Hex(bytes).also { require(it == expected.getString("sha256")) }
}

internal fun loadReferenceBundle(
    dir: File,
    inventory: JSONObject,
    profile: RhmiMenuProfile,
    context: Context? = null,
): RhmiMenuProfile {
    val resources = RhmiResourceType.entries.associateWith { type ->
        val expected = inventory.getJSONObject(type.name)
        val file = dir.resolve(type.name)
        require(file.isFile && file.length() == expected.getLong("size"))
        file.readBytes()
    }
    val hashes = referenceHashes(resources, inventory)
    val focus = JSONObject(dir.resolve("focus.json").readText())
    val event = focus.getInt("focusEventId")
    val state = focus.getInt("stateId")
    require(event > 0 && state > 0)
    val description = resources.getValue(RhmiResourceType.DESCRIPTION)
    val shell = if (BuildConfig.DEBUG && context != null) {
        runCatching {
            context.assets.open("multimedia-shell-bindings.json").bufferedReader().use {
                RhmiShellBindings.fromJson(description, JSONObject(it.readText()))
            }
        }.getOrNull()
    } else {
        null
    }
    return profile.copy(
        resources = resources,
        sha256Hex = hashes,
        openBehavior = RhmiOpenBehavior(event, state),
        shellBindings = shell,
    )
}