package taxmate_backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.repository.SavedTaxRecommendationRepository;
import taxmate_backend.service.TaxService;

class TaxHypotheticalVerificationTests {
 @Test void hypotheticalScenariosRetainScopeVersionAndNeverPersist() {
  var calculations=mock(SavedTaxCalculationRepository.class);
  var recommendations=mock(SavedTaxRecommendationRepository.class);
  var service=new TaxService(calculations,recommendations,new ObjectMapper());
  var scope=new TaxpayerScope(true,true,true,true);
  var credits=new PrepaidTax(new BigDecimal("5000"),BigDecimal.ZERO,BigDecimal.ZERO,true);
  record Fixture(TaxRegime regime,long gross,long base80c,long scenario80c,long savings) {}
  var cases=List.of(new Fixture(TaxRegime.OLD,2000000,50000,150000,31200),
    new Fixture(TaxRegime.OLD,1000000,150000,200000,0),new Fixture(TaxRegime.NEW,2000000,0,150000,0),
    new Fixture(TaxRegime.OLD,400000,0,100000,0),new Fixture(TaxRegime.OLD,600000,0,100000,33800),
    new Fixture(TaxRegime.OLD,5000010,0,10,10));
  for(var f:cases) {
   var before=new CalculationRequest(FinancialYear.FY_2025_26,f.regime(),BigDecimal.valueOf(f.gross()),BigDecimal.ZERO,BigDecimal.valueOf(f.base80c()),scope,credits);
   var after=new CalculationRequest(FinancialYear.FY_2025_26,f.regime(),BigDecimal.valueOf(f.gross()),BigDecimal.ZERO,BigDecimal.valueOf(f.scenario80c()),scope,credits);
   var baseline=service.calculate(before); var scenario=service.calculate(after);
   assertEquals(0,BigDecimal.valueOf(f.savings()).compareTo(baseline.estimatedTax().subtract(scenario.estimatedTax())),f.toString());
   assertEquals("FY2025-26-estimate-v4",baseline.breakdown().ruleVersion());
   assertEquals(baseline.breakdown().ruleVersion(),scenario.breakdown().ruleVersion());
   assertSame(scope,before.scope()); assertSame(scope,after.scope()); assertSame(credits,before.prepaidTax());
   assertEquals(BigDecimal.valueOf(f.base80c()),before.deductions());
   assertEquals(baseline,service.calculate(before));
  }
  verifyNoInteractions(calculations,recommendations);
 }
}
