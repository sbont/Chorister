package nl.stevenbontenbal.chorister.api.liturgies

import nl.stevenbontenbal.chorister.domain.rites.IReadingRepository
import nl.stevenbontenbal.chorister.domain.rites.Reading
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import org.springframework.data.rest.core.annotation.RestResource

@RepositoryRestResource(path = "massReadings")
interface ReadingRepository : IReadingRepository {
    @RestResource(exported = false)
    override fun <T : Reading> save(entity: T): T

    @RestResource(exported = false)
    override fun <T : Reading> saveAll(entities: MutableIterable<T>): MutableIterable<T>

    @RestResource(exported = false)
    override fun delete(entity: Reading)

    @RestResource(exported = false)
    override fun deleteById(id: Long)

    @RestResource(exported = false)
    override fun deleteAll(entities: MutableIterable<Reading>)

    @RestResource(exported = false)
    override fun deleteAll()
}
