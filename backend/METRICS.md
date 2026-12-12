# API Performance Metrics

Baseline results of the endpoint performance test, measured with
`./gradlew performanceTest` (see `src/test/kotlin/nl/stevenbontenbal/chorister/api/ApiPerformanceTests.kt`).

This file records the "before" state for the /repertoire and /planning page
optimisations. Update it after each change to keep the comparison history.

## Baseline - 2026-12-12 (before optimisation)

Seed: 60 songs (2048 B text each), 24 events x 5 entries, 16 categories (4 types).
Warmup: 2 runs, measured: 5 runs per endpoint.

| Page       | Endpoint                 | Median  | Min     | Max     | SQL stmts | Payload   |
|------------|--------------------------|---------|---------|---------|-----------|-----------|
| repertoire | GET /api/songs           | 114 ms  | 100 ms  | 164 ms  | 31        | 194.8 KiB |
| repertoire | GET /api/categories      | 13 ms   | 12 ms   | 14 ms   | 6         | 7.4 KiB   |
| repertoire | GET /api/categoryTypes   | 8 ms    | 7 ms    | 10 ms   | 2         | 1.7 KiB   |
| planning   | GET /api/events          | 203 ms  | 175 ms  | 242 ms  | 126       | 505.4 KiB |

Known causes to be addressed:

- `GET /api/events` cascades through `EventProjection.entries` ->
  `EventEntryProjection.song` (inline `SongProjection` with 32 KB text field,
  categories and lastEvent computation) - 126 statements, ~0.5 MB payload for
  a page that only needs event id + name.
- `GET /api/songs` ships the full song `text` CLOB for every song and computes
  `lastEvent` by loading all event entries and their events in the projection.
- No secondary indexes on `event_entry(event_id, song_id)`, `song_category`,
  or `choir_id` (RLS filter).

## How to measure

```
./gradlew performanceTest
```

Prints the table above and writes `build/perf/api-performance.json` with the
same numbers. The test is excluded from the normal `test` task.

## Caveats

- The database is in-memory H2, not CockroachDB: absolute wall times are lower
  than production, where every statement is a network round trip. SQL statement
  counts and payload sizes transfer 1:1; treat wall times as directional.
- OAuth and RLS are bypassed, isolating the query/serialisation layer.
- Keep the seed constants in `ApiPerformanceTests` stable between runs.
