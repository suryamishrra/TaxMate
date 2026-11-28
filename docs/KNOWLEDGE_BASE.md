# Phase 6 knowledge base inventory

One source was downloaded on 2026-11-26: [Income Tax Department, Salaried Individuals for AY 2026–27](https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1), HTML, associated with FY 2025–26 / AY 2026–27. This is official guidance, not a complete statute corpus; its title specifies the assessment year. Publication date and legal effective dates are unknown. Raw downloaded content is `ai-service/taxmate-ai/rag/data/ay-2026-27-salaried.html`; the index records its SHA-256 checksum. Thirty-eight chunks were indexed locally using a 900-character target and no overlap. Sections longer than the target remain intact, but the embedding model may truncate them. Each chunk retains a stable source/index identifier and original extracted text, but precise original page or section location is not yet captured.

The page does not provide sufficient evidence for all requested categories; numerical table layout and complete retrieval require review. The source's AY association does not mean every visible item is independently proven legally applicable. No user documents are indexed. Additional Finance Act, statutory and ITR sources require version and effective-date verification before ingestion.

## Increment 1B coverage and extraction review

| Topic | Official source identified | Indexed evidence status |
| --- | --- | --- |
| Old/new slabs, surcharge rates and relief, 87A thresholds | [AY 2026–27 salaried guidance](https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1) | Partial: complex tables rejected; 87A introductory paragraph indexed without threshold table. |
| Health and education cess; regime election | Same AY-specific guidance | Relevant explanatory paragraphs indexed; applicability still requires review. |
| Standard salary deduction, 87A validation | [CBDT ITR-1 validation rules, AY 2026–27](https://www.incometax.gov.in/iec/foportal/sites/default/files/2026-05/CBDT_e-Filing_ITR%201_Validation%20Rules_AY%202026-27.pdf) | Downloaded, inspected on pages 10, 14 and 16; **not indexed** because multi-column/table extraction has not been validated. |
| 80C and shared cap | [Section 80CCE](https://www.incometaxindia.gov.in/w/section-80cce-21) | Identified, not indexed or independently checked for year-specific applicability. |
| Rounding | [288A](https://www.incometaxindia.gov.in/w/section-288a-31), [288B](https://www.incometaxindia.gov.in/hi/w/section-288b-58) | Identified, not indexed or year-validated. |
| TDS, advance and self-assessment tax | Official ITR validation document and payment guidance | Not adequately indexed; authoritative year-specific coverage remains to be curated. |

The PDF is official filing guidance dated 15 May 2026, not the Finance Act or a complete statutory statement. The hybrid development index contains one source and 82 passages; 40 tables were excluded, so topic coverage is materially incomplete. It also contains some navigation and isolated list items that are not suitable evidence; manual source cleanup and section-context review remain necessary. The prototype must not drive grounded answers yet.

Source checksums (SHA-256, download 2026-11-26): AY guidance HTML `d37329e502e497e5e1939dc3bcad31fc7d135f9496ef0751f04bb2048bffbf91`; CBDT ITR-1 validation PDF `fd0e447af6c0a6ed43c29697722c4d469f42d5e7a0bad54e21bd4600803a100a`. The latter is retained for inspection only.

## Increment 1C candidate evidence and coverage

No new authoritative source was acquired in this increment. Nine AI-prepared, **pending human review** source records are staged in `rag/curated/itr1_pending.json`, extracted from the previously downloaded [CBDT ITR-1 AY 2026–27 validation rules](https://www.incometax.gov.in/iec/foportal/sites/default/files/2026-05/CBDT_e-Filing_ITR%201_Validation%20Rules_AY%202026-27.pdf). Pages 10, 14 and 16 were visually inspected by the agent; this is not human review or independent legal verification. The records retain exact normalized row text, PDF page and row, source checksum, authority, FY/AY, known provision and pending status. This is filing validation guidance, not necessarily complete substantive law; rule text describing a validation defect must not be inverted or treated as the full legal rule. A separate research index contains nine pending records. Default retrieval excludes pending records and is insufficient for generation. The 82 automatic 1B passages remain separately available but unreviewed and not generation-ready.

| Topic | Candidate source / record | Status and limitation |
| --- | --- | --- |
| Old/new slabs | AY guidance | Excluded complex tables; no reviewed records. |
| Standard salary deduction | CBDT rows `itr1-2026-row-112`, `itr1-2026-row-215`, pages 10/16 | Pending human review; validation ceilings only. |
| 80C and shared 80C/80CCC/80CCD(1) limit | Section 80CCE identified | Not staged; temporal applicability and source need review. |
| 87A rebate | CBDT row `itr1-2026-row-192`, page 14 | Pending; old-regime ₹5 lakh case only, not complete new-regime conditions. |
| Rebate marginal relief | AY guidance tables | Excluded; no reviewed evidence. |
| Surcharge / surcharge marginal relief | AY guidance tables | Excluded; no reviewed evidence. |
| Health and education cess | AY guidance | Automatic paragraph only; no reviewed evidence. |
| 288A / 288B rounding | Sections identified in TAX_RULES.md | Not staged; verify historical applicability. |
| TDS | CBDT rows `itr1-2026-row-104`, `itr1-2026-row-113` | Pending; filing validations only. |
| Advance tax | CBDT rows `itr1-2026-row-104`, `itr1-2026-row-110` | Pending; row 110 describes a mismatch defect, not a general payment deadline. |
| Self-assessment tax | CBDT rows `itr1-2026-row-104`, `itr1-2026-row-111` | Pending; filing validation only, not complete law. |
| Regime election | CBDT rows `itr1-2026-row-189`, `itr1-2026-row-190` | Pending; limited filing conditions, not complete eligibility. |
| Taxpayer eligibility | AY guidance / CBDT rules | Partial; no independently reviewed complete evidence. |

Reviewed usable evidence count: **0**. Pending: **9** curated records and 82 unreviewed automatic passages in a separate index. Forty complex tables remain excluded in the 1B extraction. No statutory topic is currently generation-ready.

## Increment 1D review package coverage

The source-linked worksheet now has **16 pending candidates**: nine CBDT validation rows, five AY guidance table references and two guidance paragraphs. None is human-approved. Table records use an exact document-order table location and flattened text only as a locator, not as a normalized tax rule; review the original visual table and all footnotes. Candidate preparation adds no automatic approvals.

| Requested topic | Candidate for human investigation | Known gap |
| --- | --- | --- |
| Old/new slabs | `itd-ay2026-table-17` | Original table layout, age/regime conditions and footnotes must be reviewed. |
| Standard deduction | `itr1-2026-row-112`, `itr1-2026-row-215` | Filing-validation ceilings only; verify full legal conditions. |
| 80C and shared limit | `itd-ay2026-table-29` | Guidance table reference only; independent statutory applicability review required. |
| 87A rebate | `itd-ay2026-table-23`, `itr1-2026-row-192` | Verify residency, regime, exceptions and current-year scope. |
| Rebate marginal relief | No reliable candidate prepared | Obtain and review an applicable authoritative source. |
| Surcharge | `itd-ay2026-table-22` | Verify rate table, income category and exceptions. |
| Surcharge marginal relief | `itd-ay2026-table-24`, `itd-ay2026-paragraph-surcharge-explanation` | Verify regime/threshold conditions, original layout and footnotes. |
| Health and education cess | `itd-ay2026-paragraph-cess` | Verify source context and FY applicability. |
| Sections 288A and 288B | No local candidate | Direct official section downloads returned HTTP 403; temporal applicability remains to be reviewed. |
| TDS, advance and self-assessment tax | `itr1-2026-row-104`, `110`, `111`, `113` | These are return validations, including mismatch conditions, not comprehensive payment law. |
| Regime election | `itr1-2026-row-189`, `190` | Narrow return-validation conditions only. |
| Taxpayer eligibility | Table headings and source context | Not a standalone comprehensive eligibility record; verify before use. |

The original 82 automatic passages and 40 excluded ambiguous tables remain research artifacts. The new candidates are not claims of complete coverage. See `HUMAN_EVIDENCE_REVIEW.md` for review and correction instructions.

## AI-assisted corrections to pending review evidence

Sixteen original candidates were corrected and two official source-linked candidates added, yielding **18 pending and zero human-approved records**. Original candidates and excerpts are preserved, AI findings are recorded separately in [AI_EVIDENCE_REVIEW_FINDINGS.md](AI_EVIDENCE_REVIEW_FINDINGS.md), and supplementary source checksums/locations are captured in each applicable record. The source-aware review workflow validates corrected records against the original and supplementary snapshots and regenerates candidate digests. Ambiguous self-assessment date wording and the higher-threshold surcharge-relief reference liability remain unresolved and cannot be approved. Direct downloads of all five requested statutory/deduction webpages returned HTTP 403; complete sections 16, 20, 288A and 288B have not been acquired. The supplementary 2024 FAQ is historical and not proof of the AY 2026–27 new-regime ceiling.

## Six priority review candidates

The first six records of `rag/curated/review_candidates_priority.json` are prioritized for human review; all 18 records remain pending. The new-regime comparison now enumerates each bracket explicitly. Links to section 16, section 80CCE, the section 87A base and Finance Act 2025 section 20 are present where relevant, but their direct downloads were blocked (403) and their content and FY applicability are not independently verified. No superseded statutory thresholds are introduced to the index. The approved corpus remains empty. See `HUMAN_EVIDENCE_REVIEW.md` for checksum-verified local source staging and `AI_EVIDENCE_REVIEW_FINDINGS.md` for the AI-only findings.

## Statutory source integration — Increment A

Three user-supplied local statutory PDFs were checksum-staged and six priority candidates now reference them; three further candidates are pending. See [source verification](STATUTORY_SOURCE_VERIFICATION.md), [review packet](PRIORITY_EVIDENCE_REVIEW_PACKET.md), and the [21-row worksheet](review/HUMAN_EVIDENCE_REVIEW_STATUTORY.csv). All 21 are pending; checksum verifies bytes, not authenticity or applicability. Earlier candidates remain preserved and two approval guards remain active. Finance Act 2026 final-assessment charging source still needs local verification.
