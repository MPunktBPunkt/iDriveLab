package lab.idrive.basic

import androidx.compose.runtime.Composable

/** Debug builds override this in `src/debug` with SFTP catalog sync. */
@Composable
internal fun MenuRhmiSyncSection(tab: MenuTab) = Unit