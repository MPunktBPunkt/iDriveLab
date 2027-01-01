package lab.idrive.basic.debug

import lab.idrive.feature.rhmi.RhmiDebugOpResult

/** App-side ops for debug RPC (profiles, logs, fullscreen). Release: never installed. */
internal interface RhmiDebugLabHost {
    suspend fun profileList(): RhmiDebugOpResult
    suspend fun profileSelect(profileId: String): RhmiDebugOpResult
    suspend fun profileSyncSftp(): RhmiDebugOpResult
    suspend fun menuRegister(profileId: String?, confirmFieldRun: Boolean): RhmiDebugOpResult
    suspend fun logsSnapshot(maxImageJournal: Int): RhmiDebugOpResult
    suspend fun fullscreenSend(profile: String?, imageBase64: String?, modelId: Int): RhmiDebugOpResult
    suspend fun rhmiDiagnose(): RhmiDebugOpResult
    suspend fun driverTripsDump(): RhmiDebugOpResult
}

internal object RhmiDebugLabHosts {
    @Volatile
    var current: RhmiDebugLabHost? = null
}