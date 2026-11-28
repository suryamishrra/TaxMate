# Tax estimate rules — FY 2025–26 / AY 2026–27

Status: **limited prototype, not independently validated filing software**. Registry identifier `FY2025-26-estimate-v4` identifies the implemented estimator, not an official government certification. Effective income period: 1 April 2025–31 March 2026. The API requires users to confirm that they are resident and under 60, all income is ordinary slab-rate income, no unsupported scenarios apply, and any 80C claim is eligible and not duplicated. These declarations are not independently verified; regime-election eligibility is not established. Users outside that scope must not rely on this estimate.

## Official sources and implementation

- [Income Tax Department: salaried individuals, AY 2026–27](https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1): old under-60 slabs ₹0–2.5 lakh nil, ₹2.5–5 lakh 5%, ₹5–10 lakh 20%, above ₹10 lakh 30%; new slabs ₹0–4 lakh nil, then 5%, 10%, 15%, 20%, 25% for successive ₹4 lakh bands, and 30% above ₹24 lakh. The page also describes resident 87A rebates, surcharge bands, marginal relief and 4% cess.
- [CBDT ITR-1 validation rules for AY 2026–27](https://www.incometax.gov.in/iec/foportal/sites/default/files/2026-05/CBDT_e-Filing_ITR%201_Validation%20Rules_AY%202026-27.pdf): new-regime salary standard deduction ceiling ₹75,000. [CBDT ITR-3 validation rules](https://www.incometax.gov.in/iec/foportal/sites/default/files/2026-06/CBDT_e-filing_ITR-3_Validation%20Rules_V1.0_AY%2026-27.pdf) describes old-regime ceiling ₹50,000 or salary, whichever is less.
- The estimator treats the user-verified input as eligible 80C, capped at ₹1.5 lakh under old regime; it does not establish eligibility or separately collect other shared-limit contributions. New regime does not apply this 80C input. Other potentially available deductions, including specified new-regime exceptions, are not modeled.
- Resident rebate implementation: up to ₹12,500 at taxable income up to ₹5 lakh old; up to ₹60,000 at ₹12 lakh new, with modeled marginal relief above that new-regime threshold. Surcharge rates and relief are modeled for ordinary income only; special-rate income is unsupported. These parts require further independent boundary verification before production reliance.

## Rounding and material limitations

[Section 288A](https://www.incometaxindia.gov.in/w/section-288a-31) describes rounding total income to ₹10 after ignoring paise. [Section 288B](https://www.incometaxindia.gov.in/hi/w/section-288b-58) describes rounding payable/refund. The estimator ignores paise and rounds non-negative taxable income to the nearest ₹10 before slab calculation. It keeps slab tax, rebate, surcharge and cess in exact decimal arithmetic, then ignores paise and rounds the estimated liability to the nearest ₹10. Confirmed prepaid credits are subtracted before the payable or excess is rounded. Interest and other filing adjustments are not modeled, and excess is not a guaranteed refund. Independent end-to-end verification remains necessary.

No HRA exemption, 80D, NPS, professional tax, guaranteed refund, losses, special-rate income, capital gains, business, foreign income or agricultural income integration is computed. The new-regime model assumes no eligible Chapter VI-A deductions rather than claiming that no exceptions exist. The user must independently verify age, residency, salary period, deduction eligibility and legal ability to elect a regime. No automated eligibility checks are made.

The comparison applies identical annual income inputs with each regime's supported deductions and saves both estimates. It identifies the lower **modeled** tax; it is not a universal recommendation. Historical calculations before V4 have no rule version or input snapshot and remain legacy records.

## Independent slab fixtures

`TaxRuleRegistryTests` contains manually derived pre-rebate, pre-cess fixtures from the official slab table: old ₹2.5 lakh → ₹0, ₹5 lakh → ₹12,500, ₹10 lakh → ₹1,12,500; new ₹4 lakh → ₹0, ₹8 lakh → ₹20,000, ₹12 lakh → ₹60,000, ₹16 lakh → ₹1,20,000, ₹20 lakh → ₹2,00,000, ₹24 lakh → ₹3,00,000. These validate selected slab boundaries only, not full statutory correctness.

## Increment 2 fixtures and scope (historical notes)

`TaxRuleRegistryTests` independently exercises ₹500004.99 → ₹500000, ₹500005 → ₹500010, and ₹500006.01 → ₹500010 for taxable-income rounding. For old-regime ordinary income with no deductions, ₹600010 produces ₹32502 slab tax, ₹1300.08 cess, and ₹33800 after rounding; ₹600030 produces ₹32506 slab tax, ₹1300.24 cess, and ₹33810 after rounding. These examples are derived from the slab table and 288A/288B, not verified against the official calculator. More independently checked surcharge, rebate and boundary fixtures are required.

Approved-document comparison requires owner-scoped approved salary and explicit confirmation that it is annual. Other ordinary income is entered separately; it saves two calculations with the document reference and original inputs. Taxpayer residency, age and special-income conditions are **still not collected or enforced**. 80D, NPS, HRA and professional tax are unsupported; their eligibility and required inputs must be designed before implementation. Prepaid tax and payable/refund separation remain unsupported.

## Increment 3 — estimator v3 (historical notes)

All public calculation and comparison requests now require `scope` confirmations; missing or false confirmations are rejected. This is a breaking API change for older clients. The pure internal calculation path enforces the same confirmations. New calculation snapshots include these declarations and a backend-produced breakdown; older snapshots are not recalculated. The V5 migration adds a nullable breakdown column.

The surcharge marginal-relief baseline includes tax **and applicable surcharge** at the preceding threshold. The new-regime rate remains 25% above ₹5 crore, so no new threshold is introduced there. Independent fixture at taxable income ₹1,00,00,010: old-regime tax before surcharge ₹28,12,503, previous threshold tax plus surcharge ₹30,93,750; marginal relief limits surcharge to ₹2,81,257 and final estimate is ₹32,17,510. New-regime slab tax ₹25,80,003, previous threshold tax plus surcharge ₹28,38,000; capped surcharge ₹2,58,007 and final estimate ₹29,51,530. Both include 4% cess and final ₹10 rounding. These calculations are derived from the [Income Tax Department surcharge and relief guidance](https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1); they were not checked against the official calculator. Other surcharge boundaries still need independent fixtures.

Pure-scenario fixture: old-regime annual salary ₹20 lakh, 80C ₹50,000 → estimated ₹3,97,800; with eligible 80C ₹1.5 lakh → ₹3,66,600; conditional modeled difference ₹31,200. This assumes all 80C eligibility and shared limits are met. No user profile or document is mutated and no history is saved by the pure method.

Prepaid TDS, advance tax, self-assessment tax and outstanding payable/refund are not modeled; section 288B applies to actual payable or refund after credits, so the current final rounded liability must not be presented as an actual balance. 80D, HRA, NPS and professional tax remain unsupported. Full independent statutory boundary validation and official calculator comparison are not yet complete.

Surcharge fixture table, independently derived from ordinary-rate slab tax at each threshold and the preceding surcharge rate. For each threshold, the `+₹10` case permits tax plus surcharge to rise only ₹10; slab tax itself rises ₹3, leaving a ₹7 increase in surcharge. Tests compare the engine output with these expected surcharge amounts:

| Regime | Threshold | Surcharge at threshold | Surcharge at threshold + ₹10 |
|---|---:|---:|---:|
| Old | ₹50 lakh | ₹0 | ₹7 |
| Old | ₹1 crore | ₹2,81,250 | ₹2,81,257 |
| Old | ₹2 crore | ₹8,71,875 | ₹8,71,882 |
| Old | ₹5 crore | ₹37,03,125 | ₹37,03,132 |
| New | ₹50 lakh | ₹0 | ₹7 |
| New | ₹1 crore | ₹2,58,000 | ₹2,58,007 |
| New | ₹2 crore | ₹8,37,000 | ₹8,37,007 |

All table fixtures passed. These are hand-derived examples, not official calculator results. Further fixtures below the thresholds, at the point relief ceases, and for all rebate and rounding interactions remain necessary.

## Increment 4: prepaid credits

Estimator `FY2025-26-estimate-v4` accepts an optional user-confirmed `prepaidTax` object for annual TDS, advance tax and self-assessment tax. Missing input is unknown, not zero. When supplied, the total is subtracted from unrounded estimated liability and the absolute payable or excess is rounded under section 288B. Excess is not a guaranteed refund. Interest, penalties and other adjustments remain excluded; the application cannot independently verify credits or detect duplicate entries. V5 JSON snapshots carry these values without a schema change. `docs/TAX_VERIFICATION.md` records the official calculator checks and independent fixture gaps.

## Increment 5 verification and limited-scope acceptance

The current estimator remains `FY2025-26-estimate-v4`. No calculation semantics or historical records were changed. Independent worksheets and 49 tested surcharge threshold/cessation cases, rebate/rounding cases, official calculator comparisons and their limits are documented in `TAX_VERIFICATION.md`. Under section 80CCE the ₹1.5 lakh limit is shared with 80CCC and 80CCD(1): [Income Tax Department](https://www.incometaxindia.gov.in/w/section-80cce-21). The application relies on users to account for shared-limit amounts and verify eligibility. The limited FY 2025–26 estimator has passed the documented verification gate; this does not establish filing readiness or validate user declarations.
