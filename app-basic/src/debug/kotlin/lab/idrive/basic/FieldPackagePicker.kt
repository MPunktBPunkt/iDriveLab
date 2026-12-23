package lab.idrive.basic

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import lab.idrive.feature.rhmi.RhmiMenuProfile
import org.json.JSONObject

private object PhoneFieldPackages {
    private var current: FieldPackageStore? = null

    @Synchronized
    fun store(app: BasicApplication): FieldPackageStore {
        current?.let { return it }
        val validation = FieldPackageValidation(
            inventory = {
                app.assets.open("multimedia-reference.json").bufferedReader().use { JSONObject(it.readText()) }
            },
            vehicleDescription = {
                app.assets.open("rhmi/rhmi_basic_vehicle_description.xml").use { it.readBytes() }
            },
            vehicleRefresh = { app.getString(R.string.menu_vehicle_refresh) },
        )
        return FieldPackageStore(app.noBackupFilesDir, validation).also { current = it }
    }
}

internal fun phoneFieldProfile(context: Context, profile: RhmiMenuProfile): RhmiMenuProfile? =
    resolvePhoneProfile(profile) {
        val app = context.applicationContext as? BasicApplication
        if (app?.phoneField == true) PhoneFieldPackages.store(app).resolve(it) else null
    }

@Composable
internal fun FieldPackagePicker(profileId: String, enabled: Boolean, onChanged: () -> Unit) {
    val app = LocalContext.current.applicationContext as? BasicApplication ?: return
    if (!app.phoneField || !isFieldPackage(profileId)) return
    key(profileId) {
        PackageControls(app, profileId, enabled, onChanged)
    }
}

@Composable
private fun PackageControls(app: BasicApplication, profileId: String, enabled: Boolean, onChanged: () -> Unit) {
    val store = remember { PhoneFieldPackages.store(app) }
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<FieldPackageStatus?>(null) }
    var pickerUnavailable by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        status = withContext(Dispatchers.IO) { store.inspect(profileId) }
        onChanged()
    }

    fun update(action: () -> FieldPackageStatus) {
        status = null
        scope.launch {
            status = withContext(Dispatchers.IO) { action() }
            onChanged()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && enabled && app.phoneField) {
            update {
                store.replace(profileId) {
                    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
                    requireNotNull(app.contentResolver.openInputStream(uri))
                }
            }
        }
    }
    val format = if (profileId == BasicRhmiCatalog.PROFILE_REFERENCE) {
        R.string.field_package_reference
    } else {
        R.string.field_package_vehicle
    }
    BasicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(format), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(status.message))
            Text(stringResource(R.string.field_package_warning), color = MaterialTheme.colorScheme.error)
            if (pickerUnavailable) Text(stringResource(R.string.field_package_no_picker))
            OutlinedButton(
                enabled = enabled && status != null,
                onClick = {
                    pickerUnavailable = false
                    try {
                        picker.launch(arrayOf("application/zip", "application/x-zip-compressed"))
                    } catch (_: ActivityNotFoundException) {
                        pickerUnavailable = true
                    }
                },
            ) { Text(stringResource(R.string.field_package_pick)) }
            if (status == FieldPackageStatus.UNCONFIRMED) {
                Button(
                    enabled = enabled,
                    onClick = { update { store.inspect(profileId, confirmUse = true) } },
                ) { Text(stringResource(R.string.field_package_confirm)) }
            }
        }
    }
}

private val FieldPackageStatus?.message: Int
    get() = when (this) {
        null -> R.string.field_package_checking
        FieldPackageStatus.MISSING -> R.string.field_package_missing
        FieldPackageStatus.INVALID -> R.string.field_package_invalid
        FieldPackageStatus.UNCONFIRMED -> R.string.field_package_unconfirmed
        FieldPackageStatus.CONFIRMED -> R.string.field_package_confirmed
    }
