package nl.stevenbontenbal.chorister.api.events.models

import java.time.LocalDate

data class CreateEventRequest(
    val name: String,
    val date: LocalDate? = null,
    val withLiturgy: Boolean? = null,
)
