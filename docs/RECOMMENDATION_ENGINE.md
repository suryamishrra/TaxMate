# Personalized recommendation engine

Phase 5 generates deterministic, on-demand scenarios from a selected saved calculation owned by the authenticated user. It uses FY 2025–26 / AY 2026–27 and accepts only `FY2025-26-estimate-v4` snapshots; recommendation logic has its own `recommendations-2025-26-v1` version. An incompatible, incomplete or inconsistent snapshot requires a fresh supported estimate. Historical calculations are preserved. Users must confirm that the saved scenario remains applicable; document-derived annual salary must already have been approved and confirmed in the saved snapshot.

## Inputs and eligibility

The saved snapshot supplies annual salary, gross income, taxpayer scope declarations, regime, year and any prepaid credits. The user confirms eligible 80C and that no 80CCC or 80CCD(1) deductions occupy the shared limit. For an old-regime baseline, confirmed 80C must match the saved calculation; a new-regime baseline permits a separately confirmed amount for the old-regime comparison. The engine cannot independently verify payment eligibility, election rights, or user declarations. It does not derive verified values from unapproved OCR. Unsupported income, taxpayer conditions and deductions are outside the accepted estimator scope.

## Rules and calculation

* **Regime comparison:** reconstruct equivalent supported inputs and calculate old and new liabilities. The lower modeled liability is conditional on election eligibility and correct inputs; no right to switch is asserted.
* **Section 80C:** for an old-regime baseline, show existing eligible amount, remaining shared capacity and the impact of a hypothetical additional eligible payment. Exhausted and zero-benefit cases are reported explicitly. New-regime 80C simulation is inapplicable. Unused capacity is not proof of an eligible payment or a recommendation to purchase a product.
* **Simulator:** accepts a nonnegative hypothetical amount within the remaining shared capacity. The original scenario and all unrelated inputs remain unchanged.
* **Missing or incompatible information:** request confirmation or a fresh estimate instead of inventing monetary benefits. Provisions including 80D, HRA, NPS and special-rate income are not modeled.

The engine calculates baseline and alternative scenarios with the existing `TaxService.calculate` path and compares total estimated liability, not payable after credits. It uses the shared limit from `TaxRuleRegistry`, BigDecimal values, and the existing rebate, surcharge, relief, cess and rounding logic. Comparison appears before the 80C scenario; the results are alternatives and are never summed. No profile, approved OCR, history or hypothetical scenario is saved by these endpoints. The former request-based `/api/tax/recommendations` endpoint is retired and returns HTTP 410 for valid requests: its shared-limit assumptions could conflict with the confirmed saved-snapshot workflow. Clients must select an owned saved calculation and migrate to the endpoints below.

## API and privacy

* `GET /api/recommendations/capabilities`
* `POST /api/recommendations/generate`
* `POST /api/recommendations/simulate`

All require authentication. The selected calculation is looked up by both ID and user. Responses provide conditions, versions, assumptions, sources and limitations. No external AI provider receives financial data. No migration or new persistence table is needed.

## Evidence and sources

A tested old-regime scenario with ₹20,00,000 salary and ₹50,000 eligible 80C shows ₹1,00,000 remaining capacity and a modeled ₹31,200 liability reduction if that additional amount qualifies. This is an illustration, not a guaranteed saving. Tests also cover exhausted capacity, zero benefit, new-regime restrictions, rebate and surcharge boundaries, credits, version mismatch and user isolation.

* [Income Tax Department: section 80CCE shared limit](https://www.incometaxindia.gov.in/w/section-80cce-21)
* [Income Tax Department: individual return and regime guidance, AY 2026–27](https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1)
* [Income Tax Department: old and new regime FAQs](https://www.incometax.gov.in/iec/foportal/help/new-tax-vs-old-tax-regime-faqs)

This is a limited estimator, not certified filing software or individualized investment advice. Historical FY 2025–26 scenarios cannot establish present-year eligibility. A synthetic browser journey against Angular, Spring Boot and isolated PostgreSQL verified generation, simulation, refresh and representative positive, exhausted, zero-benefit and new-regime outcomes. Angular component tests use API spies; security and history checks also run at backend level.
