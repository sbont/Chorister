package nl.stevenbontenbal.chorister.api.mcp

import com.fasterxml.jackson.databind.ObjectMapper
import com.ninjasquad.springmockk.MockkBean
import io.kotest.matchers.shouldBe
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.mockk.every
import io.mockk.verify
import jakarta.servlet.http.HttpServletResponse
import nl.stevenbontenbal.chorister.application.liturgy.LiturgicalContentService
import nl.stevenbontenbal.chorister.domain.rites.IProperRepository
import nl.stevenbontenbal.chorister.domain.rites.IReadingRepository
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalCalendar
import nl.stevenbontenbal.chorister.domain.rites.Proper
import nl.stevenbontenbal.chorister.domain.rites.Reading
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.MvcResult
import org.springframework.test.web.servlet.post
import java.util.Optional

/**
 * Boots the MCP server autoconfiguration with the tool and the token filter
 * (but without the database) and drives the JSON-RPC protocol over MockMvc:
 * the handshake proves that the annotation scanner registers the tool, and
 * the tool call proves that a stored day is persisted through the service.
 */
@SpringBootTest(
    classes = [McpServerIntegrationTests.TestApplication::class],
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
)
@AutoConfigureMockMvc
class McpServerIntegrationTests @Autowired constructor(
    private val mockMvc: MockMvc,
) {
    @MockkBean
    private lateinit var properRepository: IProperRepository

    @MockkBean
    private lateinit var readingRepository: IReadingRepository

    private val apiToken = "test-token"

    @Test
    fun `stores propers and readings of a day through a tool call`() {
        every { properRepository.findByDayReferenceAndType(any(), any()) } returns Optional.empty()
        every { properRepository.save(any<Proper>()) } answers { firstArg() }
        every { readingRepository.findByDayReferenceAndPart(any(), any()) } returns Optional.empty()
        every { readingRepository.save(any<Reading>()) } answers { firstArg() }

        val session = handshake()

        val toolList = post(session, """
            {"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}
        """.trimIndent())
        toolList.response.contentAsString shouldContain "store_liturgical_content"

        val result = post(
            session,
            """
            {"jsonrpc":"2.0","id":3,"method":"tools/call","params":{
                "name":"store_liturgical_content",
                "arguments":{
                    "date":"2026-11-01",
                    "propers":[{"type":"COLLECT","text":"Almighty ever-living God..."}],
                    "readings":[{"part":"GOSPEL","text":"Seeing the crowds...","reference":"Matthew 5:1-12"}]
                }
            }}
            """.trimIndent(),
        )
        result.response.status shouldBe HttpServletResponse.SC_OK
        val body = result.response.contentAsString
        body shouldContain "england-wales:day:all-saints"
        body shouldContain """propersStored\":1"""
        body shouldContain """readingsStored\":1"""
        body shouldContain """"isError":false"""
        verify(exactly = 1) { properRepository.save(any<Proper>()) }
        verify(exactly = 1) { readingRepository.save(any<Reading>()) }
    }

    @Test
    fun `returns a tool error for rejected content`() {
        val session = handshake()

        val result = post(
            session,
            """
            {"jsonrpc":"2.0","id":4,"method":"tools/call","params":{
                "name":"store_liturgical_content",
                "arguments":{
                    "date":"2026-11-01",
                    "readings":[{"part":"COLLECT","text":"Almighty ever-living God..."}]
                }
            }}
            """.trimIndent(),
        )

        result.response.status shouldBe HttpServletResponse.SC_OK
        result.response.contentAsString shouldContain """"isError":true"""
    }

    @Test
    fun `logs an unknown session as a warning`() {
        val logger = LoggerFactory.getLogger(McpErrorLoggingFilter::class.java) as ch.qos.logback.classic.Logger
        val appender = ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>()
        appender.start()
        logger.addAppender(appender)
        try {
            val result = post(
                "unknown-session",
                """{"jsonrpc":"2.0","id":5,"method":"tools/list","params":{}}""",
            )

            result.response.status shouldBe HttpServletResponse.SC_NOT_FOUND
            val warnings = appender.list
            warnings.map { it.formattedMessage }.any { it.contains("Session not found") } shouldBe true
        } finally {
            logger.detachAppender(appender)
        }
    }

    @Test
    fun `rejects a tool call without a valid API token`() {
        val response = mockMvc.post("/mcp") {
            contentType = MediaType.APPLICATION_JSON
            header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
            content = """{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}"""
        }.andReturn().response

        response.status shouldBe HttpServletResponse.SC_UNAUTHORIZED
    }

    @Test
    fun `rejects a tool call with a wrong API token`() {
        val response = mockMvc.post("/mcp") {
            contentType = MediaType.APPLICATION_JSON
            header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
            header(HttpHeaders.AUTHORIZATION, "Bearer wrong-token")
            content = """{"jsonrpc":"2.0","id":1,"method":"tools/list","params":{}}"""
        }.andReturn().response

        response.status shouldBe HttpServletResponse.SC_UNAUTHORIZED
    }

    private fun handshake(): String {
        val initialize = post(
            null,
            """
            {"jsonrpc":"2.0","id":1,"method":"initialize","params":{
                "protocolVersion":"2025-06-18",
                "capabilities":{},
                "clientInfo":{"name":"test","version":"1.0"}
            }}
            """.trimIndent(),
        )
        val sessionId = initialize.response.getHeader("Mcp-Session-Id")
        sessionId.shouldNotBeNull()
        post(sessionId, """{"jsonrpc":"2.0","method":"notifications/initialized"}""")
        return sessionId
    }

    private fun post(sessionId: String?, body: String): MvcResult = mockMvc.post("/mcp") {
        contentType = MediaType.APPLICATION_JSON
        header(HttpHeaders.ACCEPT, "application/json, text/event-stream")
        header(HttpHeaders.AUTHORIZATION, "Bearer $apiToken")
        sessionId?.let { header("Mcp-Session-Id", it) }
        content = body
    }.andReturn()

    @SpringBootApplication(exclude = [DataSourceAutoConfiguration::class])
    @Import(ChoristerMcpTools::class)
    class TestApplication {
        @Bean
        fun mcpErrorLoggingFilter(objectMapper: ObjectMapper): FilterRegistrationBean<McpErrorLoggingFilter> {
            val registration = FilterRegistrationBean(McpErrorLoggingFilter(objectMapper))
            registration.addUrlPatterns("/mcp/*")
            return registration
        }

        @Bean
        fun mcpSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
            http {
                securityMatcher("/mcp/**")
                addFilterBefore<UsernamePasswordAuthenticationFilter>(McpApiTokenFilter("test-token"))
                authorizeHttpRequests {
                    authorize("/mcp/**", authenticated)
                }
                csrf { disable() }
            }
            return http.build()
        }

        @Bean
        fun liturgicalContentService(
            properRepository: IProperRepository,
            readingRepository: IReadingRepository,
        ): LiturgicalContentService = LiturgicalContentService(LiturgicalCalendar(), properRepository, readingRepository)
    }
}
