---
name: add-entity
description: Load this skill when adding or removing a JPA entity/table in the Chorister backend, including the Liquibase changelog workflow (diffChangelog, changelog cleanup) and the RLS policy changeset that gives users access to the new table.
---

# Add entity

Adding a new entity touches three places: the Kotlin code, the Liquibase
changelog, and the row-level-security policy for the new table.

## 1. Code

Follow the existing layering (see `CategoryType.kt` and its repositories for a
minimal example):

- Entity: `src/main/kotlin/nl/stevenbontenbal/chorister/domain/<area>/<Entity>.kt`
  - Choir-owned entities implement `ChoirOwnedEntity` with a
    `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "CHOIR_ID") choir: Choir?`
    property, plus `@Id @GeneratedValue(strategy = GenerationType.IDENTITY) var id: Long?`.
- Domain repository interface: `domain/<area>/I<Entity>Repository.kt`
- Implementation: `api/<area>/<Entity>Repository.kt`
- Service/controller/DTOs where needed, following neighbors in the same package.

## 2. Changelog

The schema lives in `src/main/resources/db/changelog/changelog-master.yaml`, a
single flat changelog that changesets are appended to.

Run the stack first (Liquibase diffs against the running CockroachDB dev
database): `docker compose up -d` from the repo root. Then:

    ./gradlew diffChangelog

This compares the Hibernate entities (reference) against the dev database and
appends generated changesets to `changelog-master.yaml`.

**Clean up the generated output.** The diff output is appended as invalid YAML
(wrong indentation/fragment placement, so the file no longer parses). Do not
run `update` on the raw output:

- Rewrite the appended changesets by hand into valid YAML, matching the
  indentation and style of the existing entries (see the `databaseChangeLog`
  top-level key, two-space steps, `changeSet` → `changes` → change types).
- Keep the generated `<timestamp>-<n>` style ids, or use kebab-case ids for
  hand-written changesets (`author: Steven.Bontenbal`) — match the existing
  file.
- Merge/split changesets where it reads better, and drop diff noise that does
  not belong to the change at hand.
- Verify with `./gradlew validate` before doing anything else.

## 3. Grants for the app user

The running app connects as a non-owner role: `chorister.datasource.user.username`
(`app_user` in development, `CHORISTER_DATABASE_USER_USERNAME` in production, see
`application-*.yml`). The `ALTER DEFAULT PRIVILEGES` in `data/init-db.sql` does NOT
cover new tables: it only applies to objects created *by* the app user, while
Liquibase creates tables as root/admin. Without a grant, every query fails with
`user <app_user> does not have SELECT privilege on relation <table>`.

So after the table changesets, always append a changeset granting access. The
grantee is the `${username}` changelog parameter, resolved by Spring Boot from
`chorister.datasource.user.username` via `spring.liquibase.parameters` (and by
`parameter.username` in `liquibase.properties` for `./gradlew` runs):

```yaml
- changeSet:
    id: grant-app-user-<table-name>
    author: Steven.Bontenbal
    changes:
      - sql:
          sql: >-
            GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE <table_name> TO ${username};
            GRANT SELECT, UPDATE, USAGE ON SEQUENCE <table_name>_id_seq TO ${username};
```

The sequence grant uses the `<table_name>_id_seq` name that CockroachDB
generates for `autoIncrement` id columns.

## 4. Row-level security

RLS enforces per-choir isolation and is only meaningful for tables that carry
something to restrict on. **Do not add an RLS changeset for tables without a
`choir_id`** — a policy like `USING (true)` after `ENABLE ROW LEVEL SECURITY`
is a no-op with overhead, so no RLS changeset is the correct outcome for
global tables (e.g. `proper`, `reading`): RLS is not the access mechanism,
grants are (previous section).

For a table with a `choir_id` column (tables without one, like `choir`
itself, use `id` instead of `choir_id`), append a changeset modeled on
`enable-rls-category-type`:

```yaml
- changeSet:
    id: enable-rls-<table-name>
    author: Steven.Bontenbal
    changes:
      - sql:
          sql: >-
            ALTER TABLE <table_name> ENABLE ROW LEVEL SECURITY;
            DROP POLICY IF EXISTS <table_name>_choir_security ON <table_name>;
            CREATE POLICY <table_name>_choir_security ON <table_name>
            USING (current_setting('app.current_choir_id') = '' OR choir_id::VARCHAR = current_setting('app.current_choir_id'));
```

Notes:

- The policy name convention is `<table_name>_choir_security`.
- `current_setting('app.current_choir_id') = '' OR ...` allows queries with no
  choir set (the app sets it via `ChoirAwareDataSource`); strictly
  choir-scoped tables omit that clause (see the `enable-rls` changeset).
- RLS changesets are hand-written, id `enable-rls-<table-name>`, and placed
  after the changesets that create/alter the table.

## 5. Apply and verify

- Ask the user for confirmation before running it, then apply with
  `./gradlew update`.
- Build and test: `./gradlew test` (or `./gradlew build`).
