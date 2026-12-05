package nl.stevenbontenbal.chorister.api.events

import arrow.core.Either
import com.ninjasquad.springmockk.MockkBean
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.every
import jakarta.servlet.http.HttpServletResponse
import nl.stevenbontenbal.chorister.application.events.EventCreationService
import nl.stevenbontenbal.chorister.application.events.EventService
import nl.stevenbontenbal.chorister.application.liturgy.LiturgyComposer
import nl.stevenbontenbal.chorister.domain.events.EventEntry
import nl.stevenbontenbal.chorister.domain.events.IEventRepository
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalDayInfo
import nl.stevenbontenbal.chorister.domain.rites.Liturgy
import nl.stevenbontenbal.chorister.domain.rites.LiturgyItem
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.users.Choir
import nl.stevenbontenbal.chorister.domain.users.IUserAuthorizationService
import nl.stevenbontenbal.chorister.domain.users.IUserRepository
import nl.stevenbontenbal.chorister.domain.users.IChoirRepository
import nl.stevenbontenbal.chorister.domain.users.User
import nl.stevenbontenbal.chorister.domain.users.UserService
import nl.stevenbontenbal.chorister.shared.Failure
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.context.annotation.Configuration
import org.springframework.boot.autoconfigure.domain.EntityScan
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
import org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch
import java.time.LocalDate

/**
 * Drives the custom POST /api/events endpoint through MockMvc with the full
 * Spring Data REST web layer in place. This proves that the custom handler
 * shadows the repository endpoint and that its response contract matches the
 * Spring Data REST one.
 */
@SpringBootTest(
    classes = [EventCreationIntegrationTests.TestApplication::class],
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = [
        "spring.datasource.url=jdbc:h2:mem:eventcreation;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.data.rest.detection-strategy=annotated",
    ],
)
@AutoConfigureMockMvc
class EventCreationIntegrationTests @Autowired constructor(
    private val mockMvc: MockMvc,
    private val eventRepository: IEventRepository,
    private val eventEntryRepository: EventEntryRepository,
    private val userRepository: IUserRepository,
    private val userChoirRepository: IChoirRepository,
) {
    @MockkBean
    private lateinit var liturgyComposer: LiturgyComposer

    @MockkBean
    private lateinit var userAuthorizationService: IUserAuthorizationService

    private val date = LocalDate.of(2026, 1, 4)

    @BeforeEach
    fun seedCurrentUser() {
        val choir = userChoirRepository.findAll().firstOrNull() ?: userChoirRepository.save(
            Choir(name = "MyChoir", type = "Band", inviteToken = null, users = mutableListOf(), manager = null)
        )
        if (userRepository.findByZitadelId("test-user") == null) {
            userRepository.save(
                User(
                    choir = choir,
                    email = "me@chorister.io",
                    username = "me@chorister.io",
                    firstName = "Me",
                    lastName = "Myself",
                    zitadelId = "test-user",
                )
            )
        }
        every { userAuthorizationService.getExternalUserId() } returns "test-user"
    }

    @Test
    fun `creates entries for each mass part of the day`() {
        coEvery { liturgyComposer.getLiturgy(date, "en") } returns Either.Right(liturgyOf(
            MassPart.ENTRANCE,
            MassPart.KYRIE,
            MassPart.COMMUNION,
        ))

        val response = postEvent("""{"name": "Sunday Mass", "date": "2026-01-04"}""")

        response.status shouldBe HttpServletResponse.SC_CREATED
        val location = response.getHeader("Location")
        (location ?: "") shouldContain "/api/events/"
        response.getHeader(EventCreationController.LITURGY_ENTRIES_HEADER) shouldBe null
        val body = response.contentAsString
        body shouldContain "\"name\" : \"Sunday Mass\""
        body shouldContain "\"label\" : \"Entrance hymn\""
        body shouldContain "\"part\" : \"ENTRANCE\""
        body shouldContain "_links"

        val eventId = location!!.substringAfterLast('/').toLong()
        val persisted = eventRepository.findById(eventId).orElseThrow()
        persisted.choir?.name shouldBe "MyChoir"
        val entries = eventEntryRepository.findByEventId(eventId).sortedBy { it.sequence }
        entries.size shouldBe 3
        entries.map { it.part } shouldBe listOf(MassPart.ENTRANCE, MassPart.KYRIE, MassPart.COMMUNION)
        entries.map { it.label } shouldBe listOf("Entrance hymn", "Kyrie", "Communion hymn")
        entries.map { it.sequence } shouldBe listOf(0, 1, 2)
    }

    @Test
    fun `creates no entries when withLiturgy is false`() {
        val response = postEvent("""{"name": "Rehearsal", "date": "2026-01-04", "withLiturgy": false}""")

        response.status shouldBe HttpServletResponse.SC_CREATED
        response.getHeader(EventCreationController.LITURGY_ENTRIES_HEADER) shouldBe null
        entriesOf(response) shouldBe emptyList()
    }

    @Test
    fun `skips population without a date`() {
        val response = postEvent("""{"name": "Rehearsal"}""")

        response.status shouldBe HttpServletResponse.SC_CREATED
        response.getHeader(EventCreationController.LITURGY_ENTRIES_HEADER) shouldBe "skipped: date-not-set"
        entriesOf(response) shouldBe emptyList()
    }

    @Test
    fun `still creates the event when the date is out of range`() {
        coEvery { liturgyComposer.getLiturgy(date, "en") } returns Either.Left(Failure.DateNotInNearFuture)

        val response = postEvent("""{"name": "Sunday Mass", "date": "2026-01-04"}""")

        response.status shouldBe HttpServletResponse.SC_CREATED
        response.getHeader(EventCreationController.LITURGY_ENTRIES_HEADER) shouldBe "skipped: date-out-of-range"
        entriesOf(response) shouldBe emptyList()
    }

    @Test
    fun `still creates the event when composition fails`() {
        coEvery { liturgyComposer.getLiturgy(date, "en") } returns Either.Left(
            Failure.Unexpected("Readings provider unavailable")
        )

        val response = postEvent("""{"name": "Sunday Mass", "date": "2026-01-04"}""")

        response.status shouldBe HttpServletResponse.SC_CREATED
        response.getHeader(EventCreationController.LITURGY_ENTRIES_HEADER) shouldBe "skipped: composition-failed"
        entriesOf(response) shouldBe emptyList()
    }

    /**
     * The controller method is a suspend function, so the request goes
     * asynchronous: wait for the coroutine to finish and dispatch it before
     * reading the response.
     */
    private fun postEvent(json: String): org.springframework.mock.web.MockHttpServletResponse {
        val result = mockMvc.post("/api/events") {
            contentType = MediaType.APPLICATION_JSON
            content = json
        }.andReturn()
        if (!result.request.isAsyncStarted) return result.response
        result.getAsyncResult()
        return mockMvc.perform(asyncDispatch(result)).andReturn().response
    }

    private fun entriesOf(response: HttpServletResponse): List<EventEntry> {
        val location = response.getHeader("Location") ?: return emptyList()
        val eventId = location.substringAfterLast('/').toLong()
        return eventEntryRepository.findByEventId(eventId).toList()
    }

    private fun liturgyOf(vararg parts: MassPart) = Liturgy(
        date = date,
        languageTag = "en",
        dayReference = "england-wales:sunday:year-c:christmas:2",
        dayInfo = LiturgicalDayInfo(),
        items = parts.map { LiturgyItem(part = it) },
    )

    @Configuration
    @EnableAutoConfiguration(exclude = [SecurityAutoConfiguration::class, SecurityFilterAutoConfiguration::class])
    @EntityScan("nl.stevenbontenbal.chorister.domain")
    @EnableJpaRepositories(
        basePackages = [
            "nl.stevenbontenbal.chorister.domain.events",
            "nl.stevenbontenbal.chorister.domain.users",
            "nl.stevenbontenbal.chorister.api.events",
            "nl.stevenbontenbal.chorister.api.users",
            "nl.stevenbontenbal.chorister.api.songs",
        ]
    )
    @Import(EventCreationController::class, EventCreationService::class, EventService::class, UserService::class)
    class TestApplication
}
