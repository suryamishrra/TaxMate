# FY 2025–26 tax estimator verification

Verification date: 26 November 2026. Supported scope is limited to the user-declared resident individual under 60 with ordinary slab-rate income. The calculations below are estimates, not filing advice or independent confirmation of taxpayer declarations.

## Official basic calculator comparison

The [Income Tax Department e-filing calculator](https://eportal.incometax.gov.in/iec/foservices/#/TaxCalc/calculator) was opened in a browser, with Income-tax Act 1961, AY 2026–27, individual, resident and below 60 selected. Its basic calculator accepts already-taxable income; these checks use zero salary in TaxMate so no standard deduction changes the input. For the 80C case, ₹1 lakh was entered as old-regime Chapter VI-A deduction. No actual personal data was entered. The basic calculator explicitly directs users to the advanced calculator for marginal relief. It does not establish prepaid-tax behavior in these comparisons.

| Annual ordinary income | 80C | Official old | TaxMate old | Official new | TaxMate new | Result |
|---:|---:|---:|---:|---:|---:|---|
| ₹6,00,000 | ₹0 | ₹33,800 | ₹33,800 | ₹0 | ₹0 | Pass |
| ₹10,00,000 | ₹1,00,000 | ₹96,200 | ₹96,200 | ₹0 | ₹0 | Pass |
| ₹20,00,000 | ₹0 | ₹4,29,000 | ₹4,29,000 | ₹2,08,000 | ₹2,08,000 | Pass |
| ₹60,00,000 | ₹0 | ₹18,44,700 | ₹18,44,700 | ₹15,78,720 | ₹15,78,720 | Pass |

TaxMate outputs are asserted by `TaxRuleRegistryTests.officialBasicCalculatorRepresentativeResults`. No official calculator verification was performed for marginal-relief boundaries, salaried standard-deduction input or prepaid tax; the four checks above are not a comprehensive validation.

## Independently derived fixtures

The Income Tax Department [AY 2026–27 guidance](https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1) provides the ordinary-rate slabs, resident rebate, surcharge and cess. `TaxRuleRegistryTests.statutorySlabTaxImmediatelyAroundEachBoundary` asserts pre-rebate slab tax at ₹10 below, at and ₹10 above all old and new slab thresholds, so 288A rounding does not hide a boundary. For example: old ₹4,99,990 / ₹5,00,000 / ₹5,00,010 gives ₹12,499.50 / ₹12,500 / ₹12,502; new ₹11,99,990 / ₹12,00,000 / ₹12,00,010 gives ₹59,999 / ₹60,000 / ₹60,001.50. These tests passed.

The threshold and threshold-plus-₹10 surcharge fixtures are documented in `TAX_RULES.md`; all passed. The full range where marginal relief ceases, inputs immediately below every surcharge threshold, and every interaction with rebate/cess have not been independently verified. An official calculator comparison for these boundary cases remains outstanding.

[Section 288A](https://www.incometaxindia.gov.in/w/section-288a-31) rounds total income after ignoring paise. [Section 288B](https://www.incometaxindia.gov.in/hi/w/section-288b-58) rounds the payable/refund after ignoring paise; the estimator applies it to the absolute post-credit balance. `PrepaidTaxTests` passed zero, partial, exact, excess, multiple-category, negative/unconfirmed and both-regime cases. Example: ordinary income ₹6,00,010 old regime yields ₹33,802.08 before final rounding; confirmed credits ₹33,797 leave ₹5.08, rounded to payable ₹10. Rounding the liability first would incorrectly give ₹0 for this example. No interest, late fees or other adjustments are included; excess paid is not a guaranteed refund.

## Acceptance gaps

The fixture matrix is not yet comprehensive for rebate and surcharge relief cessation, nor is the full browser journey verified. The official calculator samples did not verify prepaid credits. Do not mark this estimator filing-ready or Phase 4 complete solely based on these checks.

### New-regime rebate marginal-relief cessation

With no deductions and ordinary taxable income, the first new-regime slab above ₹12 lakh is 15%. At ₹12,70,580, slab tax is ₹60,000 + 15% × ₹70,580 = ₹70,587, while the excess over ₹12 lakh is ₹70,580; marginal relief is ₹7 and estimated liability after cess and final rounding is ₹73,400. At ₹12,70,590, slab tax is ₹70,588.50, which is less than the excess ₹70,590; relief is zero and the corresponding estimate is ₹73,410. Both engine assertions passed. The official calculator's basic mode was not used for these cases.

## Increment 5 coverage inventory and outcome

- Slabs: below, at and above each supported slab boundary, from the official slab table.
- 87A: old and new threshold, new relief region and cessation around ₹12,70,588.24, plus 288A threshold interactions.
- Surcharge: all seven rate transitions below, at, above, within relief and around cessation; new-regime ₹5 crore no-rate-change case separately.
- Rounding and cess: paise, income threshold, post-credit ₹5 boundary on payable and excess, and no double rounding.
- 80C: zero/eligible/max cap, new-regime inapplicability, shared cap as user-confirmed. Pure hypothetical cases include existing deduction, maximum, zero benefit, rebate and surcharge proximity; they do not access profile or document repositories or save history.
- Official calculator: six already-taxable ordinary-income cases, including ₹50 lakh and ₹1 crore; the basic calculator does not calculate marginal relief and was not used to validate credits. Its results are not statutory certification.

Sources: [AY 2026–27 official slabs, rebate, surcharge, relief and cess](https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1), [section 80CCE shared limit](https://www.incometaxindia.gov.in/w/section-80cce-21), [section 288A](https://www.incometaxindia.gov.in/w/section-288a-31), [section 288B](https://www.incometaxindia.gov.in/hi/w/section-288b-58). Standard deduction source references remain above/in TAX_RULES.md.

### Independent algebra and 49 surcharge fixtures

For each threshold T, independent worksheet inputs are slab tax B at T, prior surcharge rate p and new rate q. For excess d, unreduced tax plus surcharge is `(B + 0.30d) × (1 + q)`; marginal-relief cap is `B × (1 + p) + d`. Equating these gives cessation excess `B(q−p)/(0.70−0.30q)`. The worksheet `scripts/derive_surcharge_fixtures.py` uses these separately supplied government-table values, not production code, and writes fixed expected amounts to `src/test/resources/surcharge-boundaries.json`. It chooses ₹10-grid points to reflect section 288A. For below-threshold cases it uses the previous rate; within relief it selects the lower of normal and capped liability. Cess is 4% of the resulting tax plus surcharge, and final estimated liability is rounded to ₹10 after ignoring paise.

The following rows are FY 2025–26, zero salary/deductions/credits, with user-confirmed resident/under-60/ordinary-income scope. Slab tax, surcharge, relief, cess and liability columns are independently calculated expected ₹ amounts. `SurchargeBoundaryFixtureTests` compared each displayed expected amount to the engine; all 49 passed, so actual equals expected for every row. 87A rebate is zero throughout this high-income matrix. `last-grid` is the highest ₹10-grid point at or below the exact algebraic intersection; when the intersection is exact, relief is already zero there.

| Scenario | Taxable income | Slab tax | Surcharge | Surcharge relief | Cess | Liability | Actual |
|---|---:|---:|---:|---:|---:|---:|---|
| OLD-5000000-below | 4999990 | 1312497 | 0 | 0 | 52499.88 | 1365000 | Pass |
| OLD-5000000-at | 5000000 | 1312500 | 0 | 0 | 52500 | 1365000 | Pass |
| OLD-5000000-above | 5000010 | 1312503 | 7 | 131243.3 | 52500.4 | 1365010 | Pass |
| OLD-5000000-within | 5097940 | 1341882 | 68558 | 65630.2 | 56417.6 | 1466860 | Pass |
| OLD-5000000-pre-end | 5195880 | 1371264 | 137116 | 10.4 | 60335.2 | 1568720 | Pass |
| OLD-5000000-last-grid | 5195890 | 1371267 | 137123 | 3.7 | 60335.6 | 1568730 | Pass |
| OLD-5000000-post-end | 5195900 | 1371270 | 137127 | 0 | 60335.88 | 1568730 | Pass |
| OLD-10000000-below | 9999990 | 2812497 | 281249.7 | 0 | 123749.868 | 3217500 | Pass |
| OLD-10000000-at | 10000000 | 2812500 | 281250 | 0 | 123750 | 3217500 | Pass |
| OLD-10000000-above | 10000010 | 2812503 | 281257 | 140618.45 | 123750.4 | 3217510 | Pass |
| OLD-10000000-within | 10107340 | 2844702 | 356388 | 70317.3 | 128043.6 | 3329130 | Pass |
| OLD-10000000-pre-end | 10214680 | 2876904 | 431526 | 9.6 | 132337.2 | 3440770 | Pass |
| OLD-10000000-last-grid | 10214690 | 2876907 | 431533 | 3.05 | 132337.6 | 3440780 | Pass |
| OLD-10000000-post-end | 10214700 | 2876910 | 431536.5 | 0 | 132337.86 | 3440780 | Pass |
| OLD-20000000-below | 19999990 | 5812497 | 871874.55 | 0 | 267374.862 | 6951750 | Pass |
| OLD-20000000-at | 20000000 | 5812500 | 871875 | 0 | 267375 | 6951750 | Pass |
| OLD-20000000-above | 20000010 | 5812503 | 871882 | 581243.75 | 267375.4 | 6951760 | Pass |
| OLD-20000000-within | 20465000 | 5952000 | 1197375 | 290625 | 285975 | 7435350 | Pass |
| OLD-20000000-pre-end | 20929990 | 6091497 | 1522868 | 6.25 | 304574.6 | 7918940 | Pass |
| OLD-20000000-last-grid | 20930000 | 6091500 | 1522875 | 0 | 304575 | 7918950 | Pass |
| OLD-20000000-post-end | 20930010 | 6091503 | 1522875.75 | 0 | 304575.15 | 7918950 | Pass |
| OLD-50000000-below | 49999990 | 14812497 | 3703124.25 | 0 | 740624.85 | 19256250 | Pass |
| OLD-50000000-at | 50000000 | 14812500 | 3703125 | 0 | 740625 | 19256250 | Pass |
| OLD-50000000-above | 50000010 | 14812503 | 3703132 | 1777494.11 | 740625.4 | 19256260 | Pass |
| OLD-50000000-within | 51508910 | 15265173 | 4759362 | 888752.01 | 800981.4 | 20825520 | Pass |
| OLD-50000000-pre-end | 53017810 | 15717843 | 5815592 | 9.91 | 861337.4 | 22394770 | Pass |
| OLD-50000000-last-grid | 53017820 | 15717846 | 5815599 | 4.02 | 861337.8 | 22394780 | Pass |
| OLD-50000000-post-end | 53017830 | 15717849 | 5815604.13 | 0 | 861338.1252 | 22394790 | Pass |
| NEW-5000000-below | 4999990 | 1079997 | 0 | 0 | 43199.88 | 1123200 | Pass |
| NEW-5000000-at | 5000000 | 1080000 | 0 | 0 | 43200 | 1123200 | Pass |
| NEW-5000000-above | 5000010 | 1080003 | 7 | 107993.3 | 43200.4 | 1123210 | Pass |
| NEW-5000000-within | 5080590 | 1104177 | 56413 | 54004.7 | 46423.6 | 1207010 | Pass |
| NEW-5000000-pre-end | 5161180 | 1128354 | 112826 | 9.4 | 49647.2 | 1290830 | Pass |
| NEW-5000000-last-grid | 5161190 | 1128357 | 112833 | 2.7 | 49647.6 | 1290840 | Pass |
| NEW-5000000-post-end | 5161200 | 1128360 | 112836 | 0 | 49647.84 | 1290840 | Pass |
| NEW-10000000-below | 9999990 | 2579997 | 257999.7 | 0 | 113519.868 | 2951520 | Pass |
| NEW-10000000-at | 10000000 | 2580000 | 258000 | 0 | 113520 | 2951520 | Pass |
| NEW-10000000-above | 10000010 | 2580003 | 258007 | 128993.45 | 113520.4 | 2951530 | Pass |
| NEW-10000000-within | 10098470 | 2609541 | 326929 | 64502.15 | 117458.8 | 3053930 | Pass |
| NEW-10000000-pre-end | 10196930 | 2639079 | 395851 | 10.85 | 121397.2 | 3156330 | Pass |
| NEW-10000000-last-grid | 10196940 | 2639082 | 395858 | 4.3 | 121397.6 | 3156340 | Pass |
| NEW-10000000-post-end | 10196950 | 2639085 | 395862.75 | 0 | 121397.91 | 3156350 | Pass |
| NEW-20000000-below | 19999990 | 5579997 | 836999.55 | 0 | 256679.862 | 6673680 | Pass |
| NEW-20000000-at | 20000000 | 5580000 | 837000 | 0 | 256680 | 6673680 | Pass |
| NEW-20000000-above | 20000010 | 5580003 | 837007 | 557993.75 | 256680.4 | 6673690 | Pass |
| NEW-20000000-within | 20446400 | 5713920 | 1149480 | 279000 | 274536 | 7137940 | Pass |
| NEW-20000000-pre-end | 20892790 | 5847837 | 1461953 | 6.25 | 292391.6 | 7602180 | Pass |
| NEW-20000000-last-grid | 20892800 | 5847840 | 1461960 | 0 | 292392 | 7602190 | Pass |
| NEW-20000000-post-end | 20892810 | 5847843 | 1461960.75 | 0 | 292392.15 | 7602200 | Pass |

### Exact intersections (excess over each threshold)

| Regime | Threshold ₹ | Cessation excess ₹ (approximate) |
|---|---:|---:|
| OLD | 5000000 | 195895.5223880597014925373134 |
| OLD | 10000000 | 214694.656488549618320610687 |
| OLD | 20000000 | 930000 |
| OLD | 50000000 | 3017826.82512733446519524618 |
| NEW | 5000000 | 161194.0298507462686567164179 |
| NEW | 10000000 | 196946.5648854961832061068702 |
| NEW | 20000000 | 892800 |

### Official calculator: additional exact thresholds

On 26 November 2026, Income-tax Act 1961, AY 2026–27, resident individual under 60, zero old-only deduction, already-taxable ordinary income: at ₹50,00,000 the official basic calculator showed old ₹13,65,000 and new ₹11,23,200; at ₹1,00,00,000 it showed old ₹32,17,500 and new ₹29,51,520. TaxMate produced the same results; these are asserted by `officialBasicCalculatorRepresentativeResults`. No marginal-relief, prepaid-credit or salaried-standard-deduction comparison was claimed from basic mode.

### Decision and limits

No new calculation discrepancy was found and the v4 rule version was retained. The independent boundary tests, existing API/history isolation tests and official comparisons support acceptance **only for the implemented FY 2025–26 estimator scope**, subject to user-confirmed eligibility, valid and nonduplicated credits, excluded interest/penalties and other documented limitations. This is not filing software, professional validation or statutory certification. Optional unsupported deductions and taxpayer categories remain out of scope. Full browser journey and live official marginal-relief/prepaid comparison remain unperformed; the latter is limited by official basic calculator capability, and the independent worksheets are the evidence used for relief.

Final automated execution: 64 backend test methods passed, including the 49 fixture rows within one test; 26 Angular tests passed and the production build passed with existing CSS warnings. Fixture rows are not presented as separate test-method counts. No calculation implementation changed in this increment, so no new migration or PostgreSQL persistence run was performed. The previously recorded PostgreSQL snapshot verification remains the persistence evidence.
