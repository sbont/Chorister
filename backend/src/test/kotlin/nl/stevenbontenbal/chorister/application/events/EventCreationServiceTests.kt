package nl.stevenbontenbal.chorister.application.events

import arrow.core.Either
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.CapturingSlot
import kotlinx.coroutines.runBlocking
import nl.stevenbontenbal.chorister.application.liturgy.LiturgyComposer
import nl.stevenbontenbal.chorister.application.users.create
import nl.stevenbontenbal.chorister.domain.events.EventEntry
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalDayInfo
import nl.stevenbontenbal.chorister.domain.rites.Liturgy
import nl.stevenbontenbal.chorister.domain.rites.LiturgyItem
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.users.Choir
import nl.stevenbontenbal.chorister.domain.users.User
import nl.stevenbontenbal.chorister.domain.users.UserService
import nl.stevenbontenbal.chorister.shared.Failure
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.time.LocalDate

@TestInstance(TestInstance.Lifecycle.PER_METHOD)
class EventCreationServiceTests {
    private val userService: UserService = mockk()
    private val liturgyComposer: LiturgyComposer = mockk()
    private val eventService: EventService = mockk()
    private val target = EventCreationService(userService, liturgyComposer, eventService)

    private val date = LocalDate.of(2026, 1, 4)
    private val choir = Choir.create()

    @Test
    fun `when created with liturgy then persist an entry per mass part`() = runBlocking {
        coEvery { liturgyComposer.getLiturgy(date, "en") } returns Either.Right(liturgyOf(
            MassPart.ENTRANCE,
            MassPart.KYRIE,
            MassPart.COMMUNION,
        ))
        val entries = entriesSlot()

        val creation = target.create("Sunday Mass", date, withLiturgy = true)

        creation.event.choir shouldBe choir
        creation.skippedLiturgy shouldBe null
        val persisted = entries.captured
        persisted shouldHaveSize 3
        persisted[0].part shouldBe MassPart.ENTRANCE
        persisted[0].label shouldBe "Entrance hymn"
        persisted[0].sequence shouldBe 0
        persisted[1].part shouldBe MassPart.KYRIE
        persisted[1].label shouldBe "Kyrie"
        persisted[1].sequence shouldBe 1
        persisted[2].part shouldBe MassPart.COMMUNION
        persisted[2].label shouldBe "Communion hymn"
        persisted[2].sequence shouldBe 2
        persisted.forEach {
            it.song shouldBe null
            it.event shouldBe creation.event
        }
    }

    @Test
    fun `when created without liturgy then persist no entries and do not compose`() = runBlocking {
        val entries = entriesSlot()

        val creation = target.create("Sunday Mass", date, withLiturgy = false)

        creation.skippedLiturgy shouldBe null
        entries.captured.shouldBeEmpty()
        coVerify(exactly = 0) { liturgyComposer.getLiturgy(any(), any()) }
    }

    @Test
    fun `when created without date then skip with date-not-set`() = runBlocking {
        val entries = entriesSlot()

        val creation = target.create("Sunday Mass", null, withLiturgy = true)

        creation.skippedLiturgy shouldBe LiturgySkipReason.DATE_NOT_SET
        creation.event.date shouldBe null
        entries.captured.shouldBeEmpty()
        coVerify(exactly = 0) { liturgyComposer.getLiturgy(any(), any()) }
    }

    @Test
    fun `when the date is not in the near future then skip with date-out-of-range`() = runBlocking {
        coEvery { liturgyComposer.getLiturgy(date, "en") } returns Either.Left(Failure.DateNotInNearFuture)
        val entries = entriesSlot()

        val creation = target.create("Sunday Mass", date, withLiturgy = true)

        creation.skippedLiturgy shouldBe LiturgySkipReason.DATE_OUT_OF_RANGE
        entries.captured.shouldBeEmpty()
    }

    @Test
    fun `when composition fails then skip with composition-failed`() = runBlocking {
        coEvery { liturgyComposer.getLiturgy(date, "en") } returns Either.Left(
            Failure.Unexpected("Readings provider unavailable")
        )
        val entries = entriesSlot()

        val creation = target.create("Sunday Mass", date, withLiturgy = true)

        creation.skippedLiturgy shouldBe LiturgySkipReason.COMPOSITION_FAILED
        entries.captured.shouldBeEmpty()
    }

    @Test
    fun `when composition throws then skip with composition-failed`() = runBlocking {
        coEvery { liturgyComposer.getLiturgy(date, "en") } throws IllegalStateException("boom")
        val entries = entriesSlot()

        val creation = target.create("Sunday Mass", date, withLiturgy = true)

        creation.skippedLiturgy shouldBe LiturgySkipReason.COMPOSITION_FAILED
        entries.captured.shouldBeEmpty()
    }

    private fun entriesSlot(): CapturingSlot<List<EventEntry>> {
        val slot = slot<List<EventEntry>>()
        every { userService.currentUser } returns User.create().withChoir(choir)
        every { eventService.createEvent(any(), capture(slot)) } answers { firstArg() }
        return slot
    }

    private fun liturgyOf(vararg parts: MassPart) = Liturgy(
        date = date,
        languageTag = "en",
        dayReference = "england-wales:sunday:year-c:christmas:2",
        dayInfo = LiturgicalDayInfo(),
        items = parts.map { LiturgyItem(part = it) },
    )

    private fun User.withChoir(choir: Choir): User = User(
        id = id,
        choir = choir,
        email = email,
        username = username,
        firstName = firstName,
        lastName = lastName,
        zitadelId = zitadelId,
    )
}
