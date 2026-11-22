package nl.stevenbontenbal.chorister.domain.rites

import org.springframework.data.repository.CrudRepository
import java.util.Optional

interface IProperRepository : CrudRepository<Proper, Long> {
    fun findByDayReference(dayReference: String): Iterable<Proper>

    fun findByDayReferenceAndType(dayReference: String, type: ProperType): Optional<Proper>
}
