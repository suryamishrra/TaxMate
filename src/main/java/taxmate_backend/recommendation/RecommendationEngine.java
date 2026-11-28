package taxmate_backend.recommendation;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.SavedTaxCalculation;
import taxmate_backend.recommendation.RecommendationDtos.*;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.service.TaxService;
import taxmate_backend.tax.TaxRuleRegistry;

/** On-demand, user-confirmed scenarios; no financial records are modified. */
@Service
public class RecommendationEngine {
 private static final String RULE_VERSION="recommendations-2025-26-v1";
 private static final List<String> SOURCES=List.of("https://www.incometaxindia.gov.in/w/section-80cce-21", "https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1");
 private static final List<String> LIMITATIONS=List.of("Conditional estimate, not a guarantee or filing advice.","Only additional qualifying payments actually made in FY 2025–26 may be eligible; check evidence and the shared 80C/80CCC/80CCD(1) limit.","Regime election eligibility, other deductions, special-rate income and taxpayer declarations are not independently verified.","Do not add savings from different scenarios together; they may overlap.");
 private final SavedTaxCalculationRepository calculations; private final TaxService tax; private final ObjectMapper mapper;
 public RecommendationEngine(SavedTaxCalculationRepository calculations,TaxService tax,ObjectMapper mapper){this.calculations=calculations;this.tax=tax;this.mapper=mapper.copy().enable(com.fasterxml.jackson.databind.DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);}
 private record Baseline(SavedTaxCalculation saved,CalculationRequest request,CalculationResponse result) {}
 private ResponseStatusException bad(String message){return new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
 private Baseline baseline(AppUser user,ContextRequest context) {
  if(context==null || !Boolean.TRUE.equals(context.baselineConfirmed()) || !Boolean.TRUE.equals(context.noOtherSharedDeductions()) || context.eligible80C()==null || context.eligible80C().signum()<0 || context.eligible80C().compareTo(TaxRuleRegistry.SECTION_80C_SHARED_LIMIT)>0)
   throw bad("Confirm the scenario, the eligible 80C total and that no other shared-limit deductions apply; supported 80C is ₹0–₹150,000.");
  SavedTaxCalculation saved=calculations.findByIdAndUser(context.calculationId(),user).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Saved calculation not found"));
  String supported=TaxRuleRegistry.forYear(FinancialYear.FY_2025_26,saved.getRegime()).version();
  if(!supported.equals(saved.getRuleVersion()) || saved.getFinancialYear()!=FinancialYear.FY_2025_26 || saved.getInputSnapshot()==null)
   throw new ResponseStatusException(HttpStatus.CONFLICT,"This calculation has an incompatible or incomplete rule snapshot. Create a fresh supported estimate.");
  try {
   JsonNode root=mapper.readTree(saved.getInputSnapshot()); JsonNode req=root.has("request")?root.path("request"):root;
   boolean approved=root.has("request");
   if(approved && (!req.path("annualGrossSalaryConfirmed").asBoolean(false)||!root.path("approvedAnnualSalary").isNumber()))
    throw bad("The saved annual salary has not been confirmed. Create a fresh supported estimate.");
   BigDecimal salary=approved?root.path("approvedAnnualSalary").decimalValue():required(req,"salaryIncome");
   BigDecimal gross=approved?salary.add(req.has("otherIncome")?required(req,"otherIncome"):BigDecimal.ZERO):required(req,"grossIncome");
   BigDecimal entered=required(req,"deductions");
   if(saved.getRegime()==TaxRegime.OLD && entered.compareTo(context.eligible80C())!=0)
    throw bad("Confirmed 80C must match the selected old-regime calculation. Create a fresh calculation if it changed.");
   TaxpayerScope scope=mapper.treeToValue(req.path("scope"),TaxpayerScope.class);
   PrepaidTax prepaid=req.hasNonNull("prepaidTax")?mapper.treeToValue(req.get("prepaidTax"),PrepaidTax.class):null;
   CalculationRequest input=new CalculationRequest(saved.getFinancialYear(),saved.getRegime(),gross,salary,context.eligible80C(),scope,prepaid);
   CalculationResponse result=tax.calculate(input);
   if(result.estimatedTax().compareTo(saved.getEstimatedTax())!=0)
    throw new ResponseStatusException(HttpStatus.CONFLICT,"Saved result does not match its supported inputs. Create a fresh estimate.");
   return new Baseline(saved,input,result);
  } catch (ResponseStatusException e) {throw e;} catch(Exception e) {throw new ResponseStatusException(HttpStatus.CONFLICT,"Saved financial context is incomplete. Create a fresh supported estimate.");}
 }
 private BigDecimal required(JsonNode node,String field) { if(!node.path(field).isNumber())throw bad("Saved calculation is missing financial inputs. Create a fresh estimate.");return node.path(field).decimalValue(); }
 private CalculationResponse scenario(CalculationRequest r,TaxRegime regime,BigDecimal amount){return tax.calculate(new CalculationRequest(r.financialYear(),regime,r.grossIncome(),r.salaryIncome(),amount,r.scope(),r.prepaidTax()));}
 private ScenarioContext context(Baseline b){var r=b.request();return new ScenarioContext(b.saved().getId(),r.financialYear(),"2026-27",r.regime(),b.saved().getRuleVersion(),r.grossIncome(),r.salaryIncome(),r.deductions(),b.result().estimatedTax());}
 public Analysis generate(AppUser user,ContextRequest input) {
  Baseline b=baseline(user,input);var r=b.request();var old=scenario(r,TaxRegime.OLD,r.deductions());var fresh=scenario(r,TaxRegime.NEW,r.deductions());
  BigDecimal delta=old.estimatedTax().subtract(fresh.estimatedTax()).abs();String lower=old.estimatedTax().compareTo(fresh.estimatedTax())<0?"old":old.estimatedTax().compareTo(fresh.estimatedTax())>0?"new":"neither (equal estimates)";
  Result compare=new Result("regime-comparison","REGIME_COMPARISON","Compare regimes","CONDITIONAL",r.deductions(),null,null,old.estimatedTax(),fresh.estimatedTax(),delta,"Old estimate ₹"+old.estimatedTax()+", new estimate ₹"+fresh.estimatedTax()+"; lower modeled liability: "+lower+". This does not establish the right to switch.",List.of("Confirm regime election eligibility and deadline"),SOURCES,LIMITATIONS);
  Result opportunity=opportunity(b,TaxRuleRegistry.SECTION_80C_SHARED_LIMIT.subtract(r.deductions()));
  return new Analysis(context(b),RULE_VERSION,List.of(compare,opportunity),"Scenarios are separate and may overlap; amounts are not guaranteed savings. No scenario was saved as a financial record.");
 }
 private Result opportunity(Baseline b,BigDecimal additional) {
  var r=b.request();BigDecimal room=TaxRuleRegistry.SECTION_80C_SHARED_LIMIT.subtract(r.deductions());
  if(r.regime()!=TaxRegime.OLD)return new Result("80c-capacity","SECTION_80C","Review section 80C","INAPPLICABLE",r.deductions(),room,BigDecimal.ZERO,b.result().estimatedTax(),null,null,"This 80C scenario applies only to the old regime.",List.of(),SOURCES,LIMITATIONS);
  var alternative=scenario(r,TaxRegime.OLD,r.deductions().add(additional));BigDecimal reduction=b.result().estimatedTax().subtract(alternative.estimatedTax()).max(BigDecimal.ZERO);
  String status=room.signum()==0?"EXHAUSTED":reduction.signum()==0?"ZERO_BENEFIT":"CONDITIONAL";
  return new Result("80c-capacity","SECTION_80C","Review eligible section 80C payments",status,r.deductions(),room,additional,b.result().estimatedTax(),alternative.estimatedTax(),reduction,"Unused capacity is not proof of an eligible payment. The modeled reduction assumes additional qualifying amounts already paid in the financial year.",List.of("Confirm additional qualifying payments and supporting records"),SOURCES,LIMITATIONS);
 }
 public Analysis simulate(AppUser user,SimulationRequest input){
  if(input==null || input.additional80C()==null || input.additional80C().signum()<0)throw bad("Enter a non-negative hypothetical deduction.");
  Baseline b=baseline(user,input.context());if(b.request().regime()!=TaxRegime.OLD)throw bad("80C simulation requires an old-regime baseline.");
  BigDecimal room=TaxRuleRegistry.SECTION_80C_SHARED_LIMIT.subtract(b.request().deductions());if(input.additional80C().compareTo(room)>0)throw bad("The hypothetical deduction exceeds the remaining shared limit.");
  return new Analysis(context(b),RULE_VERSION,List.of(opportunity(b,input.additional80C())),"Hypothetical values are not saved; verify eligibility and evidence.");
 }
}
