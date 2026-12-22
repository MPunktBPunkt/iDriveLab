package lab.idrive.basic

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase

// Missing CDS is not evidence of standstill. Always require the operator's confirmation.
internal fun HuMenuState.canStartFieldRun(
    profileId: String,
    confirmedId: String?,
    speedKmh: Float?,
): Boolean =
    phase == MenuPhase.IDLE && profileId == confirmedId && profileId in BasicRhmiCatalog.PROTECTED_BUILTIN_IDS &&
        (speedKmh == null || speedKmh == 0f)

internal fun HuMenuState.canEndFieldRun(): Boolean =
    phase == MenuPhase.FAILED || (phase == MenuPhase.REGISTERED && rhmiPhase != RhmiExperimentPhase.BOOTSTRAPPING)

@Composable
internal fun FieldRunConfirmation(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(stringResource(R.string.menu_field_warning)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.menu_field_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}
