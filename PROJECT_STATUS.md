# TaxMate project status

## Phase 8A verification update — 27 November 2026

Internal supported-scope preparation readiness, owner-scoped printable export and unsaved-edit invalidation are implemented. Full Spring 90 and Angular 42 tests and the production build passed outside sandbox; isolated PostgreSQL and partial browser checks passed as documented in [Phase 8A verification](docs/PHASE8A_VERIFICATION.md). Phase 8A is **not accepted** until the remaining requested browser matrix is completed. Section 112A remains outside supported preparation; conflicting general threshold guidance is documented. Phase 6 independent evaluation and professional validation remain deferred; controlled assistant and factual LLM tax answers remain disabled by default.


Source baseline: 26 November 2026. This is a prototype; no complete end-to-end or production verification has been performed. Existing uncommitted changes were preserved.

## Structure and stack
- `frontend/`: separately versioned Angular 19 client, TypeScript 5.7, RxJS 7.8.
- `src/main/java/taxmate_backend/`: Java 21, Spring Boot 3.4.5 REST API, Security, JPA, validation, JJWT 0.12.6, springdoc 2.8.6; H2 and PostgreSQL drivers.
- `ai-service/taxmate-ai/`: FastAPI 0.115.12, Uvicorn 0.34.2, PaddleOCR 3.7.0, PaddlePaddle 3.3.1.
- `src/test/`: backend tests; Angular specs reside alongside components. `uploads/` and `data/` contain existing user data; do not delete.

## Feature status
No full feature has been verified end-to-end in this audit.
- Implemented, not end-to-end verified: registration/login with BCrypt and JWT; user-scoped profile get/upsert; document upload/list/download, signature and size checks; OCR orchestration and timeout; calculation history; old/new FY 2025–26 limited tax calculation; salary review approval/rejection and use in calculation; dashboard aggregation.
- Partial: OCR extracts raw text, average confidence, PAN, year and one detected amount; the latter can match gross, net or basic labels. User verification is essential. Recommendations support a conditional 80C scenario via API and are only saved when a matching calculation exists. Dashboard recommendations remain pending. Profile has no working frontend route/form. Persistence depends on DB configuration.
- UI-only/unrouted: profile, OCR and assistant component shells. Documents screen contains OCR review.
- Not implemented: real RAG, GST, compliance calendar, ML forecasting, automated filing, migrations, exports, document delete, account recovery and rate limiting.

## Build baseline
- `./mvnw test`: 37 tests, 23 errors from Mockito inline mock-maker initialization / agent attachment in this environment; no assertion failures reported. Four JWT and ten document tests reported passing; this does not verify end-to-end behavior.
- Retrying backend tests with an explicit Mockito Java agent passed all 37 tests: `./mvnw -DargLine="-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.14.2/mockito-core-5.14.2.jar" test` (path depends on the local Maven cache).
- `npm run build`: both normal and limited-worker attempts exited 134 during Angular build. `tsc --noEmit -p tsconfig.spec.json` passed. Angular Karma tests could not bind port 9876 in the sandbox (EPERM).
- OCR service and frontend/backend end-to-end were not started or verified. No statutory rules independently verified in this audit.

## API inventory
All `/api` routes except auth require Bearer authentication; Swagger is public.
- `POST /auth/register`, `POST /auth/login`.
- `GET`, `POST`, `PUT /profile` (POST and PUT are upserts).
- `GET`, `POST /documents`; `GET /documents/{id}`; `GET /documents/{id}/download`; `POST /documents/{id}/extract`; `PUT /documents/{id}/salary-review`; `POST /documents/{id}/reject`.
- `POST /tax/calculate`; `POST /tax/approved-salary/{documentId}/calculate`; `GET /tax/calculations`; `GET /tax/calculations/{id}`; `POST /tax/recommendations`.
- `GET /dashboard`. Python exposes `GET /health` and `POST /extract`.

## Frontend connectivity
Routes: `/login`, `/signup`, `/dashboard`, `/documents`, `/tax`; unknown paths redirect to login. API service connects dashboard, profile read, documents, review and calculation/history. Signup calls auth directly; recommendations and profile update have no frontend integration. No route guard. Backend URLs are hard-coded localhost.

## Incremental workflow update — 26 November 2026
- `/profile` now reads and saves the authenticated profile, handles an absent record, and offers validation and loading, retry, error and success states. The dashboard links to it. Profile fields match the existing API; address and email editing are not supported by that API.
- Document list already reloads from the API, supports upload and download and displays OCR status; content type and size are now displayed. Delete is not yet implemented. OCR review requires manual entry of gross salary even for older extraction results; extracted values remain drafts.
- OCR parser now separates gross, basic and net labels and leaves conflicting values blank. This is still heuristic and does not establish the pay period, source page or accuracy. Old saved OCR output is not retroactively corrected.
- A MockMvc integration test exercises JWT registration, missing/edit profile, separate users, invalid uploads, document ownership, unapproved salary blocking, explicit review approval and saved salary calculation, plus calculation history isolation. OCR itself is simulated by setting a review-required result; no real PaddleOCR execution is claimed.
- Angular application and spec TypeScript compile with `ngc -p tsconfig.app.json` and `tsc --noEmit -p tsconfig.spec.json`. Karma could not listen on port 9876 (sandbox EPERM). Angular build still exits 134 even with one worker and a 1 GB Node heap; cause remains unconfirmed, rather than an established source error or memory issue.

## Database restart behavior
Default `application.properties` uses `jdbc:h2:mem:taxmate` and loses database records after the process exits. `dev` changes the JWT configuration, not this datasource. To use a separate persistent local H2 database, set `DB_URL=jdbc:h2:file:./data/<new-name>;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE` and activate `dev`; choose a new name to avoid changing existing data. PostgreSQL profile uses `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and a configured `JWT_SECRET`; PostgreSQL normally persists across application restarts, but this repository's PostgreSQL configuration and restart workflow have not been tested here. The database and `DOCUMENT_STORAGE_PATH` must both be retained for document access. Hibernate currently uses `ddl-auto=update`; no migrations exist.
- Latest full backend run after the workflow changes: 38 tests passed with the explicit Mockito Java agent. Three isolated Python salary-extraction unit tests passed; these do not load PaddleOCR models.

## Phase 3 verification — 26 November 2026
- Production Angular build passed outside the sandbox on Node 22.20.0; 20 ChromeHeadless Karma tests passed. Inside the sandbox the build exited 134 and Karma could not bind its port. The build's exact abort mechanism remains unknown; outside-sandbox success identifies an environment dependency, not its precise cause. Two CSS budget warnings remain.
- Real PaddleOCR processed one synthetic PNG and one synthetic two-page PDF. The expected PAN, year and labeled gross/basic/net amounts were returned, and both pages contributed text. These are limited examples, not an accuracy benchmark. Invalid PNG content and unsupported extension returned 400; a corrupt PDF returned 500. Parser's three unit tests passed; real-image conflict, timeout and unavailable-service scenarios remain unverified.
- In an isolated PostgreSQL cluster and temporary storage, real HTTP API tests passed for two synthetic users: registration/login, profile creation/isolation, upload/document isolation, real OCR, review-required status, blocking unapproved salary, corrected approval, both regimes, history and history isolation. After restarting Spring, profile, OCR JSON, approved salary, history and dashboard remained accessible; another user received 404 for the document. This was API-level, not a browser-based end-to-end run. Database server restart was not tested.
- PostgreSQL testing exposed large-object reads outside transactions. Repository query reads now run in read-only transactions, preserving the existing schema. Backend tests passed after the change as recorded below. PostgreSQL tests were manual and use temporary test data; no existing database was reset.
- Safe document deletion remains unimplemented and unverified. Current OCR processing state is not protected against concurrent extraction/deletion, and database plus filesystem cannot be deleted atomically. Do not treat this phase as complete.
- Schema migrations remain unimplemented: `ddl-auto=update` is not a production migration strategy. See README for a safe adoption plan. No existing schema was altered intentionally by a migration during this work.

## Phase 3 completion work — 26 November 2026
- PostgreSQL profile now uses Flyway V1 and Hibernate `validate`; fresh isolated PostgreSQL 17 database migrated and started successfully. A non-empty test schema without Flyway history was refused rather than automatically baselined. H2 remains on its own isolated schema configuration. Existing database adoption requires manual schema verification and a separately rehearsed baseline.
- Real OCR service and Spring API now return 400 for a synthetic corrupt PDF; document state was `FAILED`. Parser/validation suite: 6 tests passed. Internal OCR failure and temporary-file cleanup were exercised with a test double.
- On the Flyway-created database, a real OCR API workflow passed for two synthetic users, including approval and both tax regimes. After isolated PostgreSQL and backend restarts, profile, approved OCR data, history and cross-user document isolation were verified.
- Backend: 39 tests passed with explicit Mockito agent; frontend: 20 ChromeHeadless tests passed; production build passed outside sandbox with two existing CSS budget warnings.
- Phase 3 is NOT complete: safe document deletion, its retention policy and tests, full browser end-to-end workflow, real OCR timeout/unavailable tests, and CSS cleanup are outstanding. No deletion was performed on existing documents.

## Phase 3 deletion update
`DELETE /api/documents/{id}` now claims an owner-scoped document for deletion, rejects active OCR, deletes its private file and associated approved salary and document/OCR record, and keeps saved tax calculation snapshots. A failed cleanup remains `DELETING` and appears only as a retry entry; its details, download, OCR, approval and future calculations are unavailable. Repeating a completed deletion returns 404. The UI requires confirmation. V2 removes PostgreSQL large objects referenced by deleted OCR records transactionally. Existing historical calculations store FY, regime and calculation inputs/results, but no independent tax-rule version identifier.

PostgreSQL synthetic approved document deletion was exercised: cross-user 404, owner 204, repeat 404, history retained, new calculation 404. V2 applied on the isolated V1 database. The API tests also exercise processing conflict and simulated file deletion failure/retry. Full browser journey, response timeout/unexpected-response tests and recovery from a process crash during OCR remain unverified or incomplete. Phase 3 is not yet complete.

## OCR recovery verification
Flyway V3 adds OCR attempt ID, heartbeat and sanitized error fields. Active workers heartbeat every 10 seconds; when the owner lists documents or retries extraction, processing with a stale heartbeat is marked FAILED. The default stale threshold is 180 seconds, configurable through `OCR_STALE_PROCESSING_MS`; startup requires at least 60 seconds and more than the configured connect plus response timeouts. Completion/failure updates are conditional on the attempt ID, so an older response cannot overwrite a newer attempt or deletion. Recovery is demand-driven, not a background cleanup job.

An isolated PostgreSQL V3 database passed real synthetic OCR and tax API workflow. A simulated stale PostgreSQL record recovered to FAILED with a sanitized message. Integration tests exercise stale recovery, active record preservation and rejection of late completion/failure; 42 backend tests passed. Local HTTP test doubles covered malformed responses, HTTP 503 and response timeout, and a connection-refused test covered unavailable service. A distinct network connection-timeout and real process-kill during OCR were not tested. Python 6 and frontend 21 tests passed; Angular production build passed with the two existing CSS budget warnings.

The real browser was used with the isolated services: synthetic registration, login, dashboard and profile save worked. Upload was not completed because the in-app browser file chooser event timed out; the remaining browser journey is unverified. Phase 3 is not complete.

## Phase 4 incremental implementation
FY 2025–26 old/new slab definitions, standard deductions and rebate thresholds now have immutable registry metadata. A manual-input comparison API computes and saves both estimates. Flyway V4 stores rule version, AY and original request snapshots for new calculations; existing rows remain null/legacy. The calculator provides manual comparison and the dashboard labels legacy records. `docs/TAX_RULES.md` records official sources and limitations.

Verification: 44 backend tests passed including selected independent official slab fixtures and snapshot checks; 22 Angular tests and production build passed. On an isolated PostgreSQL database V4 migrated and comparison saved two versioned calculations while two older records remained legacy. Existing CSS budget warnings remain.

Phase 4 is **not complete**: the existing estimator does not implement full statutory rounding, does not validate residency/age or income type, lacks complete rule separation and slab-wise output, does not support prepaid tax or many deductions, and has not had comprehensive independent surcharge/marginal-relief verification. Comparison currently supports manual inputs only. The existing recommendation engine remains unchanged. Do not treat these estimates as filing-ready or proceed to personalized recommendations on the assumption that acceptance criteria are met.

## Phase 4 increment 2
Taxable income and estimated liability now use nearest-₹10 rounding after ignoring paise; intermediate slab, rebate, surcharge and cess computations retain decimal precision. New calculations use estimator version `FY2025-26-estimate-v2`; prior versioned and legacy history remains unchanged. Manual and approved-salary comparison are available; the latter requires owner-scoped approved salary and annual confirmation, accepts other income and persists both source-linked snapshots. `TaxService.calculate` remains a pure, non-persisting internal calculation path.

The scope still is not enforced: age, residency and special-income declarations are not collected. Detailed slab breakdown, 80D/NPS/HRA/professional tax, prepaid-tax accounting, independent comprehensive surcharge/rebate fixtures, dynamic capabilities UI and complete rounding/relief validation remain outstanding. Phase 4 is **not acceptance-ready** and Phase 5 should not begin on the assumption of statutory completeness. No V5 migration was needed.

## Phase 4 increment 3 — partial
Calculation and comparison APIs and the Angular form require explicit supported-scope and deduction-eligibility confirmations; the pure calculation path rejects missing or unsupported scope. `FY2025-26-estimate-v3` adds separate slab, 87A rebate, rebate marginal relief, surcharge and surcharge marginal-relief breakdowns. V5 persists the breakdown for new records without altering older snapshots. A surcharge-relief bug at higher thresholds was corrected. A pure 80C scenario comparison runs without repository writes. Existing API clients must send `scope`.

50 backend tests and 24 Angular tests passed, and the Angular production build succeeded with two existing CSS warnings. Isolated PostgreSQL upgrade V4→V5 and fresh V1–V5 initialization succeeded; a synthetic V3 comparison's breakdown persisted and older history remained unchanged. No official calculator comparison was performed. Prepaid taxes, 80D, HRA, NPS, professional tax, independent fixtures for every threshold and complete UI/history breakdown remain incomplete. Phase 4 is not acceptance-ready; defer Phase 5.

## Phase 4 increment 4
Optional, explicitly confirmed TDS/advance/self-assessment inputs are separate from deductions. v4 computes the payable/excess from unrounded liability after credits and only then applies ₹10 rounding; omission remains unknown, and excess is not a guaranteed refund. V5 snapshots preserve both inputs and breakdown; old records remain unchanged. Dashboard history displays original snapshots and marks missing legacy detail. No V6 migration was required.

The Income Tax Department basic calculator was compared using four synthetic AY 2026–27 taxable-income scenarios; old and new outputs matched. It was not used to verify marginal relief, salaried standard deduction or prepaid tax. The independent matrix covers slab boundaries and surcharge rate-change thresholds but not all relief-cessation boundaries. Phase 4 remains not acceptance-ready; Phase 5 is deferred pending these checks.

Final increment 4 verification: 58 backend tests and 26 frontend tests passed; Angular production build passed with two pre-existing CSS budget warnings. Isolated PostgreSQL v4 prepaid snapshots and prior v3/v1/legacy records were readable after backend restart. A representative new-regime rebate-relief cessation fixture also passed. Official calculator verification remains limited to the four basic taxable-income cases in `docs/TAX_VERIFICATION.md`.

## Phase 4 independent verification gate

Increment 5 added a separately derived 49-case surcharge threshold/relief-cessation matrix, rebate/rounding and post-credit boundary tests, and non-persistent hypothetical scenarios. The official basic calculator also matched exact ₹50 lakh and ₹1 crore cases under both regimes. No production calculation semantics, rule version, migration or historical data changed. `docs/TAX_VERIFICATION.md` contains the source references, calculation method, expected/actual matrix and calculator limitations.

Decision: Phase 4 is accepted **only for the documented FY 2025–26 limited estimator scope**, not as filing-ready, certified, professionally validated, or a verification of user declarations. Phase 5 may begin with the same restrictions and must use the pure calculation path and total estimated liability, with conditional eligibility and evidence checks. Official basic calculator does not validate the marginal-relief or prepaid-credit cases; those use independently derived tests. Full browser workflow and unsupported deductions remain backlog items.

Increment 5 final execution: 64 backend tests passed (including 49 matrix rows within one test), 26 Angular tests passed, and Angular production build passed with two existing CSS budget warnings. No PostgreSQL migration/persistence run was required for this test-and-documentation-only increment. No previous history or user documents were changed.

## Phase 5 update — personalized recommendations

An authenticated, on-demand recommendation page now analyzes an explicitly selected, confirmed v4 calculation. It compares regimes and simulates conditional additional eligible 80C using the existing tax engine, without writing financial history. Legacy or incomplete snapshots are rejected; other shared-limit deductions must be explicitly absent. See [recommendation engine](docs/RECOMMENDATION_ENGINE.md) for sources and limitations. Backend: 72 tests passed; Angular: 29 tests passed; production build passed outside the sandbox (existing CSS budget warnings). Isolated PostgreSQL API verification passed for generation, simulation, isolation and unchanged history. Live browser interaction was subsequently verified; see the final integration update below. No migration was added.


### Phase 5 final integration update

Phase 5 live integration: synthetic browser registration, profile, manual estimate, recommendations and simulation were verified against PostgreSQL. The positive case produced ₹31,200; zero-benefit, exhausted and new-regime cases were verified. The old request-based endpoint now returns 410 for valid requests; clients must migrate. Phase 5 is accepted for the documented limited scope, subject to the remaining verification gaps in technical debt.

## Phase 6 increment 1 — partial, not accepted

One official AY 2026–27 HTML source was downloaded; 38 chunks were indexed into an isolated SQLite development index using real pinned MiniLM embeddings. Exploratory literal-term hit@5 was 7/10, not a relevance accuracy metric; three required terms were missing. The PostgreSQL 17 installation lacks pgvector. The source parser cannot yet reliably preserve table relationships or precise section references, and model token truncation is not controlled. No assistant endpoint, UI, LLM generation or personal-data transfer was added. Nine Python tests passed (six existing OCR and three RAG prototype tests). Phase 6 and the next phase are not acceptance-ready. See `docs/RAG_ARCHITECTURE.md`, `docs/KNOWLEDGE_BASE.md`, and `docs/RAG_EVALUATION.md`.

## Phase 6 increment 1B — partial, not accepted

A separate SQLite experimental hybrid retriever combines FTS5 and real dense embeddings. Token-length checks reject oversize passages, complex tables are excluded, and PDF pages can be inspected with page numbers. One official HTML source generated 82 passages; an official ITR-1 PDF was downloaded and inspected but not indexed. Forty tables were excluded. The ten-query literal-term diagnostic scored 5/10 for each of dense, lexical and hybrid; this is not a relevance score. FY filtering was checked on one unsupported year. Seventeen Python tests passed, including existing OCR tests. pgvector, independent held-out evaluation, robust table/PDF extraction and corpus sufficiency remain incomplete; no generation is ready. See the RAG documentation for measured limitations.

## Phase 6 increment 1C — partial, not accepted

Nine CBDT ITR-1 rows were extracted into source-linked records with pending human review; a separate research index contains nine real MiniLM embeddings. Default retrieval excludes pending records. Forty AI-prepared candidate questions (18 development, 22 held-out) were run against this tiny corpus, but they share evidence IDs across splits and are not independently human-labeled; results are diagnostic only. Twenty-two Python tests passed, including existing OCR tests. Docker daemon is unavailable and pgvector remains unverified. There are zero human-reviewed generation-ready evidence records; Increment 1 remains unaccepted. See the RAG documentation.

## Phase 6 increment 1D — review handoff, not accepted

Sixteen source-linked candidates are prepared and all remain pending human review. A CSV review workflow validates decisions, identity/date attestations, source checksums and corrections; a separate approved-only development index can be rebuilt by a trusted local operator. A blank independent evaluation worksheet and validation/freeze tooling exist. A conservative sufficiency prototype has synthetic conflict/incomplete tests but cannot authorize generation. Twenty-eight Python tests passed, including existing OCR tests. No human review, independent evaluation, pgvector insertion/search or generation occurred. Official statutory page downloads for 80CCE/288A/288B returned HTTP 403; see `docs/HUMAN_EVIDENCE_REVIEW.md` and `docs/PGVECTOR_SETUP.md`.

## RAG evidence correction update

The 16 AI-prepared candidates were corrected without human approval; two additional official guidance candidates were added. The corrected human-review worksheet has 18 pending records, zero approvals; original records and worksheet are preserved. Two unresolved items are blocked from approval. All five specifically requested statutory/deduction webpages returned HTTP 403 on direct access, so complete legal sections remain unverified. Thirty-one Python tests passed, including existing OCR tests. No grounded generation is enabled.

## Phase 6 increment 2A — infrastructure only

A disabled-by-default local Ollama provider adapter and synthetic-only grounded response/citation validation primitives were added. The real generation entry point remains unconditionally disabled, including for claimed approved input; no assistant API or UI was added. Forty-four Python tests passed, including prior OCR and review tests; provider behavior was mocked and no live model ran. Eighteen candidates remain pending, zero approved. Independent evidence review, validated sufficiency and claim-level citation support remain prerequisites. See `docs/LLM_PROVIDER_REQUIREMENTS.md`.

## Phase 6 increment 3A — safe integration

Authenticated assistant capabilities/chat and minimal owner-scoped calculation previews now connect Angular and Spring to a token-protected, loopback Python status endpoint. The endpoint only checks the configured approved index and never invokes a provider; generation remains disabled. Live synthetic browser/API verification used actual services and isolated in-memory H2, including empty-index abstention, routing, preview, cross-user denial and service failure. Backend 76, Angular 32 and Python 48 tests passed; Angular production build passed with existing CSS warnings. Ollama was reachable but had no installed models, so no live LLM test occurred. Eighteen real candidates remain pending; Phase 6 is not accepted. See `docs/ASSISTANT_INTEGRATION.md`.

## Phase 6 increment 2B part 1 — local synthetic test

Installed one `qwen2.5:0.5b` local model (397 MB) and made seven real adapter calls using isolated fictional fixtures. The model missed a required citation and ignored conflicting evidence; the validator rejected fabricated citations and uncited abstentions. Actual timings and results are in `docs/LOCAL_LLM_VERIFICATION.md`. Forty-eight Python tests passed. The application still denies real generation, all 18 candidates remain pending and the approved index remains empty; Phase 6 is not accepted.

## Priority evidence preparation

Six candidates are ordered first in `docs/review/HUMAN_EVIDENCE_REVIEW_PRIORITY.csv`; all 18 remain pending and the approved index remains empty. New-regime slab boundaries are explicit. The four requested statutory references were attempted but direct access returned HTTP 403; an offline checksum-verified staging command is available without automatic approval or indexing. A separate real Ollama call succeeded on a fictional kite fixture; previous multi-citation and conflict shortcomings remain. No tax answers were enabled.

## Phase 6 increment 2B part 2 — synthetic grounding comparison

Added a separate synthetic-only per-claim citation schema, fixed-code abstention and deterministic checks over fixture-provided claims. Real generation remains unconditionally disabled; all 18 real candidates are pending and no source has been human-approved. Actual local comparison used existing Qwen 0.5B and one downloaded Llama 3.2 3B model. Gate-blocked conflict/missing cases abstained, but 0.5B propagated an injected marker and 3B falsely abstained on answerable cases. Small AI-authored frozen tests are not independent tax evaluation. Sixty-one Python tests passed. See `docs/LOCAL_LLM_VERIFICATION.md` for counts, raw files and limits.

## Phase 3 final verification — 26 November 2026 (current decision)

Phase 3 is accepted for its documented scope. The actual browser workflow used synthetic data, Chrome/Playwright file-input assignment, real PaddleOCR and isolated PostgreSQL through calculation, recommendation, deletion, history, refresh and re-login. Real backend and OCR-service crashes were recovered and retried; a distinct actual connect timeout was classified and sanitized. Owner history survived backend restart and cross-user document/history access was denied. Backend 76, Angular 32, Python 61 passed; Angular production build passed with reduced nonblocking CSS warnings. The final verification report and limits are in [Phase 3 verification](docs/PHASE3_FINAL_VERIFICATION.md). This current decision supersedes older Phase 3 open-status entries above. Normal RAG tax-answer generation remains disabled.

## Phase 6 closure Increment A — 27 November 2026

Three locally supplied statutory PDFs have been checksum-staged; six priority candidates link those sources and three additional records are pending (21 total). No human decision was added; the original versions and approval guards remain. A separate experimental pgvector backend was tested against PostgreSQL 17 and real MiniLM with synthetic evidence, including restart persistence and SQLite comparison. The [review packet](docs/PRIORITY_EVIDENCE_REVIEW_PACKET.md), [source verification](docs/STATUTORY_SOURCE_VERIFICATION.md), and [pgvector verification](docs/PGVECTOR_INTEGRATION_VERIFICATION.md) document actual results and gaps. The Finance Act 2026 charging source was identified but local download returned 403; independent review, validated sufficiency and reliable grounded generation remain unresolved. Phase 6 is not accepted and real tax answers remain disabled.

Increment A final Python regression: 66 tests passed, including actual isolated pgvector integration; PostgreSQL lexical and hybrid queries were also exercised. No Spring Boot or Angular implementation/shared contract changed, so those suites were not rerun.

## Phase 6 final statutory source integration — 27 November 2026

Two user-supplied Gazette PDFs close the previously identified local-source gaps for the Section 16 clause (iii) amendment, AY 2026–27 final-assessment charging/cess, and the Finance Act 2026 s.161 correction to the Section 87A amendment. A new version links those sources to the six priority/relevant surcharge records; 21 records remain pending. Earlier versions and both unresolved approval guards remain. [Review checklist](docs/PRIORITY_EVIDENCE_REVIEW_CHECKLIST.md), [packet](docs/PRIORITY_EVIDENCE_REVIEW_PACKET.md) and [source verification](docs/STATUTORY_SOURCE_VERIFICATION.md) identify outstanding independent-review questions. No evidence was approved and tax-answer generation remains disabled; Phase 6 is not accepted.

Final source-integration Python regression: 71 tests run, 68 passed, three pgvector tests skipped because their isolated DSN was not configured. The final worksheet validated all 21 rows with zero approvals.

## Project-owner evidence self-review — 27 November 2026

The project owner `surya` confirmed six narrow FY 2025–26 evidence statements and four assessment fields. The existing validator and ledger contain six approved and 15 pending records; a dedicated SQLite index contains exactly those six. This is project-owner self-review, not independent professional validation. Six targeted hybrid retrievals found their corresponding record in the top five; ranking limitations and scope are in [review results](docs/review/PROJECT_OWNER_REVIEW_RESULTS.md). The existing unresolved guards and disabled generation remain. Phase 6 is not accepted.

## Phase 6 Increment B — 27 November 2026

An experimental six-category policy and ledger-bound SQLite/pgvector wrappers now fail closed on stale evidence. Six owner-approved records were synchronized into a dedicated isolated pgvector database, with real MiniLM and restart checks; 15 remain pending. Synthetic revocation was tested without modifying the genuine review. Development diagnostics and a blank independent-evaluator handoff are documented in [development results](docs/GROUNDED_ANSWER_DEVELOPMENT_RESULTS.md). Normal tax-answer generation remains disabled, owner review is not expert validation, and Phase 6 remains unaccepted.

Increment B final regression: 74 Python tests passed with actual isolated pgvector integration and no skips. The assistant status endpoint now requires configured candidate, source, worksheet and ledger paths; generation remains disabled.

## Phase 6 Increment C — 27 November 2026

An experimental default-off deterministic controlled evidence path now uses explicit scope declarations, owner-reviewed exact statements, source-specific citations, ledger-bound pgvector retrieval and a cooperative runtime publication lock. Live synthetic browser/API checks, isolated pgvector concurrency/revocation checks and saved-breakdown ownership checks were performed. Final suite results and limitations are in [pre-acceptance verification](docs/PHASE6_PRE_ACCEPTANCE_VERIFICATION.md). Six records remain project-owner-reviewed and 15 pending; LLM-generated tax answers remain disabled and Phase 6 is not accepted.

## Phase 6 Increment D — 27 November 2026

A transactional evidence-version manifest, PostgreSQL advisory coordination, read-only runtime role verification and five-second UI version rechecks harden the experimental assistant; synthetic browser revocation and outage invalidation were observed. Six project-owner-reviewed approvals and 15 pending records remain. See [security hardening](docs/PHASE6_SECURITY_HARDENING.md), [evaluation RC1](docs/PHASE6_EVALUATION_RELEASE_CANDIDATE.md), and [acceptance checklist](docs/PHASE6_ACCEPTANCE_CHECKLIST.md). Controlled mode remains default off; LLM factual generation is disabled; Phase 6 is not accepted.

Increment D final checks: 77 Spring Boot, 35 Angular and 86 Python tests passed (actual isolated pgvector integration); Angular production build passed with existing CSS warnings. The new manifest survived an isolated PostgreSQL container restart. See the security report for measured UI invalidation and the non-production trust boundary.


### Phase 6 final engineering follow-up (2026-11-27)

Single-worker PaddleOCR SIGTERM handler collision was reproduced and corrected; real active-inference and restart checks passed. A separate two-worker OCR probe lost a child and remains unresolved, as do potentially unbounded native inference shutdown and one semaphore cleanup warning. See [shutdown investigation](docs/PHASE6_SHUTDOWN_INVESTIGATION.md) from the repository root (or `PHASE6_SHUTDOWN_INVESTIGATION.md` within docs). RC2 awaits independent evaluation; no Phase 6 acceptance is claimed.


### Phase 7 dashboard increment (2026-11-27)

Owner-scoped saved-estimate dashboard analytics, matching regime comparison, native meter visualizations, year selection and explicitly confirmed deterministic insights were added. Verification is partial and Phase 7 is not accepted; see `docs/FINANCIAL_DASHBOARD.md` and `docs/PHASE7_VERIFICATION.md` for tests and outstanding work, including interactive charts, approved-salary deletion flow, query scalability and CSS warnings. Phase 6 independent evaluation and professional validation remain deferred; its earlier RC2 fingerprint must be refreshed for this changed worktree.


### Phase 7 final verification attempt (2026-11-27)

Interactive charts and accessible tables, bounded owner-scoped calculation and document pages, batched document salary lookup and indexes were added. Real PaddleOCR source deletion and retained history were verified with synthetic data; backend 81, Angular 38 and Python 89 tests passed and production build has no CSS budget warnings. Phase 7 remains **not accepted**: final visual/accessibility verification was interrupted by the locked Mac, the activity view is page-local rather than a complete globally ordered event stream, and cross-page regime matching and production-scale performance remain open. See `docs/PHASE7_VERIFICATION.md`. Phase 6 independent evaluation and professional validation remain deferred.


### Phase 7 unlocked browser follow-up

The locked-Mac visual blocker was resolved: final dashboard/documents viewport widths, visible document actions, upload keyboard focus, chart controls/table, and dashboard outage/retry were checked. Angular 38 tests and production build passed after the focus fix. Phase 7 remains not accepted because complete accessibility review, globally ordered activity, cross-page comparison and broader performance/concurrency verification remain open. See `docs/PHASE7_VERIFICATION.md`.


### Phase 7 academic acceptance closure

Phase 7 is accepted for its documented academic project scope after owner-scoped globally ordered current-record activity, cursor navigation, cross-page compatible regime matching and focused concurrent, accessibility and PostgreSQL checks. Final affected tests: Spring 84, Angular 38; production build passed. See `docs/PHASE7_VERIFICATION.md` for actual measurements and nonblocking limitations: no immutable deletion audit, no cross-request snapshot, potentially expensive candidate scans, no full WCAG/screen-reader or production-load certification. Phase 6 independent evaluation and professional validation remain deferred; controlled assistant defaults off and factual LLM generation remains disabled.


### Phase 8A initial implementation — not accepted

A conservative self-declared ITR-1 eligibility screen, authenticated versioned owner-scoped draft workspace, snapshot reconciliation, conditional document declarations and informational JSON export were added for FY 2025–26 / AY 2026–27. Official ITR field-level validation and a safe ready-for-user-review transition remain incomplete; all drafts intentionally remain incomplete or outside scope. See `docs/ITR_ASSISTANCE.md`, `docs/ITR_ELIGIBILITY_RULES.md` and `docs/PHASE8A_VERIFICATION.md` for source conflict, verification and remaining work. Phase 6 independent evaluation/professional validation remain deferred; no government filing or LLM factual generation was enabled.
