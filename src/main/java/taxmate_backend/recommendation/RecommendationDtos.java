package taxmate_backend.recommendation;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.constraints.*;
import taxmate_backend.dto.TaxDtos.*;

public final class RecommendationDtos {
 private RecommendationDtos() {}
 public record ContextRequest(@NotNull @Positive Long calculationId,
   @NotNull @AssertTrue(message="Confirm the saved financial scenario is applicable") Boolean baselineConfirmed,
   @NotNull @DecimalMin("0") BigDecimal eligible80C,
   @NotNull @AssertTrue(message="Confirm no other deductions use the shared 80C limit") Boolean noOtherSharedDeductions) {}
 public record SimulationRequest(@NotNull @jakarta.validation.Valid ContextRequest context,
   @NotNull @DecimalMin("0") BigDecimal additional80C) {}
 public record ScenarioContext(Long calculationId,FinancialYear financialYear,String assessmentYear,TaxRegime baselineRegime,
   String taxRuleVersion,BigDecimal grossIncome,BigDecimal salaryIncome,BigDecimal eligible80C,BigDecimal baselineLiability) {}
 public record Result(String id,String type,String title,String eligibilityStatus,BigDecimal existing80C,
   BigDecimal remainingCapacity,BigDecimal additionalDeduction,BigDecimal baselineLiability,
   BigDecimal scenarioLiability,BigDecimal estimatedReduction,String explanation,List<String> confirmations,
   List<String> sources,List<String> limitations) {}
 public record Analysis(ScenarioContext context,String recommendationRuleVersion,List<Result> recommendations,String disclaimer) {}
}
