package nl.stevenbontenbal.chorister.application.liturgy

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import org.junit.jupiter.api.Test

class VariationCatalogTests {
    @Test
    fun `resolves a textual variation in the requested language`() {
        val apostles = VariationCatalog.variationsOf(MassPart.CREED).first { it.code == "creed-apostles" }

        apostles.textFor("en") shouldStartWith "I believe in God, the Father almighty"
        apostles.textFor("fr") shouldStartWith "Credo in Deum Patrem omnipotentem"
    }

    @Test
    fun `serves a variation that renders with the part's default text`() {
        val forms = VariationCatalog.variationsOf(MassPart.PENITENTIAL_ACT)

        forms.first { it.code == "form-i" }.textFor("en") shouldBe null
        forms.first { it.code == "form-ii" }.textFor("en") shouldStartWith "Lord, have mercy"
        forms.first { it.code == "form-iii" }.textFor("en") shouldBe null
    }

    @Test
    fun `exposes the variations of a part without any as empty`() {
        VariationCatalog.variationsOf(MassPart.KYRIE) shouldBe emptyList()
        VariationCatalog.variationsOf(MassPart.ENTRANCE) shouldBe emptyList()
    }
}
