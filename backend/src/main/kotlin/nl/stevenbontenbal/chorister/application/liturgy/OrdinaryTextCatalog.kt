package nl.stevenbontenbal.chorister.application.liturgy

import nl.stevenbontenbal.chorister.domain.rites.MassPart

data class OrdinaryText(
    val text: String,
    val languageTag: String,
)

/**
 * Fixed responses of the Mass that are not tied to a mass part: dialogues,
 * acclamations and priest's greeting and dismissal. These belong to the
 * missalette scaffolding rather than to any one [MassPart].
 */
enum class FixedResponse {
    SIGN_OF_CROSS,
    GREETING,
    PENITENTIAL_ACT_ABSOLUTION,
    WORD_RESPONSE,
    GOSPEL_RESPONSE,
    PRAYER_OVER_OFFERINGS_DIALOGUE,
    SURSUM_CORDA,
    DOXOLOGY,
    SIGN_OF_PEACE,
    EMBOLISM_RESPONSE,
    INVITATION_TO_COMMUNION,
    COMMUNION_RESPONSE,
    DISMISSAL,
}

/**
 * Catalog of the fixed texts of the Mass, keyed by part and by
 * [FixedResponse], each with a language tag. Only Latin texts are in the
 * public domain; the shipped English texts are the ICEL translation of the
 * Roman Missal and additional translations can be registered via [register]
 * and [registerResponse].
 */
object OrdinaryTextCatalog {
    private const val LATIN = "la"

    private val texts: MutableMap<MassPart, MutableMap<String, String>> = mutableMapOf(
        MassPart.PENITENTIAL_ACT to mutableMapOf(
            LATIN to (
                "Confiteor Deo omnipotenti et vobis, fratres:\n" +
                "quia peccavi nimis cogitatione, verbo, opere et omissione:\n" +
                "mea culpa, mea culpa, mea maxima culpa.\n" +
                "Ideo precor beatam Mariam semper Virginem,\n" +
                "omnes Angelos et Sanctos,\n" +
                "et vos, fratres, orare pro me ad Dominum Deum nostrum."
            ),
            "en" to (
                "I confess to almighty God and to you, my brothers and sisters,\n" +
                "that I have greatly sinned, in my thoughts and in my words,\n" +
                "in what I have done and in what I have failed to do,\n" +
                "through my fault, through my fault, through my most grievous fault;\n" +
                "therefore I ask blessed Mary ever-Virgin,\n" +
                "all the Angels and Saints,\n" +
                "and you, my brothers and sisters, to pray for me to the Lord our God."
            ),
        ),
        MassPart.KYRIE to mutableMapOf(
            LATIN to "Kyrie eleison.\nChriste eleison.\nKyrie eleison.",
            "en" to "Lord, have mercy.\nChrist, have mercy.\nLord, have mercy.",
        ),
        MassPart.GLORIA to mutableMapOf(
            LATIN to (
                "Gloria in excelsis Deo\n" +
                "et in terra pax hominibus bonae voluntatis.\n" +
                "Laudamus te,\n" +
                "benedicimus te,\n" +
                "adoramus te,\n" +
                "glorificamus te,\n" +
                "gratias agimus tibi propter magnam gloriam tuam,\n" +
                "Domine Deus, Rex caelestis,\n" +
                "Deus Pater omnipotens.\n" +
                "Domine Fili unigenite, Iesu Christe,\n" +
                "Domine Deus, Agnus Dei, Filius Patris,\n" +
                "qui tollis peccata mundi, miserere nobis;\n" +
                "qui tollis peccata mundi, suscipe deprecationem nostram.\n" +
                "Qui sedes ad dexteram Patris, miserere nobis.\n" +
                "Quoniam tu solus Sanctus,\n" +
                "tu solus Dominus,\n" +
                "tu solus Altissimus,\n" +
                "Iesu Christe,\n" +
                "cum Sancto Spiritu\n" +
                "in gloria Dei Patris.\n" +
                "Amen."
            ),
            "en" to (
                "Glory to God in the highest,\n" +
                "and on earth peace to people of good will.\n" +
                "We praise you,\n" +
                "we bless you,\n" +
                "we adore you,\n" +
                "we glorify you,\n" +
                "we give you thanks for your great glory,\n" +
                "Lord God, heavenly King,\n" +
                "O God, almighty Father.\n" +
                "Lord Jesus Christ, Only Begotten Son,\n" +
                "Lord God, Lamb of God, Son of the Father,\n" +
                "you take away the sins of the world, have mercy on us;\n" +
                "you take away the sins of the world, receive our prayer;\n" +
                "you are seated at the right hand of the Father, have mercy on us.\n" +
                "For you alone are the Holy One,\n" +
                "you alone are the Lord,\n" +
                "you alone are the Most High,\n" +
                "Jesus Christ,\n" +
                "with the Holy Spirit,\n" +
                "in the glory of God the Father.\n" +
                "Amen."
            ),
        ),
        MassPart.CREED to mutableMapOf(
            LATIN to (
                "Credo in unum Deum,\n" +
                "Patrem omnipotentem,\n" +
                "factorem caeli et terrae,\n" +
                "visibilium omnium et invisibilium.\n" +
                "Et in unum Dominum Iesum Christum,\n" +
                "Filium Dei unigenitum,\n" +
                "et ex Patre natum ante omnia saecula.\n" +
                "Deum de Deo, Lumen de Lumine, Deum verum de Deo vero,\n" +
                "genitum non factum, consubstantialem Patri;\n" +
                "per quem omnia facta sunt.\n" +
                "Qui propter nos homines et propter nostram salutem descendit de caelis.\n" +
                "Et incarnatus est de Spiritu Sancto ex Maria Virgine, et homo factus est.\n" +
                "Crucifixus etiam pro nobis sub Pontio Pilato,\n" +
                "passus et sepultus est,\n" +
                "et resurrexit tertia die, secundum Scripturas,\n" +
                "et ascendit in caelum,\n" +
                "sedet ad dexteram Patris.\n" +
                "Et iterum venturus est cum gloria,\n" +
                "iudicare vivos et mortuos,\n" +
                "cuius regni non erit finis.\n" +
                "Et in Spiritum Sanctum, Dominum et vivificantem,\n" +
                "qui ex Patre Filioque procedit.\n" +
                "Qui cum Patre et Filio simul adoratur et conglorificatur,\n" +
                "qui locutus est per prophetas.\n" +
                "Et unam sanctam catholicam et apostolicam Ecclesiam.\n" +
                "Confiteor unum baptisma in remissionem peccatorum.\n" +
                "Et exspecto resurrectionem mortuorum,\n" +
                "et vitam venturi saeculi. Amen."
            ),
            "en" to (
                "I believe in one God,\n" +
                "the Father almighty,\n" +
                "maker of heaven and earth,\n" +
                "of all things visible and invisible.\n" +
                "I believe in one Lord Jesus Christ,\n" +
                "the Only Begotten Son of God,\n" +
                "born of the Father before all ages.\n" +
                "God from God, Light from Light,\n" +
                "true God from true God,\n" +
                "begotten, not made,\n" +
                "consubstantial with the Father;\n" +
                "through him all things were made.\n" +
                "For us men and for our salvation he came down from heaven,\n" +
                "and by the Holy Spirit was incarnate\n" +
                "of the Virgin Mary, and became man.\n" +
                "For our sake he was crucified under Pontius Pilate,\n" +
                "he suffered death and was buried,\n" +
                "and rose again on the third day\n" +
                "in accordance with the Scriptures.\n" +
                "He ascended into heaven\n" +
                "and is seated at the right hand of the Father.\n" +
                "He will come again in glory\n" +
                "to judge the living and the dead\n" +
                "and his kingdom will have no end.\n" +
                "I believe in the Holy Spirit, the Lord, the giver of life,\n" +
                "who proceeds from the Father and the Son,\n" +
                "who with the Father and the Son is adored and glorified,\n" +
                "who has spoken through the prophets.\n" +
                "I believe in one, holy, catholic and apostolic Church.\n" +
                "I confess one baptism for the forgiveness of sins\n" +
                "and I look forward to the resurrection of the dead\n" +
                "and the life of the world to come.\n" +
                "Amen."
            ),
        ),
        MassPart.SANCTUS to mutableMapOf(
            LATIN to (
                "Sanctus, Sanctus, Sanctus\n" +
                "Dominus Deus Sabaoth.\n" +
                "Pleni sunt caeli et terra gloria tua.\n" +
                "Hosanna in excelsis.\n" +
                "Benedictus qui venit in nomine Domini.\n" +
                "Hosanna in excelsis."
            ),
            "en" to (
                "Holy, Holy, Holy Lord God of hosts.\n" +
                "Heaven and earth are full of your glory.\n" +
                "Hosanna in the highest.\n" +
                "Blessed is he who comes in the name of the Lord.\n" +
                "Hosanna in the highest."
            ),
        ),
        MassPart.MEMORIAL_ACCLAMATION to mutableMapOf(
            LATIN to (
                "Mortem tuam Domine annuntiamus,\n" +
                "et tuam resurrectionem confitemur,\n" +
                "donec venias."
            ),
            "en" to (
                "We proclaim your Death, O Lord,\n" +
                "and profess your Resurrection\n" +
                "until you come again."
            ),
        ),
        MassPart.PATER_NOSTER to mutableMapOf(
            LATIN to (
                "Pater noster, qui es in caelis,\n" +
                "sanctificetur nomen tuum.\n" +
                "Adveniat regnum tuum.\n" +
                "Fiat voluntas tua,\n" +
                "sicut in caelo et in terra.\n" +
                "Panem nostrum quotidianum da nobis hodie,\n" +
                "et dimitte nobis debita nostra,\n" +
                "sicut et nos dimittimus debitoribus nostris.\n" +
                "Et ne nos inducas in tentationem,\n" +
                "sed libera nos a malo."
            ),
            "en" to (
                "Our Father, who art in heaven,\n" +
                "hallowed be thy name;\n" +
                "thy kingdom come,\n" +
                "thy will be done on earth as it is in heaven.\n" +
                "Give us this day our daily bread,\n" +
                "and forgive us our trespasses,\n" +
                "as we forgive those who trespass against us;\n" +
                "and lead us not into temptation,\n" +
                "but deliver us from evil."
            ),
        ),
        MassPart.AGNUS_DEI to mutableMapOf(
            LATIN to (
                "Agnus Dei, qui tollis peccata mundi,\n" +
                "miserere nobis.\n" +
                "Agnus Dei, qui tollis peccata mundi,\n" +
                "miserere nobis.\n" +
                "Agnus Dei, qui tollis peccata mundi,\n" +
                "dona nobis pacem."
            ),
            "en" to (
                "Lamb of God, you take away the sins of the world, have mercy on us.\n" +
                "Lamb of God, you take away the sins of the world, have mercy on us.\n" +
                "Lamb of God, you take away the sins of the world, grant us peace."
            ),
        ),
    )

    private val responseTexts: MutableMap<FixedResponse, MutableMap<String, String>> = mutableMapOf(
        FixedResponse.SIGN_OF_CROSS to mutableMapOf(
            LATIN to "In nomine Patris, et Filii, et Spiritus Sancti.\nAmen.",
            "en" to "In the name of the Father, and of the Son, and of the Holy Spirit.\nAmen.",
        ),
        FixedResponse.GREETING to mutableMapOf(
            LATIN to (
                "Gratia Domini nostri Iesu Christi, et caritas Dei,\n" +
                "et communicatio Sancti Spiritus sit cum omnibus vobis.\n" +
                "Aut:\n" +
                "Dominus vobiscum.\n" +
                "Et cum spiritu tuo."
            ),
            "en" to (
                "The grace of our Lord Jesus Christ, and the love of God,\n" +
                "and the communion of the Holy Spirit be with you all.\n" +
                "Or:\n" +
                "The Lord be with you.\n" +
                "And with your spirit."
            ),
        ),
        FixedResponse.PENITENTIAL_ACT_ABSOLUTION to mutableMapOf(
            LATIN to (
                "Misereatur nostri omnipotens Deus et, dimissis peccatis nostris,\n" +
                "perducat nos ad vitam aeternam.\n" +
                "Amen."
            ),
            "en" to (
                "May almighty God have mercy on us, forgive us our sins,\n" +
                "and bring us to everlasting life.\n" +
                "Amen."
            ),
        ),
        FixedResponse.WORD_RESPONSE to mutableMapOf(
            LATIN to "Verbum Domini.\nDeo gratias.",
            "en" to "The Word of the Lord.\nThanks be to God.",
        ),
        FixedResponse.GOSPEL_RESPONSE to mutableMapOf(
            LATIN to "Evangelium Domini.\nLaus tibi, Christe.",
            "en" to "The Gospel of the Lord.\nPraise to you, Lord Jesus Christ.",
        ),
        FixedResponse.PRAYER_OVER_OFFERINGS_DIALOGUE to mutableMapOf(
            LATIN to (
                "Orate, fratres, ut meum ac vestrum sacrificium\n" +
                "acceptabile fiat apud Deum Patrem omnipotentem.\n" +
                "Suscipiat Dominus sacrificium de manibus tuis\n" +
                "ad laudem et gloriam nominis sui,\n" +
                "ad utilitatem quoque nostram totiusque Ecclesiae suae sanctae."
            ),
            "en" to (
                "Pray, brothers and sisters, that my sacrifice and yours\n" +
                "may be acceptable to God, the almighty Father.\n" +
                "May the Lord accept the sacrifice at your hands\n" +
                "for the praise and glory of his name,\n" +
                "for our good and the good of all his holy Church."
            ),
        ),
        FixedResponse.SURSUM_CORDA to mutableMapOf(
            LATIN to (
                "Dominus vobiscum.\n" +
                "Et cum spiritu tuo.\n" +
                "Sursum corda.\n" +
                "Habemus ad Dominum.\n" +
                "Gratias agamus Domino Deo nostro.\n" +
                "Dignum et iustum est."
            ),
            "en" to (
                "The Lord be with you.\n" +
                "And with your spirit.\n" +
                "Lift up your hearts.\n" +
                "We lift them up to the Lord.\n" +
                "Let us give thanks to the Lord our God.\n" +
                "It is right and just."
            ),
        ),
        FixedResponse.DOXOLOGY to mutableMapOf(
            LATIN to (
                "Per ipsum, et cum ipso, et in ipso est tibi Deo Patri omnipotenti,\n" +
                "in unitate Spiritus Sancti, omnis honor et gloria,\n" +
                "per omnia saecula saeculorum.\n" +
                "Amen."
            ),
            "en" to (
                "Through him, and with him, and in him,\n" +
                "O God, almighty Father,\n" +
                "in the unity of the Holy Spirit,\n" +
                "all glory and honour is yours,\n" +
                "for ever and ever.\n" +
                "Amen."
            ),
        ),
        FixedResponse.SIGN_OF_PEACE to mutableMapOf(
            LATIN to "Pax Domini sit semper vobiscum.\nEt cum spiritu tuo.",
            "en" to "The peace of the Lord be with you always.\nAnd with your spirit.",
        ),
        FixedResponse.EMBOLISM_RESPONSE to mutableMapOf(
            LATIN to "Quia tuum est regnum, et potestas, et gloria in saecula.",
            "en" to "For the kingdom, the power and the glory are yours now and for ever.",
        ),
        FixedResponse.INVITATION_TO_COMMUNION to mutableMapOf(
            LATIN to (
                "Ecce Agnus Dei, ecce qui tollit peccata mundi.\n" +
                "Beati qui ad cenam Agni vocati sunt.\n" +
                "Domine, non sum dignus ut intres sub tectum meum,\n" +
                "sed tantum dic verbo et sanabitur anima mea."
            ),
            "en" to (
                "Behold the Lamb of God, behold him who takes away the sins of the world.\n" +
                "Blessed are those called to the supper of the Lamb.\n" +
                "Lord, I am not worthy that you should enter under my roof,\n" +
                "but only say the word and my soul shall be healed."
            ),
        ),
        FixedResponse.COMMUNION_RESPONSE to mutableMapOf(
            LATIN to "Corpus Christi.\nAmen.",
            "en" to "The Body of Christ.\nAmen.",
        ),
        FixedResponse.DISMISSAL to mutableMapOf(
            LATIN to "Ite, missa est.\nDeo gratias.",
            "en" to "Go forth, the Mass is ended.\nThanks be to God.",
        ),
    )

    fun resolve(part: MassPart, languageTag: String): OrdinaryText? =
        resolve(texts[part], languageTag)

    fun resolveResponse(response: FixedResponse, languageTag: String): OrdinaryText? =
        resolve(responseTexts[response], languageTag)

    fun ordinaryParts(): List<MassPart> =
        MassPart.entries.filter { texts.containsKey(it) }

    fun fixedResponses(): List<FixedResponse> =
        FixedResponse.entries.filter { responseTexts.containsKey(it) }

    fun register(part: MassPart, languageTag: String, text: String) {
        texts.getOrPut(part) { mutableMapOf() }[languageTag.lowercase()] = text
    }

    fun registerResponse(response: FixedResponse, languageTag: String, text: String) {
        responseTexts.getOrPut(response) { mutableMapOf() }[languageTag.lowercase()] = text
    }

    private fun resolve(translations: Map<String, String>?, languageTag: String): OrdinaryText? {
        if (translations == null) return null
        val language = languageTag.lowercase()
        val primary = language.substringBefore('-')
        translations[language]?.let { return OrdinaryText(it, language) }
        if (primary != language) {
            translations[primary]?.let { return OrdinaryText(it, primary) }
        }
        translations[LATIN]?.let { return OrdinaryText(it, LATIN) }
        return null
    }
}
