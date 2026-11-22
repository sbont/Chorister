package nl.stevenbontenbal.chorister.api.mcp

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import java.security.MessageDigest

/**
 * Authenticates MCP requests with a static API token, accepted either as a
 * bearer token or in the X-API-Key header, compared in constant time. When no
 * token is configured, every request is rejected: fail closed.
 */
class McpApiTokenFilter(
    private val apiToken: String?,
) : OncePerRequestFilter() {

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val presented = presentedToken(request)
        if (apiToken.isNullOrBlank() || presented == null || !matches(presented)) {
            response.status = HttpServletResponse.SC_UNAUTHORIZED
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer realm=\"chorister-mcp\"")
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            response.writer.write("{\"error\": \"UNAUTHORIZED\", \"message\": \"Invalid or missing API token.\"}")
            return
        }
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL, presented, emptyList())
        chain.doFilter(request, response)
    }

    private fun matches(presented: String): Boolean =
        MessageDigest.isEqual(apiToken!!.toByteArray(), presented.toByteArray())

    private fun presentedToken(request: HttpServletRequest): String? =
        request.getHeader(HttpHeaders.AUTHORIZATION)
            ?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
            ?.substring("Bearer ".length)
            ?.trim()
            ?: request.getHeader(API_KEY_HEADER)?.trim()

    companion object {
        private const val API_KEY_HEADER = "X-API-Key"
        private const val PRINCIPAL = "mcp-client"
    }
}
