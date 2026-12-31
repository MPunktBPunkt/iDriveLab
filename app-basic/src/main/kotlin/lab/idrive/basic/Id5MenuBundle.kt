package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.feature.rhmi.RhmiReferencePolicy
import lab.idrive.feature.rhmi.RhmiShellBindings
import lab.idrive.protocol.etch.RhmiMeta
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.runtime.ConnectionDiagLog
import org.json.JSONObject
import java.io.File

private const val ID5_ASSET_ROOT = "rhmi/id5"

internal fun loadId5MenuBundle(
    context: Context,
    launch: MenuLaunch,
    id: String,
    title: String,
    sasAppAsset: String,
    rhmiMeta: RhmiMeta,
    vehicleFieldRun: Boolean,
    shellBindings: Boolean,
    shellBindingsAsset: String = "multimedia-shell-bindings.json",
): RhmiMenuProfile? = runCatching {
    val inventory = context.assets.open("$ID5_ASSET_ROOT/inventory.json").bufferedReader().use {
        JSONObject(it.readText())
    }
    val focus = JSONObject(context.assets.open("$ID5_ASSET_ROOT/focus.json").bufferedReader().use { it.readText() })
    val cache = context.cacheDir.resolve("rhmi-id5-$id")
    cache.mkdirs()
    val resources = RhmiResourceType.entries.associateWith { type ->
        val expected = inventory.getJSONObject(type.name)
        val relative = expected.getString("path")
        val assetPath = "$ID5_ASSET_ROOT/$relative"
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        require(bytes.size == expected.getInt("size")) { "$type size mismatch" }
        val actual = BasicRhmiCatalog.sha256Hex(bytes)
        require(actual == expected.getString("sha256")) { "$type sha mismatch" }
        cache.resolve(type.name).writeBytes(bytes)
        bytes
    }
    val hashes = referenceHashes(resources, inventory)
    val event = focus.getInt("focusEventId")
    val state = focus.getInt("stateId")
    val source = when (launch) {
        MenuLaunch.SIMULATOR -> RhmiMenuProfileSource.SIMULATOR
        MenuLaunch.F20 -> RhmiMenuProfileSource.F20_EXPERIMENT
        MenuLaunch.NORMAL -> RhmiMenuProfileSource.ASSET
    }
    val description = resources.getValue(RhmiResourceType.DESCRIPTION)
    val shell = if (shellBindings && BuildConfig.DEBUG) {
        runCatching {
            context.assets.open(shellBindingsAsset).bufferedReader().use {
                RhmiShellBindings.fromJson(description, JSONObject(it.readText()))
            }
        }.getOrNull()
    } else {
        null
    }
    val referencePolicy = when {
        vehicleFieldRun -> RhmiReferencePolicy.E22_FIELD
        id == BasicRhmiCatalog.PROFILE_ID5_BASIC_LAB ||
            id == BasicRhmiCatalog.PROFILE_ID5_PIDRIVE_BASIC_RHMI ||
            id == BasicRhmiCatalog.PROFILE_FAHRERPROFIL -> RhmiReferencePolicy.BASIC_LAB
        id == BasicRhmiCatalog.PROFILE_ID5_MIRROR_LAB -> RhmiReferencePolicy.MIRROR
        else -> RhmiReferencePolicy.DEFAULT
    }
    RhmiMenuProfile(
        id = id,
        title = title,
        version = "ID5 v3",
        mode = RhmiMenuMode.RHMI_REFERENCE,
        resources = resources,
        openBehavior = RhmiOpenBehavior(event, state),
        source = source,
        sha256Hex = hashes,
        shellBindings = shell,
        sasAppAsset = sasAppAsset,
        rhmiMeta = rhmiMeta,
        vehicleFieldRun = vehicleFieldRun,
        referencePolicy = referencePolicy,
    )
}.onFailure {
    ConnectionDiagLog.event("rhmi", "id5_bundle_failed", mapOf("id" to id, "error" to it.javaClass.simpleName))
}.getOrNull()