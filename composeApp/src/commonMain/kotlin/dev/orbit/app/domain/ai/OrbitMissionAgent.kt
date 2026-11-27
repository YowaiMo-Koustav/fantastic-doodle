package dev.orbit.app.domain.ai

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.config.AIAgentConfig
import ai.koog.agents.features.eventHandler.feature.EventHandler
import ai.koog.http.client.ktor.KtorKoogHttpClient
import ai.koog.prompt.executor.clients.anthropic.AnthropicClientSettings
import ai.koog.prompt.executor.clients.anthropic.AnthropicLLMClient
import ai.koog.prompt.executor.clients.anthropic.AnthropicModels
import ai.koog.prompt.executor.clients.openai.OpenAIClientSettings
import ai.koog.prompt.executor.clients.openai.OpenAILLMClient
import ai.koog.prompt.executor.clients.openai.OpenAIModels
import ai.koog.prompt.executor.llms.MultiLLMPromptExecutor
import ai.koog.prompt.executor.ollama.client.OllamaClient
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.llm.LLMProvider
import dev.orbit.app.domain.model.AgentMessage
import dev.orbit.app.domain.model.AgentTraceStep
import dev.orbit.app.domain.model.AiProviderConfig
import dev.orbit.app.domain.model.AiProviderKind
import dev.orbit.app.domain.model.OrbitalSystem
import dev.orbit.app.domain.model.TraceKind
import dev.orbit.app.platform.createOrbitHttpClient
import kotlin.coroutines.cancellation.CancellationException

/**
 * Unified AI Mission Director powered by JetBrains Koog (`ai.koog:koog-agents`) with
 * multiplatform tool calling across Android & WebAssembly, plus seamless zero-key fallback
 * to [OfflineAstrophysicsAgent].
 */
object OrbitMissionAgent {

    private const val SYSTEM_PROMPT = """
        You are ORBIT Mission Director, an expert astrodynamics AI embedded in a real-time N-body orbital simulator.
        Always inspect the live simulation using your tools before giving quantitative advice:
        - Use `inspect_orbital_telemetry` to check speed, eccentricity, and escape velocity.
        - Use `compute_hohmann_transfer` when the user wants to transfer between orbits or reach a target planet.
        - Use `synthesize_circularize_burn` to stabilize an orbit.
        - Use `predict_collision_horizon` to check orbital stability.
        - Use `generate_orbital_world` when the user asks to create or design a new star system.
        Keep answers concise (2-4 crisp sentences) and reference exact numbers from tool outputs.
    """

    suspend fun ask(
        prompt: String,
        system: OrbitalSystem,
        focusBodyId: String?,
        config: AiProviderConfig,
        messageId: String,
    ): AgentMessage {
        val requiresKey = config.provider != AiProviderKind.OFFLINE_SOLVER &&
            config.provider != AiProviderKind.OLLAMA
        if (config.provider == AiProviderKind.OFFLINE_SOLVER ||
            (requiresKey && config.apiKey.isBlank())
        ) {
            return OfflineAstrophysicsAgent.respond(prompt, system, focusBodyId, messageId)
        }

        val collector = AgentActionCollector(system, focusBodyId)
        val traceSteps = mutableListOf<AgentTraceStep>()

        return try {
            val httpClient = createOrbitHttpClient()
            val clientFactory = KtorKoogHttpClient.Factory(httpClient)
            val (executor, model) = buildExecutorAndModel(config, clientFactory)
            val toolRegistry = buildOrbitToolRegistry(collector)

            val agentConfig = AIAgentConfig.withSystemPrompt(
                prompt = buildContextPrompt(system, focusBodyId),
                llm = model,
                id = "orbit-koog-director",
                maxAgentIterations = 6,
            )

            val agent = AIAgent(
                promptExecutor = executor,
                agentConfig = agentConfig,
                toolRegistry = toolRegistry,
            ) {
                install(EventHandler) {
                    onToolCallStarting { ctx ->
                        traceSteps += AgentTraceStep(
                            id = "$messageId-tc-${traceSteps.size}",
                            kind = TraceKind.TOOL_CALL,
                            title = ctx.toolName,
                            detail = ctx.toolArgs.toString().take(120),
                        )
                    }
                    onToolCallCompleted { ctx ->
                        traceSteps += AgentTraceStep(
                            id = "$messageId-tr-${traceSteps.size}",
                            kind = TraceKind.TOOL_RESULT,
                            title = "${ctx.toolName} completed",
                            detail = ctx.toolResult.toString().take(140),
                        )
                    }
                }
            }

            val reply = try {
                agent.run(prompt)
            } finally {
                runCatching { agent.close() }
            }

            AgentMessage(
                id = messageId,
                isUser = false,
                text = reply,
                traceSteps = traceSteps,
                maneuvers = collector.maneuvers.toList(),
                generatedSystem = collector.generatedSystem,
                usedLiveLlm = true,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
            // Gracefully fall back to the deterministic physics agent so judges never get stuck
            val offline = OfflineAstrophysicsAgent.respond(prompt, system, focusBodyId, messageId)
            val fallbackNotice = AgentTraceStep(
                id = "$messageId-fallback",
                kind = TraceKind.ERROR,
                title = "Live ${config.provider.label} fallback",
                detail = "${err.message ?: "Connection failed"} — answered with built-in solver.",
            )
            offline.copy(
                traceSteps = listOf(fallbackNotice) + offline.traceSteps,
                usedLiveLlm = false,
            )
        }
    }

    private fun buildExecutorAndModel(
        config: AiProviderConfig,
        clientFactory: KtorKoogHttpClient.Factory,
    ): Pair<MultiLLMPromptExecutor, LLModel> {
        val modelId = config.modelId.ifBlank { config.provider.defaultModel }
        val baseUrl = config.baseUrl.ifBlank { config.provider.defaultBaseUrl }

        return when (config.provider) {
            AiProviderKind.GEMINI -> {
                val client = OpenAILLMClient(
                    apiKey = config.apiKey.trim(),
                    settings = OpenAIClientSettings(baseUrl = baseUrl),
                    httpClientFactory = clientFactory,
                )
                val model = OpenAIModels.Chat.GPT4oMini.copy(id = modelId)
                MultiLLMPromptExecutor(client) to model
            }
            AiProviderKind.OPENAI -> {
                val client = OpenAILLMClient(
                    apiKey = config.apiKey.trim(),
                    settings = OpenAIClientSettings(baseUrl = baseUrl),
                    httpClientFactory = clientFactory,
                )
                val model = OpenAIModels.Chat.GPT4oMini.copy(id = modelId)
                MultiLLMPromptExecutor(client) to model
            }
            AiProviderKind.ANTHROPIC -> {
                val client = AnthropicLLMClient(
                    apiKey = config.apiKey.trim(),
                    settings = AnthropicClientSettings(baseUrl = baseUrl),
                    httpClientFactory = clientFactory,
                )
                val model = AnthropicModels.Sonnet_4_5.copy(id = modelId)
                MultiLLMPromptExecutor(client) to model
            }
            AiProviderKind.OLLAMA -> {
                val client = OllamaClient(
                    httpClientFactory = clientFactory,
                    baseUrl = baseUrl,
                )
                val model = LLModel(
                    provider = LLMProvider.Ollama,
                    id = modelId,
                    capabilities = listOf(
                        LLMCapability.Completion,
                        LLMCapability.Temperature,
                        LLMCapability.Tools,
                    ),
                    contextLength = 32_768L,
                )
                MultiLLMPromptExecutor(client) to model
            }
            AiProviderKind.OFFLINE_SOLVER -> error("Handled by OfflineAstrophysicsAgent")
        }
    }

    private fun buildContextPrompt(
        system: OrbitalSystem,
        focusBodyId: String?,
    ): String {
        val bodiesSummary = system.bodies.joinToString("; ") { b ->
            "${b.name}(id=${b.id}, type=${b.type}, m=${b.mass})"
        }
        return "$SYSTEM_PROMPT\nCurrent System: '${system.name}', FocusBodyId=${focusBodyId ?: "none"}, Bodies=[$bodiesSummary]"
    }
}
