package nl.stevenbontenbal.chorister.api.liturgies

import nl.stevenbontenbal.chorister.api.liturgies.models.FixedResponseEntry
import nl.stevenbontenbal.chorister.api.liturgies.models.OrdinaryTextCatalogModel
import nl.stevenbontenbal.chorister.api.liturgies.models.OrdinaryTextEntry
import nl.stevenbontenbal.chorister.api.liturgies.models.VariationEntry
import nl.stevenbontenbal.chorister.application.liturgy.OrdinaryTextCatalog
import nl.stevenbontenbal.chorister.application.liturgy.VariationCatalog
import org.springframework.data.rest.webmvc.BasePathAwareController
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam

/**
 * Serves the fixed texts of the Mass: the ordinary per mass part with its
 * textual variations, and the fixed responses of the missalette scaffolding.
 * Date independent, so a client can cache it and only fetch the day's
 * liturgy separately. The musical setting of a part is not served here: it
 * is determined by the song linked to the event entry.
 */
@BasePathAwareController
class OrdinaryTextController {
    @GetMapping("/ordinaryTexts")
    fun getOrdinaryTexts(@RequestParam(required = false) language: String?): ResponseEntity<OrdinaryTextCatalogModel> {
        val languageTag = language ?: DEFAULT_LANGUAGE_TAG
        val ordinary = OrdinaryTextCatalog.ordinaryParts().mapNotNull { part ->
            OrdinaryTextCatalog.resolve(part, languageTag)?.let { resolved ->
                OrdinaryTextEntry(
                    part = part,
                    text = resolved.text,
                    languageTag = resolved.languageTag,
                    variations = VariationCatalog.variationsOf(part).map { variation ->
                        VariationEntry(
                            code = variation.code,
                            label = variation.label,
                            text = variation.textFor(languageTag),
                        )
                    },
                )
            }
        }
        val responses = OrdinaryTextCatalog.fixedResponses().mapNotNull { response ->
            OrdinaryTextCatalog.resolveResponse(response, languageTag)
                ?.let { FixedResponseEntry(response, it.text, it.languageTag) }
        }
        return ResponseEntity.ok(OrdinaryTextCatalogModel(languageTag, ordinary, responses))
    }

    companion object {
        const val DEFAULT_LANGUAGE_TAG = "en"
    }
}
