# Experimental evidence-sufficiency policy — Increment B

This is a development policy, not independently validated legal sufficiency, professional review or authorization to answer. The six applicable records have project-owner self-review only. The normal application still denies generated tax answers. `rag.evidence_policy.assess_current` loads the current candidate files, validates the review worksheet and matching ledger and resolves evidence from that trusted local review state; it does not accept request-supplied evidence. `assess_scope` is a lower-level research primitive and must not be exposed to untrusted callers. Retrieval relevance alone is never sufficient.

| Explicit category | Required currently approved evidence ID | Core content / limits |
|---|---|---|
| `slabs` | `itd-ay2026-table-17` | Progressive old/new ordinary-income slabs, with explicit boundaries. |
| `old_standard_deduction` | `itr1-2026-row-112` | Eligible salary; lesser of salary or ₹50,000. |
| `new_standard_deduction` | `itr1-2026-row-215` | Eligible salary under 115BAC(1A)(iii); lesser of salary or ₹75,000. |
| `80c_shared_limit` | `itd-ay2026-table-29` | Old regime; qualifying 80C/80CCC/80CCD(1) share ₹1.5 lakh, subject to payment conditions and 115BAC restrictions. |
| `basic_rebate` | `itd-ay2026-table-23` | Resident eligibility, old/new income and rebate limits, actual tax and section 115BAC rate limit; no marginal relief. |
| `cess` | `itd-ay2026-paragraph-cess` | 4% of income tax plus applicable surcharge after applicable relief. |

Every category requires FY 2025–26 and AY 2026–27, and explicit boolean confirmations of resident status, age under 60, and ordinary-income-only scope. Missing or non-boolean declarations produce clarification; false declarations produce unsupported scope. Multiple categories require every mapped evidence ID, even if the retriever returns just one. Unknown categories—including surcharge, marginal relief, self-assessment, special-rate income and other taxpayer types—abstain. The policy does not automatically route to a calculator or infer category/eligibility safely from natural language; those integrations remain future work.

Conflicts must be explicitly supplied by a trusted upstream check: an unknown conflict state asks for clarification, a reported conflict abstains. **This does not discover semantic conflicts or validate that an empty conflict list is complete.** No automated eligibility inference or legal completeness is claimed. Supersession/revocation is enforced by the separately ledger-bound retrieval wrappers. Runtime generation remains disabled even where this experimental gate reports applicable evidence.

`deterministic_response` reproduces exact owner-confirmed statements as evidence extracts, not a personalized calculation. The research-only model validator accepts only complete exact evidence extracts and matching IDs, rejecting additions, omissions, changed figures, wrong citations or injected extra claims. It is deliberately restrictive, and exact matching does not prove the underlying reviewed statements correct. It is not wired to an application endpoint.
