package nl.stevenbontenbal.chorister.api.liturgies

import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import nl.stevenbontenbal.chorister.application.liturgy.FixedResponse
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus

class OrdinaryTextControllerTests {
    private val controller = OrdinaryTextController()

    @Test
    fun `serves the ordinary texts in English by default`() {
        val response = controller.getOrdinaryTexts(null)

        response.statusCode shouldBe HttpStatus.OK
        val model = response.body!!
        model.language shouldBe "en"
        val gloria = model.ordinary.first { it.part == MassPart.GLORIA }
        gloria.text shouldStartWith "Glory to God in the highest"
        gloria.languageTag shouldBe "en"
        val greeting = model.responses.first { it.response == FixedResponse.GREETING }
        greeting.text shouldStartWith "The grace of our Lord Jesus Christ"
        greeting.languageTag shouldBe "en"
    }

    @Test
    fun `serves the Latin texts on request`() {
        val response = controller.getOrdinaryTexts("la")

        response.statusCode shouldBe HttpStatus.OK
        val model = response.body!!
        model.language shouldBe "la"
        model.ordinary.first { it.part == MassPart.SANCTUS }.text shouldStartWith "Sanctus, Sanctus, Sanctus"
        model.responses.first { it.response == FixedResponse.DISMISSAL }.text shouldStartWith "Ite, missa est"
    }

    @Test
    fun `exposes the penitential act and the fixed responses`() {
        val model = controller.getOrdinaryTexts("en").body!!

        model.ordinary.map { it.part } shouldContain MassPart.PENITENTIAL_ACT
        model.ordinary.map { it.part } shouldContain MassPart.CREED
        model.responses.map { it.response } shouldContain FixedResponse.SURSUM_CORDA
        model.responses.map { it.response } shouldContain FixedResponse.INVITATION_TO_COMMUNION
    }

    @Test
    fun `serves the textual variations of each part with their text`() {
        val model = controller.getOrdinaryTexts("en").body!!

        val memorial = model.ordinary.first { it.part == MassPart.MEMORIAL_ACCLAMATION }
        val memorialB = memorial.variations.first { it.code == "memorial-b" }
        memorialB.text shouldStartWith "When we eat this Bread"
        val penitentialAct = model.ordinary.first { it.part == MassPart.PENITENTIAL_ACT }
        penitentialAct.variations.map { it.code } shouldContain "form-ii"
        val creed = model.ordinary.first { it.part == MassPart.CREED }
        creed.variations.map { it.code } shouldContain "creed-apostles"
        val kyrie = model.ordinary.first { it.part == MassPart.KYRIE }
        kyrie.variations shouldBe emptyList()
    }
}
