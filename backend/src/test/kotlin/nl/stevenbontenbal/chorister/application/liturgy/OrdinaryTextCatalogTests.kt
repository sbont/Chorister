package nl.stevenbontenbal.chorister.application.liturgy

import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import org.junit.jupiter.api.Test

class OrdinaryTextCatalogTests {
    @Test
    fun `resolves the Latin text for an ordinary part`() {
        val gloria = OrdinaryTextCatalog.resolve(MassPart.GLORIA, "la")

        gloria?.text shouldStartWith "Gloria in excelsis Deo"
        gloria?.languageTag shouldBe "la"
    }

    @Test
    fun `falls back to Latin for an unknown language`() {
        val sanctus = OrdinaryTextCatalog.resolve(MassPart.SANCTUS, "xx-XX")

        sanctus?.text shouldStartWith "Sanctus, Sanctus, Sanctus"
        sanctus?.languageTag shouldBe "la"
    }

    @Test
    fun `resolves registered vernacular translations`() {
        OrdinaryTextCatalog.register(MassPart.KYRIE, "nl", "Heer, ontferm U over ons.\nChristus, ontferm U over ons.\nHeer, ontferm U over ons.")

        val exact = OrdinaryTextCatalog.resolve(MassPart.KYRIE, "nl")
        exact?.text shouldStartWith "Heer, ontferm"
        val regional = OrdinaryTextCatalog.resolve(MassPart.KYRIE, "nl-NL")
        regional?.text shouldStartWith "Heer, ontferm"
    }

    @Test
    fun `resolves the English text for an ordinary part`() {
        val kyrie = OrdinaryTextCatalog.resolve(MassPart.KYRIE, "en")

        kyrie?.text shouldStartWith "Lord, have mercy"
        kyrie?.languageTag shouldBe "en"
    }

    @Test
    fun `falls back to Latin for an unregistered ordinary language`() {
        val penitentialAct = OrdinaryTextCatalog.resolve(MassPart.PENITENTIAL_ACT, "fr")

        penitentialAct?.text shouldStartWith "Confiteor"
        penitentialAct?.languageTag shouldBe "la"
    }

    @Test
    fun `returns null for parts that are not ordinary texts`() {
        OrdinaryTextCatalog.resolve(MassPart.ENTRANCE, "en") shouldBe null
        OrdinaryTextCatalog.resolve(MassPart.COLLECT, "en") shouldBe null
    }

    @Test
    fun `resolves the fixed responses with language fallback`() {
        val greeting = OrdinaryTextCatalog.resolveResponse(FixedResponse.GREETING, "en")
        greeting?.text shouldStartWith "The grace of our Lord Jesus Christ"
        greeting?.languageTag shouldBe "en"

        val dismissal = OrdinaryTextCatalog.resolveResponse(FixedResponse.DISMISSAL, "xx-XX")
        dismissal?.text shouldStartWith "Ite, missa est"
        dismissal?.languageTag shouldBe "la"
    }

    @Test
    fun `resolves registered response translations`() {
        OrdinaryTextCatalog.registerResponse(FixedResponse.DISMISSAL, "nl", "Gaat, het is gezonden.\nDank zij God.")

        val dismissal = OrdinaryTextCatalog.resolveResponse(FixedResponse.DISMISSAL, "nl")

        dismissal?.text shouldStartWith "Gaat"
        dismissal?.languageTag shouldBe "nl"
    }
}
