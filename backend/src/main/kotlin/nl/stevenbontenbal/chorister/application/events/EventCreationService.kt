package nl.stevenbontenbal.chorister.application.events

import arrow.core.Either
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.stevenbontenbal.chorister.application.liturgy.LiturgyComposer
import nl.stevenbontenbal.chorister.application.users.ChoirContext
import nl.stevenbontenbal.chorister.domain.events.Event
import nl.stevenbontenbal.chorister.domain.events.EventEntry
import nl.stevenbontenbal.chorister.domain.rites.LiturgyItem
import nl.stevenbontenbal.chorister.domain.users.UserService
import nl.stevenbontenbal.chorister.shared.Failure
import org.slf4j.LoggerFactory
import org.springframework.security.core.context.SecurityContext
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import java.time.LocalDate

enum class LiturgySkipReason(val wireName: String) {
    DATE_NOT_SET("date-not-set"),
    DATE_OUT_OF_RANGE("date-out-of-range"),
    COMPOSITION_FAILED("composition-failed"),
}

data class EventCreation(val event: Event, val skippedLiturgy: LiturgySkipReason?)

/**
 * Creates an event and, when requested, an entry for each mass part of the
 * day's liturgy. Composing the liturgy may call an external readings
 * provider, so composition happens outside the persistence transaction and
 * failure is not fatal: the event is then created without entries.
 */
@Service
class EventCreationService(
    private val userService: UserService,
    private val liturgyComposer: LiturgyComposer,
    private val eventService: EventService,
) {
    private val logger = LoggerFactory.getLogger(EventCreationService::class.java)

    suspend fun create(name: String, date: LocalDate?, withLiturgy: Boolean = true): EventCreation {
        val choirId = ChoirContext.getCurrentChoirId()
        val securityContext = SecurityContextHolder.getContext()
        val event = Event(name = name, date = date, choir = null)
        event.linkChoir(userService)

        if (!withLiturgy) {
            return persist(event, emptyList(), null, choirId, securityContext)
        }
        if (date == null) {
            return persist(event, emptyList(), LiturgySkipReason.DATE_NOT_SET, choirId, securityContext)
        }

        val (items, skipReason) = composeLiturgy(date)
        return persist(event, entriesFor(event, items), skipReason, choirId, securityContext)
    }

    private suspend fun composeLiturgy(date: LocalDate): Pair<List<LiturgyItem>, LiturgySkipReason?> =
        try {
            when (val result = liturgyComposer.getLiturgy(date, LANGUAGE_TAG)) {
                is Either.Left -> {
                    logger.warn("Skipping liturgy entries for event on {}: {}", date, result.value)
                    emptyList<LiturgyItem>() to reasonFor(result.value)
                }
                is Either.Right -> result.value.items to null
            }
        } catch (t: Throwable) {
            logger.warn("Skipping liturgy entries for event on {}: {}", date, t.message)
            emptyList<LiturgyItem>() to LiturgySkipReason.COMPOSITION_FAILED
        }

    private fun reasonFor(failure: Failure): LiturgySkipReason =
        if (failure is Failure.DateNotInNearFuture) LiturgySkipReason.DATE_OUT_OF_RANGE
        else LiturgySkipReason.COMPOSITION_FAILED

    private fun entriesFor(event: Event, items: List<LiturgyItem>): List<EventEntry> =
        items.mapIndexed { index, item ->
            EventEntry(
                event = event,
                song = null,
                label = item.part.label(LANGUAGE_TAG),
                sequence = index,
                part = item.part,
            )
        }

    /**
     * The coroutine may resume on an event-loop thread after composing the
     * liturgy, so the blocking persistence call is moved off it. The choir
     * context drives row-level security on the connection and the security
     * context drives method security on the repositories, so both travel
     * along to the persistence thread.
     */
    private suspend fun persist(
        event: Event,
        entries: List<EventEntry>,
        skipReason: LiturgySkipReason?,
        choirId: Long?,
        securityContext: SecurityContext,
    ): EventCreation =
        withContext(Dispatchers.IO) {
            choirId?.let { ChoirContext.setCurrentChoirId(it) }
            SecurityContextHolder.setContext(securityContext)
            try {
                EventCreation(eventService.createEvent(event, entries), skipReason)
            } finally {
                ChoirContext.clear()
                SecurityContextHolder.clearContext()
            }
        }

    companion object {
        const val LANGUAGE_TAG = "en"
    }
}
