package nl.stevenbontenbal.chorister.application.config

import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("chorister")
data class ChoristerProperties(
    var title: String,
    val version: String,
    val baseUrl: String,
    val datasource: DataSource,
    val mcp: Mcp = Mcp(),
) {
    data class DataSource(
        val system: DataSourceProperties,
        val user: DataSourceProperties,
    )

    data class Mcp(
        val apiToken: String? = null,
    )

    companion object
}
