package nl.stevenbontenbal.chorister.application.readings

import arrow.core.Either
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import nl.stevenbontenbal.chorister.application.readings.universalis.UniversalisReadingsProvider
import nl.stevenbontenbal.chorister.domain.rites.IReadingRepository
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalCalendar
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.rites.Reading
import nl.stevenbontenbal.chorister.shared.Failure
import org.junit.jupiter.api.Test
import java.time.LocalDate

class PersistedReadingsProviderTests {
    private val readingRepository: IReadingRepository = mockk()
    private val universalisReadingsProvider: UniversalisReadingsProvider = mockk()
    private val provider = PersistedReadingsProvider(
        LiturgicalCalendar(),
        readingRepository,
        universalisReadingsProvider,
    )

    private val date = LocalDate.of(2026, 11, 1)
    private val dayReference = "england-wales:day:all-saints"

    private fun stored(part: MassPart, text: String = "Text of ${part.name.lowercase()}.", reference: String = "Reference") =
        Reading(dayReference = dayReference, part = part, reference = reference, text = text)

    @Test
    fun `resolves readings from persisted readings of the day`() = runTest {
        every { readingRepository.findByDayReference(dayReference) } returns listOf(
            stored(MassPart.READING_1, reference = "Revelation 7:2-4"),
            stored(MassPart.PSALM_1),
            stored(MassPart.READING_2),
            stored(MassPart.GOSPEL_ACCLAMATION),
            stored(MassPart.GOSPEL, reference = "Matthew 5:1-12"),
        )

        val readings = (provider.getReadings(date) as Either.Right).value

        readings.date shouldBe "20261101"
        readings.day shouldBe "All Saints"
        readings.reading1.source shouldBe "Revelation 7:2-4"
        readings.reading1.text shouldBe "Text of reading_1."
        readings.psalm.text shouldBe "Text of psalm_1."
        readings.reading2?.text shouldBe "Text of reading_2."
        readings.gospelAcclamation?.text shouldBe "Text of gospel_acclamation."
        readings.gospelReading.source shouldBe "Matthew 5:1-12"
        readings.reading3 shouldBe null
        readings.psalm8 shouldBe null
        verify { readingRepository.findByDayReference(dayReference) }
    }

    @Test
    fun `uses the last stored reading per part`() = runTest {
        every { readingRepository.findByDayReference(dayReference) } returns listOf(
            stored(MassPart.READING_1, text = "Outdated"),
            stored(MassPart.READING_1, text = "Current"),
            stored(MassPart.PSALM_1),
            stored(MassPart.GOSPEL),
        )

        val readings = (provider.getReadings(date) as Either.Right).value

        readings.reading1.text shouldBe "Current"
    }

    @Test
    fun `falls back to universalis when nothing is persisted`() = runTest {
        every { readingRepository.findByDayReference(dayReference) } returns emptyList()
        val universalis = Readings(
            date = "20261101",
            day = "All Saints",
            reading1 = Reading(source = "Revelation 7:2-4", text = "Universalis"),
            psalm = Reading(source = "Psalm 23", text = "Universalis"),
            reading2 = null, psalm2 = null, reading3 = null, psalm3 = null,
            reading4 = null, psalm4 = null, reading5 = null, psalm5 = null,
            reading6 = null, psalm6 = null, reading7 = null, psalm7 = null,
            reading8 = null, psalm8 = null,
            gospelAcclamation = null,
            gospelReading = Reading(source = "Matthew 5:1-12", text = "Universalis"),
            copyright = Copyright("Universalis copyright"),
        )
        coEvery { universalisReadingsProvider.getReadings(date) } returns Either.Right(universalis)

        val readings = provider.getReadings(date)

        (readings as Either.Right).value shouldBe universalis
    }

    @Test
    fun `falls back to universalis when only partially persisted`() = runTest {
        every { readingRepository.findByDayReference(dayReference) } returns listOf(
            stored(MassPart.READING_1),
            stored(MassPart.PSALM_1),
        )
        val universalis = mockk<Readings>()
        coEvery { universalisReadingsProvider.getReadings(date) } returns Either.Right(universalis)

        val readings = provider.getReadings(date)

        (readings as Either.Right).value shouldBe universalis
    }

    @Test
    fun `falls back to universalis when a stored reading has no text`() = runTest {
        every { readingRepository.findByDayReference(dayReference) } returns listOf(
            stored(MassPart.READING_1),
            stored(MassPart.PSALM_1),
            stored(MassPart.GOSPEL, text = ""),
        )
        val universalis = mockk<Readings>()
        coEvery { universalisReadingsProvider.getReadings(date) } returns Either.Right(universalis)

        val readings = provider.getReadings(date)

        (readings as Either.Right).value shouldBe universalis
    }

    @Test
    fun `falls back to universalis when the repository fails`() = runTest {
        every { readingRepository.findByDayReference(dayReference) } throws IllegalStateException("database down")
        val failure = Failure.Unexpected("Universalis failed too")
        coEvery { universalisReadingsProvider.getReadings(date) } returns Either.Left(failure)

        val readings = provider.getReadings(date)

        (readings as Either.Left).value shouldBe failure
    }
}
