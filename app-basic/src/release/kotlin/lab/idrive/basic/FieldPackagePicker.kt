package lab.idrive.basic

import android.content.Context
import androidx.compose.runtime.Composable
import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile

@Composable
internal fun FieldPackagePicker(profileId: String, enabled: Boolean, onChanged: () -> Unit) = Unit

internal fun phoneFieldProfile(context: Context, profile: RhmiMenuProfile): RhmiMenuProfile? = when (profile.id) {
    BasicRhmiCatalog.PROFILE_AM_ONLY,
    BasicRhmiCatalog.PROFILE_AM_CUSTOM_ICON,
    BasicRhmiCatalog.PROFILE_AM_ALTERNATIVE_CATEGORY,
    -> profile.takeIf { it.mode == RhmiMenuMode.AM_ONLY && it.resources.isEmpty() && it.openBehavior == null }
    else -> null
}
