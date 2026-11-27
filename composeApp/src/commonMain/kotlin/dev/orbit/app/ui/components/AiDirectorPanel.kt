package dev.orbit.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.orbit.app.domain.model.AgentMessage
import dev.orbit.app.domain.model.AgentTraceStep
import dev.orbit.app.domain.model.AiProviderConfig
import dev.orbit.app.domain.model.AiProviderKind
import dev.orbit.app.domain.model.ManeuverRecommendation
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.TraceKind
import dev.orbit.app.ui.theme.OrbitColors
import dev.orbit.app.ui.theme.OrbitIcons
import dev.orbit.app.ui.theme.OrbitTextStyles

private val QuickPrompts = listOf(
    "Circularize orbit",
    "Compute Hohmann transfer",
    "Check collision horizon",
    "Create binary star with comet",
    "Build 5-planet resonant world",
)

/**
 * Interactive JetBrains Koog AI Mission Director chat, observable tool-call trace view,
 * and one-tap maneuver/world execution cards.
 */
@Composable
fun AiDirectorPanel(
    messages: List<AgentMessage>,
    isThinking: Boolean,
    aiConfig: AiProviderConfig,
    onAskPrompt: (String) -> Unit,
    onExecuteManeuver: (ManeuverRecommendation) -> Unit,
    onLoadGeneratedSystem: (OrbitalSystem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header + Engine Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = OrbitIcons.AiSpark,
                    contentDescription = null,
                    tint = OrbitColors.VioletAi,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Koog AI Mission Director",
                    style = MaterialTheme.typography.titleMedium,
                    color = OrbitColors.TextPrimary,
                )
            }

            val badgeText = if (aiConfig.provider == AiProviderKind.OFFLINE_SOLVER ||
                (aiConfig.provider != AiProviderKind.OLLAMA && aiConfig.apiKey.isBlank())
            ) {
                "OFFLINE SOLVER"
            } else {
                aiConfig.provider.name
            }
            Box(
                modifier = Modifier
                    .background(OrbitColors.VioletAi.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                    .border(1.dp, OrbitColors.VioletAi.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(text = badgeText, style = OrbitTextStyles.badge, color = OrbitColors.VioletAi)
            }
        }

        // Quick Action Prompts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            QuickPrompts.forEach { prompt ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(OrbitColors.SurfaceCard)
                        .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(16.dp))
                        .clickable(enabled = !isThinking) { onAskPrompt(prompt) }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = OrbitColors.CyanSignal,
                    )
                }
            }
        }

        // Message & Tool Trace Stream
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                AgentMessageBubble(
                    message = msg,
                    onExecuteManeuver = onExecuteManeuver,
                    onLoadGeneratedSystem = onLoadGeneratedSystem,
                )
            }

            if (isThinking) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(OrbitColors.SurfaceCard, RoundedCornerShape(12.dp))
                            .border(1.dp, OrbitColors.BorderSubtle, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = OrbitColors.VioletAi,
                        )
                        Text(
                            text = "Running Koog physics tools & Verlet solver...",
                            style = MaterialTheme.typography.bodySmall,
                            color = OrbitColors.TextSecondary,
                        )
                    }
                }
            }
        }

        // Prompt Input Composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Ask AI or describe a star system...",
                        style = MaterialTheme.typography.bodySmall,
                        color = OrbitColors.TextMuted,
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = OrbitColors.VioletAi,
                    unfocusedBorderColor = OrbitColors.BorderSubtle,
                    focusedContainerColor = OrbitColors.SurfaceCard,
                    unfocusedContainerColor = OrbitColors.SurfaceCard,
                    focusedTextColor = OrbitColors.TextPrimary,
                    unfocusedTextColor = OrbitColors.TextPrimary,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputText.isNotBlank() && !isThinking) {
                            onAskPrompt(inputText)
                            inputText = ""
                        }
                    },
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    if (inputText.isNotBlank() && !isThinking) {
                        onAskPrompt(inputText)
                        inputText = ""
                    }
                },
                enabled = inputText.isNotBlank() && !isThinking,
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (inputText.isNotBlank()) OrbitColors.VioletAi else OrbitColors.SurfaceCard,
                        RoundedCornerShape(12.dp),
                    ),
            ) {
                Icon(
                    imageVector = OrbitIcons.Send,
                    contentDescription = "Send prompt",
                    tint = if (inputText.isNotBlank()) OrbitColors.Void else OrbitColors.TextMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AgentMessageBubble(
    message: AgentMessage,
    onExecuteManeuver: (ManeuverRecommendation) -> Unit,
    onLoadGeneratedSystem: (OrbitalSystem) -> Unit,
) {
    val bgColor = if (message.isUser) Color(0xFF162544) else OrbitColors.SurfaceCard
    val borderColor = if (message.isUser) OrbitColors.SkyAccent.copy(alpha = 0.45f) else OrbitColors.BorderSubtle

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor, RoundedCornerShape(12.dp))
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!message.isUser) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (message.usedLiveLlm) "KOOG LIVE AGENT" else "ORBIT PHYSICS AGENT",
                    style = OrbitTextStyles.badge,
                    color = if (message.usedLiveLlm) OrbitColors.EmeraldSafe else OrbitColors.VioletAi,
                )
            }
        }

        if (message.traceSteps.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                message.traceSteps.forEach { step ->
                    TraceStepPill(step)
                }
            }
        }

        Text(
            text = message.text.replace("**", ""),
            style = MaterialTheme.typography.bodyMedium,
            color = OrbitColors.TextPrimary,
        )

        // Executable Burn Cards
        message.maneuvers.forEach { maneuver ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OrbitColors.GlassElevated, RoundedCornerShape(10.dp))
                    .border(1.dp, OrbitColors.CyanSignal.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = maneuver.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = OrbitColors.CyanSignal,
                )
                Text(
                    text = maneuver.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = OrbitColors.TextSecondary,
                )
                Button(
                    onClick = { onExecuteManeuver(maneuver) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrbitColors.CyanSignal,
                        contentColor = OrbitColors.Void,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                ) {
                    Text(
                        text = if (maneuver.spawnBody != null) "Deploy Into Orbit" else "Execute Burn",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        // Load AI-Generated Star System Card
        message.generatedSystem?.let { genSys ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OrbitColors.GlassElevated, RoundedCornerShape(10.dp))
                    .border(1.dp, OrbitColors.EmeraldSafe.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "${genSys.name} · ${genSys.bodies.size} Bodies",
                    style = MaterialTheme.typography.titleSmall,
                    color = OrbitColors.EmeraldSafe,
                )
                Text(
                    text = genSys.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = OrbitColors.TextSecondary,
                )
                Button(
                    onClick = { onLoadGeneratedSystem(genSys) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrbitColors.EmeraldSafe,
                        contentColor = OrbitColors.Void,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(36.dp),
                ) {
                    Text(text = "Load Generated World", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TraceStepPill(step: AgentTraceStep) {
    val accent = when (step.kind) {
        TraceKind.REASONING -> OrbitColors.TextSecondary
        TraceKind.TOOL_CALL -> OrbitColors.CyanSignal
        TraceKind.TOOL_RESULT -> OrbitColors.EmeraldSafe
        TraceKind.ACTION_READY -> OrbitColors.StarGold
        TraceKind.ERROR -> OrbitColors.CoralAlert
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(OrbitColors.Void.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(
            text = "${step.kind.name}: ${step.title}",
            style = OrbitTextStyles.badge,
            color = accent,
        )
        Text(
            text = step.detail,
            style = MaterialTheme.typography.bodySmall,
            color = OrbitColors.TextSecondary,
        )
    }
}
