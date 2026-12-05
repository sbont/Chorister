package nl.stevenbontenbal.chorister.application.readings

import arrow.core.Either
import nl.stevenbontenbal.chorister.application.readings.universalis.UniversalisReadingsProvider
import nl.stevenbontenbal.chorister.domain.rites.IReadingRepository
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalCalendar
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalDay
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.rites.Reading as StoredReading
import nl.stevenbontenbal.chorister.shared.Failure
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Resolves the readings of a date from the persisted readings of its
 * liturgical day, and falls back to [UniversalisReadingsProvider] when the
 * day's readings are not (fully) persisted. A day counts as persisted when
 * at least the first reading, the psalm and the gospel are stored.
 */
@Component
@Primary
class PersistedReadingsProvider(
    private val calendar: LiturgicalCalendar,
    private val readingRepository: IReadingRepository,
    private val universalisReadingsProvider: UniversalisReadingsProvider,
) : IReadingsProvider {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val logger = LoggerFactory.getLogger(PersistedReadingsProvider::class.java)

    override suspend fun getReadings(date: LocalDate): Either<Failure, Readings> {
        val day = calendar.day(date)
        val stored = try {
            readingRepository.findByDayReference(day.reference.value)
        } catch (t: Throwable) {
            logger.warn("Failed to load persisted readings for ${day.reference}: $t")
            null
        } ?: return universalisReadingsProvider.getReadings(date)

        val readingsByPart = stored
            .filter { !it.text.isNullOrEmpty() }
            .groupBy { it.part }
            .mapValues { (_, readings) -> readings.last() }
        if (!REQUIRED_PARTS.all(readingsByPart::containsKey)) {
            return universalisReadingsProvider.getReadings(date)
        }
        return Either.Right(map(date, day, readingsByPart))
    }

    private fun map(date: LocalDate, day: LiturgicalDay, readingsByPart: Map<MassPart, StoredReading>): Readings {
        fun reading(part: MassPart): Reading? = readingsByPart[part]?.let {
            Reading(source = it.reference, text = it.text!!)
        }
        return Readings(
            date = date.format(dateFormatter),
            day = day.info.name ?: "",
            reading1 = reading(MassPart.READING_1)!!,
            psalm = reading(MassPart.PSALM_1)!!,
            reading2 = reading(MassPart.READING_2),
            psalm2 = reading(MassPart.PSALM_2),
            reading3 = reading(MassPart.READING_3),
            psalm3 = reading(MassPart.PSALM_3),
            reading4 = reading(MassPart.READING_4),
            psalm4 = reading(MassPart.PSALM_4),
            reading5 = reading(MassPart.READING_5),
            psalm5 = reading(MassPart.PSALM_5),
            reading6 = reading(MassPart.READING_6),
            psalm6 = reading(MassPart.PSALM_6),
            reading7 = reading(MassPart.READING_7),
            psalm7 = reading(MassPart.PSALM_7),
            reading8 = reading(MassPart.READING_8),
            psalm8 = reading(MassPart.PSALM_8),
            gospelAcclamation = reading(MassPart.GOSPEL_ACCLAMATION),
            gospelReading = reading(MassPart.GOSPEL)!!,
            copyright = Copyright(""),
        )
    }

    companion object {
        private val REQUIRED_PARTS = setOf(MassPart.READING_1, MassPart.PSALM_1, MassPart.GOSPEL)
    }
}
