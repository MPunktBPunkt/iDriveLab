package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.runtime.ConnectionDiagLog
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

internal fun multimediaReferenceProfile(context: Context, simulatorOnly: Boolean): RhmiMenuProfile {
    val placeholder = RhmiMenuProfile(
        id = BasicRhmiCatalog.PROFILE_REFERENCE,
        title = context.getString(R.string.menu_reference_title),
        version = "ID5 v3",
        mode = RhmiMenuMode.RHMI_REFERENCE,
        source = RhmiMenuProfileSource.SIMULATOR,
    )
    if (!simulatorOnly) return placeholder
    return runCatching {
        val inventory = context.assets.open("multimedia-reference.json").bufferedReader().use { JSONObject(it.readText()) }
        loadReferenceBundle(context.cacheDir.resolve("rhmi-reference"), inventory, placeholder)
    }.getOrElse {
        ConnectionDiagLog.event("rhmi", "reference_invalid", mapOf("error" to it.javaClass.simpleName))
        placeholder
    }
}

/** Recheck the private copies against the APK's inventory, not an adb-supplied digest. */
internal fun loadReferenceBundle(dir: File, inventory: JSONObject, profile: RhmiMenuProfile): RhmiMenuProfile {
    val hashes = mutableMapOf<RhmiResourceType, String>()
    val resources = RhmiResourceType.entries.associateWith { type ->
        val expected = inventory.getJSONObject(type.name)
        val file = dir.resolve(type.name)
        require(file.isFile && file.length() == expected.getLong("size"))
        val bytes = file.readBytes()
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        require(sha == expected.getString("sha256"))
        hashes[type] = sha
        bytes
    }
    val focus = JSONObject(dir.resolve("focus.json").readText())
    val event = focus.getInt("focusEventId")
    val state = focus.getInt("stateId")
    require(event > 0 && state > 0)
    return profile.copy(resources = resources, sha256Hex = hashes, openBehavior = RhmiOpenBehavior(event, state))
}
