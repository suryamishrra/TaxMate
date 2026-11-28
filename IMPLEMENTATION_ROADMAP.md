# Implementation roadmap

## Phase 8A next verification — 27 November 2026

Finish the outstanding isolated-browser cases in [Phase 8A verification](docs/PHASE8A_VERIFICATION.md), including actual summary download, unsupported and incomplete cases, unknown prepaid inputs, cross-user rejection and keyboard/error recovery. Review the documented 112A threshold conflict only for any future expansion beyond the current no-capital-gains scope. Do not treat internal readiness as official form validation or begin GST on the basis of this partial verification.


1. Security and reliability: constrain token transmission, audit authentication and ownership with integration tests, fix reproducible build/test setup, secure file storage and deployment configuration; design retention and audit logging.
2. Core flow: connect profile editing, establish persistent local setup, verify upload → OCR → review → approval across restarts and users; improve field-specific OCR with traceability and explicit periods.
3. Tax engine: independently verify FY rules from official sources, separate versioned rule sets, add boundary and integration tests, preserve rule versions and implement supported comparison.
4. Connect saved recommendations and dashboard to real records, with eligibility and limitations.
5. Implement source ingestion, temporal retrieval, citations and grounded assistant; deterministic engine remains responsible for arithmetic.
6. Separate GST and compliance domains with verified configurable sources; then evidence-based ML only when data and evaluation are available.
7. Production: migrations, PostgreSQL verification, CI, containerization, monitoring, security testing, backup and recovery.

First files: `frontend/src/app/interceptors/auth.interceptor.ts` and its spec (restrict token destination); then `frontend/src/app/app.routes.ts`, `frontend/src/app/pages/profile/`, `frontend/src/app/services/api.service.ts` for profile workflow. Review `pom.xml` and test execution for the Java agent issue before altering build configuration. Preserve existing user modifications.

## Next incremental task
Implement and verify safe, user-scoped document deletion with an explicit policy for approved data, calculation history, filesystem/DB failure recovery and concurrent operations. Then exercise the real OCR flow and restart persistence using an isolated database and sample documents; run PostgreSQL integration checks. Resolve the frontend build process abort and run Karma outside the restricted port environment before calling the UI verified.

## Phase 3 follow-up
1. Implement versioned PostgreSQL migrations on an isolated copy, including OID/LOB data and existing schema baselining; prove backup and restore before production adoption.
2. Design deletion with durable cleanup/retry, atomic OCR state transitions and explicit retention of calculation snapshots, then implement and test failure/concurrency cases.
3. Complete browser-driven end-to-end testing, PostgreSQL server restart, real OCR ambiguous and failure scenarios, and production-like security testing.

## Immediate remaining Phase 3 work
Implement and verify deletion with owner-scoped locking, OCR concurrency exclusion, durable file cleanup/retry and an explicit policy for retaining historical calculation snapshots; do not delete personal files until crash recovery is tested. Then complete a real browser journey, service-failure tests and CSS cleanup. Verify Flyway adoption on a restored copy before using an existing database. Phase 4 should begin only after these checks and focus on a versioned, independently verified deterministic tax engine.

## Remaining Phase 3 checks
Complete a real browser journey including deletion and refresh, add response-timeout and malformed OCR-response tests, and implement recovery for interrupted OCR without allowing a still-running worker to race deletion. Add an explicit tax-rule version identifier to calculation snapshots when the tax engine is versioned. Existing database adoption must still be rehearsed on a restored copy.

## Outstanding verification
Complete the browser upload-through-deletion journey with a browser that supports its file chooser, test a real killed worker and a distinct connection timeout, and assess heartbeat behavior during long database outages or scheduler pauses. Capture synthetic screenshots if useful. Phase 3 remains open until those checks pass.

## Phase 4 remaining
Implement and independently verify statutory rounding, all slab and relief boundaries, explicit taxpayer conditions and unsupported-income rejection, complete rule-based orchestration, detailed breakdown, and prepaid-tax separation. Add approved-document comparison and frontend history details. Verify new and legacy snapshot persistence and upgrades with integration tests, and perform independent official-calculator comparison. Do not mark Phase 4 complete or use its estimates as filing-ready until those checks pass.

## Phase 4 remaining after increment 2
Enforce taxpayer age/residency/income scope end-to-end, add transparent backend-generated slab and separate relief breakdowns, independently verify surcharge/87A and rounding boundaries, model prepaid taxes without double counting, and design evidence-based 80D/NPS/HRA inputs before claiming support. Add dynamic capabilities and complete scenario/persistence integration testing. Defer Phase 5 until these are addressed.

## Remaining Phase 4
Implement confirmed prepaid-tax credits and payable/excess treatment with section 288B at the appropriate post-credit stage, and persist original inputs/results. Add independently derived fixtures around every slab, rebate and surcharge threshold and compare representative results with an official calculator if accessible. Finish history breakdown UI, capability-driven form and completeness tests. 80D may follow only once eligibility inputs and boundaries are independently verified. Phase 5 remains blocked on the supported estimator acceptance criteria.

## Phase 4 acceptance work remaining
Complete independent fixtures at relief-cessation points and below each surcharge boundary, verify rounding/cess interactions, and compare marginal-relief and salaried/prepaid examples against an appropriate official calculator where possible. Validate historical snapshot display end-to-end and run additional cross-user and rejected-document regression cases. Do not mark Phase 4 accepted until the documented criteria are met.

## Phase 4 verification gate outcome

Increment 5 passes the documented limited-estimator gate. Phase 5 may begin as a conditional rules-based recommendation engine using the existing non-persistent tax calculation and total estimated liability; it must not imply filing eligibility or guaranteed savings. Keep unsupported tax categories and prior end-to-end browser limitations explicit. Optional future verification includes additional official advanced-calculator comparisons and professional review.

## Phase 5 verification status

Implemented owned-snapshot recommendation generation, conditional regime comparison and 80C simulation, frontend integration and regression tests. Live PostgreSQL API verification passed. The subsequent live browser integration and acceptance update appears below. No RAG capability was added.


### Phase 5 final integration update

Phase 5 is accepted within its documented estimator scope following the live browser and PostgreSQL checks. Phase 6 may be planned separately; no RAG implementation was started.

## Phase 6 increment 1 status

Real model download, local embedding generation and exploratory retrieval have been exercised. Before increments 2–4, improve source extraction and table/token handling, curate additional applicable sources, create independently labeled held-out evidence and measure real retrieval quality, and enable pgvector on an isolated PostgreSQL instance. Then implement grounded provider integration and authorized application mediation, and evaluate live generation. Phase 6 remains incomplete.

## Phase 6 increment 1B status

Experimental hybrid retrieval exists but Increment 1 is not accepted: repair and independently review complex tables and source context, incorporate reviewed official FY-specific evidence, create and freeze the required independently labeled held-out evaluation, and verify pgvector insertion/search on isolated PostgreSQL. Do not begin LLM generation until evidence sufficiency is established.

## Phase 6 increment 1C status

Nine candidate CBDT filing-validation records and a 40-question AI-authored diagnostic set now exist, but neither is independently human-reviewed. Before Increment 2, obtain independent review of selected source records, expand and verify missing statutory topics, prepare a genuinely independent held-out evidence benchmark, implement tested sufficiency/conflict/clarification handling, and verify isolated pgvector. No generation-ready topic is declared.

## Phase 6 increment 1D handoff

A project reviewer must inspect and attest candidate evidence using `docs/HUMAN_EVIDENCE_REVIEW.md`; independently authored evaluation questions must be created and frozen according to `docs/RAG_EVALUATION_GUIDE.md`. Resolve documented source gaps and verify pgvector in an isolated environment before accepting retrieval. Do not begin live grounded generation with the current empty approved corpus.

## Increment 2A infrastructure

Provider abstraction, local-only adapter and synthetic fail-closed tests are implemented; actual generation remains disabled. Before any enablement, complete independent evidence review and source validation, a defensible sufficiency/conflict policy, citation-support evaluation, live synthetic provider verification and secure authorized application integration. Do not equate infrastructure tests with tax-answer readiness.

## Phase 6 increment 3A status

Safe application navigation, chat-style abstention and authorized saved preview are integrated; no actual generated tax answers are enabled. Complete independent review of applicable evidence, verified provenance/sufficiency, a real synthetic Ollama smoke test after resource review, independent retrieval/answer evaluation, and secure production deployment design before considering generation or Phase 6 acceptance.

## Phase 3 closure — 26 November 2026

The previously listed browser, process-crash and connection-timeout checks are complete for the isolated synthetic environment; Phase 3 is accepted within its documented scope. See [verification report](docs/PHASE3_FINAL_VERIFICATION.md). Remaining nonblocking work includes broader visual regression, testing long database interruptions and production load, and reducing the two remaining CSS budget warnings without increasing budgets. Later phases remain subject to their own acceptance gates; do not infer that RAG generation is enabled.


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
