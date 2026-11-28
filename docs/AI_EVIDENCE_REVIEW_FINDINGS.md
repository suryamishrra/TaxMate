# AI-assisted evidence review findings

These are user-supplied AI-assisted comparison findings and subsequent AI-prepared changes, **not independent human or professional review**. All corrected and new records remain `pending_human_review`. Original records and source excerpts remain in `rag/curated/review_candidates.json` and `docs/review/HUMAN_EVIDENCE_REVIEW_1D.csv`; the corrected version is `rag/curated/review_candidates_corrected.json`. The review exporter generates new candidate digests and old review decisions do not transfer.

| Candidate | Finding / treatment |
| --- | --- |
| `itr1-2026-row-104` | Narrow ITR payment reconciliation; explicitly note TCS is not a supported TaxMate prepaid-tax input. |
| `itr1-2026-row-110` | Express as reconciliation of eligible previous-year deposits, not as a complete tax-payment rule. |
| `itr1-2026-row-111` | Preserve ambiguous source date wording; supplementary 140A guidance added separately. Approval is blocked until ambiguity is resolved and evidence is revised. |
| `itr1-2026-row-112`, `itr1-2026-row-215` | Add salary limitation, referencing the Department's 2024 FAQ while separately retaining the AY 2026–27 ITR validation ceiling; verify section 16(ia) and later amendments independently. |
| `itr1-2026-row-113` | Identify the specific defect of claimed TDS without corresponding reported income; not complete TDS eligibility. |
| `itr1-2026-row-189` | Restrict to the specified revised-return and belated-original-return scenario. |
| `itr1-2026-row-190` | Preserve the section 139(1) deadline and link the AY 2026–27 non-business election guidance. |
| `itr1-2026-row-192` | State resident individual, total-income threshold and income-tax/max-rebate relationship, subject to independent review of statutory restrictions. |
| `itd-ay2026-table-17` | Proposed progressive old/new slab structure states individual under 60 and ordinary-rate scope; verify original age header, all rows and footnotes. |
| `itd-ay2026-table-22` | Proposed rates include explicit total-income boundaries, regime distinction and special-income warning; verify original note and law. |
| `itd-ay2026-table-23` | Proposed rebate conditions include resident eligibility and maximum/threshold by regime; verify special-rate restrictions and relief separately. |
| `itd-ay2026-table-24` | Reference-liability meaning at higher thresholds is unresolved; approval is blocked pending stronger statutory evidence. |
| `itd-ay2026-table-29` | State old regime, shared 80C/80CCC/80CCD(1) ceiling and qualification/evidence conditions. |
| `itd-ay2026-paragraph-cess` | Retain narrow 4% income-tax-plus-surcharge guidance. |
| `itd-ay2026-paragraph-surcharge-explanation` | Threshold guidance only; insufficient to calculate relief. |

Two supplementary source-linked pending records were prepared: `itd-tax-payments-140a` from the [Department's tax-payment guidance](https://www.incometax.gov.in/iec/foportal/help/all-topics/e-filing-services/tax-payments), and `itd-faq-2024-salary-limit` from the [Department's July 2024 regime FAQ](https://www.incometax.gov.in/iec/foportal/sites/default/files/2024-07/New%20vs.%20Old%20Regime%20FAQs%20approved%20final.pdf). The FAQ is historical, including an AY 2024–25 ₹50,000 statement, and is not treated as evidence of the later new-regime ceiling. Checksums and precise locations are in the candidate records.

Direct attempts to acquire the specified official section 16, Finance Act 2025 section 20, 288A, 288B and deduction-guidance pages returned HTTP 403. Do not assume their complete statutory text was inspected or that the current web version establishes historical applicability. The income-tax guidance on AY 2026–27 is explanatory and itself says it is not exhaustive. A human reviewer must inspect the applicable legislation, exceptions and source version before approving any row. No pending evidence is enabled for generation.

## Six priority records and statutory source staging

A further AI-assisted comparison requested six initial review priorities, now ordered first in [the priority worksheet](review/HUMAN_EVIDENCE_REVIEW_PRIORITY.csv). The new-regime slab text enumerates every boundary explicitly. Section 16 is linked to both salary-deduction rows; section 80CCE to the shared-cap row; and both section 87A base provision and Finance Act 2025 section 20 to the rebate row. These four references remain **not acquired**, without fabricated checksums: direct requests returned HTTP 403. Section 87A requires base provision and amendments to be read together; historical thresholds must not be indexed as current rules. A checksum-verified local staging command is documented in `HUMAN_EVIDENCE_REVIEW.md`; it does not imply authenticity, applicability, approval or indexing. All records remain pending human review and the two prior approval blocks are unchanged.
