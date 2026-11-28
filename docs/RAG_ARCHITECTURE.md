# Phase 6 — Increment 1 prototype

Status: **incomplete and not exposed to the application**. The existing OCR service and tax engine are unchanged. The offline Python package `rag` loads a downloaded public document, extracts HTML sections, chunks them, embeds with a pinned local Sentence Transformers model, and stores/searches cosine vectors in a separate SQLite development index. It enforces the selected FY against an explicitly associated source year and refuses a different embedding model identifier. There is no HTTP endpoint, LLM, assistant frontend, financial context handling or citation validation. No private records are indexed.

This is a development fallback, not the intended PostgreSQL production architecture. The installed PostgreSQL 17 has no `vector.control`; pgvector is not available. No database migration was added and existing databases were not modified. Install a compatible pgvector extension and verify privileges on an isolated PostgreSQL instance before designing the reviewed migration; see [pgvector installation](https://github.com/pgvector/pgvector). The SQLite index is not a concurrent, access-controlled or production vector store.

Model: `sentence-transformers/all-MiniLM-L6-v2`, revision `1110a243fdf4706b3f48f1d95db1a4f5529b4d41`, 384 dimensions, English, Apache-2.0 per its [model card](https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2). We downloaded and executed it; model cache is temporary, not a committed artifact. The model truncates long inputs, and this prototype does not yet enforce tokenizer-level chunk limits or adequately preserve table structure. Do not use the output for financial answers. Model loading may download weights; the dependency/model supply chain and resource requirements need production review.

Indexing is an explicit CLI operation; it is not an administration API. It transactionally replaces the source's chunks, preserves a SHA-256 checksum and rejects incompatible model revisions. Extraction currently preserves raw table text but not row/column relationships or precise section/page references; repetitive page content is not fully removed. HTML only is supported. These defects, incomplete evidence and retrieval evaluation must be addressed before adding generation or claiming genuine grounded legal answers.

To reproduce in an isolated environment:

```sh
cd ai-service/taxmate-ai
python3 -m venv /tmp/taxmate-rag-venv
/tmp/taxmate-rag-venv/bin/pip install -r rag/requirements.txt
/tmp/taxmate-rag-venv/bin/python -m rag.cli index --source rag/data/ay-2026-27-salaried.html --db /tmp/taxmate-rag-dev.sqlite
/tmp/taxmate-rag-venv/bin/python -m rag.cli search --db /tmp/taxmate-rag-dev.sqlite --year FY_2025_26 --query 'What is section 80C?'
/tmp/taxmate-rag-venv/bin/python -m rag.evaluation.run_tuning /tmp/taxmate-rag-dev.sqlite
```

The first model load requires network access unless cached. No provider credentials were available in the execution environment; real generation was not tested. External financial context must not be transmitted without the requested disclosure and consent. Implement and verify authenticated Spring mediation and ownership before any UI integration.

## Increment 1B — experimental hybrid retrieval

`rag.hybrid` is a separate development implementation; the original baseline is retained. HTML extraction tracks headings and rejects nested/spanned or header-ambiguous tables instead of flattening them. Simple table rows are emitted with their column headers. Paragraphs and rows are checked with the actual model tokenizer including special tokens and rejected when they exceed its 256-token limit; they are not silently truncated. There is no overlap or automatic subdivision of long legal passages. HTML heading context and original text are stored, but weak heading associations and context-free list items still need review. PDF text extraction returns page numbers for inspection, not indexing; complex page layouts are not yet reliably parsed. No claims of complete legal table extraction are made.

SQLite FTS5 lexical ranks and dense cosine ranks are combined using reciprocal rank fusion `1/(60+rank)`. Results are deduplicated by normalized passage text; only the configured FY is eligible. Returned status is `potentially_relevant_unverified`, never a finding of legal sufficiency. Similarity is not factual confidence; no conflict detection or ambiguity classification is implemented. The index remains entirely separate from private records. It replaces the *entire* local evidence index when re-indexing, so use only a disposable isolated index path.

Reproduce using the temporary Python environment and source listed above:

```sh
python -m rag.hybrid_cli index --source rag/data/ay-2026-27-salaried.html --db /tmp/taxmate-rag1b.sqlite
python -m rag.hybrid_cli search --db /tmp/taxmate-rag1b.sqlite --year FY_2025_26 --method hybrid --query 'section 87A'
python -m rag.evaluation.run_hybrid_diagnostics /tmp/taxmate-rag1b.sqlite
```

On this macOS host PostgreSQL 17 is present but `/opt/homebrew/share/postgresql@17/extension/vector.control` is absent. The official [pgvector installation guide](https://github.com/pgvector/pgvector#installation) describes compatible PostgreSQL 13+ extension installation; building/installing into this Homebrew PostgreSQL installation requires write access to its extension and library directories and appropriate database privileges to create the extension. No installation, shared service restart, schema migration, vector insertion or PostgreSQL similarity test was performed. SQLite is a development fallback only. No LLM, chat, private financial context or application endpoint was added.

## Increment 1C: candidate evidence staging

`rag.curated_evidence` prepares nine stable, AI-assisted records directly from specific CBDT ITR-1 PDF rows and validates source checksum, page/row text, identifiers and pending-review status before indexing. The separate SQLite research index enforces MiniLM revision and 384-vector dimensions, checks model token limits and uses idempotent replacement. Default retrieval excludes pending evidence; the explicit `research_pending` mode is for offline evaluation only and still returns `insufficient_evidence`. The implementation does not promote records to reviewed status or infer sufficiency from similarity. No human review, conflict resolution, complete eligibility assessment, LLM, app endpoint or UI is implemented. Source documents and evaluation labels are public synthetic research material; no private financial records are indexed.

The installed PostgreSQL 17 has no pgvector extension, and `docker info` could not connect to `/Users/surya/.docker/run/docker.sock` because the Docker daemon is not running. No PostgreSQL vector insertion, search or migration was attempted. One reproducible isolated option, after an operator starts Docker and confirms the port is free, is `docker run --rm --name taxmate-vector-test -e POSTGRES_PASSWORD=<test-password> -p 127.0.0.1:55440:5432 pgvector/pgvector:pg17`, followed by `docker exec -i taxmate-vector-test psql -U postgres -c 'CREATE EXTENSION vector;'`. A dedicated test schema and vector insertion/search and FY-filter tests must still be written and executed; this command is a setup suggestion, not a successful verification. Do not point this at an existing database.

## Increment 1D review and sufficiency preparation

`rag.review` exports a worksheet, validates locally completed reviews, stores a separate ledger and rebuilds a dedicated approved-only SQLite index. Candidate records remain unchanged; decisions bind SHA-256 candidate digests and local source checksums, and corrections remain separately attributable. Rebuild/coverage revalidate the worksheet and ledger. This is a trusted local workflow, not an authentication mechanism: identities cannot be independently authenticated, old indexes must be rebuilt after review changes, and no app endpoint consumes them. An explicit `sufficiency.assess` prototype differentiates empty, pending, unsupported year, ambiguous/out-of-domain, incomplete, explicit conflict and applicable approved inputs; even applicable results have `generation_eligible=false`. Claim fields and question selections are supplied by a trusted caller and are not independently inferred or validated; no real evidence is approved.

`rag.evaluation.review_dataset` produces an empty human-authoring template, validates structure and freezes a no-overwrite JSON with SHA-256. `evaluate_frozen` requires the recorded hash and an approved-only index. Neither can establish human authorship or legal correctness. A previously AI-prepared diagnostic set remains separate. See `HUMAN_EVIDENCE_REVIEW.md`, `RAG_EVALUATION_GUIDE.md`, `PGVECTOR_SETUP.md` and `LLM_PROVIDER_REQUIREMENTS.md`.

## AI-assisted evidence corrections

The original 16-record snapshot is preserved. A deterministic correction layer constructs 16 revised pending records plus two supplementary source-backed pending records, checks their original and supplementary source checksums, and exposes fresh candidate digests in a separate review worksheet. Old review files cannot be carried over to the corrected candidate set. The unresolved self-assessment-date and surcharge-relief records cannot be approved until the evidence and guard are revisited. AI findings are not human review; no grounded generation is enabled.

## Increment 2A generation infrastructure

`rag.generation` adds a disabled-by-default provider interface, local-only Ollama adapter, strict structured-answer/citation validation and sanitized failure mappings. The application entry point remains unconditionally fail-closed; neither provider configuration nor caller-supplied records can enable tax answers. Synthetic-only internal composition is exercised by unit tests and is not routed through FastAPI. All 18 real candidates remain pending and the approved index remains empty. Citation-ID membership and URL filtering do not verify factual support; evidence provenance, claim-level grounding and prompt-injection resistance still require independent evaluation. See `LLM_PROVIDER_REQUIREMENTS.md`.

## Increment 3A application integration

A token-protected internal FastAPI endpoint accepts only question, FY and request ID, checks configured approved-index status, and returns abstention or disabled generation without provider invocation. Spring mediates authenticated access and owner-scoped minimal previews. Angular holds a bounded session-only conversation. The generation denial remains unchanged; see `ASSISTANT_INTEGRATION.md` for trust boundaries and limitations.

## Increment 2B synthetic provider diagnostic

The existing local Ollama adapter was exercised with a single lightweight model and seven isolated non-financial cases. The test revealed incomplete multi-passage citation and conflict handling; the runtime generation-denial guard remains intact. Synthetic responses and their limitations are documented in `LOCAL_LLM_VERIFICATION.md`; the synthetic fixtures are not part of the approved tax index.

## Increment 2B Part 2 synthetic-only experiment

`rag.synthetic_grounding` is a separate experimental contract with per-claim evidence IDs and explicit fixed-code abstentions. Before a synthetic provider call, it blocks missing fixture fields, explicit conflicting fixture values, unsupported years and out-of-scope/ambiguous cases. These values and required IDs are supplied by the test harness, not independently inferred from source text. The validator checks ID membership and required coverage, not semantic entailment. It cannot detect arbitrary contradictions or prompt injections. It returns fixed application messages for abstentions, avoiding free-text factual claims disguised as reasons. It is not called by the internal assistant API or the normal generation entry point; the latter remains unconditionally disabled. No evidence approvals, app integration, tax engine or corpus were changed.

## Increment A: isolated PostgreSQL backend

An experimental, separate `taxmate_rag` pgvector schema can synchronize a validated local review worksheet and matching ledger, preserve source metadata/digests and search 384-dimensional vectors. Its synthetic verification and operational limits are in [pgvector verification](PGVECTOR_INTEGRATION_VERIFICATION.md). It is not connected to the assistant or generation; SQLite remains the fallback. Both index types require explicit rebuild to reflect revocation.

## Increment B: experimental ledger-bound retrieval

`verified_retrieval` validates the current ledger/worksheet/source chain and indexed records before returning evidence; the assistant status endpoint now requires the four trusted review paths. Existing raw retrieval APIs remain offline research only. The structured scope policy and exact-extract validator remain experimental and do not enable generation. See [sufficiency](EVIDENCE_SUFFICIENCY_POLICY.md) and [revocation](EVIDENCE_REVOCATION_VERIFICATION.md).
