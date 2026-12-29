package lab.idrive.basic

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import lab.idrive.feature.rhmi.HuError
import lab.idrive.feature.rhmi.HuLogLine
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.MenuStep
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.feature.rhmi.RhmiInstallStepStatus
import lab.idrive.feature.rhmi.RhmiMenuProfile
import lab.idrive.feature.rhmi.RhmiMenuProfileSource
import lab.idrive.feature.rhmi.e22.RhmiObservedSession
import lab.idrive.feature.rhmi.rhmiInstallSteps
import lab.idrive.protocol.etch.AmAppSpec
import lab.idrive.protocol.etch.RhmiResourceType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** State and actions of the „Menü“ tab. */
data class MenuTab(
    val state: HuMenuState,
    val profiles: List<RhmiMenuProfile>,
    val selectedProfileId: String,
    val onSelectProfile: (String) -> Unit,
    val onRegister: (FieldConfirmation?) -> Unit,
    val fieldTicket: Any?,
    val onTogglePhoneField: () -> Unit,
    val onNextFieldRun: () -> Unit,
    val speedKmh: Float?,
    val onClearLog: () -> Unit,
    val onRefreshProfiles: () -> Unit = {},
    val onLabExecute: suspend (lab.idrive.feature.rhmi.RhmiDebugOp) -> lab.idrive.feature.rhmi.RhmiDebugOpResult = {
        lab.idrive.feature.rhmi.RhmiDebugOpResult(false, "unconfigured")
    },
    val onLabExportEvidence: (
        String,
        Map<String, String>,
        List<String>,
        lab.idrive.feature.rhmi.RhmiDebugOpResult?,
    ) -> Unit = { _, _, _, _ -> },
)

private const val PRESS_FLASH_MS = 900L
private val HuScreen = Color(0xFF05080E)
private val HuRowIdle = Color(0xFF1C2533)

/** HU menu tab: AM entry, optional RHMI profile, press events, HU errors and log. */
@Composable
fun MenuBody(tab: MenuTab, accent: Color, live: Boolean, modifier: Modifier = Modifier) {
    val state = tab.state
    val selected = tab.profiles.firstOrNull { it.id == tab.selectedProfileId }
    val app = LocalContext.current.applicationContext as? BasicApplication
    val launch = app?.launchState?.collectAsStateWithLifecycle()?.value ?: MenuLaunch.NORMAL
    val field = launch == MenuLaunch.F20
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (launch == MenuLaunch.SIMULATOR) {
            MenuLine(stringResource(R.string.menu_simulator_only), accent)
        } else if (field) {
            MenuLine(stringResource(R.string.menu_field_title), MaterialTheme.colorScheme.error)
        } else if (BuildConfig.EXPOSE_FIELD_TEST_PROFILES) {
            MenuLine(stringResource(R.string.menu_exposed_field_profiles), accent)
        }
        Text(
            stringResource(if (live) R.string.menu_scope_hint else R.string.menu_offline_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        MenuHero(state, accent)
        if (BuildConfig.DEBUG && selected?.id == BasicRhmiCatalog.E22_FIELD_PROFILE_ID) {
            E22ResearchCard(launch)
            E22ObservedStateInspector()
        }
        if (BuildConfig.DEBUG && selected?.id == BasicRhmiCatalog.PROFILE_ID5_BASIC_LAB) {
            Id5LabConsole(
                profile = selected,
                menu = state,
                onExecute = tab.onLabExecute,
                onExportEvidence = tab.onLabExportEvidence,
            )
        }
        MenuProfileCard(
            state,
            tab.profiles,
            tab.selectedProfileId,
            tab.onSelectProfile,
            tab.onRefreshProfiles,
            registerLocked = state.phase != MenuPhase.IDLE && state.phase != MenuPhase.FAILED,
        )
        if (BuildConfig.DEBUG && tab.selectedProfileId == BasicRhmiCatalog.PROFILE_REFERENCE) {
            FieldPackagePicker(tab.selectedProfileId, state.phase == MenuPhase.IDLE, tab.onRefreshProfiles)
        }
        MenuRegistration(tab, selected, accent, live, launch)
        if (BuildConfig.DEBUG && app != null && app.processLaunch == MenuLaunch.NORMAL) {
            val idle = state.phase == MenuPhase.IDLE
            OutlinedButton(
                onClick = tab.onTogglePhoneField,
                enabled = canSwitchPhoneMode(app.processLaunch, BuildConfig.DEBUG, idle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (field) R.string.field_phone_stop else R.string.field_phone_start))
            }
            MenuHint(stringResource(R.string.field_phone_switch_hint))
        }
        RhmiInstallCard(state)
        if (BuildConfig.DEBUG && app != null) FieldAssistant(app.fieldJournal, launch)
        ErrorsCard(state.errors)
        LogCard(tab, launch)
    }
}

@Composable
private fun MenuRegistration(
    tab: MenuTab,
    selected: RhmiMenuProfile?,
    accent: Color,
    live: Boolean,
    launch: MenuLaunch,
) {
    val vehicleField = selected?.vehicleFieldRun == true
    val enabled = live && selected?.canRegister() == true && (!vehicleField || tab.fieldTicket != null) &&
        (tab.state.phase == MenuPhase.IDLE || tab.state.phase == MenuPhase.FAILED)
    var confirming by remember(selected, enabled, tab.fieldTicket) { mutableStateOf(false) }
    RegisterCard(tab.state, accent, enabled) {
        if (vehicleField) confirming = true else tab.onRegister(null)
    }
    val ticket = tab.fieldTicket
    if (confirming && selected != null && ticket != null) {
        FieldRunConfirmation(selected.title, onDismiss = { confirming = false }) {
            confirming = false
            tab.onRegister(FieldConfirmation(selected.id, ticket))
        }
    }
    if (BuildConfig.DEBUG && tab.state.canEndFieldRun()) {
        OutlinedButton(onClick = tab.onNextFieldRun, enabled = live, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.menu_field_next))
        }
        MenuHint(stringResource(R.string.menu_field_save))
    }
}

@Composable
private fun E22ObservedStateInspector() {
    val snap by RhmiObservedSession.snapshot.collectAsState()
    MenuCard("E22 State Inspector (Observed)") {
        MenuHint("DESCRIPTION ≠ beobachteter HU-State. ACK_SENT ≠ HU akzeptiert.")
        RhmiObservedSession.inspectorLines().forEach { line ->
            MenuLine(line)
        }
        snap.transitions.takeLast(3).forEach { t ->
            MenuHint(
                "${t.kind} ${t.stateBefore ?: "?"}→${t.stateAfter ?: "?"} " +
                    "[${t.confidence.name}]",
            )
        }
    }
}

@Composable
private fun E22ResearchCard(launch: MenuLaunch) {
    MenuCard(stringResource(R.string.menu_e22_card_title)) {
        MenuLine(stringResource(R.string.menu_e22_frozen_run))
        when (launch) {
            MenuLaunch.F20 -> MenuHint(stringResource(R.string.menu_e22_run_field))
            else -> MenuHint(stringResource(R.string.menu_e22_run_normal))
        }
        MenuHint(stringResource(R.string.menu_e22_trace_first))
        MenuHint(stringResource(R.string.menu_e22_debug_channel))
    }
}

@Composable
private fun MenuHero(state: HuMenuState, accent: Color) {
    var flashing by remember { mutableStateOf(false) }
    LaunchedEffect(state.pressCount) {
        if (state.pressCount == 0) return@LaunchedEffect
        flashing = true
        delay(PRESS_FLASH_MS)
        flashing = false
    }
    val base = when (state.phase) {
        MenuPhase.REGISTERED -> accent.copy(alpha = 0.32f)
        MenuPhase.REGISTERING -> accent.copy(alpha = 0.16f)
        MenuPhase.FAILED -> MaterialTheme.colorScheme.error.copy(alpha = 0.22f)
        MenuPhase.IDLE -> HuRowIdle
    }
    val rowColor by animateColorAsState(if (flashing) BasicLiveGreen.copy(alpha = 0.55f) else base, tween(280))
    BasicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.menu_hero_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Column(
                Modifier.fillMaxWidth().background(HuScreen, RoundedCornerShape(14.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlaceholderRow()
                PlaceholderRow()
                EntryRow(state, rowColor, accent)
                PlaceholderRow()
            }
            Text(
                stringResource(R.string.menu_presses, state.pressCount) +
                    (state.lastPressAtMs?.let { "  ·  " + stringResource(R.string.menu_last_press, clock(it)) } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.pressCount > 0) BasicLiveGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.earlyPress && !state.sessionLost && state.rhmiPhase != RhmiExperimentPhase.FAILED) {
                MenuLine(stringResource(R.string.field_early_press), MaterialTheme.colorScheme.primary)
            } else if (state.pressCount > 0 && state.rhmiPhase != RhmiExperimentPhase.READY) {
                MenuHint(stringResource(R.string.menu_press_hint))
            }
        }
    }
}

@Composable
private fun PlaceholderRow() {
    Box(Modifier.fillMaxWidth().height(14.dp).padding(end = 80.dp).background(HuRowIdle, RoundedCornerShape(7.dp)))
}

@Composable
private fun EntryRow(state: HuMenuState, rowColor: Color, accent: Color) {
    Row(
        Modifier.fillMaxWidth().background(rowColor, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dot = if (state.phase == MenuPhase.REGISTERED) accent else Color.Gray
        Box(Modifier.size(10.dp).background(dot, CircleShape))
        Text(
            AmAppSpec.BASIC.name,
            Modifier.weight(1f).padding(start = 10.dp),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            maxLines = 1,
        )
        Text(
            stringResource(state.phase.label),
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun MenuProfileCard(
    state: HuMenuState,
    profiles: List<RhmiMenuProfile>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onRefreshProfiles: () -> Unit,
    registerLocked: Boolean,
) {
    val selected = profiles.firstOrNull { it.id == selectedId }
    var expanded by remember { mutableStateOf(false) }
    MenuCard(stringResource(R.string.menu_rhmi_card)) {
        if (selected?.id == BasicRhmiCatalog.E22_FIELD_PROFILE_ID) {
            MenuHint(stringResource(R.string.menu_e22_profile_hint))
        } else {
            MenuHint(stringResource(R.string.menu_rhmi_aaidrive_hint))
        }
        MenuLine(stringResource(R.string.menu_vehicle_release))
        Text(
            stringResource(R.string.menu_profile_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { if (!registerLocked) expanded = true },
                    enabled = !registerLocked,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        selected?.title ?: selectedId,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    for (profile in profiles) {
                        DropdownMenuItem(
                            text = {
                                val sha = profile.shortSha()?.let { " · ${it}…" }.orEmpty()
                                Text("${profile.title}$sha", maxLines = 2, overflow = TextOverflow.Ellipsis)
                            },
                            onClick = {
                                expanded = false
                                if (profile.id != selectedId) onSelect(profile.id)
                            },
                            enabled = !registerLocked,
                        )
                    }
                }
            }
            OutlinedButton(onClick = onRefreshProfiles, enabled = !registerLocked) {
                Text(stringResource(R.string.menu_profile_refresh))
            }
        }
        selected?.let { ProfileMetadataLines(it) }
        ProfileStatus(state, selected)
    }
}

@Composable
private fun ProfileStatus(state: HuMenuState, selected: RhmiMenuProfile?) {
    val focusOnly = selected?.openBehavior?.labelModelId == null
    if (selected?.id == BasicRhmiCatalog.PROFILE_VEHICLE) {
        MenuHint(stringResource(R.string.menu_vehicle_hint))
    }
    if (state.phase == MenuPhase.REGISTERED) {
        state.menuProfileTitle?.let { MenuLine(stringResource(R.string.menu_profile_active, it)) }
    }
    if (selected?.rhmiEnabled() == true) {
        when (state.rhmiPhase) {
            RhmiExperimentPhase.OFF -> MenuHint(stringResource(R.string.menu_rhmi_pending_register))
            RhmiExperimentPhase.BOOTSTRAPPING -> MenuLine(stringResource(R.string.menu_rhmi_bootstrap))
            RhmiExperimentPhase.READY -> MenuLine(
                stringResource(if (focusOnly) R.string.menu_reference_ready else R.string.menu_rhmi_ready),
                MaterialTheme.colorScheme.primary,
            )
            RhmiExperimentPhase.FAILED -> MenuLine(
                stringResource(R.string.menu_rhmi_failed, state.rhmiFailure.orEmpty()),
                MaterialTheme.colorScheme.error,
            )
        }
        state.rhmiHandle?.let { MenuLine(stringResource(R.string.menu_rhmi_handle, it)) }
        state.lastRhmiResourceCheck?.let { MenuLine(stringResource(R.string.menu_rhmi_last_check, it)) }
        when {
            selected?.id == BasicRhmiCatalog.E22_FIELD_PROFILE_ID ->
                MenuHint(stringResource(R.string.menu_e22_ready_hint))
            !focusOnly -> MenuHint(stringResource(R.string.menu_rhmi_press_hint))
        }
    }
}

@Composable
private fun ProfileMetadataLines(profile: RhmiMenuProfile) {
    if (profile.id == BasicRhmiCatalog.PROFILE_REFERENCE) {
        MenuHint(stringResource(if (profile.canRegister()) R.string.menu_reference_hint else R.string.menu_reference_missing))
    }
    val source = when (profile.source) {
        RhmiMenuProfileSource.BUILTIN -> "builtin"
        RhmiMenuProfileSource.ASSET -> "asset"
        RhmiMenuProfileSource.SIMULATOR -> "iDriveSim"
        RhmiMenuProfileSource.F20_EXPERIMENT -> "F20"
        RhmiMenuProfileSource.SFTP -> "sftp${profile.storageDirName?.let { "/$it" }.orEmpty()}"
    }
    MenuLine(stringResource(R.string.menu_profile_meta, profile.version, source))
    profile.sha256Hex[RhmiResourceType.DESCRIPTION]?.let { full ->
        val size = profile.descriptionSizeBytes() ?: 0
        MenuLine(stringResource(R.string.menu_profile_sha, full.take(16) + "…", size))
    }
    profile.openBehavior?.let { ob ->
        val modelId = ob.labelModelId
        if (modelId == null) {
            MenuLine(stringResource(R.string.menu_reference_focus, ob.focusEventId, ob.stateId))
            return@let
        }
        MenuLine(
            stringResource(
                R.string.menu_profile_open,
                ob.stateId,
                modelId,
                ob.labelText,
            ),
        )
    }
}

@Composable
private fun RhmiInstallCard(state: HuMenuState) {
    val steps = state.rhmiInstallSteps()
    if (steps.isEmpty()) return
    MenuCard(stringResource(R.string.menu_rhmi_install_title)) {
        val measured = state.measurements.filterNot { it.isSendOnly }
        val blocked = measured.firstOrNull { it.outcome !in setOf("OK", "CACHED", "MISS") }
        if (blocked != null) {
            val cause = listOfNotNull(blocked.resource?.name, blocked.operation, blocked.outcome).joinToString(" · ")
            MenuLine(stringResource(R.string.field_first_stop, cause), MaterialTheme.colorScheme.error)
        }
        for (measurement in measured) {
            val step = listOfNotNull(measurement.resource?.name, measurement.operation, measurement.outcome)
            MenuHint("${step.joinToString(" · ")} · ${measurement.elapsedMs} ms")
        }
        for (step in steps) {
            if (measured.any { it.operation == step.label } && step.status != RhmiInstallStepStatus.ACTIVE) continue
            val color = when (step.status) {
                RhmiInstallStepStatus.DONE, RhmiInstallStepStatus.SKIPPED -> MaterialTheme.colorScheme.onSurface
                RhmiInstallStepStatus.ACTIVE -> MaterialTheme.colorScheme.primary
                RhmiInstallStepStatus.FAILED -> MaterialTheme.colorScheme.error
                RhmiInstallStepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val suffix = when (step.status) {
                RhmiInstallStepStatus.SKIPPED -> " · " + stringResource(R.string.field_skipped)
                RhmiInstallStepStatus.FAILED -> " · " + stringResource(R.string.field_failed)
                else -> ""
            }
            val detail = step.detail.takeIf { it.isNotBlank() && step.status != RhmiInstallStepStatus.SKIPPED }
                ?.let { " ($it)" }.orEmpty()
            MenuLine("${step.label}$suffix$detail", color)
        }
    }
}

@Composable
private fun RegisterCard(state: HuMenuState, accent: Color, live: Boolean, onRegister: () -> Unit) {
    MenuCard(stringResource(R.string.menu_register_card)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (step in MenuStep.entries) StepChip(step, state.stepStatus(step), accent, Modifier.weight(1f))
        }
        state.amHandle?.let { MenuLine(stringResource(R.string.menu_handle, it)) }
        state.rhmiHandle?.let { MenuLine(stringResource(R.string.menu_rhmi_handle, it)) }
        state.failure?.let { MenuLine(stringResource(R.string.menu_failure, it), MaterialTheme.colorScheme.error) }
        if (state.sessionLost) MenuHint(stringResource(R.string.menu_session_lost))
        Button(
            onClick = onRegister,
            enabled = live && (state.phase == MenuPhase.IDLE || state.phase == MenuPhase.FAILED),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.menu_register))
        }
    }
}

private enum class StepStatus { PENDING, ACTIVE, DONE, FAILED }

private fun HuMenuState.stepStatus(step: MenuStep): StepStatus {
    if (phase == MenuPhase.REGISTERED) return StepStatus.DONE
    val current = this.step ?: return StepStatus.PENDING
    return when {
        step.ordinal < current.ordinal -> StepStatus.DONE
        step.ordinal > current.ordinal -> StepStatus.PENDING
        phase == MenuPhase.FAILED -> StepStatus.FAILED
        phase == MenuPhase.REGISTERING -> StepStatus.ACTIVE
        else -> StepStatus.PENDING
    }
}

@Composable
private fun StepChip(step: MenuStep, status: StepStatus, accent: Color, modifier: Modifier) {
    val color = when (status) {
        StepStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        StepStatus.ACTIVE -> accent
        StepStatus.DONE -> MaterialTheme.colorScheme.onSurfaceVariant
        StepStatus.FAILED -> MaterialTheme.colorScheme.error
    }
    Column(
        modifier.background(color.copy(alpha = 0.12f), RoundedCornerShape(10.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(
            step.wire.removePrefix("am_"),
            Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ErrorsCard(errors: List<HuError>) {
    MenuCard(stringResource(R.string.menu_errors_title, errors.size)) {
        if (errors.isEmpty()) {
            MenuLine(stringResource(R.string.menu_errors_none))
        }
        for (error in errors.asReversed()) {
            Column {
                MenuHint("${clock(error.atMs)}  ${error.name}")
                Text(error.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun LogCard(
    tab: MenuTab,
    launch: MenuLaunch,
) {
    val state = tab.state
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    MenuCard(stringResource(R.string.menu_log_title)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = tab.onClearLog, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.menu_log_clear))
            }
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(menuLogText(state, launch)))
                    Toast.makeText(context, R.string.expert_copied, Toast.LENGTH_SHORT).show()
                },
                enabled = state.log.isNotEmpty() || state.errors.isNotEmpty(),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.menu_copy))
            }
        }
        if (state.log.isEmpty()) MenuHint(stringResource(R.string.menu_log_empty))
        for (line in state.log) LogRow(line)
    }
}

@Composable
private fun LogRow(line: HuLogLine) {
    Column {
        Text(
            "${clock(line.atMs)} ${if (line.outgoing) "→" else "←"} ${line.name}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            color = if (line.outgoing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (line.detail.isNotEmpty()) {
            Text(
                line.detail,
                Modifier.padding(start = 16.dp),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MenuCard(title: String, content: @Composable () -> Unit) {
    BasicCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun MenuLine(text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
private fun MenuHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val MenuPhase.label: Int
    get() = when (this) {
        MenuPhase.IDLE -> R.string.menu_phase_idle
        MenuPhase.REGISTERING -> R.string.menu_phase_registering
        MenuPhase.REGISTERED -> R.string.menu_phase_registered
        MenuPhase.FAILED -> R.string.menu_phase_failed
    }

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

internal fun clock(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(clockFormat)

/** Plain-text export of the tab log and HU errors for field notes. */
internal fun menuLogText(
    state: HuMenuState,
    launch: MenuLaunch = MenuLaunch.NORMAL,
): String = buildString {
    appendLine("iDrive Basic ${BuildConfig.VERSION_NAME} — AM ${AmAppSpec.BASIC.appId}")
    appendLine("launch=$launch")
    val profile = state.menuProfileId?.takeIf { it in BasicRhmiCatalog.PROTECTED_BUILTIN_IDS }
    appendLine("profile=${profile ?: "-"}")
    appendLine("phase=${state.phase} am=${state.amHandle ?: "-"} rhmi=${state.rhmiHandle ?: "-"} presses=${state.pressCount}")
    appendLine("rhmi=${state.rhmiPhase} ${state.rhmiFailure?.fieldReason().orEmpty()}".trimEnd())
    state.measurements.forEach {
        appendLine("${it.operation} ${it.resource ?: "-"} outcome=${it.outcome} elapsedMs=${it.elapsedMs}")
    }
    state.lastSetResourceElapsedMs?.let { elapsed ->
        appendLine("setResource outcome=${state.lastSetResourceOutcome.orEmpty()} elapsedMs=$elapsed")
    }
    val steps = state.rhmiInstallSteps()
    if (steps.isNotEmpty()) {
        appendLine("rhmi-steps:")
        steps.forEach { appendLine("  ${it.label} ${it.status}") }
    }
    if (state.errors.isNotEmpty()) {
        appendLine("HU errors:")
        state.errors.forEach { appendLine("  ${clock(it.atMs)} ${it.name}: ${it.text.fieldReason()}") }
    }
    appendLine("Log:")
    state.log.forEach { line ->
        val arrow = if (line.outgoing) "->" else "<-"
        appendLine("  ${clock(line.atMs)} $arrow ${line.name}")
    }
}
