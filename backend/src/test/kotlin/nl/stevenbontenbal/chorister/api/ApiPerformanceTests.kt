package nl.stevenbontenbal.chorister.api

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityManagerFactory
import nl.stevenbontenbal.chorister.domain.events.Event
import nl.stevenbontenbal.chorister.domain.events.EventEntry
import nl.stevenbontenbal.chorister.domain.rites.MassPart
import nl.stevenbontenbal.chorister.domain.songs.Category
import nl.stevenbontenbal.chorister.domain.songs.CategoryType
import nl.stevenbontenbal.chorister.domain.songs.Song
import nl.stevenbontenbal.chorister.domain.songs.Songbook
import nl.stevenbontenbal.chorister.domain.users.Choir
import org.hibernate.SessionFactory
import org.hibernate.stat.Statistics
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.autoconfigure.EnableAutoConfiguration
import org.springframework.boot.autoconfigure.domain.EntityScan
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration
import org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.data.jpa.repository.config.EnableJpaRepositories
import org.springframework.data.rest.core.config.RepositoryRestConfiguration
import org.springframework.data.rest.core.mapping.RepositoryDetectionStrategy
import org.springframework.data.rest.webmvc.config.RepositoryRestConfigurer
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Measures the Spring Data REST endpoints backing the repertoire (/songs) and
 * planning (/planning) pages. Run with:
 *
 *     ./gradlew performanceTest
 *
 * It reports wall time, SQL statement count and payload size per endpoint,
 * and writes the results to build/perf/api-performance.json for before/after
 * comparison. The database is in-memory H2, so absolute wall times will be
 * lower than against CockroachDB; SQL statement counts and payload sizes are
 * representative of production behaviour.
 *
 * Keep the seed sizes stable between runs so results stay comparable.
 */
@Tag("performance")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SpringBootTest(
    classes = [ApiPerformanceTests.TestApplication::class],
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = [
        "spring.datasource.url=jdbc:h2:mem:apiperf;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.jpa.properties.hibernate.format_sql=false",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.engine.internal=WARN",
        "spring.liquibase.enabled=false",
        "spring.data.rest.detection-strategy=annotated",
    ],
)
@AutoConfigureMockMvc
class ApiPerformanceTests @Autowired constructor(
    private val mockMvc: MockMvc,
    private val entityManagerFactory: EntityManagerFactory,
    private val entityManager: EntityManager,
    transactionManager: PlatformTransactionManager,
) {
    private val transactionTemplate = TransactionTemplate(transactionManager)
    private val statistics: Statistics get() = entityManagerFactory.unwrap(SessionFactory::class.java).statistics
    private val objectMapper = ObjectMapper()

    companion object {
        // Seed sizes: keep stable so runs are comparable.
        const val SONGS = 60
        const val EVENTS = 24
        const val ENTRIES_PER_EVENT = 5
        const val CATEGORY_TYPES = 4
        const val CATEGORIES = 16
        const val SONG_TEXT_BYTES = 2048

        const val WARMUP_RUNS = 2
        const val MEASURED_RUNS = 5

        const val RESULTS_FILE = "build/perf/api-performance.json"
    }

    private data class Result(
        val page: String,
        val uri: String,
        val medianMs: Double,
        val minMs: Double,
        val maxMs: Double,
        val sqlStatements: Long,
        val payloadBytes: Int,
    )

    @BeforeAll
    fun seedData() {
        transactionTemplate.execute {
            val choir = Choir(name = "PerfChoir", type = "Choir", inviteToken = null, users = mutableListOf(), manager = null)
            entityManager.persist(choir)

            val songbook = Songbook(title = "Laudate")
            entityManager.persist(songbook)

            val categoryTypes = (1..CATEGORY_TYPES).map { i ->
                CategoryType(choir = choir, name = "Type $i").also(entityManager::persist)
            }
            val categories = (1..CATEGORIES).map { i ->
                Category(choir = choir, name = "Category $i", categoryType = categoryTypes[i % CATEGORY_TYPES])
                    .also(entityManager::persist)
            }

            val songs = (1..SONGS).map { i ->
                Song(
                    choir = choir,
                    title = "Song %03d".format(Locale.ROOT, i),
                    composer = if (i % 3 == 0) "Composer $i" else null,
                    recordingUrl = null,
                    scoreUrl = null,
                    songbook = if (i % 2 == 0) songbook else null,
                    songbookNumber = if (i % 2 == 0) i else null,
                    text = "lyrics ".repeat(SONG_TEXT_BYTES / "lyrics ".length).trim(),
                    categories = mutableSetOf(categories[i % CATEGORIES], categories[(i * 7) % CATEGORIES]),
                ).also(entityManager::persist)
            }

            val today = LocalDate.now()
            (1..EVENTS).map { i ->
                val date = today.minusWeeks((i - 1).toLong() * 3)
                val event = Event(name = "Mass $i", date = date, choir = choir)
                entityManager.persist(event)
                (1..ENTRIES_PER_EVENT).map { j ->
                    val song = songs[(i * j) % SONGS]
                    val entry = EventEntry(
                        event = event,
                        song = song,
                        songTitle = song.title,
                        label = "Entrance hymn",
                        part = MassPart.ENTRANCE,
                        variation = null,
                    )
                    entry.sequence = j
                    entityManager.persist(entry)
                }
            }
            entityManager.flush()
            entityManager.clear()
        }
        statistics.clear()
    }

    @Test
    fun `measures endpoints for repertoire and planning pages`() {
        val endpoints = listOf(
            "repertoire" to "/api/songs",
            "repertoire" to "/api/categories",
            "repertoire" to "/api/categoryTypes",
            "planning" to "/api/events",
        )

        val results = endpoints.map { (page, uri) -> measure(page, uri) }
        report(results)
    }

    private fun measure(page: String, uri: String): Result {
        repeat(WARMUP_RUNS) { perform(uri) }

        val samples = (1..MEASURED_RUNS).map {
            statistics.clear()
            val start = System.nanoTime()
            val response = perform(uri)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
            Sample(elapsedMs, statistics.prepareStatementCount, response.contentAsByteArray.size)
        }

        val times = samples.map { it.elapsedMs }.sorted()
        val median = times[times.size / 2]
        val queryCounts = samples.map { it.sqlStatements }.distinct().let {
            check(it.size == 1) { "SQL statement count varied between runs for $uri: $it" }
            it.single()
        }
        return Result(
            page = page,
            uri = uri,
            medianMs = median,
            minMs = times.first(),
            maxMs = times.last(),
            sqlStatements = queryCounts,
            payloadBytes = samples.first().payloadBytes,
        )
    }

    private fun perform(uri: String): MockHttpServletResponse =
        mockMvc.get(uri)
            .andExpect { status().isOk }
            .andReturn().response

    private data class Sample(val elapsedMs: Double, val sqlStatements: Long, val payloadBytes: Int)

    private fun report(results: List<Result>) {
        println()
        println("-".repeat(104))
        println("API performance baseline")
        println(
            "Seed: $SONGS songs (${SONG_TEXT_BYTES} B text each), $EVENTS events x $ENTRIES_PER_EVENT entries, " +
                "$CATEGORIES categories ($CATEGORY_TYPES types)"
        )
        println("Warmup: $WARMUP_RUNS runs | Measured: $MEASURED_RUNS runs per endpoint")
        println("-".repeat(104))
        println("%-11s %-24s %10s %10s %10s %14s %12s".format("Page", "Endpoint", "Median", "Min", "Max", "SQL stmts", "Payload"))
        results.forEach { r ->
            println(
                "%-11s %-24s %8.0f ms %8.0f ms %8.0f ms %14d %12s".format(
                    r.page, "GET ${r.uri}", r.medianMs, r.minMs, r.maxMs, r.sqlStatements, formatBytes(r.payloadBytes)
                )
            )
        }
        println("-".repeat(104))

        val outputFile = File(RESULTS_FILE)
        outputFile.parentFile.mkdirs()
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(outputFile, mapOf(
            "seed" to mapOf(
                "songs" to SONGS,
                "songTextBytes" to SONG_TEXT_BYTES,
                "events" to EVENTS,
                "entriesPerEvent" to ENTRIES_PER_EVENT,
                "categories" to CATEGORIES,
                "categoryTypes" to CATEGORY_TYPES,
            ),
            "warmupRuns" to WARMUP_RUNS,
            "measuredRuns" to MEASURED_RUNS,
            "results" to results.map { mapOf(
                "page" to it.page,
                "endpoint" to "GET ${it.uri}",
                "medianMs" to (it.medianMs * 10).roundToInt() / 10.0,
                "minMs" to (it.minMs * 10).roundToInt() / 10.0,
                "maxMs" to (it.maxMs * 10).roundToInt() / 10.0,
                "sqlStatements" to it.sqlStatements,
                "payloadBytes" to it.payloadBytes,
            ) },
        ))
        println("Results written to $RESULTS_FILE")
    }

    private fun formatBytes(bytes: Int): String =
        if (bytes >= 1024 * 1024) "%.1f MiB".format(Locale.ROOT, bytes / 1024.0 / 1024.0)
        else "%.1f KiB".format(Locale.ROOT, bytes / 1024.0)

    @Configuration
    @EnableAutoConfiguration(exclude = [SecurityAutoConfiguration::class, SecurityFilterAutoConfiguration::class])
    @EntityScan("nl.stevenbontenbal.chorister.domain")
    @EnableJpaRepositories(
        basePackages = [
            "nl.stevenbontenbal.chorister.domain.events",
            "nl.stevenbontenbal.chorister.domain.users",
            "nl.stevenbontenbal.chorister.api.events",
            "nl.stevenbontenbal.chorister.api.users",
            "nl.stevenbontenbal.chorister.api.songs",
        ]
    )
    @Import(ApiPerformanceTests.SdrConfiguration::class)
    class TestApplication

    @Configuration
    class SdrConfiguration {
        @Bean
        fun repositoryRestConfigurer(): RepositoryRestConfigurer =
            object : RepositoryRestConfigurer {
                override fun configureRepositoryRestConfiguration(
                    configuration: RepositoryRestConfiguration,
                    corsRegistry: org.springframework.web.servlet.config.annotation.CorsRegistry
                ) {
                    configuration.exposeIdsFor(
                        Song::class.java,
                        Category::class.java,
                        CategoryType::class.java,
                        Event::class.java,
                        EventEntry::class.java,
                    )
                    configuration.repositoryDetectionStrategy =
                        RepositoryDetectionStrategy.RepositoryDetectionStrategies.ANNOTATED
                }
            }
    }
}
