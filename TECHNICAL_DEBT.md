# Technical debt and risks

## Phase 8A residual verification — 27 November 2026

The final browser scenario matrix and download-event capture are incomplete; see [verification](docs/PHASE8A_VERIFICATION.md). Draft updates use optimistic locking but do not retain immutable revision history. Readiness reconciles user declarations with saved estimates, not government records, and does not validate every notified ITR field. Official sources differ on whether qualifying section 112A gains are excluded from the ₹50 lakh threshold; all capital gains are outside the implemented preparation scope. Independent tax-professional validation and Phase 6 evaluation remain deferred.


- JWT in localStorage is accessible to injected scripts; no revocation, refresh lifecycle, rate limiting or recovery. Route guards are absent; backend remains the authorization boundary.
- Interceptor originally sent bearer tokens to every Angular HTTP destination; restrict to configured API and maintain this alongside backend URL configuration.
- OCR salary parser can assign net/basic amount to gross; fields lack per-field confidence, page provenance, history and document-specific schemas. It must not be treated as verified data.
- Synchronous OCR consumes request threads; no durable queue, concurrency controls or documented retry policy. Review/re-extraction state transitions need integration and concurrency tests.
- Local file storage has no documented access controls, encryption, retention/deletion or orphan cleanup on database failure. No database migration framework; default H2 loses data on restart.
- FY 2025–26 calculations cover a constrained resident individual scenario; legal accuracy and unsupported cases need independent official-source review. No versioned rule data or full regime comparison.
- Profile, recommendation, RAG, GST and compliance frontend workflows incomplete. URLs hard-coded; README and `docs/architecture.md` are stale.
- Limited cross-user API, persistence and full workflow coverage; backend test agent initialization fails in this environment. Angular build initially aborted; investigate environment and rerun.
- Several production classes are compressed into single lines, hindering maintenance. Sensitive data handling and logs need a comprehensive audit. `DocumentService.java.bak` is stale and should not be mistaken for active code.

## Workflow update
- Document delete remains unavailable. Define retention and historical calculation references before implementing filesystem/database deletion, including recovery from partial failure.
- Gross salary is deliberately not prefilled from OCR into the approval form, including legacy OCR results. Field parsing still has no per-field confidence, layout understanding or period detection and needs real-document tests.
- Real OCR, browser interaction, restart persistence and PostgreSQL remain unverified. MockMvc review testing injects a stored review result rather than running OCR.
- Angular `ngc` and spec TypeScript pass, but the Angular bundler still aborts with 134 even with limited workers; root cause unknown. Karma is blocked by sandbox port binding. Profile UI tests are written but not executed.

## Phase 3 findings
- PostgreSQL OID-backed `@Lob` reads need transaction boundaries; repository query fix was exercised manually, but a repeatable PostgreSQL integration test remains needed. Hibernate schema update is unsafe for production and migrations are not configured.
- A synthetic corrupt PDF returned OCR HTTP 500; distinguish invalid document errors from internal errors. Actual OCR timeout, unavailable service, concurrent processing and ambiguous real-image handling remain unverified.
- Browser end-to-end flow and safe deletion remain incomplete. Two Angular component CSS budget warnings remain. Sandbox build exit 134's exact mechanism remains unknown despite successful outside-sandbox build.

## Completion update
Flyway V1 now works on a fresh isolated PostgreSQL database and rejects an unknown non-empty schema. Existing-data baselining and upgrade are not yet verified; automatic Hibernate updates remain limited to the default H2 setup. Deletion remains absent because concurrent OCR, durable cleanup and the retention policy have not been implemented. Browser end-to-end and OCR timeout/unavailable paths remain untested. The two CSS budget warnings remain.

## Deletion implementation limitations
Deletion uses a durable `DELETING` state and manual retry; there is no automatic background cleanup. A nonempty directory, permission problem, or database/LOB failure requires remediation and retry. PostgreSQL V2 unlinks OCR large objects on document removal, but backup retention and pre-existing orphan large objects are not erased by this mechanism. A process crash during OCR can leave `PROCESSING` stuck; do not manually reset it while a worker may still run. Browser E2E, OCR response-timeout/invalid-response scenarios and explicit rule-version snapshots remain outstanding. CSS budget warnings remain.

## OCR recovery limits
V3 uses a 10-second local heartbeat and lazy recovery; long GC/scheduler pauses or database outages longer than the configured stale threshold can expire an otherwise active request. Late results are rejected, but the OCR service may still consume resources. An interrupted worker was simulated in PostgreSQL rather than killed during real OCR. A separate connection-timeout test and full browser workflow remain outstanding. In-app browser file chooser timed out during synthetic upload.

## Phase 4 limitations
Tax calculation still rounds intermediate amounts to whole rupees instead of the complete 288A/288B sequence; resident/age/income conditions are assumptions rather than validated inputs. Surcharge and some constants remain in the service, and the slab method is tied to FY 2025–26. No independently verified full-boundary fixtures, prepaid tax, explicit rule version for old records, or approved-salary comparison UI exists. Additional deductions and exemptions are unsupported. The registry version identifies this limited estimator and is not an official certification.

## Increment 2 update
The estimator uses ₹10 rounding for taxable income and estimated liability, but prepaid tax, interest and actual payable/refund are not modeled; no claim of complete filing computation is made. Age/residency/ordinary-income eligibility remains assumed, not enforced. Expanded deductions, complete breakdown, independent surcharge/relief fixture coverage and official-calculator comparison are pending. Existing documentation that describes whole-rupee-only rounding is historical; current rules are in `docs/TAX_RULES.md`.

## Increment 3 limitations
Required scope confirmations are user assertions rather than independent eligibility determination; all legacy API clients must supply them. Full statutory boundary coverage, official-calculator cross-check, prepaid credits and post-credit rounding are not implemented. 80D, HRA, NPS and professional tax remain unsupported. The structured breakdown is persisted only for v3 records and not yet fully displayed in history. Prior documentation describing scope as unconfirmed and surcharge higher-threshold behavior describes earlier estimator versions.

## Estimator v4 limitations
Prepaid inputs are user-confirmed; the application cannot verify annual completeness or detect duplicated credits across categories. Interest, penalties and filing adjustments are excluded. Official basic-calculator checks cover four already-taxable-income cases, not marginal relief or prepaid credit calculations. The independent statutory matrix is not yet exhaustive. Prior statements that prepaid tax is unsupported describe earlier estimator versions; see `docs/TAX_VERIFICATION.md` for the current scope.

## Increment 5 verification outcome

The v4 limited estimator passed the independent high-income threshold/cessation, rebate, rounding, credit and hypothetical fixtures documented in `docs/TAX_VERIFICATION.md`. Official calculator basic-mode comparisons do not cover marginal relief or prepaid credits. User declarations, 80C shared-limit eligibility and prepaid completeness are not independently verified; interest, penalties and unsupported income/deductions are excluded. The result is not filing-ready or professionally certified. Previous statements that relief-cessation fixtures are entirely absent refer to earlier increments.

## Phase 5 follow-ups

* The main Angular recommendation journey was verified against the live backend and PostgreSQL; component tests use spies. Additional error-state browser coverage remains below.
* The prior request-based `/api/tax/recommendations` route is retired for valid requests (HTTP 410); clients must migrate to the owned-snapshot API.
* Only FY 2025–26 v4, the supported taxpayer scope, and explicitly confirmed absence of other shared-limit deductions are supported. Eligibility and regime election cannot be independently established.
* Sandboxed Angular build exits 134; unrestricted build succeeds with pre-existing dashboard and document CSS budget warnings.


### Phase 5 final integration update

Phase 5 acceptance follow-ups: the saved-calculation selector gives multiple same-day calculations identical labels; review inputs after selection. Full browser checks for legacy snapshots, backend outage and expired sessions were not completed in this run; backend/unit coverage remains separate. The retired legacy recommendation endpoint returns 410 for valid requests, a breaking change for its clients. Existing dashboard and document CSS budget warnings remain.

## Phase 6 prototype limitations

The local SQLite development index is not production pgvector. Source extraction loses some text and table structure, section/page provenance and applicability metadata are incomplete, model token truncation is uncontrolled, and retrieval is uncalibrated. The 7/10 literal-term smoke test is not a relevance metric. Forty to sixty independently sourced evaluation items and a held-out set are missing. No provider key was configured and no live LLM answers, citation validation, user context, assistant APIs or UI were implemented or verified. No Phase 6 acceptance is claimed.

## Phase 6 increment 1B follow-up

The hybrid index excluded 40 complex HTML tables and retains unrelated navigation/list fragments. The ITR-1 PDF is inspection-only, and precise citation-level provenance and legally sufficient evidence are not established. The 10-query 5/10 literal diagnostic is not relevance evaluation; 40–60 independently labeled items and held-out metrics are missing. PostgreSQL pgvector remains unavailable and untested. Filtering and refusal statuses are preliminary, not conflict detection or proof of applicability. Increment 1 and generation readiness remain unaccepted.

## Phase 6 increment 1C limitations

All nine curated records remain pending human review and come from filing validation guidance, not comprehensive statutory evidence. The AI-authored 40-question candidate split shares evidence rows and is not independently labeled. Retrieval always reports insufficient evidence; ambiguous and conflicting cases do not yet receive complete differentiated handling. No generation-ready topic, production database integration or pgvector verification exists. Docker CLI is installed but its daemon socket is unavailable. See `docs/RAG_EVALUATION.md`.

The exact-question ambiguity guard was added after observing a candidate held-out example; the non-answer split is therefore contaminated and needs replacement by a newly authored independent test set.

## Phase 6 increment 1D limitations

Sixteen AI-prepared candidate records have zero genuine human approvals. Table text is a locator, not a verified structured rule; legal coverage and 288A/288B, rebate marginal relief and eligibility gaps persist. CSV review is a trusted local process without identity authentication; previously built indexes do not auto-invalidate. Sufficiency uses caller-supplied synthetic claims and never authorizes generation; conflict and numerical completeness have not been independently validated. The independent evaluation worksheet is blank. pgvector is untested, and direct official statutory downloads returned HTTP 403.

## AI evidence correction follow-up

Obtain and review complete applicable sections 16, Finance Act 2025 section 20, 288A and 288B and official deduction guidance; direct requests returned HTTP 403. Review all 18 corrected/supplementary candidates independently. Resolve the self-assessment validation date and higher-threshold surcharge marginal-relief reference liability before removing their approval guards. Historical FY/AY applicability and special-rate exceptions remain subject to human verification.

## Increment 2A generation limitations

Real generation is unconditionally disabled. The Ollama adapter has not been tested against a live server or model; no model is installed in this environment. Synthetic response tests validate citation identifiers, not claim-to-source entailment or factual accuracy. Prompt injection remains an open risk, source URLs/checksums are input metadata rather than independently reverified by the response validator, and no user authorization, privacy consent, conversation handling or assistant endpoint exists. The 18 real evidence records are pending and independent evaluation is absent.

## Phase 6 increment 3A limitations

The assistant is a status/navigation interface, not an operating tax-answer LLM. The internal SQLite check trusts local index labels and does not revalidate the review ledger. Python endpoints require loopback deployment plus a shared secret; multi-host transport/security needs design. Provider configuration does not establish model availability. Ollama had no installed models during verification. Citation support/answer quality, human evidence approvals and PostgreSQL pgvector remain unverified. Live application test used isolated in-memory H2 rather than PostgreSQL.

## Increment 2B local diagnostic findings

The tested 0.5B local model ignored one conflict and omitted a citation for a second factual claim. The parser rejects natural-language abstentions that have empty citation lists unless the answer is also empty. The diagnostic is not a claim-level support verifier and its one injection case is not a security evaluation. No actual tax answers should be enabled until independent evidence review, sufficiency/conflict and citation-support validation, and independent evaluation are complete.

## Priority review follow-up

The six priority records require independent human review. The section 16, 80CCE, 87A and Finance Act 2025 section 20 links are unacquired references; obtain authentic sources, compare checksums and review applicable amendments before relying on them. The local source importer only stages bytes and a receipt; it does not establish provenance, link the source into approved evidence or invalidate existing indexes automatically. Unresolved self-assessment and surcharge-relief candidates remain blocked.

## Increment 2B Part 2 synthetic grounding limitations

The synthetic pre-gate depends on test-provided required fields and explicit claim values; it does not detect arbitrary real-world semantic conflict, establish approved evidence, or prove source applicability. Claim-level citation IDs and union coverage cannot prove entailment. One 0.5B response propagated an injected marker; 3B over-abstained on all four answerable provider calls in the new eight-case split. One early test split was viewed before a validator fix and is contaminated; the later frozen split is AI-authored and not independent. The actual app remains disabled pending human evidence review, independent evaluation and validated sufficiency/claim-support safeguards.

## Phase 3 closure residuals — 26 November 2026

The browser upload workflow, actual isolated backend/OCR process crashes and a distinct actual connect timeout are now verified; earlier open notes are historical. The dashboard and document component CSS remain over the 4 kB warning budget (5.79 and 4.98 kB respectively) after removing unused selectors. Broader visual regression, extended database outages/scheduler pauses and production concurrency/load were not tested. Old-attempt rejection is covered by controlled database tests, not a separately observed late response from a killed backend. See [final verification](docs/PHASE3_FINAL_VERIFICATION.md).

## Phase 6 Increment A residuals

The 21 statutory candidates require real independent human review; source checksums do not establish authenticity. Obtain and verify Finance Act 2026 AY 2026–27 charging and cess text locally, section 16(iii) amendment chain, consolidated s.87A footnotes and remaining self-assessment/surcharge relief/regime-election provisions. Pgvector sync is manual and trusted-local: existing indexes remain stale until rebuilt, reviewer identity is an attestation, and a deployment needs access controls, backups and revocation automation. Synthetic backend comparison is not tax-retrieval evaluation. Phase 6 and generated tax answers remain blocked by evidence review, sufficient coverage, grounded-answer reliability and independent evaluation.

## Final statutory-source update

The previously missing local Finance Act 2026 final-assessment source and 2025 s.16(ia) amendment source have been supplied and checksum-staged. Source authenticity, statutory applicability and 87A/surcharge threshold details still require independent human review; the self-assessment and surcharge-relief guards are unchanged. Refer to [statutory source verification](docs/STATUTORY_SOURCE_VERIFICATION.md) and the [review checklist](docs/PRIORITY_EVIDENCE_REVIEW_CHECKLIST.md). Real generation remains blocked pending review, sufficiency policy and independent quality evaluation.

## Project-owner review limitation

Six source-linked records have project-owner self-review, not independent professional review; 15 remain pending. The dedicated approved index requires a verified manual rebuild after review/source changes; query ranking, sufficiency, conflict handling and independent evaluation remain unvalidated. Generation remains disabled. See [review results](docs/review/PROJECT_OWNER_REVIEW_RESULTS.md).

## Increment B limitations

The scope policy requires explicit trusted declarations and conflict input; it cannot classify arbitrary natural language or discover semantic conflicts. Raw retrieval functions remain research-only; cross-file/database atomic revocation, trusted reviewer identity, index tamper resilience and deployment security remain unresolved. PostgreSQL lexical retrieval missed three of six hand-authored topic queries. Strict copying rejected every synthetic model output; it does not establish language-model reliability or legal correctness. Independent evaluation and verified sufficiency remain prerequisites for tax-answer generation.

## Increment C remaining security/evaluation work

Evidence locking is cooperative and single-host: out-of-band writers and already delivered client content are not instantaneously revoked. Angular expires displayed controlled responses after 30 seconds, not immediately. Semantic conflict detection and unrestricted natural-language classification are not solved. Administrative review permissions, production transports, multi-host atomic publication, independent professional source verification and independent evaluation remain necessary. See [runtime verification](docs/RAG_RUNTIME_SECURITY_VERIFICATION.md).

## Increment D residuals

Versioned manifest and managed locks strengthen consistency but do not protect against privileged admins, uncooperative writes or coherent rollback of old files and databases. Cross-filesystem publication is not intrinsically atomic; runtime OS read-only permissions and authenticated review administration require deployment design. Browser version refresh has a configured five-second interval and two-second timeout plus scheduling/network delay, not instantaneous revocation. Pattern-based intent, structured fact pinning and small development tests are not semantic conflict detection, independent legal review or independent evaluation. See [security hardening](docs/PHASE6_SECURITY_HARDENING.md).

During Increment D's intentional Python-service outage test, the isolated Uvicorn/PaddleOCR process exited 139 after SIGTERM; investigate shutdown stability separately. An earlier isolated process also exited 137 during concurrent test execution, cause unconfirmed.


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
