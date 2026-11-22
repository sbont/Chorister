package nl.stevenbontenbal.chorister.application.liturgy

import nl.stevenbontenbal.chorister.domain.rites.ContentKind
import nl.stevenbontenbal.chorister.domain.rites.IProperRepository
import nl.stevenbontenbal.chorister.domain.rites.IReadingRepository
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalCalendar
import nl.stevenbontenbal.chorister.domain.rites.LiturgicalDayReference
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.rites.Proper
import nl.stevenbontenbal.chorister.domain.rites.ProperType
import nl.stevenbontenbal.chorister.domain.rites.Reading
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

data class ProperInput(
    val type: ProperType,
    val text: String,
    val translation: String? = null,
)

data class ReadingInput(
    val part: MassPart,
    val text: String,
    val reference: String? = null,
    val translation: String? = null,
)

data class LiturgicalContentSummary(
    val dayReference: String,
    val propersStored: Int,
    val propersUpdated: Int,
    val readingsStored: Int,
    val readingsUpdated: Int,
)

/**
 * Stores the propers and readings of a liturgical day, keyed by the canonical
 * [LiturgicalDayReference] of the day: propers by type and readings by Mass
 * part. Existing entries of the same day are updated, so re-importing a day
 * is idempotent.
 */
@Service
class LiturgicalContentService(
    private val calendar: LiturgicalCalendar,
    private val properRepository: IProperRepository,
    private val readingRepository: IReadingRepository,
) {
    @Transactional
    fun store(
        date: LocalDate?,
        dayReference: String?,
        propers: List<ProperInput>?,
        readings: List<ReadingInput>?,
    ): LiturgicalContentSummary {
        val reference = resolveDayReference(date, dayReference)
        val propersByType = propers.orEmpty().groupBy { it.type }.mapValues { (_, v) -> v.last() }
        val readingsByPart = readings.orEmpty().groupBy { it.part }.mapValues { (_, v) -> v.last() }
        require(propersByType.isNotEmpty() || readingsByPart.isNotEmpty()) {
            "Provide at least one proper or one reading to store."
        }
        (propersByType.values.map { it.text } + readingsByPart.values.map { it.text }).forEach { validateTextLength(it) }
        readingsByPart.keys.forEach { part ->
            require(part.contentKind == ContentKind.READING) {
                "A reading's part must be a reading part, but was $part"
            }
        }

        val properCounts = upsertPropers(reference, propersByType)
        val readingCounts = upsertReadings(reference, readingsByPart)

        return LiturgicalContentSummary(
            dayReference = reference,
            propersStored = properCounts.first,
            propersUpdated = properCounts.second,
            readingsStored = readingCounts.first,
            readingsUpdated = readingCounts.second,
        )
    }

    private fun resolveDayReference(date: LocalDate?, dayReference: String?): String {
        require(date == null || dayReference == null) {
            "Provide either a date or a day reference, not both."
        }
        dayReference?.let {
            requireNotNull(LiturgicalDayReference.parse(it)) {
                "Invalid day reference '$it': expected the form '{calendar key}:{day key}', " +
                    "e.g. 'england-wales:sunday:year-c:ordinary-time:23'."
            }
            return it
        }
        date ?: throw IllegalArgumentException(
            "Provide the date (YYYY-MM-DD) of the liturgical day, or its day reference."
        )
        return calendar.referenceFor(date).value
    }

    private fun validateTextLength(text: String) {
        require(text.length <= MAX_TEXT_LENGTH) {
            "A text exceeds the maximum length of $MAX_TEXT_LENGTH characters."
        }
    }

    private fun upsertPropers(dayReference: String, propers: Map<ProperType, ProperInput>): Pair<Int, Int> {
        var stored = 0
        var updated = 0
        for ((type, input) in propers) {
            val existing = properRepository.findByDayReferenceAndType(dayReference, type)
            if (existing.isPresent) {
                existing.get().translation = input.translation
                existing.get().text = input.text
                updated++
            } else {
                properRepository.save(
                    Proper(
                        dayReference = dayReference,
                        type = input.type,
                        translation = input.translation,
                        text = input.text,
                    )
                )
                stored++
            }
        }
        return stored to updated
    }

    private fun upsertReadings(dayReference: String, readings: Map<MassPart, ReadingInput>): Pair<Int, Int> {
        var stored = 0
        var updated = 0
        for ((part, input) in readings) {
            val existing = readingRepository.findByDayReferenceAndPart(dayReference, part)
            if (existing.isPresent) {
                existing.get().reference = input.reference
                existing.get().translation = input.translation
                existing.get().text = input.text
                updated++
            } else {
                readingRepository.save(
                    Reading(
                        dayReference = dayReference,
                        part = input.part,
                        reference = input.reference,
                        translation = input.translation,
                        text = input.text,
                    )
                )
                stored++
            }
        }
        return stored to updated
    }

    companion object {
        const val MAX_TEXT_LENGTH = 32000
    }
}
