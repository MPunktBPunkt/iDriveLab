package lab.idrive.basic

import android.content.Context
import lab.idrive.runtime.ConnectionDiagLog
import lab.idrive.security.OemSecurityBridge

/** Keeps `files/secrets/sas-app.p7b` aligned with the selected Menü-Profil (re-auth via reconnect). */
object SasProfileSync {
    @Volatile
    private var appliedAsset: String? = null

    /** Asset last copied to `files/secrets/sas-app.p7b` (not proof the open tunnel used it). */
    fun appliedAssetPath(): String? = appliedAsset

    fun applyAsset(context: Context, assetPath: String): Boolean {
        if (assetPath == appliedAsset) return false
        val bridge = OemSecurityBridge(context.applicationContext)
        val result = bridge.installBundledSasAppAsset(assetPath)
        if (result.isFailure) {
            ConnectionDiagLog.event(
                "sas",
                "profile_asset_failed",
                mapOf("asset" to assetPath, "reason" to (result.exceptionOrNull()?.message ?: "unknown")),
            )
            return false
        }
        appliedAsset = assetPath
        ConnectionDiagLog.event(
            "sas",
            "profile_asset",
            mapOf("asset" to assetPath, "bytes" to result.getOrNull().toString()),
        )
        return true
    }

    fun ensureStartupProfile(context: Context, profileId: String) {
        val profile = BasicRhmiCatalog.resolve(context, profileId) ?: return
        if (applyAsset(context, profile.sasAppAsset)) appliedAsset = profile.sasAppAsset
    }
}