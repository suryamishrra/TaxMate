package taxmate_backend;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.Optional;
import com.fasterxml.jackson.databind.ObjectMapper;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.SavedTaxCalculation;
import taxmate_backend.entity.SavedTaxRecommendation;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.repository.SavedTaxRecommendationRepository;
import taxmate_backend.service.TaxService;

class TaxServiceTests {
 private final TaxpayerScope scope=new TaxpayerScope(true,true,true,true);
 private final SavedTaxCalculationRepository calculationRepository=mock(SavedTaxCalculationRepository.class);
 private final SavedTaxRecommendationRepository recommendationRepository=mock(SavedTaxRecommendationRepository.class);
 private final TaxService service=new TaxService(calculationRepository,recommendationRepository,new ObjectMapper());
 private CalculationRequest request(TaxRegime regime,long income,long salary,long deductions){return new CalculationRequest(FinancialYear.FY_2025_26,regime,BigDecimal.valueOf(income),BigDecimal.valueOf(salary),BigDecimal.valueOf(deductions),scope);} private CalculationRequest request(TaxRegime regime,long income,long deductions){return request(regime,income,0,deductions);}
 @Test void oldRegimeApplies80CCapSlabsAndCess(){var r=service.calculate(request(TaxRegime.OLD,1000000,999999));assertEquals(new BigDecimal("150000"),r.eligibleDeductions());assertEquals(new BigDecimal("850000"),r.taxableIncome());assertEquals(new BigDecimal("82500"),r.taxBeforeRebate());assertEquals(BigDecimal.ZERO,r.rebate());assertEquals(new BigDecimal("3300"),r.healthAndEducationCess());assertEquals(new BigDecimal("85800"),r.estimatedTax());}
 @Test void oldRegimeRebateEliminatesTaxAtFiveLakh(){var r=service.calculate(request(TaxRegime.OLD,500000,0));assertEquals(new BigDecimal("12500"),r.taxBeforeRebate());assertEquals(new BigDecimal("12500"),r.rebate());assertEquals(BigDecimal.ZERO,r.estimatedTax());}
 @Test void oldRegimeDoesNotRebateAboveLimit(){var r=service.calculate(request(TaxRegime.OLD,500010,0));assertEquals(BigDecimal.ZERO,r.rebate());assertEquals(new BigDecimal("13000"),r.estimatedTax());}
 @Test void newRegimeUsesFY2025SlabsAndRebate(){var r=service.calculate(request(TaxRegime.NEW,1200000,150000));assertEquals(BigDecimal.ZERO,r.eligibleDeductions());assertEquals(new BigDecimal("60000"),r.taxBeforeRebate());assertEquals(new BigDecimal("60000"),r.rebate());assertEquals(BigDecimal.ZERO,r.estimatedTax());}
 @Test void newRegimeUsesMarginalReliefJustAboveRebateLimit(){var r=service.calculate(request(TaxRegime.NEW,1200010,0));assertEquals(new BigDecimal("59991.5"),r.rebate());assertEquals(new BigDecimal("10"),r.taxBeforeCess());assertEquals(new BigDecimal("10"),r.estimatedTax());}
 @Test void newRegimeSlabBoundaryAndSurcharge(){var r=service.calculate(request(TaxRegime.NEW,5000010,0));assertEquals(new BigDecimal("1080003"),r.taxBeforeRebate());assertEquals(new BigDecimal("7"),r.surcharge());assertEquals(new BigDecimal("1123210"),r.estimatedTax());}
 @Test void zeroIncomeProducesZeroTax(){var r=service.calculate(request(TaxRegime.NEW,0,0));assertEquals(BigDecimal.ZERO,r.estimatedTax());}
 @Test void oldRegimeSalaryDeductionIsCappedAtFiftyThousand(){var r=service.calculate(request(TaxRegime.OLD,100000,75000,0));assertEquals(new BigDecimal("50000"),r.standardDeduction());assertEquals(new BigDecimal("50000"),r.taxableIncome());}
 @Test void standardDeductionDoesNotExceedSalaryIncome(){var r=service.calculate(request(TaxRegime.OLD,49999,49999,0));assertEquals(new BigDecimal("49999"),r.standardDeduction());assertEquals(BigDecimal.ZERO,r.taxableIncome());}
 @Test void newRegimeSalaryDeductionIsCappedAtSeventyFiveThousand(){var r=service.calculate(request(TaxRegime.NEW,1275000,75001,0));assertEquals(new BigDecimal("75000"),r.standardDeduction());assertEquals(new BigDecimal("1200000"),r.taxableIncome());assertEquals(BigDecimal.ZERO,r.estimatedTax());}
 @Test void otherIncomeDoesNotReceiveStandardDeduction(){var r=service.calculate(request(TaxRegime.NEW,200000,0,0));assertEquals(BigDecimal.ZERO,r.standardDeduction());assertEquals(new BigDecimal("200000"),r.taxableIncome());}
 @Test void approvedSalaryIsUsedOnceAsGrossAndSalaryIncome(){var r=service.calculateApprovedSalary(new ApprovedSalaryCalculationRequest(FinancialYear.FY_2025_26,TaxRegime.OLD,BigDecimal.ZERO,true,scope),new BigDecimal("1000000"));assertEquals(new BigDecimal("1000000"),r.grossIncome());assertEquals(new BigDecimal("1000000"),r.salaryIncome());assertEquals(new BigDecimal("50000"),r.standardDeduction());assertEquals(new BigDecimal("950000"),r.taxableIncome());}
 @Test void approvedSalaryRequiresAnnualAmountConfirmation(){assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.calculateApprovedSalary(new ApprovedSalaryCalculationRequest(FinancialYear.FY_2025_26,TaxRegime.NEW,BigDecimal.ZERO,false),BigDecimal.ONE));}

 @Test void manualCalculationPersistsInputBreakdownAndTimestamp(){
  AppUser owner=new AppUser("owner@example.com","hash","Owner");
  when(calculationRepository.save(any())).thenAnswer(invocation->invocation.getArgument(0));
  var result=service.calculateAndSave(owner,request(TaxRegime.OLD,1000000,900000,160000));
  var saved=org.mockito.ArgumentCaptor.forClass(SavedTaxCalculation.class);
  verify(calculationRepository).save(saved.capture());
  assertEquals(owner,saved.getValue().getUser()); assertEquals("MANUAL",saved.getValue().getSource());
  assertEquals(new BigDecimal("160000"),saved.getValue().getInputDeductions());
  assertEquals(result.estimatedTax(),saved.getValue().getEstimatedTax());
  assertEquals(result.taxableIncome(),saved.getValue().getTaxableIncome());
  assertTrue(saved.getValue().getAssumptionsJson().contains("FY 2025-26"));
  assertNotNull(saved.getValue().getCreatedAt());
 }

 @Test void approvedSalaryCalculationPersistsItsSourceAndDocument(){
  AppUser owner=new AppUser("owner@example.com","hash","Owner");
  when(calculationRepository.save(any())).thenAnswer(invocation->invocation.getArgument(0));
  var request=new ApprovedSalaryCalculationRequest(FinancialYear.FY_2025_26,TaxRegime.NEW,BigDecimal.ZERO,true,scope);
  var result=service.calculateApprovedSalaryAndSave(owner,42L,request,new BigDecimal("1500000"));
  var saved=org.mockito.ArgumentCaptor.forClass(SavedTaxCalculation.class);
  verify(calculationRepository).save(saved.capture());
  assertEquals("APPROVED_SALARY",saved.getValue().getSource());
  assertEquals(42L,saved.getValue().getSourceDocumentId());
  assertEquals(new BigDecimal("1500000"),saved.getValue().getGrossIncome());
  assertEquals(new BigDecimal("1500000"),saved.getValue().getSalaryIncome());
  assertEquals(result.estimatedTax(),saved.getValue().getEstimatedTax());
 }

 @Test void historyLookupIsOwnerScopedAndHidesOtherUsersRecords(){
  AppUser owner=new AppUser("owner@example.com","hash","Owner");
  when(calculationRepository.findByIdAndUser(9L,owner)).thenReturn(Optional.empty());
  var error=assertThrows(org.springframework.web.server.ResponseStatusException.class,()->service.historyItem(owner,9L));
  assertEquals(org.springframework.http.HttpStatus.NOT_FOUND,error.getStatusCode());
  verify(calculationRepository).findByIdAndUser(9L,owner);
 }

 @Test void oldRegimeGeneratesConditional80CRecommendationFromActualUnusedRoom(){
  var response=service.recommend(request(TaxRegime.OLD,2000000,2000000,50000));
  assertEquals(1,response.recommendations().size());
  var recommendation=response.recommendations().get(0);
  assertEquals(new BigDecimal("100000"),recommendation.potentialAdditionalDeduction());
  assertEquals(new BigDecimal("31200"),recommendation.potentialTaxReduction());
  assertTrue(recommendation.condition().contains("actually paid"));
  assertTrue(recommendation.condition().contains("80CCC and 80CCD(1)"));
  assertTrue(recommendation.limitations().contains("not verified"));
  assertTrue(recommendation.reason().contains("₹50000"));
 }

 @Test void newRegimeDoesNotRecommend80C(){
  assertTrue(service.recommend(request(TaxRegime.NEW,2000000,2000000,0)).recommendations().isEmpty());
 }

 @Test void recommendationRequiresAllCalculationInputs(){
  var incomplete=new CalculationRequest(FinancialYear.FY_2025_26,TaxRegime.OLD,new BigDecimal("2000000"),null,BigDecimal.ZERO);
  var response=service.recommend(incomplete);
  assertTrue(response.recommendations().isEmpty());
  assertTrue(response.disclaimer().contains("required"));
 }

 @Test void doesNotRecommendWhenTheMaximumDeductionHasNoTaxBenefit(){
  var response=service.recommend(request(TaxRegime.OLD,500000,0,0));
  assertTrue(response.recommendations().isEmpty());
  assertTrue(response.disclaimer().contains("does not reduce"));
 }

 @Test void persistsOnlyGeneratedRecommendationLinkedToMatchingSavedCalculation(){
  AppUser owner=new AppUser("owner@example.com","hash","Owner");
  var request=request(TaxRegime.OLD,1000000,0,0);
  when(calculationRepository.findTopByUserAndFinancialYearAndRegimeAndGrossIncomeAndSalaryIncomeAndInputDeductionsOrderByCreatedAtDesc(
   owner,request.financialYear(),request.regime(),request.grossIncome(),request.salaryIncome(),request.deductions())).thenReturn(Optional.empty());
  var withoutSavedCalculation=service.recommendAndSave(owner,request);
  assertFalse(withoutSavedCalculation.recommendations().isEmpty());
  assertTrue(withoutSavedCalculation.disclaimer().contains("was not persisted"));
  verifyNoInteractions(recommendationRepository);

  when(calculationRepository.save(any())).thenAnswer(invocation->invocation.getArgument(0));
  service.calculateAndSave(owner,request);
  var savedCalculation=org.mockito.ArgumentCaptor.forClass(SavedTaxCalculation.class);
  verify(calculationRepository).save(savedCalculation.capture());
  when(calculationRepository.findTopByUserAndFinancialYearAndRegimeAndGrossIncomeAndSalaryIncomeAndInputDeductionsOrderByCreatedAtDesc(
   owner,request.financialYear(),request.regime(),request.grossIncome(),request.salaryIncome(),request.deductions())).thenReturn(Optional.of(savedCalculation.getValue()));

  service.recommendAndSave(owner,request);
  var savedRecommendation=org.mockito.ArgumentCaptor.forClass(SavedTaxRecommendation.class);
  verify(recommendationRepository).save(savedRecommendation.capture());
  assertEquals(owner,savedRecommendation.getValue().getUser());
  assertEquals(savedCalculation.getValue(),savedRecommendation.getValue().getCalculation());
  assertTrue(savedRecommendation.getValue().getRecommendationsJson().contains("potentialTaxReduction"));
 }
}
