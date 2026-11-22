package nl.stevenbontenbal.chorister.api.mcp

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import nl.stevenbontenbal.chorister.application.liturgy.LiturgicalContentService
import nl.stevenbontenbal.chorister.application.liturgy.LiturgicalContentSummary
import nl.stevenbontenbal.chorister.application.liturgy.ProperInput
import nl.stevenbontenbal.chorister.application.liturgy.ReadingInput
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.rites.ProperType
import org.junit.jupiter.api.Test
import java.time.LocalDate

class ChoristerMcpToolsTests {
    private val liturgicalContentService: LiturgicalContentService = mockk()
    private val tools = ChoristerMcpTools(liturgicalContentService)

    private val propers = listOf(ProperInput(type = ProperType.COLLECT, text = "Collect"))
    private val readings = listOf(ReadingInput(part = MassPart.GOSPEL, text = "Gospel text", reference = "Matthew 5:1-12"))

    @Test
    fun `stores propers and readings for a date`() {
        val summary = LiturgicalContentSummary("england-wales:day:all-saints", 1, 0, 1, 0)
        every { liturgicalContentService.store(LocalDate.of(2026, 11, 1), null, propers, readings) } returns summary

        val result = tools.storeLiturgicalContent("2026-11-01", null, propers, readings)

        result shouldBe summary
    }

    @Test
    fun `passes a day reference through`() {
        val summary = LiturgicalContentSummary("england-wales:day:all-saints", 1, 0, 0, 0)
        every { liturgicalContentService.store(null, "england-wales:day:all-saints", propers, null) } returns summary

        tools.storeLiturgicalContent(null, "england-wales:day:all-saints", propers, null)

        verify { liturgicalContentService.store(null, "england-wales:day:all-saints", propers, null) }
    }

    @Test
    fun `rejects an invalid date`() {
        val exception = shouldThrow<IllegalArgumentException> {
            tools.storeLiturgicalContent("01-11-2026", null, emptyList(), null)
        }
        exception.message shouldBe "Invalid date '01-11-2026': use the YYYY-MM-DD format."
    }
}

