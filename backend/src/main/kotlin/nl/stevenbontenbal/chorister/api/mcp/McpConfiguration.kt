package nl.stevenbontenbal.chorister.api.mcp

import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.ai.tool.ToolCallback
import org.springframework.ai.tool.ToolCallbackProvider
import org.springframework.ai.tool.method.MethodToolCallbackProvider
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/**
 * Exposes the MCP server tools: the MCP server autoconfiguration picks up the
 * [ToolCallbackProvider] bean and registers its tools as MCP tools. Every
 * callback is wrapped because the MCP layer returns failed tool calls to the
 * client as tool errors without logging them server-side.
 */
@Configuration
class McpConfiguration {
    private val logger = LoggerFactory.getLogger(McpConfiguration::class.java)

    @Bean
    fun choristerToolCallbackProvider(tools: ChoristerMcpTools): ToolCallbackProvider =
        ToolCallbackProvider.from(
            MethodToolCallbackProvider.builder()
                .toolObjects(tools)
                .build()
                .toolCallbacks
                .map { callback -> ToolCallLoggingCallback(callback, logger) }
        )

    private class ToolCallLoggingCallback(
        private val delegate: ToolCallback,
        private val logger: Logger,
    ) : ToolCallback by delegate {
        override fun call(toolInput: String): String = try {
            delegate.call(toolInput)
        } catch (e: Exception) {
            var cause = e
            while (cause.cause != null && cause.cause !== cause) {
                cause = cause.cause as Exception
            }
            if (cause is IllegalArgumentException) {
                // Rejected input (validation/argument binding): no stack trace needed.
                logger.warn(
                    "Rejected MCP tool call '{}' ({}): {}",
                    delegate.toolDefinition.name(),
                    toolInput.take(500),
                    cause.message,
                )
            } else {
                logger.error(
                    "MCP tool call '{}' failed ({})",
                    delegate.toolDefinition.name(),
                    toolInput.take(500),
                    e,
                )
            }
            throw e
        }
    }
}
