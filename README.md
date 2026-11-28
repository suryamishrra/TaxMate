# TaxMate

TaxMate is a presentation-ready tax-assistance prototype. Spring Boot owns authentication, data, deterministic calculations and business rules. The optional FastAPI service is reserved for OCR.

## Structure

- `src/main/java`: Spring Boot API (the current backend root; it can be moved into `backend/taxmate-backend` without changing package boundaries)
- `frontend/taxmate-frontend`: Angular client starter
- `ai-service/taxmate-ai`: OCR service prototype
- `docs`: design and demo notes

## Run the backend

Requires Java 21. For an immediate demo it uses a local H2 file database; no credentials are committed.

```bash
./mvnw -Dmaven.repo.local=.m2 spring-boot:run
```

Open Swagger at `http://localhost:8080/swagger-ui/index.html`. For PostgreSQL, create a database, copy `.env.example` values into your environment, and run with `SPRING_PROFILES_ACTIVE=postgres`.

## Run the Angular client

```bash
cd frontend/taxmate-frontend
npm install
npm start
```

It runs at `http://localhost:4200`. The initial dashboard provides real registration/login and tax-estimate calls; use Swagger for the full profile/document/OCR verification workflow during this iteration.

## Run OCR prototype

```bash
cd ai-service/taxmate-ai
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt
uvicorn main:app --reload --port 8000
```

The prototype returns review-required output rather than asserting accuracy. Wire PaddleOCR into `main.py` for controlled sample documents.

## APIs

- `POST /api/auth/register`, `POST /api/auth/login`
- `GET|POST|PUT /api/profile`
- `GET|POST /api/documents`, `POST /api/documents/{id}/extract`, `GET /api/documents/{id}/download`
- `POST /api/tax/calculate`, `POST /api/tax/recommendations`
- `GET /api/dashboard`

All endpoints except auth and Swagger require `Authorization: Bearer <token>`.

## Test

```bash
./mvnw -Dmaven.repo.local=.m2 test
```

The estimate uses a deliberately limited, documented old-regime individual slab model with a capped entered deduction. It is not filing software or professional tax advice.



##frontend

cd ~/Desktop/taxmate/frontend
npm start




##backend

cd ~/Desktop/taxmate
./mvnw spring-boot:run



##pyhton module 

cd ~/Desktop/taxmate/ai-service/taxmate-ai
python3 -m uvicorn main:app --reload --port 8000
## Current local setup and verification

The frontend directory is `frontend` (the earlier `frontend/taxmate-frontend` path is outdated). Use Java 21, a compatible Node version, and the pinned Python dependencies. Default H2 is **in memory**; data does not survive a backend restart. `dev` supplies a development-only JWT secret but does not make H2 persistent. The PostgreSQL profile requires an existing database and environment variables, for example:

```bash
export SPRING_PROFILES_ACTIVE=postgres
export DB_URL='jdbc:postgresql://localhost:5432/taxmate'
export DB_USERNAME='your_database_user'
export DB_PASSWORD='your_database_password'
export JWT_SECRET='replace-with-a-unique-random-secret-of-at-least-32-characters'
export DOCUMENT_STORAGE_PATH='./uploads'
./mvnw spring-boot:run
```

Retain and back up both the database (including PostgreSQL large objects) and document storage. Do not use real personal data in test accounts. The following are separate terminal commands:

```bash
cd frontend
npm install
npm run build
npm test -- --watch=false --browsers=ChromeHeadless
npm start
```

```bash
cd ai-service/taxmate-ai
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
python -m uvicorn main:app --port 8000
```

Run backend tests using `./mvnw test`; if Java 21 blocks Mockito self-attachment, configure the Mockito Java agent for the locally resolved version. In this environment `./mvnw -DargLine="-javaagent:$HOME/.m2/repository/org/mockito/mockito-core/5.14.2/mockito-core-5.14.2.jar" test` passed. Run parser tests with `python3 -m unittest discover -s ai-service/taxmate-ai/tests -v`.

### PostgreSQL migrations and existing databases

The PostgreSQL profile now enables Flyway and Hibernate schema validation. On a new, empty PostgreSQL database, Flyway applies `V1__initial_schema.sql`; H2 remains isolated from the PostgreSQL migrations. `baseline-on-migrate` is disabled: startup intentionally fails on an existing non-empty database without Flyway history. Do not enable automatic baselining or point the new configuration at an existing database without checking it.

For an existing database: first back up and restore-test the database **including PostgreSQL large objects**, and back up document storage. Restore to an isolated copy. Compare its schema, constraints, indexes, data types and large-object mappings against V1; account for any drift with reviewed migration scripts. Only after independent validation should an operator explicitly baseline that copy at version 1 using an appropriately configured Flyway CLI and test upgrades, application validation and data recovery. Repeat the reviewed process for production with a rollback plan. No automatic upgrade of unknown existing schemas is provided. Never drop or reset an existing schema to make startup succeed.

The OCR service validates PDF and image structure before inference; corrupt input receives a client error, while inference failures remain server errors. Document deletion is not implemented. The browser end-to-end journey and deletion remain outstanding.

### Deleting documents

The Documents page asks for confirmation. `DELETE /api/documents/{id}` requires the owner; it returns 204 after cleanup, 409 during OCR and 404 for missing or another user's document (including repeated completed deletions). A cleanup error leaves a `DELETING` retry entry: the source is unavailable for download, OCR, approval or calculations, and the user may retry after the underlying storage problem is fixed. Successful cleanup removes the file, document/OCR data and approved salary. Existing calculation snapshots and their source ID are retained; their financial inputs remain personal data and are not deleted by this operation. Backups have separate retention requirements.

PostgreSQL Flyway V2 adds transactional cleanup of OCR large objects when a document is deleted. Restore-test migrations and existing schema adoption before using real data. OCR processing interrupted by a process crash currently has no automatic recovery; investigate before resetting its status.

### OCR recovery and testing

`OCR_CONNECT_TIMEOUT_MS` (default 3000) and `OCR_RESPONSE_TIMEOUT_MS` (default 30000) control the OCR client. `OCR_STALE_PROCESSING_MS` defaults to 180000, must be at least 60000 and greater than the sum of those timeouts. Set it above expected OCR duration, database interruptions and scheduler pauses. Active workers heartbeat every 10 seconds. Listing documents or retrying extraction recovers stale attempts as FAILED; there is no background recovery worker. Attempt IDs prevent a delayed response from overwriting a later attempt. Flyway V3 must be applied before using the PostgreSQL profile; follow the existing-database adoption steps above.

For browser verification start PostgreSQL, the backend, Python OCR and Angular using the setup above; open `http://localhost:4200` (the default CORS origin). Use a synthetic salary slip and test account. The in-app browser's file chooser timed out in this environment, so upload-through-deletion browser verification remains pending. The real OCR API workflow was verified separately.

## Tax calculation scope

The FY 2025–26 prototype assumes a resident individual under 60 with ordinary slab-rate income. It requires users to confirm those conditions, but cannot independently verify them, and is not a filing calculation. It supports a user-verified 80C amount in the old regime, limited standard deduction, basic slab/rebate/surcharge/cess estimates and manual old/new comparison. Special-rate income, senior-specific slabs, other exemptions and prepaid tax are not calculated. Income and estimated liability are rounded to the nearest ₹10 after ignoring paise; prepaid tax and filing adjustments are not modeled. Review [tax rule documentation](docs/TAX_RULES.md) before using results.

`GET /api/tax/capabilities` describes the current scope. `POST /api/tax/compare` takes the same FY, gross income, salary income and deduction fields as calculation, without a regime, and saves both estimates. V4 adds versioned input snapshots to new records; existing records remain legacy. Back up and verify existing PostgreSQL migration history before applying V4.

The approved-salary comparison endpoint is `POST /api/tax/approved-salary/{documentId}/compare`; it requires an owner-approved document, explicit annual salary confirmation, other ordinary income, deductions and financial year. Calculation version `FY2025-26-estimate-v2` identifies the revised rounding algorithm; earlier versioned and legacy records are not recalculated. No V5 migration was needed. Taxpayer conditions are now mandatory confirmations; older API clients must send the scope object.

### Tax API scope and breakdown

Calculation and comparison requests require `scope` containing `residentUnder60`, `ordinaryIncomeOnly`, `noUnsupportedIncome`, and `deductionEligibilityConfirmed`, all explicitly true. This is a breaking request change; the application cannot independently verify the declarations. New responses include a structured slab and separate relief breakdown. Version `FY2025-26-estimate-v3` includes the scope and corrected surcharge-relief calculation. Flyway V5 stores breakdown snapshots; older calculations retain their original versions and have no fabricated breakdown. Prepaid tax and actual payable/refund are not supported.

### Prepaid credits and saved history

Calculation and comparison requests may include `prepaidTax: {tds, advanceTax, selfAssessmentTax, confirmed: true}`. Amounts must be non-negative and explicitly confirmed as complete and not duplicated. If omitted, no payable/excess estimate is asserted. The estimate subtracts credits from the unrounded liability, then rounds payable or excess to ₹10. Excess is not a guaranteed refund; interest and penalties are excluded. The dashboard displays original snapshots and reports unavailable detail for older records. Estimator version `FY2025-26-estimate-v4` distinguishes the new behavior; no V6 database migration is required. See `docs/TAX_VERIFICATION.md` for official-calculator checks and remaining validation gaps.

### Limited estimator verification

Phase 4 has passed the documented FY 2025–26 limited-estimator verification gate. This is not filing software or statutory certification; taxpayer declarations, deduction eligibility and prepaid credits remain the user's responsibility. See `docs/TAX_VERIFICATION.md` for independent relief fixtures, six official basic-calculator comparisons and their limitations. Phase 5 may build conditional recommendations using the pure calculation path, without promising savings.

### Personalized recommendation scenarios

Choose a saved supported calculation in **Tax Saving**, confirm the financial context and eligible 80C information, then generate a conditional regime comparison or explore a hypothetical additional eligible 80C amount. Scenarios do not change your saved calculations. See [recommendation engine documentation](docs/RECOMMENDATION_ENGINE.md) for supported scope, sources and limitations.


### Phase 5 final integration update

Phase 5 has been browser-tested with synthetic data against Angular, the backend and isolated PostgreSQL. The former `POST /api/tax/recommendations` endpoint is retired (HTTP 410 for valid requests); select a saved calculation and use `/api/recommendations/generate` and `/api/recommendations/simulate`. See the recommendation documentation for supported scope and assumptions.

### Phase 6 knowledge retrieval prototype

An offline local-development knowledge index is available under `ai-service/taxmate-ai/rag`; it is not connected to the assistant UI and must not be used to provide tax advice. See [RAG architecture](docs/RAG_ARCHITECTURE.md), [source inventory](docs/KNOWLEDGE_BASE.md) and [evaluation](docs/RAG_EVALUATION.md) for setup, measured exploratory results and unresolved blockers. pgvector and live LLM generation remain unverified.

An experimental token-checked SQLite FTS5/dense hybrid retriever is also available for offline research; it is not ready to ground tax answers. See the Increment 1B sections of [RAG architecture](docs/RAG_ARCHITECTURE.md), [knowledge coverage](docs/KNOWLEDGE_BASE.md), and [evaluation](docs/RAG_EVALUATION.md).

A further offline candidate-evidence index stages source-linked CBDT validation rows as **pending human review**, and excludes them from normal retrieval. The small candidate ranking experiment is not independent legal or retrieval validation. See [RAG evaluation](docs/RAG_EVALUATION.md); no topic is ready for generated advice.

### Human review and independent retrieval evaluation

The project team can use the [evidence review instructions](docs/HUMAN_EVIDENCE_REVIEW.md) and [independent evaluation guide](docs/RAG_EVALUATION_GUIDE.md). All 16 candidates remain pending; there is no approved knowledge for generated tax answers. [pgvector setup](docs/PGVECTOR_SETUP.md) and future [provider requirements](docs/LLM_PROVIDER_REQUIREMENTS.md) are documented but not verified or implemented.

### Generation infrastructure status

A disabled-by-default local provider adapter and synthetic citation-validation tests exist, but TaxMate does not yet generate tax answers. The 18 evidence candidates remain pending review. Configuration and limitations are documented in [provider requirements](docs/LLM_PROVIDER_REQUIREMENTS.md).

### Assistant integration (generation disabled)

The AI Assistant page can route users to supported workflows and show an owner-scoped saved preview; it abstains from tax answers while approved knowledge is unavailable. Configure its loopback service and internal secret as described in [assistant integration](docs/ASSISTANT_INTEGRATION.md). No actual tax-answer generation is enabled.

The local provider has been exercised with fictional fixtures; results and observed grounding failures are in [local LLM verification](docs/LOCAL_LLM_VERIFICATION.md). This did not enable tax-answer generation.

### Phase 3 final verification

The synthetic browser workflow and actual isolated OCR/backend crash recovery were verified against PostgreSQL and real PaddleOCR. A distinct connection timeout and safe retry were also exercised. See [Phase 3 final verification](docs/PHASE3_FINAL_VERIFICATION.md) for evidence, commands, screenshots and limits. Phase 3 is accepted for its documented scope; this does not change the disabled status of generated tax answers.





Backend
cd /Users/surya/Desktop/taxmate
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run




Frontend
cd /Users/surya/Desktop/taxmate/frontend
npm start



python
cd /Users/surya/Desktop/taxmate/ai-service/taxmate-ai
source .venv/bin/activate
python -m uvicorn main:app --host 127.0.0.1 --port 8000
