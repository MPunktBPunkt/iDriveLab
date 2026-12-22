package lab.idrive.basic

import android.content.Context
import lab.idrive.domain.BasicMenuHuSnapshot
import lab.idrive.domain.BasicMenuRhmiStep
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.RhmiOpenBehavior
import lab.idrive.feature.rhmi.rhmiInstallSteps
import lab.idrive.protocol.etch.RhmiResourceType

internal fun buildMenuHuSnapshot(
    context: Context,
    menu: HuMenuState,
    selectedProfileId: String,
): BasicMenuHuSnapshot {
    val profile = BasicRhmiCatalog.resolve(context, selectedProfileId)
    val descSha = profile?.sha256Hex?.get(RhmiResourceType.DESCRIPTION).orEmpty()
    val descBytes = profile?.resources?.get(RhmiResourceType.DESCRIPTION)?.size ?: 0
    return BasicMenuHuSnapshot(
        selectedProfileId = selectedProfileId,
        selectedTitle = profile?.title ?: menu.menuProfileTitle.orEmpty(),
        profileSource = profile?.source?.name.orEmpty(),
        profileVersion = profile?.version.orEmpty(),
        descriptionSha256 = descSha,
        descriptionBytes = descBytes,
        openBehavior = profile?.openBehavior?.formatForDiag().orEmpty(),
        amPhase = menu.phase.name,
        amHandle = menu.amHandle,
        rhmiPhase = menu.rhmiPhase.name,
        rhmiHandle = menu.rhmiHandle,
        lastCheckResource = menu.lastRhmiResourceCheck.orEmpty(),
        setResourceOutcome = menu.lastSetResourceOutcome.orEmpty(),
        setResourceElapsedMs = menu.lastSetResourceElapsedMs,
        vehicleRelease = "ungeklärt",
        rhmiSteps = menu.rhmiInstallSteps().map {
            BasicMenuRhmiStep(it.id, it.label, it.status.name, it.detail)
        },
        pressCount = menu.pressCount,
    )
}

private fun RhmiOpenBehavior.formatForDiag(): String =
    "focus=$focusEventId state=$stateId" + (labelModelId?.let { " model=$it text=$labelText" } ?: "")