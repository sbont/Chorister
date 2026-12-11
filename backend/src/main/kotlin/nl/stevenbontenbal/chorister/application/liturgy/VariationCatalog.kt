package nl.stevenbontenbal.chorister.application.liturgy

import nl.stevenbontenbal.chorister.domain.rites.MassPart

/**
 * A choosable textual variant of a mass part, e.g. the form of the penitential
 * act or the memorial acclamation. A variation without texts renders with the
 * part's default ordinary text (e.g. form I of the penitential act, the
 * Confiteor). The musical setting is not a variation: it is determined by
 * the song linked to the event entry.
 */
data class MassPartVariation(
    val code: String,
    val label: String,
    val texts: Map<String, String> = emptyMap(),
) {
    fun textFor(languageTag: String): String? {
        if (texts.isEmpty()) return null
        val language = languageTag.lowercase()
        val primary = language.substringBefore('-')
        return texts[language]
            ?: if (primary != language) texts[primary] else null
            ?: texts[LATIN]
    }
}

private const val LATIN = "la"

/**
 * Catalog of the choosable textual variations of the mass parts. Texts follow
 * the same language resolution as [OrdinaryTextCatalog].
 */
object VariationCatalog {
    private val variations: MutableMap<MassPart, MutableList<MassPartVariation>> = mutableMapOf(
        MassPart.PENITENTIAL_ACT to mutableListOf(
            MassPartVariation(code = "form-i", label = "Form I - Confiteor"),
            MassPartVariation(
                code = "form-ii",
                label = "Form II - Kyrie invocations",
                texts = mapOf(
                    "la" to "Kyrie eleison.\nChriste eleison.\nKyrie eleison.",
                    "en" to "Lord, have mercy.\nChrist, have mercy.\nLord, have mercy.",
                ),
            ),
            MassPartVariation(code = "form-iii", label = "Form III - Kyrie with invocations"),
        ),
        MassPart.CREED to mutableListOf(
            MassPartVariation(code = "creed-nicene", label = "Nicene Creed"),
            MassPartVariation(
                code = "creed-apostles",
                label = "Apostles' Creed",
                texts = mapOf(
                    "la" to (
                        "Credo in Deum Patrem omnipotentem, creatorem caeli et terrae,\n" +
                        "et in Iesum Christum, Filium eius unicum, Dominum nostrum,\n" +
                        "qui conceptus est de Spiritu Sancto, natus ex Maria Virgine,\n" +
                        "passus sub Pontio Pilato, crucifixus, mortuus et sepultus,\n" +
                        "descendit ad inferos, tertia die resurrexit a mortuis,\n" +
                        "ascendit ad caelos, sedet ad dexteram Dei Patris omnipotentis,\n" +
                        "inde venturus est iudicare vivos et mortuos.\n" +
                        "Credo in Spiritum Sanctum, sanctam Ecclesiam catholicam,\n" +
                        "sanctorum communionem, remissionem peccatorum,\n" +
                        "carnis resurrectionem vitam aeternam. Amen."
                    ),
                    "en" to (
                        "I believe in God, the Father almighty, Creator of heaven and earth,\n" +
                        "and in Jesus Christ, his only Son, our Lord,\n" +
                        "who was conceived by the Holy Spirit, born of the Virgin Mary,\n" +
                        "suffered under Pontius Pilate, was crucified, died and was buried;\n" +
                        "he descended into hell; on the third day he rose again from the dead;\n" +
                        "he ascended into heaven, and is seated at the right hand of God the Father almighty;\n" +
                        "from there he will come to judge the living and the dead.\n" +
                        "I believe in the Holy Spirit, the holy catholic Church,\n" +
                        "the communion of saints, the forgiveness of sins,\n" +
                        "the resurrection of the body, and life everlasting. Amen."
                    ),
                ),
            ),
        ),
        MassPart.MEMORIAL_ACCLAMATION to mutableListOf(
            MassPartVariation(code = "memorial-a", label = "We proclaim your Death, O Lord"),
            MassPartVariation(
                code = "memorial-b",
                label = "When we eat this Bread and drink this Cup",
                texts = mapOf(
                    "la" to (
                        "Quotiescumque manducamus hunc panem et bibimus calicem,\n" +
                        "mortem tuam Domine annuntiamus, donec venias."
                    ),
                    "en" to (
                        "When we eat this Bread and drink this Cup,\n" +
                        "we proclaim your Death, O Lord, until you come again."
                    ),
                ),
            ),
            MassPartVariation(
                code = "memorial-c",
                label = "Save us, Saviour of the world",
                texts = mapOf(
                    "la" to (
                        "Salvator mundi, salva nos, qui per crucem et resurrectionem tuam liberasti nos."
                    ),
                    "en" to (
                        "Save us, Saviour of the world,\n" +
                        "for by your Cross and Resurrection you have set us free."
                    ),
                ),
            ),
        ),
    )

    fun variationsOf(part: MassPart): List<MassPartVariation> =
        variations[part] ?: emptyList()

    fun registerVariation(part: MassPart, variation: MassPartVariation) {
        variations.getOrPut(part) { mutableListOf() }.add(variation)
    }
}
