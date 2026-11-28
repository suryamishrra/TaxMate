# Architecture

Angular → Spring REST API → JPA repositories → configured H2/PostgreSQL. Spring owns authentication, user data and deterministic tax calculations. Spring stores uploaded files locally using generated names and sends them as multipart requests to FastAPI `/extract`; Python uses PaddleOCR. OCR output is persisted and shown for user review; approved salary fields are separately persisted. Calculation from a document checks ownership, approval, financial year and explicit annual salary confirmation.

## Data model (JPA mapping, not an inspection of an existing database)
- `users`: unique email, password hash, name and creation time.
- `taxpayer_profile`: one-to-one user; name, PAN, birth date, taxpayer/residency/occupation/income types and phone.
- `tax_document`: many-to-one user; stored and original names, type, size, timestamps, status and OCR JSON.
- `approved_salary_slip`: one-to-one document and many-to-one approving user; reviewed PAN, year and salary values.
- `saved_tax_calculations`: many-to-one user, inputs and result breakdown, source document ID, assumptions and limitations; indexed by user and creation time.
- `saved_tax_recommendations`: many-to-one user and calculation, year/regime and JSON; indexed by user and creation time.

Default datasource is in-memory H2, so restart loses DB records; PostgreSQL profile needs external configuration. Hibernate `ddl-auto=update` is used, with no migration framework. File storage and database are separate; backup, retention, encryption and transactional cleanup need design. OCR is synchronous with configured network timeouts. No job queue or field-level provenance exists.

## PostgreSQL large objects
JPA maps OCR and calculation JSON fields with `@Lob`. PostgreSQL requires a transaction while reading those large objects. Derived document, approved-salary and calculation repository reads use read-only transactions. Changing OID-backed columns to text requires a separately reviewed, data-preserving migration; do not let Hibernate silently convert an existing database. No file/database deletion transaction or concurrent OCR deletion lock exists yet.

## Versioned PostgreSQL schema
PostgreSQL starts with Flyway migrations in `db/migration/postgresql` and Hibernate validates the schema. V1 matches the observed isolated PostgreSQL schema including OID-backed large objects. Unknown non-empty schemas are not baselined automatically. H2 does not run PostgreSQL migrations.

## Document deletion
An atomic owner-scoped state claim serializes deletion against OCR start and transactions lock the document while approving, rejecting or calculating from approved salary. `DELETING` denies normal access and allows retry; physical cleanup is attempted before database record removal under a row lock. If filesystem or database work fails, the claim remains committed and a subsequent request retries; a missing file is accepted on retry after a partial failure. A pending deletion remains visible only as a retry entry. PostgreSQL V2 unlinks the document's OCR large objects as part of the deletion transaction. The database record, original extraction and approved salary are removed, while historical calculation input/result snapshots and source ID remain. This is not a full account erasure or backup-retention mechanism. A process killed while OCR is processing can leave `PROCESSING` without an automatic recovery mechanism.

## OCR processing leases
Each OCR attempt gets a UUID and start time. A worker refreshes a database heartbeat; an owner document-list or extraction request lazily marks expired processing FAILED. Only a matching active UUID may finish or fail that attempt. This guards against late responses after recovery, retry or deletion. Heartbeats use a local daemon scheduler, not a durable job queue. Size the stale threshold for worst-case scheduler pauses, database delays and long OCR requests; prolonged pauses or lost database connectivity can cause an active attempt to expire. Recovery starts only when a user lists or retries, and there is no background recovery scanner.

## Tax calculation versioning
`TaxRuleRegistry` holds immutable FY 2025–26 slab, standard deduction and rebate metadata for the existing estimator. `TaxService` remains responsible for orchestration and still contains surcharge and other calculation logic; this is an incremental separation, not a complete multi-year engine. V4 adds nullable rule version, assessment year and original input snapshot to saved calculations. Legacy rows are not assigned versions or recalculated. Compare saves both calculations transactionally. See `docs/TAX_RULES.md` for statutory sources and gaps.

## Increment 2 tax behavior
The existing V4 snapshots support approved-salary comparison without a schema change. Both calculation snapshots are saved in a controller transaction while the source document is locked. Pure `TaxService.calculate` performs no persistence and can support future scenario simulations within the current limited scope. The v2 estimator rounds taxable income and estimated liability to ₹10 after ignoring paise and keeps intermediate arithmetic in BigDecimal. This does not account for prepaid amounts or establish filing liability.

## Estimator v3
Taxpayer declarations are required and validated both at public endpoints and pure calculation. V5 stores the serialized structured calculation breakdown for new calculations; older records return no breakdown and are not recalculated. The current breakdown separates standard 87A rebate from modeled rebate marginal relief and surcharge before relief from surcharge relief. The former surcharge calculation omitted previous-band surcharge at certain marginal-relief thresholds; v3 corrects that behavior. Prepaid taxes remain outside this calculation.

## Estimator v4 prepaid snapshots
Optional confirmed TDS, advance and self-assessment amounts remain in the V4 input snapshot and V5 breakdown JSON; no schema migration or historical recalculation occurs. The post-credit balance uses unrounded liability before 288B rounding. `estimatedTax` remains the rounded pre-credit estimate so hypothetical deduction comparisons do not depend on prepaid credits. Dashboard history renders the stored snapshot and breakdown, not a new calculation.

## Phase 5 recommendations

The authenticated `/api/recommendations` controller delegates to a deterministic on-demand engine. It loads an owned versioned snapshot, checks explicit confirmations, reconstructs the accepted tax input, verifies the saved baseline and calls the existing non-persistent tax calculation path for alternatives. The Angular recommendation page consumes these endpoints. Recommendation and tax rule versions are separate; no recommendation persistence or external AI is introduced. See [recommendation engine](docs/RECOMMENDATION_ENGINE.md).

## Phase 6 local knowledge prototype

An offline `rag` package creates a temporary SQLite vector index from one official AY 2026–27 HTML source with a pinned local embedding model. It is not connected to FastAPI, Spring, or Angular and is not the production pgvector architecture. Retrieval is experimental and incomplete; see `docs/RAG_ARCHITECTURE.md`.

## Phase 6 increment 1B prototype

A separate offline development index combines SQLite FTS5 and MiniLM dense ranks with reciprocal rank fusion, filters the requested FY, deduplicates results and returns unverified evidence. It rejects ambiguous tables and oversize embedding inputs. It is not wired to the application, and it is not a PostgreSQL integration. Detailed limitations are in `docs/RAG_ARCHITECTURE.md`.

## Phase 6 increment 1C staging

A separate source-checksummed candidate-evidence pipeline records PDF page and validation-row provenance, pending human review, and supports a research-only embedding index. Default retrieval excludes pending evidence and does not assert sufficiency. The pipeline is not connected to the application. See `docs/RAG_ARCHITECTURE.md`.

## Phase 6 increment 1D review handoff

A trusted offline CSV review workflow binds decisions to source/candidate checksums and builds a separate approved-only research index. A conservative standalone sufficiency prototype cannot authorize generation. Human identity verification, stale-index operational controls, independent evidence review, app integration and production pgvector remain outside the implementation; see `docs/RAG_ARCHITECTURE.md`.

## Increment 2A provider primitives

`rag.generation` contains a local-only Ollama provider adapter and structured response/citation primitives. Real generation remains guarded off by the existing evidence sufficiency policy and an unconditional application-entry denial; no endpoint or financial data path was introduced. See `docs/LLM_PROVIDER_REQUIREMENTS.md`.

## Phase 6 increment 3A application boundary

Authenticated Spring assistant endpoints mediate Angular requests. Deterministic calculator/recommendation/document routing is local; other questions reach a token-protected Python loopback status endpoint with no JWT or financial snapshot. Python counts only the configured approved-labelled SQLite index and never invokes a provider. Saved calculation previews are owner-scoped and minimal. The existing generation denial remains active. See `docs/ASSISTANT_INTEGRATION.md`.
