package lab.idrive.feature.rhmi.pidrive

/**
 * Desk-prepared RHMI primitives. [productEnabled] stays false until F20-MEASURED.
 */
data class PidriveFeatureGate(
    val tier: PidriveEvidenceTier,
    val productEnabled: Boolean = false,
    val notes: String = "",
)

object PidriveRhmiPrimitives {
    val focusProgrammatic = PidriveFeatureGate(
        PidriveEvidenceTier.SOURCE_DOCUMENTATION_FACT,
        notes = "focusEvent listId + param 41",
    )
    val visibleEvent11 = PidriveFeatureGate(
        PidriveEvidenceTier.SOURCE_DOCUMENTATION_FACT,
        notes = "onHmiEvent id 11 param 23",
    )
    val statusbarEvent8 = PidriveFeatureGate(
        PidriveEvidenceTier.DESCRIPTION_FACT,
        notes = "setData 638 + event 8 — not model 461",
    )
    val multimediaInfo7 = PidriveFeatureGate(
        PidriveEvidenceTier.DESCRIPTION_FACT,
        notes = "636/637 + event 7 — separate from IC 540/539",
    )
    val popupOverlay = PidriveFeatureGate(
        PidriveEvidenceTier.DESCRIPTION_FACT,
        notes = "popupEvent 1→13, 5→19",
    )
    val instrumentClusterDirect = PidriveFeatureGate(
        PidriveEvidenceTier.DESCRIPTION_FACT,
        notes = "IC-A setData 540/539 without event",
    )
    val instrumentClusterMultimediaInfo = PidriveFeatureGate(
        PidriveEvidenceTier.DESCRIPTION_FACT,
        notes = "IC-B event 7",
    )
    val entIcPlaylist535 = PidriveFeatureGate(
        PidriveEvidenceTier.SOURCE_CODE_FACT,
        notes = "Not playListModel 458 — EntIC 7-col AAIdrive ref",
    )
    val entIcDetails534 = PidriveFeatureGate(
        PidriveEvidenceTier.UNKNOWN,
        notes = "Column schema OPEN (A-2026-195 C-ID5-IC-007)",
    )
    val linkNavigate = PidriveFeatureGate(
        PidriveEvidenceTier.STRUCTURAL_ONLY,
        notes = "event 2 + model 571 — no product use",
    )
    val linkCall = PidriveFeatureGate(
        PidriveEvidenceTier.STRUCTURAL_ONLY,
        notes = "event 3 + model 572 — no product use",
    )
    val combinedActionAckChain = PidriveFeatureGate(
        PidriveEvidenceTier.SOURCE_DOCUMENTATION_FACT,
        notes = "setData(targetModel)+ack — F20 UNKNOWN",
    )
    val listSelectionIndex = PidriveFeatureGate(
        PidriveEvidenceTier.SOURCE_DOCUMENTATION_FACT,
        notes = "ACTION_PARAM_LISTINDEX=1 — Basic handler F20 UNKNOWN",
    )

    object PlaybackPathA {
        const val NAME = "shell_audio_hmi_state"
        val tier = PidriveEvidenceTier.MEASURED
        val models = listOf(
            PidriveDescriptionIds.ShellNowPlaying.TRACK,
            PidriveDescriptionIds.ShellNowPlaying.ARTIST,
            PidriveDescriptionIds.ShellNowPlaying.ALBUM,
            PidriveDescriptionIds.ShellNowPlaying.COVER_BIG,
            PidriveDescriptionIds.ShellNowPlaying.COVER_SMALL,
            PidriveDescriptionIds.ShellNowPlaying.PLAYLIST,
        )
    }

    object PlaybackPathB {
        const val NAME = "multimedia_info_event"
        val tier = PidriveEvidenceTier.DESCRIPTION_FACT
    }

    object PlaybackPathC {
        const val NAME = "instrument_cluster"
        val tier = PidriveEvidenceTier.DESCRIPTION_FACT
    }
}

/** Optional wire payloads when research flags enable experimental outputs. */
data class PidriveExperimentalWire(
    val statusbarText: String? = null,
    val multimediaTitle: String? = null,
    val multimediaArtist: String? = null,
    val icDirectTitle: String? = null,
    val icDirectArtist: String? = null,
    val icMultimediaTitle: String? = null,
    val icMultimediaArtist: String? = null,
)

data class PidriveExperimentalFlags(
    val statusbar: Boolean = false,
    val multimediaInfo: Boolean = false,
    val icPathA: Boolean = false,
    val icPathB: Boolean = false,
    val popupA: Boolean = false,
    val popupB: Boolean = false,
    val focusProgrammatic: Boolean = false,
    val fullscreenImageLab: Boolean = false,
    val frameUpdateLab: Boolean = false,
    val streamLab: Boolean = false,
    val mapLab: Boolean = false,
)