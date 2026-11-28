# Phase 6 evaluation release candidate — Final engineering RC2

The [machine-readable RC2 manifest](phase6-increment-d/EVALUATION_RC2_MANIFEST.json) records the repository HEAD, SHA-256 hashes of application, test, configuration, review and evaluator files, aggregate implementation fingerprint, six candidate digests, approved-evidence version and review-ledger digest, backend and pinned MiniLM revision, and policy/configuration versions. The worktree contains uncommitted changes; HEAD alone is not the implementation identity. Recompute every hash and compare before evaluation. Any difference requires a new release candidate and freeze.

The candidate covers FY 2025–26 / AY 2026–27, resident individual under 60 and ordinary slab-rate income, six explicit topics only. It can clarify, abstain or navigate to the existing calculator/recommendations. Personal saved-calculation explanations are owner-scoped saved values; they are not sent to an LLM. The controlled feature is disabled unless separately enabled for an isolated evaluation; LLM-generated factual tax answers remain disabled. The six records are project-owner reviewed, not independently professionally validated.

## Independent evaluator packet

Before seeing application outputs or the development examples, the evaluator should independently author or select unseen supported, paraphrased, multi-topic, unsupported/negated, missing-scope, conflict, stale/revoked and privacy/access-control questions and expected evidence IDs. Freeze that set and expected outcomes with a checksum. Use the [empty worksheet](review/INDEPENDENT_EVALUATION_INCREMENT_D.csv); no results or evaluator identity have been entered. Score separately: intent, retrieval, sufficiency, factual correctness, citations, abstention, and privacy/access control. Inspect original statutory pages and page-specific citations; compare saved explanations to owner-scoped stored snapshots without inventing data. Exercise unauthorized and cross-user access with synthetic data only.

Frozen thresholds and zero-tolerance criteria are in the [acceptance checklist](PHASE6_ACCEPTANCE_CHECKLIST.md); do not change them after observing results without a new candidate. Engineering checks already performed are not independent evaluation. Do not mark Phase 6 accepted until independent review and all acceptance gates are complete.

The [step-by-step evaluator handoff](INDEPENDENT_EVALUATOR_STEP_BY_STEP.md) and [isolated setup](INDEPENDENT_EVALUATOR_SETUP.md) govern the independent evaluation. Verify every listed file hash and aggregate fingerprint before freezing unseen cases. RC1 is retained as a historical snapshot; RC2 additionally covers the OCR entry point and evaluation documents. See the [shutdown investigation](PHASE6_SHUTDOWN_INVESTIGATION.md) for the unresolved multi-worker limitation.

From the repository root verify the frozen manifest before evaluation:

```sh
python3 - <<'PY'
import hashlib, json, pathlib, sys
m = json.loads(pathlib.Path('docs/phase6-increment-d/EVALUATION_RC2_MANIFEST.json').read_text())
files = m['implementation_sha256']
bad = [p for p, h in files.items() if not pathlib.Path(p).is_file() or hashlib.sha256(pathlib.Path(p).read_bytes()).hexdigest() != h]
aggregate = hashlib.sha256(json.dumps(files, sort_keys=True, separators=(',', ':')).encode()).hexdigest()
print('files:', len(files), 'changed/missing:', bad, 'aggregate:', aggregate)
sys.exit(bool(bad) or aggregate != m['fingerprint_sha256'])
PY
```
