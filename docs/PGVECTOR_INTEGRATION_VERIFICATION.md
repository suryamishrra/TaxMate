# pgvector integration verification — Increment A

## Isolation and safety

Docker Desktop 29.2.0, aarch64, 8 CPUs; locally present image `pgvector/pgvector:pg17`, image ID `sha256:b513c48566e4777cd3370451400000c78eda6a08131d68f4c31d4a76f27bd8fd`. A new named container `taxmate-p6a-vector-20261127`, dedicated volume `taxmate-p6a-vector-20261127`, dedicated synthetic database/user and verified loopback-only port 55441 were used. No existing application PostgreSQL, Docker resource or user upload was modified. Test password was synthetic and ephemeral; no real credentials were committed. Only synthetic fixture vectors entered this test database.

The new experimental backend `rag/pgvector_store.py` creates pgvector extension **0.8.7**, a dedicated schema and schema/model version metadata, 384-dimensional vector column and PostgreSQL full-text index. Its synchronization entry point reloads the existing candidate/source validation, worksheet and matching review ledger and atomically replaces its dedicated index with matching approved items. It rejects duplicate IDs and nonfinite, zero or wrong-dimensional embeddings. Queries use parameters and filter by year and reviewed status; PostgreSQL lexical search uses `plainto_tsquery`, and hybrid ranking uses reciprocal-rank fusion. Pending/rejected/superseded/revoked records do not survive a successful synchronized rebuild. The private synthetic test helper is not an HTTP interface. This store is not wired to the assistant or generation; callers cannot submit evidence through the application to authorize answers.

**Operational limitation:** like the SQLite rebuild, updates are administrator-triggered; until synchronization completes, an older index can remain stale. There is no authenticated reviewer service or automatic ledger/source revocation check at query time. PostgreSQL has no approximate vector index here; exact similarity scan is used. A privileged local operator controls source/worksheet paths and DB credentials. Consult the packet before importing real decisions. Runtime tax-answer generation remains denied regardless of results.

## Actual isolated checks

A real 384-dimensional `sentence-transformers/all-MiniLM-L6-v2` model at pinned revision `1110a243fdf4706b3f48f1d95db1a4f5529b4d41` generated vectors from four synthetic non-financial passages. Both stores used the same vectors/queries, three FY 2025–26 records and one unsupported-year record. Results below are IDs in dense rank order. Times are individual local observations including query embedding, not statistically valid benchmarks.

| Synthetic query | pgvector IDs | SQLite IDs | pgvector ms | SQLite ms |
|---|---|---|---:|---:|
| blue planet star | syn-orbit, syn-ocean, syn-garden | syn-orbit, syn-ocean, syn-garden | 49.6 | 8.9 |
| red flowers garden | syn-garden, syn-orbit, syn-ocean | syn-garden, syn-orbit, syn-ocean | 11.7 | 11.4 |
| whale ocean | syn-ocean, syn-orbit, syn-garden | syn-ocean, syn-orbit, syn-garden | 36.4 | 8.2 |

The unsupported-year record was excluded. A genuine container restart preserved all four database rows, extension and the three rankings; post-restart observed times were 144.5, 14.2 and 45.0 ms. The exact ranking match is an engineering observation, not independent retrieval or tax accuracy evidence. SQLite FTS uses OR across tokens while PostgreSQL `plainto_tsquery` generally requires all lexemes; lexical/hybrid rankings can therefore differ. Small-data timings include cold-start effects and do not demonstrate comparative production performance.

The actual integration tests exercised pending/rejected filtering, unsupported-year filtering, duplicate rejection, synthetic revocation via replacement, untrusted caller evidence rejection, valid empty review-ledger sync, and SQLite fallback. The real current worksheet yields zero approved items. Existing review tests cover the two unresolved candidate approval guards and runtime generation denial. This is a database restart, not a production application deployment or an independent assessment of tax-law correctness.

## Test setup

Install `rag/requirements.txt` in an isolated Python environment. Set `TAXMATE_TEST_PGVECTOR_DSN` **only to a dedicated synthetic database**; tests replace rows in `taxmate_rag.evidence`. Set `HF_HOME` to the existing pinned MiniLM cache and run:

```sh
PYTHONPATH=. python -m unittest discover -s tests -v
```

Without the DSN the real PostgreSQL integration tests are skipped. The optional backend requires a PostgreSQL role allowed to initialize its dedicated schema and extension; production least-privilege deployment, backups, connection limits and source-revocation automation remain unverified. The test volume may be retained for inspection; never remove unrelated Docker resources.

A separate PostgreSQL lexical query for `red flowers garden` returned `syn-garden`; hybrid returned `syn-garden`, `syn-orbit`, `syn-ocean`. The full Python suite passed **66 tests**, including three actual PostgreSQL integration methods and existing OCR/RAG safety tests; the 21-row worksheet independently validated with zero approvals. Spring Boot and Angular suites were not rerun because their code and shared contracts were unchanged.
