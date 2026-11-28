# Priority evidence review checklist

**For an actual independent reviewer.** The suggestions below are AI-assisted and are not approval. Scope: FY 2025–26 / AY 2026–27; resident individual under 60, ordinary slab-rate income. PDF page numbers are one-based. Each suggested disposition is **Pending** until reviewed. Source checksums establish byte integrity, not authenticity or applicability. Use [full packet](PRIORITY_EVIDENCE_REVIEW_PACKET.md) and [source verification](STATUTORY_SOURCE_VERIFICATION.md) for excerpts, hashes and context.

- [ ] **Old/new slabs (`itd-ay2026-table-17`):** [Finance Act 2026](official_sources/271439.pdf) pp.2, 80 s.2(1), Part I-A Paragraph A(I); [Finance Act 2025](official_sources/262125.pdf) pp.24–25 s.25. Check each threshold, progressive rates, ordinary-income scope and under-60 condition. Senior and special-rate rules are outside scope. Do not use Finance Act 2026 s.3 or Part I-B. Suggested: Pending.
- [ ] **Old standard deduction (`itr1-2026-row-112`):** [consolidated Act](<official_sources/Income_Tax_Act_1961_as_amended_by_FA_Act_2026%20(1).pdf>) p.165 s.16(ia), and [2025 amendment](official_sources/265618.pdf) p.2 s.3. Confirm deduction is the lesser of salary and ₹50,000, for eligible salary; not an unconditional flat deduction. Suggested: Pending.
- [ ] **New standard deduction (`itr1-2026-row-215`):** [2024 Act](official_sources/256436.pdf) p.21 s.10; [2025 amendment](official_sources/265618.pdf) p.2 s.3; consolidated Act p.165; 2025 Finance Act pp.24–25. Confirm salary-based restriction, ₹75,000 ceiling, clause (iii) and each effective/assessment date. Suggested: Pending.
- [ ] **80C shared ceiling (`itd-ay2026-table-29`):** consolidated Act pp.407 and 569, ss.80CCE and 115BAC(2); original guidance table. Confirm eligible payments, ₹1.5 lakh shared 80C/80CCC/80CCD(1) cap and old-regime applicability; exclusions and other limits may apply. Suggested: Pending.
- [ ] **Basic rebate (`itd-ay2026-table-23`):** consolidated Act p.508 s.87A; [Finance Act 2025](official_sources/262125.pdf) p.23 s.20; [Finance Act 2026](official_sources/271439.pdf) p.79 s.161. Verify resident-individual conditions, old ₹5 lakh/₹12,500, new ₹12 lakh/₹60,000, actual tax and 115BAC slab-rate limits and special-rate exceptions. Check the “both” → “all” amendment against its own and s.20's effective dates. Suggested: Pending.
- [ ] **Rebate marginal relief (`statute-87a-marginal-relief`):** consolidated Act p.508 and Finance Acts 2025 p.23, 2026 p.79. Verify the above-₹12 lakh condition, excess-income comparison and slab-rate tax limit. This is **not surcharge marginal relief**. Suggested: Pending.
- [ ] **Health and education cess (`itd-ay2026-paragraph-cess`):** Finance Act 2026 p.9 s.2(6). Verify 4% on income tax plus applicable surcharge after applicable relief, within the cited assessment context. Suggested: Pending.
- [ ] **Surcharge rates (`itd-ay2026-table-22`):** Finance Act 2026 p.7 s.2(4)(b), entry 10; pp.82–83 Part I-A Paragraph F. Verify threshold boundaries and old/new rates for ordinary income; special-rate income/dividends require source-specific treatment and remain outside this candidate. Suggested: Pending.
- [ ] **Surcharge marginal relief (`itd-ay2026-table-24` and threshold summary):** Finance Act 2026 pp.8–9 s.2(5), entry 6; p.84 Part I-A Paragraph F Table 2. Verify threshold tax **plus applicable surcharge**, excess-income cap and higher-threshold cases. This is not rebate relief; the table-24 approval guard remains active pending independent review and a separately reviewed guard change. Suggested: Pending.

## Record a genuine decision

1. Copy [the current 21-row worksheet](review/HUMAN_EVIDENCE_REVIEW_STATUTORY_FINAL.csv). Keep all candidate/source/digest columns unchanged. Leave unreviewed rows `Pending`.
2. In reviewed rows choose `Approved`, `Correction required`, `Rejected`, or `Pending`. For a non-pending decision enter your own identifier and date (`YYYY-MM-DD`). Approval requires `Yes` in all four assessment columns. For a table candidate include complete reviewer-corrected wording; explain corrections in comments. Guards prevent approval of the unresolved self-assessment and surcharge-relief rows even if fields are filled.
3. Give the completed CSV to Codex. From `ai-service/taxmate-ai`, validate and then import the reviewer's decisions with the existing ledger:

```sh
python -m rag.review validate --candidates rag/curated/review_candidates_statutory_final.json --csv /path/to/completed.csv
python -m rag.review import --candidates rag/curated/review_candidates_statutory_final.json --csv /path/to/completed.csv --ledger /path/to/review-ledger.json
```

All 21 rows must remain present. Reviewer identifiers are attestations, not authenticated identities. No approval or independent professional validation has been made in this package; normal tax-answer generation remains disabled.
