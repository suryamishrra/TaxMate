# Assistant integration — Increment 3A

The Angular `/assistant` page displays session-only messages, an availability indicator, a reset action, deterministic navigation and an owner-scoped saved calculation preview. Questions use the authenticated Spring endpoint; previews are retrieved separately and are never included in the Python request. Logging out, leaving the component or resetting clears its in-memory messages. No conversation history is persisted. The page prepares citation labels/official HTTPS links, but the backend currently rejects all nonempty citation responses: no AI-generated answer is available.

## APIs and boundaries

* `GET /api/assistant/capabilities`: authenticated state of the configured Python service, approved-index availability, provider **configuration** (not model health), supported year and disabled generation/personalized explanation. On Python failure values are unknown/unavailable and generation remains false.
* `POST /api/assistant/chat`: authenticated `{question, financialYear}`; maximum 2,000 characters. Supported deterministic routing leads to `/tax`, `/recommendations` or `/documents`; unsupported years and knowledge questions receive status/abstention, not tax advice. Python sends only a UUID, year and question. No JWT, calculation, financial context or profile is forwarded. Do not place sensitive information in a question.
* `GET /api/assistant/calculations` and `GET /api/assistant/calculations/{id}`: authenticated minimal saved calculation previews; ownership is enforced by the existing saved history service. No PAN, document content or input snapshot is returned. Results are stored calculations, not recalculated explanations.
* Python `GET /internal/assistant/capabilities` and `POST /internal/assistant/chat` require `X-Assistant-Token` matching `ASSISTANT_INTERNAL_TOKEN` (at least 32 characters). Request validation rejects extra fields, including caller-supplied evidence. Python reads only the configured SQLite index's review-status counts in read-only mode; it does not retrieve passages or invoke a provider. Missing/mixed/unreadable indexes fail closed. Nonempty approved-labelled records still yield `GENERATION_DISABLED`. The record labels/index location are trusted local-administrator configuration, not an independent verification of the review ledger. The existing unconditional generation denial remains unchanged.

Both services must share a secret via environment variables, not client code. Python should bind to loopback (`uvicorn main:app --host 127.0.0.1 --port 8000`); the token is an additional internal boundary, not a replacement for network isolation. Spring accepts only a loopback HTTP origin for `ASSISTANT_SERVICE_URL`, disables redirects, and uses `ASSISTANT_CONNECT_TIMEOUT_MS` and `ASSISTANT_RESPONSE_TIMEOUT_MS` (defaults 2000 and 5000). Internal communication is plain HTTP over loopback; multi-host or container deployments need a separately reviewed secure transport and authentication design. Java accepts only allowlisted statuses, matching request ID and empty citations, and uses fixed server-side messages; malformed or timed-out service responses become sanitized `PROVIDER_UNAVAILABLE`. No app input selects the knowledge index, provider or prompt.

Set `ASSISTANT_APPROVED_INDEX` to the dedicated approved-only SQLite index prepared by the trusted local review process; leave it unset to report unconfigured. Never point it at a private financial database. A local SQLite status check is not pgvector integration or evidence sufficiency. No schema migration is introduced.

## Ollama synthetic smoke test (optional, separate from application)

First inspect resources and installed models, without automatically downloading one:

```sh
ollama --version
ollama list
```

If a suitably licensed model is already installed and adequate memory is available, set its actual ID locally and run this **synthetic-only** check from `ai-service/taxmate-ai`:

```sh
export TAXMATE_LLM_PROVIDER=ollama
export TAXMATE_LLM_MODEL='<your-installed-local-model>'
python - <<'PY'
import json
from rag.generation import provider_from_env, _synthetic_pipeline
record={'id':'synthetic-1','review_status':'human_reviewed','source_url':'https://example.gov.in/synthetic','source_checksum':'a'*64,'text':'In this fictional test, the limit is 10 units.','applicable_year':'FY_2025_26','selected_for_question':True,'title':'Synthetic fixture','authority':'Synthetic fixture','location':'Test only','claims':{'limit':'10'}}
print(json.dumps(_synthetic_pipeline('What is the fictional limit?', [record], provider_from_env()), indent=2))
PY
```

A successful synthetic response must use only ID `synthetic-1`; this is not tax evidence and does not enable the application. On this machine `ollama list` succeeded but returned no installed models, so no live provider response was tested. Never download a large model without first checking disk/memory and license.

## Verification and limitations

Live synthetic browser checks used actual Angular, Spring, FastAPI and an isolated in-memory H2 database: signup/login, empty approved-index abstention, navigation, owned preview, reset, and service-down status. Live API checks verified unsupported year, unauthenticated access rejection and another user's preview returned 404. These are not tax-answer or LLM tests. Unit tests cover Python internal token/extra-field rejection and provider non-invocation, Spring response validation and service timeout, and Angular session/error states. The 18 real candidates remain pending; independent source review, evidence sufficiency, actual model testing, claim-level citation validation and research evaluation remain required before Phase 6 acceptance.

## Increment B: verified index status

When configuring `ASSISTANT_APPROVED_INDEX`, also configure trusted local `ASSISTANT_CANDIDATES`, `ASSISTANT_SOURCE`, `ASSISTANT_REVIEW_WORKSHEET`, and `ASSISTANT_REVIEW_LEDGER` paths. The status endpoint revalidates all four and compares the complete indexed records to current approvals; missing paths or a stale index report unavailable/invalid evidence. The endpoint still does not retrieve passages or invoke a provider, and generation remains disabled. See [revocation verification](EVIDENCE_REVOCATION_VERIFICATION.md) for its security and race limitations.
