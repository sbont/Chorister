package nl.stevenbontenbal.chorister.api.events

import nl.stevenbontenbal.chorister.api.events.models.CreateEventRequest
import nl.stevenbontenbal.chorister.application.events.EventCreationService
import nl.stevenbontenbal.chorister.domain.events.Event
import org.springframework.data.rest.webmvc.BasePathAwareController
import org.springframework.data.rest.webmvc.PersistentEntityResource
import org.springframework.data.rest.webmvc.PersistentEntityResourceAssembler
import org.springframework.hateoas.server.ExposesResourceFor
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.context.request.RequestAttributes
import org.springframework.web.context.request.RequestContextHolder

/**
 * Takes over POST /events from Spring Data REST to support populating the
 * event with an entry per mass part of the day's liturgy. The response is
 * identical to the Spring Data REST one.
 */
@BasePathAwareController
@ExposesResourceFor(Event::class)
class EventCreationController(
    private val eventCreationService: EventCreationService
) {
    @PreAuthorize("hasRole('EDITOR')")
    @PostMapping("/events")
    suspend fun createEvent(
        @RequestBody request: CreateEventRequest,
        assembler: PersistentEntityResourceAssembler,
    ): ResponseEntity<PersistentEntityResource> {
        val requestAttributes = RequestContextHolder.getRequestAttributes()
        val creation = eventCreationService.create(request.name, request.date, request.withLiturgy ?: true)
        val resource = withRequestContext(requestAttributes) { assembler.toFullResource(creation.event) }
        val response = ResponseEntity.created(resource.getRequiredLink("self").toUri())
        creation.skippedLiturgy?.let {
            response.header(LITURGY_ENTRIES_HEADER, "skipped: ${it.wireName}")
        }
        return response.body(resource)
    }

    /**
     * The controller method suspends on liturgy composition and may resume on
     * another thread, but assembling the response needs the request bound to
     * the current thread to build links.
     */
    private fun <T> withRequestContext(attributes: RequestAttributes?, block: () -> T): T {
        if (attributes == null) return block()
        val previous = RequestContextHolder.getRequestAttributes()
        RequestContextHolder.setRequestAttributes(attributes)
        return try {
            block()
        } finally {
            RequestContextHolder.setRequestAttributes(previous)
        }
    }

    companion object {
        const val LITURGY_ENTRIES_HEADER = "X-Liturgy-Entries"
    }
}
