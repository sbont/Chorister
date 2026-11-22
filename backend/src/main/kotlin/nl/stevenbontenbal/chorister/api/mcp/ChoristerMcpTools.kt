package nl.stevenbontenbal.chorister.api.mcp

import nl.stevenbontenbal.chorister.application.liturgy.LiturgicalContentService
import nl.stevenbontenbal.chorister.application.liturgy.LiturgicalContentSummary
import nl.stevenbontenbal.chorister.application.liturgy.ProperInput
import nl.stevenbontenbal.chorister.application.liturgy.ReadingInput
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.annotation.ToolParam
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * The tools exposed over MCP. [LiturgicalContentService] does the actual
 * persistence; this class only shapes the tool contract.
 */
@Service
class ChoristerMcpTools(
    private val liturgicalContentService: LiturgicalContentService,
) {
    @Tool(
        name = "store_liturgical_content",
        description = "Stores the proper texts and the readings of a Mass for one liturgical day. " +
            "Propers are stored per type (entrance antiphon, collect, prayer over the offerings, " +
            "communion antiphon, prayer after communion) and readings per Mass part " +
            "(first/eighth reading, responsorial psalm, gospel acclamation, gospel), " +
            "keyed by the canonical day reference of the liturgical day. " +
            "Storing a day again overwrites its existing texts, so imports can be repeated safely.",
    )
    fun storeLiturgicalContent(
        @ToolParam(
            description = "The date of the liturgical day in YYYY-MM-DD format. " +
                "Preferred over the day reference: the canonical day reference is derived from it.",
            required = false,
        )
        date: String?,
        @ToolParam(
            description = "The canonical day reference of the liturgical day, " +
                "'{calendar key}:{day key}', e.g. 'england-wales:sunday:year-c:ordinary-time:23'. " +
                "Only use this when the date is unknown.",
            required = false,
        )
        dayReference: String?,
        @ToolParam(description = "The proper texts of the day, in markdown.", required = false)
        propers: List<ProperInput>?,
        @ToolParam(description = "The readings of the day, in markdown.", required = false)
        readings: List<ReadingInput>?,
    ): LiturgicalContentSummary {
        val parsedDate = date?.let {
            try {
                LocalDate.parse(it)
            } catch (_: DateTimeParseException) {
                throw IllegalArgumentException("Invalid date '$it': use the YYYY-MM-DD format.")
            }
        }
        return liturgicalContentService.store(parsedDate, dayReference, propers, readings)
    }
}
