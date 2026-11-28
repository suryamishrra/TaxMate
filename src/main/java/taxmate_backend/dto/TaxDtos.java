package taxmate_backend.dto;
import jakarta.validation.constraints.*; import jakarta.validation.Valid; import java.math.BigDecimal; import java.time.Instant; import java.util.List;
public final class TaxDtos {private TaxDtos(){}
 public enum FinancialYear { FY_2025_26 }
 public enum TaxRegime { OLD, NEW }
 /** deductions is a user-verified section 80C amount; this engine does not determine eligibility. */
 public record TaxpayerScope(@NotNull @AssertTrue(message="Only resident individuals under 60 are supported") Boolean residentUnder60,
   @NotNull @AssertTrue(message="Confirm income is ordinary slab-rate income") Boolean ordinaryIncomeOnly,
   @NotNull @AssertTrue(message="Special-rate income and other unsupported scenarios are not supported") Boolean noUnsupportedIncome,
   @NotNull @AssertTrue(message="Confirm any entered 80C amount is eligible and not duplicated") Boolean deductionEligibilityConfirmed){}
 public record PrepaidTax(@NotNull @DecimalMin("0") BigDecimal tds,@NotNull @DecimalMin("0") BigDecimal advanceTax,@NotNull @DecimalMin("0") BigDecimal selfAssessmentTax,@NotNull @AssertTrue(message="Confirm prepaid tax amounts are complete and not duplicated") Boolean confirmed){}
 public record PrepaidTaxResult(BigDecimal tds,BigDecimal advanceTax,BigDecimal selfAssessmentTax,BigDecimal total,BigDecimal outstandingPayable,BigDecimal excessPaid){}
 public record CalculationRequest(@NotNull FinancialYear financialYear,@NotNull TaxRegime regime,@NotNull @DecimalMin("0") BigDecimal grossIncome,@NotNull @DecimalMin("0") BigDecimal salaryIncome,@NotNull @DecimalMin("0") BigDecimal deductions,@NotNull @Valid TaxpayerScope scope,@Valid PrepaidTax prepaidTax){
  public CalculationRequest(FinancialYear y,TaxRegime r,BigDecimal gross,BigDecimal salary,BigDecimal deduction,TaxpayerScope scope){this(y,r,gross,salary,deduction,scope,null);}
  public CalculationRequest(FinancialYear y,TaxRegime r,BigDecimal gross,BigDecimal salary,BigDecimal deduction){this(y,r,gross,salary,deduction,null,null);}}
 public record ComparisonRequest(@NotNull FinancialYear financialYear,@NotNull @DecimalMin("0") BigDecimal grossIncome,@NotNull @DecimalMin("0") BigDecimal salaryIncome,@NotNull @DecimalMin("0") BigDecimal deductions,@NotNull @Valid TaxpayerScope scope,@Valid PrepaidTax prepaidTax){
  public ComparisonRequest(FinancialYear y,BigDecimal gross,BigDecimal salary,BigDecimal deduction,TaxpayerScope scope){this(y,gross,salary,deduction,scope,null);}
  public ComparisonRequest(FinancialYear y,BigDecimal gross,BigDecimal salary,BigDecimal deduction){this(y,gross,salary,deduction,null,null);}}
 public record ApprovedSalaryComparisonRequest(@NotNull FinancialYear financialYear,@NotNull @DecimalMin("0") BigDecimal otherIncome,@NotNull @DecimalMin("0") BigDecimal deductions,@NotNull @AssertTrue(message="Confirm that the approved gross salary is an annual amount") Boolean annualGrossSalaryConfirmed,@NotNull @Valid TaxpayerScope scope,@Valid PrepaidTax prepaidTax){}
 public record ComparisonResponse(CalculationResponse oldRegime,CalculationResponse newRegime,BigDecimal difference,String lowerRegime,String ruleVersion,String disclaimer){}
 public record ApprovedSalaryCalculationRequest(@NotNull FinancialYear financialYear,@NotNull TaxRegime regime,@NotNull @DecimalMin("0") BigDecimal deductions,@NotNull @AssertTrue(message="Confirm that the approved gross salary is an annual amount") Boolean annualGrossSalaryConfirmed,@NotNull @Valid TaxpayerScope scope,@Valid PrepaidTax prepaidTax){
  public ApprovedSalaryCalculationRequest(FinancialYear y,TaxRegime r,BigDecimal deduction,Boolean confirmed,TaxpayerScope scope){this(y,r,deduction,confirmed,scope,null);}
  public ApprovedSalaryCalculationRequest(FinancialYear y,TaxRegime r,BigDecimal deduction,Boolean confirmed){this(y,r,deduction,confirmed,null,null);}}
 public record SlabBreakdown(BigDecimal lower,BigDecimal upper,BigDecimal rate,BigDecimal taxableAmount,BigDecimal tax){}
 public record CalculationBreakdown(String assessmentYear,String ruleVersion,List<String> sources,BigDecimal salaryIncome,BigDecimal ordinaryOtherIncome,BigDecimal grossIncome,BigDecimal exemptions,BigDecimal standardDeduction,BigDecimal eligible80C,BigDecimal taxableIncomeBeforeRounding,BigDecimal taxableIncomeAfterRounding,List<SlabBreakdown> slabs,BigDecimal slabTax,BigDecimal section87ARebate,BigDecimal rebateMarginalRelief,BigDecimal surchargeBeforeRelief,BigDecimal surchargeMarginalRelief,BigDecimal surcharge,BigDecimal cess,BigDecimal liabilityBeforeFinalRounding,BigDecimal estimatedLiability,PrepaidTaxResult prepaidTax){}
 public record CalculationResponse(FinancialYear financialYear,TaxRegime regime,BigDecimal grossIncome,BigDecimal salaryIncome,BigDecimal standardDeduction,BigDecimal eligibleDeductions,BigDecimal taxableIncome,BigDecimal taxBeforeRebate,BigDecimal rebate,BigDecimal surcharge,BigDecimal taxBeforeCess,BigDecimal healthAndEducationCess,BigDecimal estimatedTax,List<String> assumptions,List<String> limitations,CalculationBreakdown breakdown){
  public CalculationResponse(FinancialYear y,TaxRegime r,BigDecimal gross,BigDecimal salary,BigDecimal standard,BigDecimal deductions,BigDecimal income,BigDecimal tax,BigDecimal rebate,BigDecimal surcharge,BigDecimal beforeCess,BigDecimal cess,BigDecimal total,List<String> assumptions,List<String> limitations){this(y,r,gross,salary,standard,deductions,income,tax,rebate,surcharge,beforeCess,cess,total,assumptions,limitations,null);}}
 public record SavedCalculationResponse(Long id,String source,Long sourceDocumentId,FinancialYear financialYear,TaxRegime regime,BigDecimal grossIncome,BigDecimal salaryIncome,BigDecimal inputDeductions,CalculationResponse calculation,Instant createdAt,String ruleVersion,String assessmentYear,String inputSnapshot){}
 public record Recommendation(String title,String reason,String condition,BigDecimal potentialAdditionalDeduction,BigDecimal potentialTaxReduction,String documentRequired,String limitations){}
 public record RecommendationResponse(List<Recommendation> recommendations,String disclaimer){}
}
