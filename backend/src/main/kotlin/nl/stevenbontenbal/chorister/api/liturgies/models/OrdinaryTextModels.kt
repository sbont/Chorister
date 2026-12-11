package nl.stevenbontenbal.chorister.api.liturgies.models

import nl.stevenbontenbal.chorister.application.liturgy.FixedResponse
import nl.stevenbontenbal.chorister.domain.rites.MassPart

data class VariationEntry(
    val code: String,
    val label: String,
    val text: String?,
)

data class OrdinaryTextEntry(
    val part: MassPart,
    val text: String,
    val languageTag: String,
    val variations: List<VariationEntry>,
)

data class FixedResponseEntry(
    val response: FixedResponse,
    val text: String,
    val languageTag: String,
)

data class OrdinaryTextCatalogModel(
    val language: String,
    val ordinary: List<OrdinaryTextEntry>,
    val responses: List<FixedResponseEntry>,
)
