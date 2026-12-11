package nl.stevenbontenbal.chorister.api.events

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import nl.stevenbontenbal.chorister.application.events.create
import nl.stevenbontenbal.chorister.application.songs.create
import nl.stevenbontenbal.chorister.application.users.create
import nl.stevenbontenbal.chorister.domain.events.Event
import nl.stevenbontenbal.chorister.domain.events.EventEntry
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.songs.Song
import nl.stevenbontenbal.chorister.domain.users.Choir
import nl.stevenbontenbal.chorister.persist
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager

@DataJpaTest
class EventEntryRepositoryTests @Autowired constructor(
    val entityManager: TestEntityManager,
    val eventEntryRepository: EventEntryRepository,
) {
    @Test
    fun `When findByEventId then return all event's entries`() {
        // Arrange
        val choir = Choir.create().persist(entityManager)
        val event = Event.create(choir, entityManager)
        val song1 = Song.create(choir).persist(entityManager)
        val song2 = Song.create(choir).persist(entityManager)
        Song.create(choir).persist(entityManager)
        EventEntry.create(event, song1).persist(entityManager)
        EventEntry.create(event, song2).persist(entityManager)
        // Act
        val events = eventEntryRepository.findByEventId(eventId = event.id!!)
        // Assert
        events shouldHaveSize 2
    }

    @Test
    fun `When persisting an entry then keep its variation`() {
        val choir = Choir.create().persist(entityManager)
        val event = Event.create(choir, entityManager)
        val entry = EventEntry(event = event, song = null, part = MassPart.PENITENTIAL_ACT, variation = "form-ii")
            .persist(entityManager)

        entityManager.refresh(entry)

        entry.variation shouldBe "form-ii"
    }
}