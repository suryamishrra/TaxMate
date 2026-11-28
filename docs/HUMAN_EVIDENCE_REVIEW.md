# Human evidence review handoff

**No evidence in this package is approved.** The [corrected review worksheet](review/HUMAN_EVIDENCE_REVIEW_CORRECTED.csv) contains 18 pending AI-prepared candidates: 16 corrected original records and two supplementary official guidance records. The [prior worksheet](review/HUMAN_EVIDENCE_REVIEW_1D.csv) and original records are retained for comparison. This is not independent legal review. Source-linked references are recorded in `ai-service/taxmate-ai/rag/curated/review_candidates_corrected.json` (original: `review_candidates.json`); PDFs and HTML are local snapshots. An actual qualified human reviewer must make all decisions.

## Review procedure

1. Open the CSV in Excel or Google Sheets without changing column names or candidate fields. Open the official URL for each row; for PDF rows navigate to its page and validation rule. For guidance tables, the reference gives the table's 1-based document order and topic: find the **AY 2026–27** heading, applicable taxpayer/age/regime and surrounding footnotes. The flattened table excerpt is a locator, not a validated table reconstruction. For guidance paragraphs locate the quoted phrase and context.
2. Compare the source's date, legal authority and applicability to FY 2025–26 / AY 2026–27. Check every number, labels, thresholds, conditions, exceptions, footnotes and whether an ITR validation defect is being incorrectly stated as substantive law. Record unresolved or contradictory material in comments. Check checksum and source version if a site has changed. Pending sources do not establish complete statutory coverage.
3. Enter exactly `Yes` in all four assessment columns only when the financial year, numerical accuracy, conditions/exceptions and source authority have actually been checked. Choose exactly `Approved`, `Correction required`, `Rejected` or `Pending`. Every non-pending decision requires your identifier and review date in `YYYY-MM-DD`; approval requires all four `Yes`. If approving a corrected statement, put the complete corrected wording in `reviewer_corrected_text` and explain the correction in comments. Use `Correction required` when a correction cannot be safely approved yet. Large table references need a short, complete and faithful corrected statement with all relevant context before they can be indexed within the model token limit; otherwise leave pending or request correction.
4. Save a separate UTF-8 CSV; do not modify original candidate fields, IDs, checksum or digest. Avoid exposing the completed review to untrusted users. The import is a **trusted local administrator operation**, not an authenticated review service; reviewer identity is an attestation, not cryptographic proof. An organization should independently control write access and verify the reviewer.

## Commands

From the repository's `ai-service/taxmate-ai` directory, using the RAG environment in `RAG_ARCHITECTURE.md`:

```sh
python -m rag.review export --csv /tmp/taxmate-review-new.csv
python -m rag.review validate --csv /path/to/completed-review.csv
python -m rag.review import --csv /path/to/completed-review.csv --ledger /path/to/review-ledger.json
python -m rag.review coverage --csv /path/to/completed-review.csv --ledger /path/to/review-ledger.json
python -m rag.review rebuild --csv /path/to/completed-review.csv --ledger /path/to/review-ledger.json --db /tmp/taxmate-approved-knowledge.sqlite
```

Export refuses to overwrite an existing file. Validate/import verify all IDs, exact original candidate fields and current PDF/HTML checksums before making any changes. Import writes a separate ledger atomically and retains the original candidate. Coverage/rebuild revalidate the CSV and require it to match the ledger; reimport after changing decisions. Rebuild **replaces all records in the specified index**, so use a dedicated disposable knowledge index and never point it at the application database or a prior research index. It includes only approved records, preserves original and correction, and rejects oversized texts. Rebuild after any change, rejection or source update; an old index is not automatically invalidated. There is no online deployment or application hookup. The import accepts reviewer assertions but cannot verify the reviewer is human or that a statement is legally correct.

## Priorities and gaps

Review salary standard deductions and 87A, then old/new slabs and shared 80C cap, then cess/surcharge and payment/regime-election records. ITR-1 validation rules alone do not establish all eligibility. Rebate marginal relief, 288A/288B, complete 80C, taxpayer eligibility and fuller statutory sources remain gaps; official section pages returned HTTP 403 on direct download in this environment. Do not approve missing evidence by inference or merely because it matches the application. No source is approved and no assistant topic is generation-ready.


## AI-assisted correction update

The corrected worksheet displays supplementary source references and AI findings separately from human decisions. See [AI evidence review findings](AI_EVIDENCE_REVIEW_FINDINGS.md). Source and candidate digest checks invalidate prior reviews after a change: re-export and conduct a new review rather than copying old approvals. The ambiguous self-assessment row `itr1-2026-row-111` and surcharge-relief table `itd-ay2026-table-24` cannot be approved until the unresolved source issue is corrected and the software guard is appropriately reviewed. All 18 current rows remain pending.

## Six priority candidates — latest worksheet

Use [HUMAN_EVIDENCE_REVIEW_PRIORITY.csv](review/HUMAN_EVIDENCE_REVIEW_PRIORITY.csv), whose first six rows are `itd-ay2026-table-17`, `itr1-2026-row-112`, `itr1-2026-row-215`, `itd-ay2026-table-29`, `itd-ay2026-table-23` and `itd-ay2026-paragraph-cess`. The other twelve rows remain in the same worksheet because the review importer requires a decision for every candidate. Every decision is `Pending`, with reviewer identity and date blank. The earlier corrected worksheet and records remain unchanged. Candidate digests differ for the prioritized records; previous review decisions must not be copied forward.

New-regime slabs now list each lower/upper boundary explicitly. Review the source table, boundaries, taxpayer conditions and footnotes. Supplementary statutory reference links appear in the corresponding worksheet rows, but all four direct downloads returned HTTP 403; their `sha256` is null and their status is `not_acquired`. Read section 87A's base text **together with applicable amendments**, including Finance Act 2025 section 20. Do not treat a superseded base provision or an older FAQ as the current year's rate or index it as such. The two unresolved self-assessment and surcharge-relief rows remain approval-blocked.

### Staging a locally saved source

A trusted reviewer who obtained an official PDF or HTML file can calculate and retain its checksum independently, then stage it as follows from `ai-service/taxmate-ai`:

```sh
shasum -a 256 /path/to/official-document.pdf
python -m rag.import_official_source --source-id section16 --file /path/to/official-document.pdf --sha256 <verified-sha256> --out-dir /path/to/separate-review-source-staging
```

Allowed source IDs: `section16`, `section80cce`, `section87a`, `finance2025s20`. The command validates the supplied 64-character SHA-256, file size and PDF/HTML signature, writes a new content-addressed copy and JSON receipt without overwriting, and does **not** mark it approved, attach it to the corpus, alter the ledger, or index it. Compare the source's official origin, title, full text, amendments and FY applicability independently; a checksum verifies bytes, not origin or correctness. Give the reviewer the staged file and receipt. To bind an acquired document as permanent evidence, update its source manifest/candidate in a separately reviewed change and issue a new worksheet with new digests; do not overwrite a previously reviewed source or simply enter a hash into the worksheet.

## Increment A reviewer packet

Use [the concise priority packet](PRIORITY_EVIDENCE_REVIEW_PACKET.md) and the new [statutory worksheet](review/HUMAN_EVIDENCE_REVIEW_STATUTORY.csv). It contains 21 pending records, including the six updated priority candidates and three new narrowly scoped candidates. The original 18-record worksheet remains unchanged. Sources, hashes and outstanding applicability questions are documented in [source verification](STATUTORY_SOURCE_VERIFICATION.md). Follow the packet's explicit `--candidates` commands: the existing CLI default remains the older priority dataset. No human decision has been entered.

## Final statutory-source worksheet — 27 November 2026

Use [the short checklist](PRIORITY_EVIDENCE_REVIEW_CHECKLIST.md), [updated packet](PRIORITY_EVIDENCE_REVIEW_PACKET.md), and [final 21-row worksheet](review/HUMAN_EVIDENCE_REVIEW_STATUTORY_FINAL.csv). The earlier worksheets and candidates are preserved. The newly acquired assessment and amendment sources do not themselves constitute approval; all decisions remain pending and both existing unresolved-record guards remain active. Use the explicit final candidate filename in the checklist's validation/import commands.
