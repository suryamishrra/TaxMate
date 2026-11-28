# Phase 6 retrieval evaluation

A preliminary **tuning smoke test**, not the requested held-out evaluation: ten manually written questions, the official salaried-individual source, 38 chunks, 900-character target, top K=5, cosine similarity, MiniLM revision recorded in RAG_ARCHITECTURE. On 2026-11-26, 7/10 queries had the specified literal term in at least one of the top five chunks. Missing terms were `87a`, `standard deduction` and `advance tax`. First match ranks: 80C 1, old regime 1, cess 2, surcharge 1, ITR-1 1, TDS 1, 80D 2. The terms are not independent relevance labels: a match does not establish factual support, correct year applicability or legal accuracy, and a miss can reflect synonyms. This is not Recall@5 or evidence-grounding accuracy. Dataset and runner are in `rag/evaluation`.

The required independently sourced 40–60 question dataset, held-out relevance labels, chunk-level supporting facts, retrieval metrics and independent answer quality evaluation remain incomplete. There is no generated answer to evaluate. In particular, the extracted corpus did not capture adequate material for the three misses; fix extraction, add authoritative evidence and validate sections and numerical tables before proceeding to a provider. No RAG-versus-no-RAG or hallucination reduction claim is justified.

## Increment 1B diagnostics — not held-out evaluation

Same ten original exploratory questions, same pinned 384-dimensional MiniLM, one indexed source, 82 passages, tokenizer limit 256, top 5. Each strategy was run against the new index. Literal term hits: dense **5/10**, lexical **5/10**, hybrid **5/10**. The prior 7/10 baseline was a different index/chunking and is not evidence of a controlled improvement. In this run 87A now appeared at rank 1 in all methods, but the indexed passage is an introduction and the threshold table was excluded; it is not sufficient evidence of the statutory benefit. Standard salary deduction and advance tax still miss because the relevant content is absent from the indexed source, not merely because of ranking. ITR-1, TDS and 80D also missed the literal test. In one local run all ten queries took approximately 0.35 s dense, 0.006 s lexical and 0.16 s hybrid; these small-run timings include differing encoding work and are not a latency benchmark.

An unsupported FY 2024–25 request returned `unsupported_year` with no evidence. This is one executed filtering check, not a complete correctness audit. Diagnostics are reproducible with `rag/evaluation/run_hybrid_diagnostics.py`. The independently labeled 40–60-question dataset, frozen held-out set, evidence-based hit rates, MRR, recall/precision and topic-level sufficiency evaluation have **not** been completed. No measured improvement or Increment 1 acceptance is claimed.

## Increment 1C: candidate passage-ranking experiment

Forty AI-prepared candidate questions and labels are stored in `rag/evaluation/itr1_candidate_40.json` (SHA-256 `9b1db851a6b7729c973ef35ae82b70a738bc048c7205107feeb10b81191bf1ff`). The source passages and questions were prepared before retrieval evaluation: 18 development and 22 held-out questions (18 passage-ranking cases and four non-answer cases). They are **not independently human-labeled**, often paraphrase the same nine source rows across splits, and lack full legal relevance judgments. The same agent prepared evidence, labels and questions; the resulting numbers are a small research diagnostic, not an independently validated benchmark or generalization claim. Each candidate names one expected row; labels are incomplete, so recall and precision are not claimed.

On nine pending-review records indexed with actual MiniLM embeddings, Hit@K is the fraction of the 18 answerable candidate queries whose one named evidence ID appears within K; MRR@5 is mean reciprocal rank, with zero for a miss. Times are wall time for the entire split, including different encoding/cache effects, not service latency measurements:

| Split | Method | Hit@1 | Hit@3 | Hit@5 | MRR@5 | Time |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| Development | Dense | 16/18 | 18/18 | 18/18 | 0.944 | 1.524 s |
| Development | Lexical | 15/18 | 18/18 | 18/18 | 0.907 | 0.007 s |
| Development | Hybrid | 16/18 | 18/18 | 18/18 | 0.944 | 0.152 s |
| Held-out candidate | Dense | 18/18 | 18/18 | 18/18 | 1.000 | 0.561 s |
| Held-out candidate | Lexical | 15/18 | 16/18 | 18/18 | 0.880 | 0.008 s |
| Held-out candidate | Hybrid | 16/18 | 18/18 | 18/18 | 0.944 | 0.181 s |

Dense was selected for this research experiment on the development split because it tied hybrid on these ranking measures and is simpler; the held-out results did not drive that selection. The held-out set does not establish independence: both splits use the same evidence IDs and AI author. The four non-answer examples returned unsupported-year once and insufficient-evidence three times; the ambiguous personal-tax question returned insufficient-evidence instead of the requested clarification-specific status. No reliable conflict detection is implemented. Even a top-ranked row is insufficient to establish the full legal answer, and pending records must never be treated as approved generation evidence.

Reproduce from `ai-service/taxmate-ai` with the environment described in `RAG_ARCHITECTURE.md`:

```sh
python -m rag.curated_cli index --db /tmp/taxmate-rag1c.sqlite
python -m rag.evaluation.eval_curated --db /tmp/taxmate-rag1c.sqlite --split development --methods dense lexical hybrid
python -m rag.evaluation.eval_curated --db /tmp/taxmate-rag1c.sqlite --split held_out --methods dense lexical hybrid
```

Independent human source review, a separately authored and frozen relevance set, comprehensive conditions, negative/conflict cases and a valid evidence-sufficiency evaluation remain necessary before accepting these metrics.

After inspecting the candidate held-out non-answer result, a narrow guard for the exact question “What is my tax?” was added and the split rerun. It now returns `ambiguous`; this guard was **tuned using a held-out example**, so those non-answer results must not be treated as held-out evidence. The ranking algorithm and answerable-case ranks above were not changed. Broader ambiguity and conflict handling remain untested and incomplete.

## Increment 1D: independent evaluation preparation

An empty human-author worksheet, a structural validator, no-overwrite freeze command with SHA-256, and an approved-index-only evaluator are available; see `RAG_EVALUATION_GUIDE.md`. The blank template was deliberately rejected by validation because it contains no questions. No independent human question set, frozen evaluation or new independent metric exists. The earlier candidate numbers are not independent and remain development diagnostics. The sufficiency prototype has synthetic tests for explicit conflicts and missing fields, but its caller-supplied claims/selections and rules have not been independently validated. It never authorizes generation.

## Increment 2A testing scope

Synthetic fixture tests exercise source-ID validation, fabricated citations and links, pending/incorrect-year evidence rejection, prompt-injection-shaped inputs, provider error mapping and default fail-closed behavior. These are mocked engineering checks, not a retrieval benchmark, a live LLM experiment or proof of hallucination prevention. No generated tax answer or independent answer-quality evaluation exists.

## Increment 2B local model diagnostic

Seven real local LLM calls were executed on non-financial synthetic fixtures. This is an AI-assessed engineering diagnostic, not independently reviewed tax-answer evaluation; the model ignored a conflicting source and omitted one required citation, and the strict response validator rejected uncited abstentions. Full raw outputs and timings are in `LOCAL_LLM_SYNTHETIC_RESULTS.json`; interpretation is in `LOCAL_LLM_VERIFICATION.md`. No tax RAG accuracy claim follows.

## Increment 2B Part 2 synthetic comparison

A fixed-reason abstention and claim/evidence-ID experiment was evaluated with local 0.5B and 3B models on fictional data. Known missing/conflicting test fixtures were blocked before provider calls. The 0.5B included an injected marker in one cited claim; the 3B returned valid abstentions but refused several answerable cases. The earlier comparison split was seen before a parser fix and is contaminated; a later separately frozen eight-case split is still AI-authored by the same agent and is not independent. Exact methods, metrics, provider counts, latencies and raw outputs are in `LOCAL_LLM_VERIFICATION.md` and separately versioned JSON artifacts. Citation identifiers do not prove claim support.

## Increment A backend comparison

A three-query non-financial synthetic comparison produced identical SQLite and PostgreSQL dense rank orders, with year and review filters tested. A container restart retained vectors. Per-query IDs and observed times are in [pgvector verification](PGVECTOR_INTEGRATION_VERIFICATION.md). This is engineering verification, not independent held-out tax retrieval evaluation.
