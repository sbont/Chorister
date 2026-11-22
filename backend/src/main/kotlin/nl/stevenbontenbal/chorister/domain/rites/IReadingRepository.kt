package nl.stevenbontenbal.chorister.domain.rites

import org.springframework.data.repository.CrudRepository
import java.util.Optional

interface IReadingRepository : CrudRepository<Reading, Long> {
    fun findByDayReference(dayReference: String): Iterable<Reading>

    fun findByDayReferenceAndPart(dayReference: String, part: MassPart): Optional<Reading>
}
