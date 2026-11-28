# Independent retrieval evaluation handoff

The [independent evaluation worksheet](review/INDEPENDENT_EVALUATION.csv) is intentionally empty. A human question author who did not tune retrieval or inspect ranking outputs should fill it from official source documents and approved evidence. The existing AI-prepared 40 questions are development candidates, not independent human labels or a valid final test set.

Use unique IDs, FY as `FY_2025_26`, topic, author identifier and expected behavior exactly one of `Answerable`, `Clarification required`, `Unsupported financial year`, `Insufficient evidence`, `Conflicting evidence`, `Out of scope`. For answerable items provide independently checked facts, official HTTPS government source, precise page/section and semicolon-separated approved evidence IDs. Non-answer items should describe expected behavior and author notes without inventing facts. Include numerical thresholds with eligibility and exceptions, semantically diverse paraphrases, ambiguity, different years and conflicts. The tooling validates structure and known IDs, not authorship, legal correctness, independence or that the IDs are approved: the study coordinator must verify these separately. Do not show authors retrieval results while preparing labels. Securely preserve their worksheet and separate development work from the held-out set.

From `ai-service/taxmate-ai`:

```sh
python -m rag.evaluation.review_dataset template --csv /tmp/independent-questions.csv
python -m rag.evaluation.review_dataset validate --csv /path/to/independent-questions.csv
python -m rag.evaluation.review_dataset freeze --csv /path/to/independent-questions.csv --out /path/to/frozen-independent.json
python -m rag.evaluation.evaluate_frozen --dataset /path/to/frozen-independent.json --sha256 <recorded-sha256> --db /tmp/taxmate-approved-knowledge.sqlite --method dense
```

The template command and freeze refuse to overwrite files. Record the SHA-256 with the study protocol, store the frozen file read-only under team controls, and check the hash before every run. If retrieval is tuned using these results, disclose it and use a genuinely new held-out set. `evaluate_frozen` rejects an absent, empty or unreviewed index; it reports passage-ranking metrics and non-answer statuses, not answer correctness or legal sufficiency. Independently review relevance judgments, incomplete labels and missed conditions. A checksum cannot prove authorship or prevent external edits; it only detects changes when compared to a securely retained value. The project has no completed independent dataset and no actual frozen-evaluation result yet.
