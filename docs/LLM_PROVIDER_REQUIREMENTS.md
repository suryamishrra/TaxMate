# Increment 2A provider configuration

The Python `rag.generation` module implements a configurable provider interface, disabled provider and a local [Ollama chat API](https://docs.ollama.com/api/chat) adapter. It has no FastAPI route and is not connected to Spring or Angular. Real tax-answer generation is **unconditionally disabled**: the public `generate` entry point calls the existing sufficiency gate, then has an additional unconditional disabled branch even if a gate were to report eligibility. Provider configuration does not override either guard. The current 18 real candidates remain pending and the approved knowledge index contains zero records.

Configuration for future controlled use is loaded only when `provider_from_env` is called:

* `TAXMATE_LLM_PROVIDER`: `disabled` (default) or `ollama`.
* `TAXMATE_LLM_MODEL`: required local model identifier when `ollama` is selected; no model is bundled or automatically selected.
* `TAXMATE_LLM_ENDPOINT`: default `http://127.0.0.1:11434`; only an HTTP loopback origin without credentials, path, query or fragment is accepted. Proxies and redirects are disabled.
* `TAXMATE_LLM_TIMEOUT_SECONDS`: default 30, maximum 120.
* `TAXMATE_LLM_MAX_TOKENS`: default 400, maximum 1000.

No API credential is needed for the local adapter. Do not put secrets in source, browser code, logs or chat. A locally running Ollama installation and model must be provisioned independently with suitable license, memory and disk; `ollama` was not installed or verified in this environment. No live model call was made. The adapter sends only its provided prompt and synthetic/approved evidence to loopback; no application operation currently calls it. Never send private financial context without explicit disclosure, consent, ownership checks and an independently reviewed data-flow design.

Synthetic test primitives apply bounded question/evidence/response sizes, a prompt separating untrusted evidence from instructions, strict JSON with `answer` and `citation_ids`, selected-ID validation, and citations rendered only from input metadata. Model-generated links and unknown IDs cause abstention. HTTP errors, 429, timeout and malformed responses map to sanitized failure codes. These checks cannot prove the answer is supported by the cited text, prevent every prompt injection, establish legal applicability or independently verify source metadata. They must not be treated as assurance of accuracy. The internal `_compose_for_test_only` and `_synthetic_pipeline` primitives are for isolated synthetic testing, not application routes or real records.

Before actual grounded generation: independently review applicable evidence; establish source integrity and a validated sufficiency/conflict policy; authorize a specific enabled path through code review; validate claim-level citation support and prompt-injection defenses; test the provider with non-sensitive synthetic examples; add authenticated Spring mediation, explicit context disclosure and consent, and a separately evaluated UI. Continue using the deterministic Java engine for tax arithmetic.

## Increment 3A verification

`ollama list` ran successfully against the local service but listed no installed models. No model was downloaded and no live synthetic response was generated. `ASSISTANT_INTEGRATION.md` documents a separate synthetic-only smoke test for an already installed suitable model; the application endpoint does not invoke it.

## Increment 2B synthetic execution

One local `qwen2.5:0.5b` model was installed and tested through the existing adapter with non-financial synthetic fixtures. Actual results include a missing citation and an ignored conflicting passage; uncited abstentions and a fabricated citation were rejected by the parser. No normal tax-answer generation was enabled. See [local LLM verification](LOCAL_LLM_VERIFICATION.md) and its raw JSON for exact output and timings.

## Increment 2B Part 2 synthetic contract

A separate experimental per-claim schema and fixed-code abstention policy is available only to synthetic evaluation code. It has not replaced the existing runtime provider-denial safeguard, and source-ID checks are not claim-support verification. The synthetic gates depend on fixture-provided structured values and labels; they do not automatically derive legal applicability or resolve arbitrary contradictions. No private financial context or real evidence should be passed to this experiment.

## Increment 2B Part 2 comparison

The local `llama3.2:3b` Q4_K_M model was evaluated alongside the existing 0.5B model on synthetic fixtures. Structured output compliance, false abstentions, prompt injection and model resource observations are documented in `LOCAL_LLM_VERIFICATION.md`. The synthetic-only contract and pre-gate do not enable the application or establish legal grounding. The existing environment settings and unconditional runtime denial remain unchanged.
