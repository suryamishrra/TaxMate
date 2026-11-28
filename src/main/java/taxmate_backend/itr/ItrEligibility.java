package taxmate_backend.itr;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** Conservative, self-declared screen; no tax return or government eligibility decision. */
@Service
public class ItrEligibility {
 public enum Residency { RESIDENT_ORDINARY, RESIDENT_NOT_ORDINARY, NON_RESIDENT }
 public enum Outcome { ELIGIBLE_WITHIN_SUPPORTED_SCOPE, ADDITIONAL_INFORMATION_REQUIRED, OUTSIDE_SUPPORTED_SCOPE, ELIGIBILITY_CANNOT_BE_ESTABLISHED }
 public enum StatutoryScreen { NO_IDENTIFIED_EXCLUSION, IDENTIFIED_EXCLUSION, NOT_ESTABLISHED }
 public record Questionnaire(Residency residency, Boolean individual, Boolean under60, BigDecimal totalIncome, Boolean salaryOrPension,
   Integer houseProperties, Boolean capitalGains, Boolean businessOrProfession, Boolean specialRateOtherIncome,
   BigDecimal agriculturalIncome, Boolean companyDirector, Boolean unlistedShares, Boolean foreignAsset,
   Boolean foreignIncome, Boolean foreignSigningAuthority, Boolean tds194N, Boolean deferredEsop,
   Boolean carryForwardLoss, Boolean section5aApportionment, Boolean otherEligibilityConditionsReviewed) {}
 public record Result(Outcome outcome, StatutoryScreen statutoryScreen, List<String> reasons, String disclaimer) {}
 public Result assess(Questionnaire q) {
  String disclaimer="Self-declared preliminary screen for FY 2025–26 / AY 2026–27; not an official eligibility decision or filing validation. Verify the full rule 12 conditions and current official instructions.";
  if(q==null) return new Result(Outcome.ADDITIONAL_INFORMATION_REQUIRED,StatutoryScreen.NOT_ESTABLISHED,List.of("Complete the eligibility questions."),disclaimer);
  List<String> missing=new ArrayList<>(), excluded=new ArrayList<>(), narrow=new ArrayList<>();
  if(q.individual()==null) missing.add("Confirm the taxpayer is an individual."); else if(!q.individual()) excluded.add("ITR-1 applies to individuals, not other taxpayer types.");
  if(q.residency()==null) missing.add("Residential status is required.");
  else if(q.residency()!=Residency.RESIDENT_ORDINARY) excluded.add("ITR-1 requires a resident other than not ordinarily resident.");
  if(q.totalIncome()==null) missing.add("Total income is required; do not substitute gross income.");
  else if(q.totalIncome().signum()<0) missing.add("Total income must be non-negative for this supported screen.");
  else if(q.totalIncome().compareTo(new BigDecimal("5000000"))>0 && Boolean.FALSE.equals(q.capitalGains())) excluded.add("Reported total income exceeds ₹50 lakh; review current official instructions.");
  else if(q.totalIncome().compareTo(new BigDecimal("5000000"))>0) narrow.add("Income threshold treatment with capital gains requires separate official review.");
  if(q.salaryOrPension()==null) missing.add("State whether salary or pension income is present."); else if(!q.salaryOrPension()) narrow.add("This preparation scope requires salary or pension income.");
  if(q.under60()==null) missing.add("Confirm whether the taxpayer is under 60."); else if(!q.under60()) narrow.add("The existing calculator supports only individuals under 60; this is not an ITR-1 age restriction.");
  if(q.houseProperties()==null) missing.add("Number of house properties with income is required."); else if(q.houseProperties()<0) missing.add("House-property count cannot be negative."); else if(q.houseProperties()>2) excluded.add("Income from more than two house properties is outside ITR-1."); else if(q.houseProperties()>0) narrow.add("House-property calculations are outside TaxMate's current preparation scope, even where ITR-1 may permit them.");
  if(q.agriculturalIncome()==null) missing.add("Agricultural income is required; enter zero only if confirmed."); else if(q.agriculturalIncome().signum()<0) missing.add("Agricultural income must be non-negative for this screen."); else if(q.agriculturalIncome().compareTo(new BigDecimal("5000"))>0) excluded.add("Agricultural income exceeds ₹5,000."); else if(q.agriculturalIncome().signum()>0) narrow.add("Agricultural income is outside TaxMate's current calculation scope.");
  if(q.capitalGains()==null) missing.add("Confirm whether any capital gains exist."); else if(q.capitalGains()) narrow.add("Capital gains require separate ITR assessment; some section 112A gains may be eligible for ITR-1 but are unsupported here.");
  check(q.businessOrProfession(),"business or professional income",missing,excluded);
  check(q.specialRateOtherIncome(),"other special-rate income",missing,excluded);
  check(q.companyDirector(),"company directorship",missing,excluded);
  check(q.unlistedShares(),"unlisted equity holdings",missing,excluded);
  check(q.foreignAsset(),"foreign assets",missing,excluded);
  check(q.foreignIncome(),"foreign income",missing,excluded);
  check(q.foreignSigningAuthority(),"foreign account signing authority",missing,excluded);
  check(q.tds194N(),"section 194N TDS",missing,excluded);
  check(q.deferredEsop(),"deferred ESOP tax",missing,excluded);
  check(q.carryForwardLoss(),"brought-forward or carried-forward losses",missing,excluded);
  check(q.section5aApportionment(),"section 5A income apportionment",missing,excluded);
  List<String> reasons=new ArrayList<>();reasons.addAll(excluded);reasons.addAll(narrow);reasons.addAll(missing);
  if(!excluded.isEmpty()) return new Result(Outcome.OUTSIDE_SUPPORTED_SCOPE,StatutoryScreen.IDENTIFIED_EXCLUSION,List.copyOf(reasons),disclaimer);
  if(!missing.isEmpty()) return new Result(Outcome.ADDITIONAL_INFORMATION_REQUIRED,StatutoryScreen.NOT_ESTABLISHED,List.copyOf(reasons),disclaimer);
  if(!narrow.isEmpty()) return new Result(Outcome.OUTSIDE_SUPPORTED_SCOPE,StatutoryScreen.NOT_ESTABLISHED,List.copyOf(reasons),disclaimer);
  if(!Boolean.TRUE.equals(q.otherEligibilityConditionsReviewed())) return new Result(Outcome.ELIGIBILITY_CANNOT_BE_ESTABLISHED,StatutoryScreen.NOT_ESTABLISHED,List.of("Review all other applicable rule 12 conditions and confirm that no further exclusion applies."),disclaimer);
  return new Result(Outcome.ELIGIBLE_WITHIN_SUPPORTED_SCOPE,StatutoryScreen.NO_IDENTIFIED_EXCLUSION,List.of("No exclusion was identified from the supplied answers and declaration; verify all applicable conditions independently."),disclaimer);
 }
 private void check(Boolean value,String label,List<String> missing,List<String> excluded) {if(value==null)missing.add("Confirm " + label + ".");else if(value)excluded.add("Reported " + label + " is outside the supported ITR-1 screen.");}
}
