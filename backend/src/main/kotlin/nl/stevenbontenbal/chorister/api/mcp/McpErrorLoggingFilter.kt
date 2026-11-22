package nl.stevenbontenbal.chorister.api.mcp

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import java.nio.charset.StandardCharsets
import org.slf4j.LoggerFactory
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.util.ContentCachingResponseWrapper

/**
 * The MCP transport reports its errors only in the response body, as a raw
 * serialized [io.modelcontextprotocol.spec.McpError] (a RuntimeException),
 * and some paths — an unknown session id, for instance — do not log at all.
 * This filter logs every non-2xx MCP response. GET requests, the long-lived
 * response streams, pass through untouched.
 */
class McpErrorLoggingFilter(
    private val objectMapper: ObjectMapper,
) : OncePerRequestFilter() {
    private val logger = LoggerFactory.getLogger(McpErrorLoggingFilter::class.java)

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        if (request.method.equals("GET", ignoreCase = true)) {
            chain.doFilter(request, response)
            return
        }
        val wrapped = ContentCachingResponseWrapper(response)
        try {
            chain.doFilter(request, wrapped)
        } finally {
            if (wrapped.status >= 400) {
                logger.warn(
                    "MCP {} {} -> {} (session: {}) {}",
                    request.method,
                    request.requestURI,
                    wrapped.status,
                    request.getHeader("Mcp-Session-Id") ?: "-",
                    messageOf(wrapped),
                )
            }
            wrapped.copyBodyToResponse()
        }
    }

    /**
     * A serialized McpError buries its message beneath the serialized stack
     * trace, so extract it instead of logging the whole body.
     */
    private fun messageOf(response: ContentCachingResponseWrapper): String {
        val body = String(response.contentAsByteArray, StandardCharsets.UTF_8)
        return try {
            objectMapper.readTree(body).path("message").asText(body.take(200))
        } catch (_: Exception) {
            body.take(200)
        }
    }
}
