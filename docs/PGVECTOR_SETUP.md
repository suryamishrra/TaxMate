# Isolated pgvector verification setup

**Not verified:** this Mac has Homebrew PostgreSQL 17, `/opt/homebrew/share/postgresql@17/extension/vector.control` is absent, and the Docker CLI could not connect because `/Users/surya/.docker/run/docker.sock` was absent. We did not install packages, alter the Homebrew installation, restart services or modify databases. [pgvector's official installation guide](https://github.com/pgvector/pgvector#installation) describes PostgreSQL compatibility and platform-specific options. Building into the existing Homebrew PostgreSQL installation would require access to its `pg_config` extension/library directories and appropriate database privileges; do not do this on shared infrastructure without authorization.

## Disposable container option

Install/start Docker Desktop through your organization's normal process, then verify `docker info`. Ensure loopback port 55440 is free. Use only an isolated container, with a unique test password set in your shell (do not paste production credentials). These commands require network access to the official pgvector image; the container is ephemeral and data will be removed when it stops.

```sh
export TAXMATE_VECTOR_TEST_PASSWORD='replace-with-a-unique-test-only-password'
docker run -d --rm --name taxmate-vector-isolated -e POSTGRES_PASSWORD="$TAXMATE_VECTOR_TEST_PASSWORD" -p 127.0.0.1:55440:5432 pgvector/pgvector:pg17
docker exec -i taxmate-vector-isolated psql -U postgres -v ON_ERROR_STOP=1 <<'SQL'
CREATE DATABASE taxmate_vector_test;
SQL
docker exec -i taxmate-vector-isolated psql -U postgres -d taxmate_vector_test -v ON_ERROR_STOP=1 <<'SQL'
CREATE EXTENSION vector;
CREATE SCHEMA knowledge_test;
CREATE TABLE knowledge_test.evidence (id text PRIMARY KEY, financial_year text NOT NULL, embedding vector(3) NOT NULL);
INSERT INTO knowledge_test.evidence VALUES ('sample-fy25', 'FY_2025_26', '[1,0,0]'), ('sample-fy24', 'FY_2024_25', '[0,1,0]') ON CONFLICT (id) DO UPDATE SET financial_year=EXCLUDED.financial_year, embedding=EXCLUDED.embedding;
SELECT id, embedding <=> '[1,0,0]' AS cosine_distance FROM knowledge_test.evidence WHERE financial_year='FY_2025_26' ORDER BY embedding <=> '[1,0,0]';
SELECT count(*) AS idempotent_count FROM knowledge_test.evidence;
SQL
```

Expected: first query returns only `sample-fy25` with cosine distance zero; count is two. Repeat the insertion to verify idempotence. Attempting `INSERT INTO knowledge_test.evidence VALUES ('bad','FY_2025_26','[1,2]');` should fail on vector dimension. In a separate shell command, stop the **named isolated test container only**: `docker stop taxmate-vector-isolated`; it is removed by `--rm`. `unset TAXMATE_VECTOR_TEST_PASSWORD` removes the shell variable. This is an illustrative extension test, not an application knowledge schema, migration, 384-dimensional model integration or executed verification.

For a durable knowledge store, design separately owned public source and chunk tables, reviewed schema migrations, permissions, backup/recovery and 384-dimensional embeddings. Verify fresh initialization and existing application compatibility before integration. SQLite remains the development fallback.

## Increment A update — 27 November 2026

The earlier blocker above is historical. An isolated Docker PostgreSQL 17/pgvector container, real 384-dimensional MiniLM insertion, filtered retrieval and restart persistence have now been verified. The experimental backend and detailed synthetic SQLite comparison are documented in [pgvector integration verification](PGVECTOR_INTEGRATION_VERIFICATION.md). The application assistant does not use this store, and generation remains disabled.
