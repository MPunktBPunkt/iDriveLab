package lab.idrive.basic

import android.content.Context
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.RhmiMeta

// AAIdrive cc81d8e: AMAppList.kt defines this value; CarInfoApp.kt sends it at key 3.
// This is not evidence of acceptance by a particular head unit.
private const val VEHICLE_INFORMATION = "VehicleInformation"

internal fun RhmiMenuProfile.basicAmSpec(context: Context): AmAppSpec =
    basicAmSpec { filename -> context.assets.open(filename).use { it.readBytes() } }

internal fun RhmiMenuProfile.basicAmSpec(readAsset: (String) -> ByteArray): AmAppSpec {
    val basic = AmAppSpec.BASIC
    if (!BuildConfig.DEBUG) return basic
    return when (id) {
        BasicRhmiCatalog.PROFILE_AM_CUSTOM_ICON ->
            AmAppSpec(basic.appId, basic.name, basic.eventIdent, basic.category, readAsset("am_basic_icon.png"))
        BasicRhmiCatalog.PROFILE_AM_ALTERNATIVE_CATEGORY ->
            AmAppSpec(basic.appId, basic.name, basic.eventIdent, VEHICLE_INFORMATION, basic.iconPng)
        BasicRhmiCatalog.PROFILE_ID5_SPOTIFY_BASIC,
        ->
            AmAppSpec(basic.appId, basic.name, basic.eventIdent, basic.category, readAsset("am_id5_spotify_icon.png"))
        BasicRhmiCatalog.PROFILE_ID5_SPOTIFY_MUSIC_AM -> {
            val music = RhmiMeta.AAIDRIVE_MUSIC
            AmAppSpec(music.appId, music.name, music.eventIdent, basic.category, readAsset("am_id5_spotify_icon.png"))
        }
        BasicRhmiCatalog.PROFILE_ID5_MIRROR_LAB -> {
            val mirror = AmAppSpec.BASIC_MIRROR
            AmAppSpec(mirror.appId, mirror.name, mirror.eventIdent, mirror.category, readAsset("am_id5_spotify_icon.png"))
        }
        // The field reference guard requires the original singleton, not an equivalent copy.
        else -> basic
    }
}
