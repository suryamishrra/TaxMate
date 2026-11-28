# Phase 3 final verification — 26 November 2026

**Decision:** accepted for the existing documented Phase 3 scope. This is a synthetic end-to-end and recovery verification, not a tax-law certification or production-load test. Later project phases retain their separately documented restrictions. This update supersedes older Phase 3 open-status notes, which remain as historical records.

## Environment and method

Real Angular development server, Spring Boot, PaddleOCR FastAPI and an isolated PostgreSQL database `taxmate_p3close_20261126` on port 55439 were used. Flyway ran against this new database; files were stored under `/private/tmp/taxmate-p3close-uploads`. No shared database or existing uploads were reset. Test credentials and salary-slip information were synthetic. Chrome was driven through Playwright Core 1.56.1 installed under `/private/tmp`, using the actual hidden file input's `setInputFiles`; no direct API upload substituted for the browser journey. The browser log was split across runs because the test script initially waited for an HTML option to be visible; a separate final run used the actual logout control. These were test-selector issues, not application failures.

## Browser journey

Passed: synthetic registration and login; financial profile creation; Documents page and browser file upload; real PaddleOCR output; review and manual correction of FY and annual gross salary; approval; selection of approved salary; all scope declarations; comparison of both regimes and expanded old-regime breakdown; saving and viewing calculation history; generating an eligible personalized 80C scenario; deleting the source document; absence of approved document for new calculations; historical breakdown remaining after deletion and refresh; logout, login and persisted history. Verification of the review and comparison screens is captured in [OCR review](phase3-verification/ocr-review.png) and [tax comparison](phase3-verification/tax-comparison.png). The screenshot amounts are synthetic and do not independently validate tax-law accuracy.

## Actual process failures

Both experiments sent real synthetic documents to the running PaddleOCR service, observed the document in PROCESSING and an established TCP connection to the OCR service, then sent SIGKILL only to the identified isolated test process. Each used the same isolated PostgreSQL database and real OCR; neither was a manufactured stale row.

- **Backend crash:** PostgreSQL retained PROCESSING with attempt `2f5d9164-6dd0-4f21-9a2f-d7f5e2995cff`. After backend restart and the 60-second test threshold, document listing recovered it to FAILED with `Processing was interrupted. Please retry.` Retry claimed attempt `819246bf-ccaf-437f-8772-01c6514bfecb` and completed as REVIEW_REQUIRED (HTTP 200).
- **OCR-service crash:** the backend returned HTTP 502 with `OCR could not complete. Please retry later.`, persisted FAILED, and did not remain PROCESSING. After restarting the real OCR service, retry used a fresh attempt and completed REVIEW_REQUIRED (HTTP 200).
- **Late responses:** the existing controlled concurrency regression exercises attempt-identifier conditional updates so an old attempt cannot finish over a newer one. A genuinely late response arriving after a backend process was killed is not separately observed; the process-crash experiment and controlled test cover distinct circumstances.

The 60-second test threshold exceeded the configured 1-second connect plus 25-second response timeouts. Heartbeats protect active attempts; prolonged database outages, scheduler pauses and sustained production concurrency remain outside this run.

## Distinct connection timeout

A separately started backend on port 58081 used `OCR_SERVICE_URL=http://192.0.2.1:81` (reserved TEST-NET-1), a 1000 ms connect timeout and the isolated database/storage. A raw socket first confirmed a one-second timeout. Two synthetic OCR attempts each produced `ConnectTimeoutException` in the backend log (1.11 and 1.03 seconds), sanitized HTTP 502, and FAILED with a retryable message. Retrying the same document against the real OCR backend succeeded as REVIEW_REQUIRED. This was an actual network connection timeout, not connection refusal or an established response timeout; behavior depends on the test host's routing and may differ elsewhere. An attempted purely loopback full-backlog test instead produced a connection reset on macOS and is not counted as a timeout. Existing `DocumentServiceTests` separately cover unavailable/refused service, response timeout, malformed response and HTTP failure.

## Ownership and persistence

With the restarted backend and isolated PostgreSQL, a second synthetic user received 404 for another user's document metadata, download and delete; an unauthenticated document-list request received 403. Browser history survived deletion, refresh, logout/login and backend restart; the second user received 404 for the owner’s saved calculation. The backend automated ownership suite additionally covers profile and calculation isolation. This live PostgreSQL check does not claim exhaustive cross-user testing of every endpoint.

## Commands and results

- `./mvnw -DargLine="-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.14.2/mockito-core-5.14.2.jar" test`: **76 passed, 0 failed/skipped**. Includes workflow ownership, old/new tax engine, recommendations, OCR errors and late-attempt tests; automated suite uses its configured test database, not the isolated live PostgreSQL database.
- `npm test -- --watch=false --browsers=ChromeHeadless` in `frontend`: **32 passed** after CSS changes.
- `PYTHONPATH=ai-service/taxmate-ai /private/tmp/taxmate-rag-venv/bin/python -m unittest discover -s ai-service/taxmate-ai/tests -v`: **61 passed**, including OCR and RAG regressions.
- `NG_BUILD_MAX_WORKERS=1 npm run build` in `frontend`: **passed** after CSS changes. The restricted sandbox prevented Karma from binding and produced Angular exit 134; execution outside that sandbox passed. The final build still has two nonblocking component CSS warnings: dashboard 5.79 kB vs 4.00 kB (previously 6.30 kB), documents 4.98 kB (previously 7.96 kB). No budget was increased.
- PostgreSQL integration: actual browser workflow, crash/restart/retry, document ownership and timeout/retry checks described above were executed on the isolated database. They are live integration experiments, not an additional automated test-suite count.

Unused component selectors were removed without intended visual changes. Remaining CSS warnings, broader visual regression checks, network-fault variability, prolonged-heartbeat interruption and production-load behavior are nonblocking technical debt. Normal RAG tax-answer generation remains disabled; no review approvals, tax rules, migrations or Phase 7 features changed.
