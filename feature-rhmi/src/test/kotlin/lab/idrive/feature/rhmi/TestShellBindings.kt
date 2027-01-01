package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.hu.HuActionMap
import java.nio.charset.StandardCharsets

/** Builds [RhmiShellBindings] backed by the bundled ID5 DESCRIPTION used in unit tests. */
object TestShellBindings {
    val descriptionXml: String by lazy {
        requireNotNull(
            TestShellBindings::class.java.getResourceAsStream("/id5/ui_description.xml"),
        ) { "test resource /id5/ui_description.xml missing" }
            .readBytes()
            .toString(StandardCharsets.UTF_8)
    }

    fun id5Lab(
        playListModelId: Int? = 458,
        albumModelId: Int? = 446,
        pidrive: Boolean = false,
    ): RhmiShellBindings {
        val map = HuActionMap.fromDescriptionXml(descriptionXml)
        val profile = if (pidrive) HuActionMap.PROFILE_PIDRIVE_BASIC_RHMI else "id5-basic-lab"
        return RhmiShellBindings(
            titleModelId = 447,
            artistModelId = 445,
            albumModelId = albumModelId,
            albumArtBigModelId = 456,
            albumArtSmallModelId = 455,
            playListModelId = playListModelId,
            searchActionId = 298,
            appSwitcherActionId = 336,
            id5MenuLab = !pidrive,
            pidriveMenu = pidrive,
            huActionMap = map,
            huNavigation = HuActionMap.navigationForProfileId(profile),
        )
    }
}