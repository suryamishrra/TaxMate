package taxmate_backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.Optional;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.entity.*;
import taxmate_backend.repository.*;
import taxmate_backend.recommendation.RecommendationDtos.*;
import taxmate_backend.recommendation.RecommendationEngine;
import taxmate_backend.service.TaxService;

class RecommendationEngineTests {
 private final SavedTaxCalculationRepository calculations=mock(SavedTaxCalculationRepository.class);
 private final SavedTaxRecommendationRepository recommendations=mock(SavedTaxRecommendationRepository.class);
 private final ObjectMapper mapper=new ObjectMapper();
 private final TaxService tax=new TaxService(calculations,recommendations,mapper);
 private final RecommendationEngine engine=new RecommendationEngine(calculations,tax,mapper);
 private final AppUser owner=new AppUser("owner@example.test","hash","User");
 private final TaxpayerScope scope=new TaxpayerScope(true,true,true,true);
 private BigDecimal n(String s){return new BigDecimal(s);}
 private SavedTaxCalculation saved(TaxRegime regime,String gross,String salary,String deduction){
  tax.calculateAndSave(owner,new CalculationRequest(FinancialYear.FY_2025_26,regime,n(gross),n(salary),n(deduction),scope));
  var capture=ArgumentCaptor.forClass(SavedTaxCalculation.class);verify(calculations).save(capture.capture());reset(calculations);
  var saved=capture.getValue();when(calculations.findByIdAndUser(1L,owner)).thenReturn(Optional.of(saved));return saved;
 }
 private ContextRequest context(String deduction){return new ContextRequest(1L,true,n(deduction),true);}
 @Test void verifiedSalaryScenarioUsesPureEngineWithoutWrites(){
  saved(TaxRegime.OLD,"2000000","2000000","50000");var response=engine.generate(owner,context("50000"));
  var opportunity=response.recommendations().get(1);assertEquals("CONDITIONAL",opportunity.eligibilityStatus());
  assertEquals(0,n("100000").compareTo(opportunity.remainingCapacity()));assertEquals(0,n("31200").compareTo(opportunity.estimatedReduction()));
  var simulation=engine.simulate(owner,new SimulationRequest(context("50000"),n("100000")));
  assertEquals(0,n("31200").compareTo(simulation.recommendations().get(0).estimatedReduction()));
  verify(calculations,never()).save(any());verifyNoInteractions(recommendations);
 }
 @Test void prepaidCreditsDoNotChangeModeledTaxSavings(){
  var prepaid=new PrepaidTax(n("1000000"),BigDecimal.ZERO,BigDecimal.ZERO,true);
  tax.calculateAndSave(owner,new CalculationRequest(FinancialYear.FY_2025_26,TaxRegime.OLD,n("2000000"),n("2000000"),n("50000"),scope,prepaid));
  var capture=ArgumentCaptor.forClass(SavedTaxCalculation.class);verify(calculations).save(capture.capture());reset(calculations);
  when(calculations.findByIdAndUser(1L,owner)).thenReturn(Optional.of(capture.getValue()));
  var result=engine.simulate(owner,new SimulationRequest(context("50000"),n("100000"))).recommendations().get(0);
  assertEquals(0,n("31200").compareTo(result.estimatedReduction()));
  verify(calculations,never()).save(any());
 }
 @Test void deductionNearRebateThresholdIsSimulatedNotFlatRate(){
  saved(TaxRegime.OLD,"600000","0","0");
  var result=engine.simulate(owner,new SimulationRequest(context("0"),n("100000"))).recommendations().get(0);
  assertEquals(0,n("33800").compareTo(result.estimatedReduction()));
 }
 @Test void deductionNearSurchargeBoundaryUsesMarginalRelief(){
  saved(TaxRegime.OLD,"5000010","0","0");var result=engine.simulate(owner,new SimulationRequest(context("0"),n("10"))).recommendations().get(0);
  assertEquals(0,n("10").compareTo(result.estimatedReduction()));
 }
 @Test void detectsZeroBenefitAndExhaustedLimit(){
  saved(TaxRegime.OLD,"500000","0","0");var result=engine.generate(owner,context("0"));assertEquals("ZERO_BENEFIT",result.recommendations().get(1).eligibilityStatus());
  reset(calculations);saved(TaxRegime.OLD,"1000000","0","150000");assertEquals("EXHAUSTED",engine.generate(owner,context("150000")).recommendations().get(1).eligibilityStatus());
 }
 @Test void newRegimeMarks80CInapplicable(){saved(TaxRegime.NEW,"2000000","2000000","0");assertEquals("INAPPLICABLE",engine.generate(owner,context("50000")).recommendations().get(1).eligibilityStatus());}
 @Test void rejectsUnconfirmedAndExcessScenario(){saved(TaxRegime.OLD,"2000000","2000000","50000");
  assertThrows(ResponseStatusException.class,()->engine.generate(owner,new ContextRequest(1L,false,n("50000"),true)));
  assertThrows(ResponseStatusException.class,()->engine.generate(owner,new ContextRequest(1L,true,n("50000"),false)));
  assertThrows(ResponseStatusException.class,()->engine.simulate(owner,new SimulationRequest(context("50000"),n("100001"))));
  assertThrows(ResponseStatusException.class,()->engine.generate(owner,context("40000")));
 }
 @Test void rejectsLegacyAndCrossUserRecords(){var record=saved(TaxRegime.OLD,"2000000","2000000","50000");record.setRuleSnapshot(null,null,null);
  assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,()->engine.generate(owner,context("50000"))).getStatusCode());
  var other=new AppUser("other@example.test","hash","Other");assertEquals(HttpStatus.NOT_FOUND,assertThrows(ResponseStatusException.class,()->engine.generate(other,context("50000"))).getStatusCode());
 }
}
