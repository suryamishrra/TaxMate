package taxmate_backend.service;

import java.math.*;
import java.util.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.tax.TaxRuleRegistry;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.SavedTaxCalculation;
import taxmate_backend.entity.SavedTaxRecommendation;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.repository.SavedTaxRecommendationRepository;

/** FY 2025-26 (AY 2026-27) normal-rate resident-individual estimate only. */
@Service
public class TaxService {
 private static final BigDecimal ZERO=BigDecimal.ZERO, CESS=new BigDecimal("0.04"), MAX_80C=TaxRuleRegistry.SECTION_80C_SHARED_LIMIT, OLD_STANDARD_DEDUCTION=new BigDecimal("50000"), NEW_STANDARD_DEDUCTION=new BigDecimal("75000");
 private static final BigDecimal L50=new BigDecimal("5000000"), CR1=new BigDecimal("10000000"), CR2=new BigDecimal("20000000"), CR5=new BigDecimal("50000000");
 private final SavedTaxCalculationRepository calculations;
 private final SavedTaxRecommendationRepository savedRecommendations;
 private final ObjectMapper mapper;

 public TaxService(SavedTaxCalculationRepository calculations, SavedTaxRecommendationRepository savedRecommendations, ObjectMapper mapper) {
  this.calculations=calculations; this.savedRecommendations=savedRecommendations; this.mapper=mapper;
 }

 /** Calculates without persistence for internal use and deterministic tax-rule tests. */
 public CalculationResponse calculate(CalculationRequest r){
  if(r == null || r.scope() == null || !Boolean.TRUE.equals(r.scope().residentUnder60()) || !Boolean.TRUE.equals(r.scope().ordinaryIncomeOnly()) || !Boolean.TRUE.equals(r.scope().noUnsupportedIncome()) || !Boolean.TRUE.equals(r.scope().deductionEligibilityConfirmed()))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm the supported taxpayer, income and deduction conditions");
  if(r.grossIncome()==null || r.salaryIncome()==null || r.deductions()==null || r.grossIncome().signum()<0 || r.salaryIncome().signum()<0 || r.deductions().signum()<0 || r.regime()==null)
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Valid non-negative income and deduction inputs are required");
  if (r.prepaidTax()!=null && (!Boolean.TRUE.equals(r.prepaidTax().confirmed()) || r.prepaidTax().tds()==null || r.prepaidTax().advanceTax()==null || r.prepaidTax().selfAssessmentTax()==null || r.prepaidTax().tds().signum()<0 || r.prepaidTax().advanceTax().signum()<0 || r.prepaidTax().selfAssessmentTax().signum()<0))
   throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm non-negative, non-duplicated prepaid tax amounts");
  if(r.financialYear()!=FinancialYear.FY_2025_26)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Only FY 2025-26 is supported");
  if(r.salaryIncome().compareTo(r.grossIncome())>0)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Salary income cannot exceed gross income");
  var rules=TaxRuleRegistry.forYear(r.financialYear(),r.regime());
  BigDecimal standardDeduction=r.salaryIncome().min(rules.standardDeduction());
  BigDecimal incomeBeforeChapterVia=r.grossIncome().subtract(standardDeduction);
  BigDecimal deductions=r.regime()==TaxRegime.OLD?r.deductions().min(MAX_80C).min(incomeBeforeChapterVia):ZERO;
  BigDecimal unroundedIncome=normalize(incomeBeforeChapterVia.subtract(deductions));
  BigDecimal income=roundTen(unroundedIncome); BigDecimal beforeRebate=slab(income,r.regime());
  BigDecimal rebate=rebate(income,beforeRebate,r.regime()); BigDecimal taxAfterRebate=normalize(beforeRebate.subtract(rebate));
  BigDecimal surcharge=surcharge(income,taxAfterRebate,r.regime()); BigDecimal beforeCess=normalize(taxAfterRebate.add(surcharge));
  BigDecimal cess=normalize(beforeCess.multiply(CESS)); BigDecimal finalTax=roundTen(beforeCess.add(cess));
  var lines=rules.slabs().stream().map(s -> {
   BigDecimal amount=normalize((s.upper()==null?income:income.min(s.upper())).subtract(s.lower()).max(ZERO));
   return new SlabBreakdown(s.lower(),s.upper(),s.rate(),amount,normalize(amount.multiply(s.rate())));
  }).toList();
  BigDecimal surchargeRaw=rawSurcharge(income,taxAfterRebate,r.regime());
  BigDecimal rebateRegular=income.compareTo(rules.rebateThreshold())<=0?rebate:ZERO;
  BigDecimal rebateRelief=normalize(rebate.subtract(rebateRegular));
  PrepaidTaxResult prepaid=null;
  if(r.prepaidTax()!=null) {
   var p=r.prepaidTax(); BigDecimal total=normalize(p.tds().add(p.advanceTax()).add(p.selfAssessmentTax()));
   BigDecimal balance=beforeCess.add(cess).subtract(total);
   prepaid=new PrepaidTaxResult(p.tds(),p.advanceTax(),p.selfAssessmentTax(),total,roundTen(balance.max(ZERO)),roundTen(balance.negate().max(ZERO)));
  }
  var breakdown=new CalculationBreakdown(rules.assessmentYear(),rules.version(),rules.sources(),money(r.salaryIncome()),normalize(r.grossIncome().subtract(r.salaryIncome())),money(r.grossIncome()),ZERO,money(standardDeduction),money(deductions),unroundedIncome,income,lines,beforeRebate,rebateRegular,rebateRelief,surchargeRaw,normalize(surchargeRaw.subtract(surcharge)),surcharge,cess,normalize(beforeCess.add(cess)),finalTax,prepaid);
  return new CalculationResponse(r.financialYear(),r.regime(),money(r.grossIncome()),money(r.salaryIncome()),money(standardDeduction),money(deductions),money(income),beforeRebate,rebate,surcharge,beforeCess,cess,finalTax,
   List.of("FY 2025-26 (AY 2026-27)","Resident individual with normal-rate income",r.regime()==TaxRegime.OLD?"Salary standard deduction is the lesser of salary income and ₹50,000":"Salary standard deduction is the lesser of salary income and ₹75,000",r.regime()==TaxRegime.OLD?"User-entered deductions are treated as eligible section 80C and capped at ₹150,000":"Chapter VI-A deductions are not applied under the new regime"),
   List.of("Not a filing calculation: excludes special-rate income, capital gains, agricultural-income rate effects, losses, interest, late fees, exemptions and deductions other than the limited 80C input","Old-regime senior/super-senior citizen slabs require data this API does not collect","Taxpayer must independently establish salary classification, deduction eligibility and regime-election requirements","Income is rounded under section 288A and estimated liability under section 288B; estimated credits exclude interest, penalties and other filing adjustments; excess is not a guaranteed refund"),breakdown);
 }

 public CalculationResponse calculateAndSave(AppUser user, CalculationRequest request) {
  CalculationResponse result=calculate(request);
  var saved=new SavedTaxCalculation(user,"MANUAL",null,request.deductions(),result,json(result.assumptions()),json(result.limitations()));
  var rules=TaxRuleRegistry.forYear(request.financialYear(),request.regime());
  saved.setRuleSnapshot(rules.version(),rules.assessmentYear(),json(request));
  saved.setBreakdownJson(json(result.breakdown()));
  calculations.save(saved);
  return result;
 }

 public ComparisonResponse compare(AppUser user, ComparisonRequest request) {
  CalculationResponse oldResult=calculateAndSave(user,new CalculationRequest(request.financialYear(),TaxRegime.OLD,request.grossIncome(),request.salaryIncome(),request.deductions(),request.scope(),request.prepaidTax()));
  CalculationResponse newResult=calculateAndSave(user,new CalculationRequest(request.financialYear(),TaxRegime.NEW,request.grossIncome(),request.salaryIncome(),request.deductions(),request.scope(),request.prepaidTax()));
  int comparison=oldResult.estimatedTax().compareTo(newResult.estimatedTax());
  return new ComparisonResponse(oldResult,newResult,oldResult.estimatedTax().subtract(newResult.estimatedTax()).abs(),comparison<0?"OLD":comparison>0?"NEW":"EQUAL",TaxRuleRegistry.forYear(request.financialYear(),TaxRegime.OLD).version(),"Comparison is limited to these inputs; it does not establish eligibility to elect a regime.");
 }

 public ComparisonResponse compareApprovedSalary(AppUser user, Long documentId, ApprovedSalaryComparisonRequest request, BigDecimal annualSalary) {
  if (!Boolean.TRUE.equals(request.annualGrossSalaryConfirmed())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm that the approved gross salary is an annual amount");
  BigDecimal gross=annualSalary.add(request.otherIncome());
  CalculationResponse oldResult=calculate(new CalculationRequest(request.financialYear(),TaxRegime.OLD,gross,annualSalary,request.deductions(),request.scope(),request.prepaidTax()));
  CalculationResponse newResult=calculate(new CalculationRequest(request.financialYear(),TaxRegime.NEW,gross,annualSalary,request.deductions(),request.scope(),request.prepaidTax()));
  for (CalculationResponse result:List.of(oldResult,newResult)) {
   var saved=new SavedTaxCalculation(user,"APPROVED_SALARY",documentId,request.deductions(),result,json(result.assumptions()),json(result.limitations()));
   var rules=TaxRuleRegistry.forYear(request.financialYear(),result.regime());
   saved.setRuleSnapshot(rules.version(),rules.assessmentYear(),json(Map.of("request",request,"approvedAnnualSalary",annualSalary)));
   saved.setBreakdownJson(json(result.breakdown()));
   calculations.save(saved);
  }
  int difference=oldResult.estimatedTax().compareTo(newResult.estimatedTax());
  return new ComparisonResponse(oldResult,newResult,oldResult.estimatedTax().subtract(newResult.estimatedTax()).abs(),difference<0?"OLD":difference>0?"NEW":"EQUAL",TaxRuleRegistry.forYear(request.financialYear(),TaxRegime.OLD).version(),"Comparison is limited to these inputs; it does not establish eligibility to elect a regime.");
 }

 public CalculationResponse calculateApprovedSalary(ApprovedSalaryCalculationRequest r,BigDecimal approvedAnnualSalary){
  if(!Boolean.TRUE.equals(r.annualGrossSalaryConfirmed()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Confirm that the approved gross salary is an annual amount");
  return calculate(new CalculationRequest(r.financialYear(),r.regime(),approvedAnnualSalary,approvedAnnualSalary,r.deductions(),r.scope(),r.prepaidTax()));
 }

 public CalculationResponse calculateApprovedSalaryAndSave(AppUser user, Long documentId, ApprovedSalaryCalculationRequest request, BigDecimal approvedAnnualSalary) {
  CalculationResponse result=calculateApprovedSalary(request,approvedAnnualSalary);
  var saved=new SavedTaxCalculation(user,"APPROVED_SALARY",documentId,request.deductions(),result,json(result.assumptions()),json(result.limitations()));
  var rules=TaxRuleRegistry.forYear(request.financialYear(),request.regime());
  saved.setRuleSnapshot(rules.version(),rules.assessmentYear(),json(Map.of("request",request,"approvedAnnualSalary",approvedAnnualSalary)));
  saved.setBreakdownJson(json(result.breakdown()));
  calculations.save(saved);
  return result;
 }

 public List<SavedCalculationResponse> history(AppUser user) {
  return calculations.findByUserOrderByCreatedAtDesc(user).stream().map(this::response).toList();
 }

 public List<FinancialYear> historyYears(AppUser user) { return calculations.findFinancialYears(user); }
 public List<SavedCalculationResponse> historyPage(AppUser user, FinancialYear year, int page, int size) {
  return calculations.findByUserAndFinancialYearOrderByCreatedAtDescIdDesc(user, year, org.springframework.data.domain.PageRequest.of(page,size)).stream().map(this::response).toList();
 }

 public List<SavedCalculationResponse> comparisonCandidates(AppUser user, SavedCalculationResponse anchor, int page) {
  return calculations.comparisonCandidates(user,anchor.financialYear(),anchor.regime()==TaxRegime.OLD?TaxRegime.NEW:TaxRegime.OLD,anchor.ruleVersion(),anchor.source(),anchor.sourceDocumentId(),anchor.grossIncome(),anchor.salaryIncome(),anchor.inputDeductions(),org.springframework.data.domain.PageRequest.of(page,64)).stream().map(this::response).toList();
 }

 public SavedCalculationResponse historyItem(AppUser user, Long id) {
  SavedTaxCalculation saved=calculations.findByIdAndUser(id,user).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Saved tax calculation not found"));
  return response(saved);
 }

 public RecommendationResponse recommend(CalculationRequest r){
  if(r==null || r.financialYear()==null || r.regime()==null || r.grossIncome()==null || r.salaryIncome()==null || r.deductions()==null)
   return noRecommendations("A financial year, regime, gross income, salary income, and user-verified deduction amount are required before recommendations can be evaluated.");
  if(r.grossIncome().signum()<0 || r.salaryIncome().signum()<0 || r.deductions().signum()<0 || r.salaryIncome().compareTo(r.grossIncome())>0)
   return noRecommendations("Valid non-negative income and deduction inputs are required before recommendations can be evaluated.");
  if(r.financialYear()!=FinancialYear.FY_2025_26)
   return noRecommendations("Recommendations are available only for FY 2025-26.");
  if(r.regime()!=TaxRegime.OLD)
   return noRecommendations("No supported deduction recommendation applies to the new regime; section 80C is not available under that regime.");

  CalculationResponse current=calculate(r);
  BigDecimal remainingLimit=MAX_80C.subtract(current.eligibleDeductions()).max(ZERO);
  BigDecimal additionalDeduction=remainingLimit.min(current.taxableIncome());
  if(additionalDeduction.signum()<=0)
   return noRecommendations("The reported eligible section 80C amount has no remaining deductible room under this estimate.");

  BigDecimal scenarioDeduction=current.eligibleDeductions().add(additionalDeduction);
  CalculationResponse scenario=calculate(new CalculationRequest(r.financialYear(),r.regime(),r.grossIncome(),r.salaryIncome(),scenarioDeduction,r.scope(),r.prepaidTax()));
  BigDecimal taxReduction=current.estimatedTax().subtract(scenario.estimatedTax()).max(ZERO);
  if(taxReduction.signum()<=0)
   return noRecommendations("The maximum additional section 80C deduction modeled here does not reduce the estimated tax for these inputs.");

  Recommendation recommendation=new Recommendation(
   "Review eligible section 80C payments",
   "You reported ₹"+current.eligibleDeductions().toPlainString()+" in eligible section 80C deductions. The model shows up to ₹"+additionalDeduction.toPlainString()+" of remaining deductible room and a potential tax reduction of ₹"+taxReduction.toPlainString()+" if that full amount is supported by additional qualifying payments.",
   "Only claim additional amounts actually paid during FY 2025-26 for qualifying section 80C purposes and supported by the required records. The combined eligible total under sections 80C, 80CCC and 80CCD(1) must remain within ₹150,000. Do not invest or claim solely to match this estimate.",
   additionalDeduction,
   taxReduction,
   "Proof and details for each eligible section 80C payment or investment",
   "The tax impact is a comparison using this calculator's normal-rate old-regime assumptions. The request does not separately report sections 80CCC or 80CCD(1), which share the ₹150,000 cap, so available room may be lower. Eligibility, payment dates, the regime election, senior-citizen slabs, special-rate income, other deductions and filing conditions are not verified. This is a conditional estimate, not guaranteed savings or filing advice.");
  return new RecommendationResponse(List.of(recommendation),"Potential tax impact assumes you have additional eligible section 80C payments that are not already included. Verify eligibility and evidence before making or claiming any deduction.");
 }

 private RecommendationResponse noRecommendations(String reason) { return new RecommendationResponse(List.of(),reason); }

 public RecommendationResponse recommendAndSave(AppUser user, CalculationRequest request) {
  RecommendationResponse response=recommend(request);
  if(!response.recommendations().isEmpty()) {
   Optional<SavedTaxCalculation> associatedCalculation=calculations.findTopByUserAndFinancialYearAndRegimeAndGrossIncomeAndSalaryIncomeAndInputDeductionsOrderByCreatedAtDesc(
    user,request.financialYear(),request.regime(),request.grossIncome(),request.salaryIncome(),request.deductions());
   if(associatedCalculation.isPresent()) savedRecommendations.save(new SavedTaxRecommendation(user,request.financialYear(),request.regime(),request.grossIncome(),associatedCalculation.get(),json(response.recommendations())));
   else return new RecommendationResponse(response.recommendations(),response.disclaimer()+" No matching saved calculation exists, so this recommendation was not persisted.");
  }
  return response;
 }

 private SavedCalculationResponse response(SavedTaxCalculation saved) {
  CalculationBreakdown detail=breakdown(saved.getBreakdownJson());
  CalculationResponse calculation;
  if (detail != null && "FY2025-26-estimate-v4".equals(saved.getRuleVersion())) {
   BigDecimal savedRebate=normalize(detail.section87ARebate().add(detail.rebateMarginalRelief()));
   BigDecimal savedBeforeCess=normalize(detail.liabilityBeforeFinalRounding().subtract(detail.cess()));
   calculation=new CalculationResponse(saved.getFinancialYear(),saved.getRegime(),detail.grossIncome(),detail.salaryIncome(),detail.standardDeduction(),detail.eligible80C(),detail.taxableIncomeAfterRounding(),detail.slabTax(),savedRebate,detail.surcharge(),savedBeforeCess,detail.cess(),detail.estimatedLiability(),list(saved.getAssumptionsJson()),list(saved.getLimitationsJson()),detail);
  } else {
   calculation=new CalculationResponse(saved.getFinancialYear(),saved.getRegime(),saved.getGrossIncome(),saved.getSalaryIncome(),saved.getStandardDeduction(),saved.getEligibleDeductions(),saved.getTaxableIncome(),saved.getTaxBeforeRebate(),saved.getRebate(),saved.getSurcharge(),saved.getTaxBeforeCess(),saved.getHealthAndEducationCess(),saved.getEstimatedTax(),list(saved.getAssumptionsJson()),list(saved.getLimitationsJson()),detail);
  }
  return new SavedCalculationResponse(saved.getId(),saved.getSource(),saved.getSourceDocumentId(),saved.getFinancialYear(),saved.getRegime(),saved.getGrossIncome(),saved.getSalaryIncome(),saved.getInputDeductions(),calculation,saved.getCreatedAt(),saved.getRuleVersion(),saved.getAssessmentYear(),saved.getInputSnapshot());
 }

 private CalculationBreakdown breakdown(String value) { if(value==null)return null; try{return mapper.readValue(value,CalculationBreakdown.class);}catch(JsonProcessingException e){throw new IllegalStateException("Could not read saved tax breakdown",e);} }
 private String json(Object value) { try { return mapper.writeValueAsString(value); } catch (JsonProcessingException e) { throw new IllegalStateException("Could not serialize saved tax data",e); } }
 private List<String> list(String value) { try { return mapper.readValue(value,new TypeReference<List<String>>(){}); } catch (JsonProcessingException e) { throw new IllegalStateException("Could not read saved tax data",e); } }
 private BigDecimal slab(BigDecimal income,TaxRegime regime){
  BigDecimal total=ZERO;
  for(var slab:TaxRuleRegistry.forYear(FinancialYear.FY_2025_26,regime).slabs()) {
   BigDecimal amount=(slab.upper()==null?income:income.min(slab.upper())).subtract(slab.lower()).max(ZERO);
   total=total.add(amount.multiply(slab.rate()));
  }
  return normalize(total);
 }
 private BigDecimal rebate(BigDecimal income,BigDecimal tax,TaxRegime regime){var rules=TaxRuleRegistry.forYear(FinancialYear.FY_2025_26,regime);BigDecimal threshold=rules.rebateThreshold();if(income.compareTo(threshold)<=0)return tax.min(rules.rebateMaximum());if(regime==TaxRegime.NEW)return tax.subtract(tax.min(income.subtract(threshold)));return ZERO;}
 private BigDecimal surcharge(BigDecimal income,BigDecimal tax,TaxRegime regime){
  BigDecimal threshold=income.compareTo(CR5)>0 && regime==TaxRegime.OLD?CR5:income.compareTo(CR2)>0?CR2:income.compareTo(CR1)>0?CR1:income.compareTo(L50)>0?L50:null; if(threshold==null)return ZERO;
  BigDecimal normal=rawSurcharge(income,tax,regime); BigDecimal thresholdTax=slab(threshold,regime); BigDecimal cap=thresholdTax.add(rawSurcharge(threshold,thresholdTax,regime)).add(income.subtract(threshold)); return normal.min(cap.subtract(tax).max(ZERO));
 }
 private BigDecimal rawSurcharge(BigDecimal income,BigDecimal tax,TaxRegime regime) {
  if(income.compareTo(L50)<=0)return ZERO;
  BigDecimal percentage=income.compareTo(CR5)>0?(regime==TaxRegime.NEW?rate(".25"):rate(".37")):income.compareTo(CR2)>0?rate(".25"):income.compareTo(CR1)>0?rate(".15"):rate(".10");
  return normalize(tax.multiply(percentage));
 }
 private BigDecimal portion(BigDecimal value,long from,long to){return value.min(BigDecimal.valueOf(to)).subtract(BigDecimal.valueOf(from)).max(ZERO);} private BigDecimal rate(String value){return new BigDecimal(value);} private BigDecimal normalize(BigDecimal value){BigDecimal n=value.stripTrailingZeros();return n.scale()<0?n.setScale(0):n;} private BigDecimal roundTen(BigDecimal value){return normalize(value.setScale(0,RoundingMode.DOWN).add(new BigDecimal("5")).divideToIntegralValue(BigDecimal.TEN).multiply(BigDecimal.TEN));} private BigDecimal money(BigDecimal value){return normalize(value);}
}
