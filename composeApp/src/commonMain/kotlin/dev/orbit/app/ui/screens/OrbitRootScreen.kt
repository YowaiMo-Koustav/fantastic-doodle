package dev.orbit.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.orbit.app.domain.model.MissionStatus
import dev.orbit.app.platform.PlatformFeedback
import dev.orbit.app.presentation.CanvasInteractionMode
import dev.orbit.app.presentation.OrbitUiState
import dev.orbit.app.presentation.OrbitViewModel
import dev.orbit.app.presentation.WorkspacePanel
import dev.orbit.app.ui.canvas.OrbitalCanvas
import dev.orbit.app.ui.components.AiDirectorPanel
import dev.orbit.app.ui.components.BodyInspectorPanel
import dev.orbit.app.ui.components.MissionHubPanel
import dev.orbit.app.ui.components.SettingsPanel
import dev.orbit.app.ui.components.TelemetryLabPanel
import dev.orbit.app.ui.theme.OrbitColors
import dev.orbit.app.ui.theme.OrbitIcons
import dev.orbit.app.ui.theme.OrbitTextStyles
import kotlinx.coroutines.delay

/**
 * Adaptive root observatory shell switching seamlessly between edge-to-edge mobile layout
 * (Android phone) and three-zone widescreen Mission Control (WebAssembly / Tablet).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitRootScreen(
    viewModel: OrbitViewModel = viewModel { OrbitViewModel() },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2800L)
            viewModel.clearToast()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitColors.Void)
            .onKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (keyEvent.key) {
                    Key.Spacebar -> {
                        viewModel.togglePlayPause()
                        true
                    }
                    Key.R -> {
                        viewModel.resetActiveMission()
                        true
                    }
                    Key.M -> {
                        viewModel.toggleAudio()
                        true
                    }
                    Key.V -> {
                        viewModel.toggleVectors()
                        true
                    }
                    Key.G -> {
                        viewModel.toggleGravityGrid()
                        true
                    }
                    Key.B -> {
                        viewModel.applyThrust(true)
                        true
                    }
                    Key.N -> {
                        viewModel.applyThrust(false)
                        true
                    }
                    Key.C -> {
                        viewModel.circularizeFocusedBody()
                        true
                    }
                    else -> false
                }
            },
    ) {
        val isExpanded = maxWidth >= 840.dp

        if (isExpanded) {
            ExpandedMissionControlLayout(
                state = state,
                viewModel = viewModel,
            )
        } else {
            CompactMobileObservatoryLayout(
                state = state,
                viewModel = viewModel,
            )
        }

        // Toast HUD pill
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 66.dp),
        ) {
            state.toastMessage?.let { msg ->
                Box(
                    modifier = Modifier
                        .background(OrbitColors.GlassElevated, RoundedCornerShape(20.dp))
                        .border(1.dp, OrbitColors.CyanSignal.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = OrbitColors.TextPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedMissionControlLayout(
    state: OrbitUiState,
    viewModel: OrbitViewModel,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        // Left Slim Navigation Rail
        Column(
            modifier = Modifier
                .width(74.dp)
                .fillMaxHeight()
                .background(OrbitColors.SpaceSlate)
                .border(1.dp, OrbitColors.BorderSubtle)
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = OrbitIcons.OrbitLogo,
                contentDescription = "Orbit",
                tint = OrbitColors.CyanSignal,
                modifier = Modifier.size(30.dp),
            )
            Text(
                text = "ORBIT",
                style = OrbitTextStyles.badge,
                color = OrbitColors.TextPrimary,
            )
            Spacer(modifier = Modifier.height(6.dp))

            PanelNavItems.forEach { (panel, label, icon) ->
                val active = state.activePanel == panel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) OrbitColors.CyanSignal.copy(alpha = 0.14f) else Color.Transparent)
                        .border(
                            1.dp,
                            if (active) OrbitColors.CyanSignal.copy(alpha = 0.5f) else Color.Transparent,
                            RoundedCornerShape(12.dp),
                        )
                        .clickable { viewModel.openPanel(panel, openSheetOnCompact = false) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (active) OrbitColors.CyanSignal else OrbitColors.TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = label,
                        style = OrbitTextStyles.telemetryLabel,
                        color = if (active) OrbitColors.CyanSignal else OrbitColors.TextSecondary,
                    )
                }
            }
        }

        // Center Full-Bleed Orbital Canvas + Floating HUD Bars
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            ObservatoryCanvasStage(state = state, viewModel = viewModel)

            TopMissionHudBar(
                state = state,
                viewModel = viewModel,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(14.dp),
            )

            BottomFlightTransportDeck(
                state = state,
                viewModel = viewModel,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(14.dp),
            )
        }

        // Right Docked Inspector / AI / Telemetry Panel
        Box(
            modifier = Modifier
                .width(376.dp)
                .fillMaxHeight()
                .background(OrbitColors.SpaceSlate)
                .border(1.dp, OrbitColors.BorderSubtle),
        ) {
            PanelHostContent(state = state, viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactMobileObservatoryLayout(
    state: OrbitUiState,
    viewModel: OrbitViewModel,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Box(modifier = Modifier.fillMaxSize()) {
        ObservatoryCanvasStage(state = state, viewModel = viewModel)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            TopMissionHudBar(state = state, viewModel = viewModel)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BottomFlightTransportDeck(state = state, viewModel = viewModel)

                // Mobile Bottom Navigation Dock
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OrbitColors.GlassPanel, RoundedCornerShape(16.dp))
                        .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(16.dp))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    PanelNavItems.forEach { (panel, label, icon) ->
                        val active = state.isCompactSheetOpen && state.activePanel == panel
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) OrbitColors.CyanSignal.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { viewModel.openPanel(panel, openSheetOnCompact = true) }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (active) OrbitColors.CyanSignal else OrbitColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = label,
                                style = OrbitTextStyles.telemetryLabel,
                                color = if (active) OrbitColors.CyanSignal else OrbitColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        if (state.isCompactSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.closeCompactSheet() },
                sheetState = sheetState,
                containerColor = OrbitColors.SpaceSlate,
                contentColor = OrbitColors.TextPrimary,
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(500.dp)) {
                    PanelHostContent(state = state, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun ObservatoryCanvasStage(
    state: OrbitUiState,
    viewModel: OrbitViewModel,
) {
    OrbitalCanvas(
        system = state.system,
        focusBodyId = state.focusBodyId,
        cameraCenter = state.cameraCenter,
        cameraZoom = state.cameraZoom,
        interactionMode = state.interactionMode,
        showVectors = state.showVectors,
        showGravityGrid = state.showGravityGrid,
        showOrbits = state.showOrbits,
        tiltVector = state.currentTiltVector,
        tiltEnabled = state.tiltEnabled,
        onSelectBody = viewModel::selectBody,
        onPanCamera = viewModel::panCamera,
        onZoomBy = viewModel::zoomBy,
        onLaunchSlingshot = viewModel::launchSlingshotProbe,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun TopMissionHudBar(
    state: OrbitUiState,
    viewModel: OrbitViewModel,
    modifier: Modifier = Modifier,
) {
    val statusColor = when (state.missionProgress.status) {
        MissionStatus.COMPLETED -> OrbitColors.EmeraldSafe
        MissionStatus.ACTIVE -> OrbitColors.CyanSignal
        MissionStatus.READY -> OrbitColors.StarGold
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OrbitColors.GlassPanel, RoundedCornerShape(16.dp))
            .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.activeMission.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = OrbitColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.missionProgress.statusSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val timeScales = listOf(0.5f, 1.0f, 2.0f, 4.0f, 8.0f)
                val nextScale = timeScales[(timeScales.indexOf(state.timeScale) + 1) % timeScales.size]
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(OrbitColors.SurfaceCard)
                        .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(8.dp))
                        .clickable { viewModel.setTimeScale(nextScale) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = "${if (state.timeScale == 0.5f) "0.5" else state.timeScale.toInt().toString()}x",
                        style = OrbitTextStyles.badge,
                        color = OrbitColors.StarGold,
                    )
                }

                IconButton(onClick = viewModel::togglePlayPause, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (state.isPlaying) OrbitIcons.Pause else OrbitIcons.Play,
                        contentDescription = "Play/Pause",
                        tint = OrbitColors.CyanSignal,
                        modifier = Modifier.size(18.dp),
                    )
                }

                IconButton(onClick = viewModel::toggleAudio, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (state.audioEnabled) OrbitIcons.AudioOn else OrbitIcons.AudioOff,
                        contentDescription = "Toggle Harmonic Sound",
                        tint = if (state.audioEnabled) OrbitColors.EmeraldSafe else OrbitColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }

                IconButton(onClick = viewModel::resetActiveMission, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = OrbitIcons.Reset,
                        contentDescription = "Reset Mission",
                        tint = OrbitColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (state.missionProgress.progressFraction > 0f &&
            state.missionProgress.status != MissionStatus.COMPLETED
        ) {
            LinearProgressIndicator(
                progress = { state.missionProgress.progressFraction },
                color = statusColor,
                trackColor = OrbitColors.Void,
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
            )
        }
    }
}

@Composable
private fun BottomFlightTransportDeck(
    state: OrbitUiState,
    viewModel: OrbitViewModel,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(OrbitColors.GlassPanel, RoundedCornerShape(14.dp))
            .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(14.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val slingActive = state.interactionMode == CanvasInteractionMode.SLINGSHOT_LAUNCH
        HudActionChip(
            label = if (slingActive) "Sling Mode" else "Pan Mode",
            active = slingActive,
            accent = OrbitColors.CyanSignal,
            onClick = {
                viewModel.setInteractionMode(
                    if (slingActive) CanvasInteractionMode.PAN_AND_INSPECT
                    else CanvasInteractionMode.SLINGSHOT_LAUNCH,
                )
            },
        )
        HudActionChip(
            label = "+Burn",
            active = false,
            accent = OrbitColors.CyanSignal,
            onClick = { viewModel.applyThrust(true) },
        )
        HudActionChip(
            label = "-Retro",
            active = false,
            accent = OrbitColors.CoralAlert,
            onClick = { viewModel.applyThrust(false) },
        )
        HudActionChip(
            label = "Circularize",
            active = false,
            accent = OrbitColors.EmeraldSafe,
            onClick = viewModel::circularizeFocusedBody,
        )
        HudActionChip(
            label = "Vectors",
            active = state.showVectors,
            accent = OrbitColors.StarGold,
            onClick = viewModel::toggleVectors,
        )
        HudActionChip(
            label = "Grid",
            active = state.showGravityGrid,
            accent = OrbitColors.VioletAi,
            onClick = viewModel::toggleGravityGrid,
        )
        if (PlatformFeedback.supportsTiltSensor) {
            HudActionChip(
                label = "Tilt Sail",
                active = state.tiltEnabled,
                accent = OrbitColors.StarGold,
                onClick = viewModel::toggleTiltSensor,
            )
        }
        HudActionChip(
            label = "Zoom+",
            active = false,
            accent = OrbitColors.TextPrimary,
            onClick = { viewModel.zoomBy(1.22f) },
        )
        HudActionChip(
            label = "Zoom-",
            active = false,
            accent = OrbitColors.TextPrimary,
            onClick = { viewModel.zoomBy(0.82f) },
        )
        HudActionChip(
            label = "Center",
            active = false,
            accent = OrbitColors.TextSecondary,
            onClick = viewModel::resetCamera,
        )
    }
}

@Composable
private fun HudActionChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) accent.copy(alpha = 0.2f) else OrbitColors.SurfaceCard)
            .border(
                1.dp,
                if (active) accent else OrbitColors.BorderSubtle,
                RoundedCornerShape(9.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = OrbitTextStyles.badge,
            color = if (active) accent else OrbitColors.TextPrimary,
        )
    }
}

@Composable
private fun PanelHostContent(
    state: OrbitUiState,
    viewModel: OrbitViewModel,
) {
    when (state.activePanel) {
        WorkspacePanel.AI_DIRECTOR -> AiDirectorPanel(
            messages = state.agentMessages,
            isThinking = state.isAgentThinking,
            aiConfig = state.aiConfig,
            onAskPrompt = viewModel::askAiDirector,
            onExecuteManeuver = viewModel::executeManeuver,
            onLoadGeneratedSystem = viewModel::loadGeneratedSystem,
        )
        WorkspacePanel.TELEMETRY -> TelemetryLabPanel(
            elements = state.focusElements,
            history = state.telemetryHistory,
            simTime = state.simTime,
            deltaVUsed = state.missionProgress.deltaVUsed,
        )
        WorkspacePanel.INSPECTOR -> BodyInspectorPanel(
            bodies = state.system.bodies,
            focusedBody = state.focusedBody,
            followFocusBody = state.followFocusBody,
            onSelectBody = { viewModel.selectBody(it) },
            onToggleFollow = viewModel::toggleFollowFocus,
            onUpdateMass = viewModel::updateBodyMass,
            onTogglePin = viewModel::togglePinBody,
            onDeleteBody = viewModel::deleteBody,
            onThrust = viewModel::applyThrust,
            onCircularize = viewModel::circularizeFocusedBody,
        )
        WorkspacePanel.MISSIONS -> MissionHubPanel(
            missions = state.missions,
            activeMissionId = state.activeMission.id,
            savedBlueprints = state.savedBlueprints,
            onSelectMission = {
                viewModel.loadMission(it)
                viewModel.closeCompactSheet()
            },
            onSaveSnapshot = viewModel::saveCurrentBlueprint,
            onExportJson = viewModel::exportActiveBlueprintFile,
            onCopyShareCode = viewModel::copyShareCode,
            onLoadBlueprint = {
                viewModel.loadBlueprint(it)
                viewModel.closeCompactSheet()
            },
            onImportRaw = viewModel::importBlueprintInput,
        )
        WorkspacePanel.SETTINGS -> SettingsPanel(
            audioEnabled = state.audioEnabled,
            scalePreset = state.scalePreset,
            tiltEnabled = state.tiltEnabled,
            aiConfig = state.aiConfig,
            onToggleAudio = viewModel::toggleAudio,
            onSelectScale = viewModel::setScalePreset,
            onToggleTilt = viewModel::toggleTiltSensor,
            onSaveAiConfig = viewModel::updateAiConfig,
        )
    }
}

private data class PanelNavItem(
    val panel: WorkspacePanel,
    val label: String,
    val icon: ImageVector,
)

private val PanelNavItems = listOf(
    PanelNavItem(WorkspacePanel.AI_DIRECTOR, "AI", OrbitIcons.AiSpark),
    PanelNavItem(WorkspacePanel.TELEMETRY, "Charts", OrbitIcons.Telemetry),
    PanelNavItem(WorkspacePanel.INSPECTOR, "Inspect", OrbitIcons.Inspector),
    PanelNavItem(WorkspacePanel.MISSIONS, "Missions", OrbitIcons.Missions),
    PanelNavItem(WorkspacePanel.SETTINGS, "Setup", OrbitIcons.Settings),
)
