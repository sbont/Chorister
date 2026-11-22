package nl.stevenbontenbal.chorister.api.mcp

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder

class McpApiTokenFilterTests {
    private val configuredToken = "secret-token"
    private var chainInvoked = false
    private val chain = FilterChain { _: ServletRequest, _: ServletResponse -> chainInvoked = true }

    @BeforeEach
    fun resetChain() {
        chainInvoked = false
    }

    @AfterEach
    fun clearContext() {
        SecurityContextHolder.clearContext()
    }

    private fun request(headers: Map<String, String> = emptyMap()): MockHttpServletRequest =
        MockHttpServletRequest("POST", "/mcp").apply { headers.forEach { (name, value) -> addHeader(name, value) } }

    private fun filter(token: String? = configuredToken): McpApiTokenFilter = McpApiTokenFilter(token)

    @Test
    fun `authenticates a valid bearer token`() {
        val response = MockHttpServletResponse()

        filter().doFilter(request(mapOf(HttpHeaders.AUTHORIZATION to "Bearer $configuredToken")), response, chain)

        chainInvoked shouldBe true
        response.status shouldBe 200
        SecurityContextHolder.getContext().authentication.shouldBeInstanceOf<UsernamePasswordAuthenticationToken>()
    }

    @Test
    fun `authenticates a valid X-API-Key header`() {
        val response = MockHttpServletResponse()

        filter().doFilter(request(mapOf("X-API-Key" to configuredToken)), response, chain)

        chainInvoked shouldBe true
        SecurityContextHolder.getContext().authentication.shouldBeInstanceOf<UsernamePasswordAuthenticationToken>()
    }

    @Test
    fun `rejects a request without a token`() {
        val response = MockHttpServletResponse()

        filter().doFilter(request(), response, chain)

        chainInvoked shouldBe false
        response.status shouldBe 401
        response.getHeader(HttpHeaders.WWW_AUTHENTICATE) shouldContain "Bearer"
        SecurityContextHolder.getContext().authentication shouldBe null
    }

    @Test
    fun `rejects a wrong token`() {
        val response = MockHttpServletResponse()

        filter().doFilter(request(mapOf(HttpHeaders.AUTHORIZATION to "Bearer wrong-token")), response, chain)

        chainInvoked shouldBe false
        response.status shouldBe 401
    }

    @Test
    fun `rejects every request when no token is configured`() {
        val response = MockHttpServletResponse()

        filter(null).doFilter(request(mapOf(HttpHeaders.AUTHORIZATION to "Bearer anything")), response, chain)

        chainInvoked shouldBe false
        response.status shouldBe 401
    }
}
