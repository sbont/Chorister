package nl.stevenbontenbal.chorister.application.liturgy

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import nl.stevenbontenbal.chorister.domain.rites.IProperRepository
import nl.stevenbontenbal.chorister.domain.rites.IReadingRepository
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalCalendar
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.rites.Proper
import nl.stevenbontenbal.chorister.domain.rites.ProperType
import nl.stevenbontenbal.chorister.domain.rites.Reading
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.util.Optional

class LiturgicalContentServiceTests {
    private lateinit var properRepository: IProperRepository
    private lateinit var readingRepository: IReadingRepository
    private lateinit var service: LiturgicalContentService

    private val date = LocalDate.of(2026, 11, 1)
    private val dayReference = "england-wales:day:all-saints"

    @BeforeEach
    fun setUp() {
        properRepository = mockk()
        readingRepository = mockk()
        every { properRepository.save(any<Proper>()) } answers { firstArg() }
        every { readingRepository.save(any<Reading>()) } answers { firstArg() }
        service = LiturgicalContentService(LiturgicalCalendar(), properRepository, readingRepository)
    }

    private fun propers(vararg types: ProperType): List<ProperInput> =
        types.map { ProperInput(type = it, text = "Text of ${it.name.lowercase()}.") }

    private fun readings(vararg parts: MassPart): List<ReadingInput> =
        parts.map { ReadingInput(part = it, text = "Text of ${it.name.lowercase()}.", reference = "Reference") }

    @Test
    fun `stores new propers and readings for a date, resolved to its day reference`() {
        every { properRepository.findByDayReferenceAndType(any(), any()) } returns Optional.empty()
        every { readingRepository.findByDayReferenceAndPart(any(), any()) } returns Optional.empty()

        val summary = service.store(date, null, propers(ProperType.COLLECT), readings(MassPart.READING_1, MassPart.GOSPEL))

        summary shouldBe LiturgicalContentSummary(
            dayReference = dayReference,
            propersStored = 1,
            propersUpdated = 0,
            readingsStored = 2,
            readingsUpdated = 0,
        )
        val proper = slot<Proper>()
        verify { properRepository.save(capture(proper)) }
        proper.captured.dayReference shouldBe dayReference
        proper.captured.type shouldBe ProperType.COLLECT
        verify(exactly = 2) { readingRepository.save(any<Reading>()) }
    }

    @Test
    fun `updates existing propers and readings of the day`() {
        val existingProper = Proper(dayReference = dayReference, type = ProperType.COLLECT, text = "Old collect")
        val existingReading = Reading(dayReference = dayReference, part = MassPart.GOSPEL, text = "Old gospel")
        every { properRepository.findByDayReferenceAndType(dayReference, ProperType.COLLECT) } returns Optional.of(existingProper)
        every { readingRepository.findByDayReferenceAndPart(dayReference, MassPart.GOSPEL) } returns Optional.of(existingReading)

        val summary = service.store(
            null,
            dayReference,
            listOf(ProperInput(type = ProperType.COLLECT, text = "New collect", translation = "ICET")),
            listOf(ReadingInput(part = MassPart.GOSPEL, text = "New gospel", reference = "Matthew 5:1-12", translation = "ESV-CE")),
        )

        summary shouldBe LiturgicalContentSummary(dayReference, 0, 1, 0, 1)
        existingProper.text shouldBe "New collect"
        existingProper.translation shouldBe "ICET"
        existingReading.text shouldBe "New gospel"
        existingReading.reference shouldBe "Matthew 5:1-12"
        existingReading.translation shouldBe "ESV-CE"
        verify(exactly = 0) { properRepository.save(any<Proper>()) }
        verify(exactly = 0) { readingRepository.save(any<Reading>()) }
    }

    @Test
    fun `keeps the last entry when a type or part occurs twice`() {
        every { properRepository.findByDayReferenceAndType(any(), any()) } returns Optional.empty()

        service.store(
            null,
            dayReference,
            listOf(
                ProperInput(type = ProperType.COLLECT, text = "First"),
                ProperInput(type = ProperType.COLLECT, text = "Second"),
            ),
            emptyList(),
        )

        val proper = slot<Proper>()
        verify(exactly = 1) { properRepository.save(capture(proper)) }
        proper.captured.text shouldBe "Second"
    }

    @Test
    fun `rejects a date and a day reference at the same time`() {
        val exception = shouldThrow<IllegalArgumentException> {
            service.store(date, dayReference, propers(ProperType.COLLECT), null)
        }
        exception.message shouldBe "Provide either a date or a day reference, not both."
    }

    @Test
    fun `rejects a request without a day`() {
        val exception = shouldThrow<IllegalArgumentException> {
            service.store(null, null, propers(ProperType.COLLECT), null)
        }
        exception.message shouldBe "Provide the date (YYYY-MM-DD) of the liturgical day, or its day reference."
    }

    @Test
    fun `rejects a request without content`() {
        val exception = shouldThrow<IllegalArgumentException> {
            service.store(date, null, emptyList(), emptyList())
        }
        exception.message shouldBe "Provide at least one proper or one reading to store."
    }

    @Test
    fun `rejects an invalid day reference`() {
        val exception = shouldThrow<IllegalArgumentException> {
            service.store(null, "mars:day:all-saints", propers(ProperType.COLLECT), null)
        }
        exception.message!!.contains("Invalid day reference 'mars:day:all-saints'") shouldBe true
    }

    @Test
    fun `rejects a reading with a part that is not a reading part`() {
        every { readingRepository.findByDayReferenceAndPart(any(), any()) } returns Optional.empty()

        val exception = shouldThrow<IllegalArgumentException> {
            service.store(date, null, null, readings(MassPart.COLLECT))
        }
        exception.message shouldBe "A reading's part must be a reading part, but was COLLECT"
    }

    @Test
    fun `rejects a text that exceeds the column length`() {
        every { properRepository.findByDayReferenceAndType(any(), any()) } returns Optional.empty()

        val exception = shouldThrow<IllegalArgumentException> {
            service.store(date, null, listOf(ProperInput(ProperType.COLLECT, "x".repeat(32001))), null)
        }
        exception.message shouldBe "A text exceeds the maximum length of 32000 characters."
    }
}
