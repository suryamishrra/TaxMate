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

class PrepaidTaxTests {
 private final TaxService service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
 private final TaxpayerScope scope = new TaxpayerScope(true,true,true,true);
 private BigDecimal n(String x) { return new BigDecimal(x); }
 private CalculationResponse calc(TaxRegime regime, PrepaidTax p) {
  return service.calculate(new CalculationRequest(FinancialYear.FY_2025_26,regime,n("600010"),BigDecimal.ZERO,BigDecimal.ZERO,scope,p));
 }
 @Test void noInputIsUnknownNotAssumedZero() { assertNull(calc(TaxRegime.OLD,null).breakdown().prepaidTax()); }
 @Test void zeroPartialExactExcessAndCategories() {
  record Fixture(String tds,String advance,String self,String payable,String excess) {}
  for (var f:List.of(new Fixture("0","0","0","33800","0"),new Fixture("10000","0","0","23800","0"),
    new Fixture("33802.08","0","0","0","0"),new Fixture("34000","0","0","0","200"),
    new Fixture("10000","10000","5000","8800","0"))) {
   var c=calc(TaxRegime.OLD,new PrepaidTax(n(f.tds()),n(f.advance()),n(f.self()),true)).breakdown().prepaidTax();
   assertEquals(0,n(f.payable()).compareTo(c.outstandingPayable()),f.toString()); assertEquals(0,n(f.excess()).compareTo(c.excessPaid()),f.toString());
  }
 }
 @Test void balanceUsesUnroundedLiabilityBeforeCredits() {
  var r=calc(TaxRegime.OLD,new PrepaidTax(n("33797"),BigDecimal.ZERO,BigDecimal.ZERO,true));
  assertEquals(0,n("33802.08").compareTo(r.breakdown().liabilityBeforeFinalRounding()));
  assertEquals(0,n("10").compareTo(r.breakdown().prepaidTax().outstandingPayable()));
 }
 @Test void section288BRoundingAroundPostCreditFiveRupees() {
  // Unrounded old-regime liability is 33,802.08, including 1,300.08 cess.
  record Case(String credit,String payable,String excess) {}
  for (var c:List.of(new Case("33797.09","0","0"),new Case("33797.08","10","0"),new Case("33797.07","10","0"),
                     new Case("33807.07","0","0"),new Case("33807.08","0","10"),new Case("33807.09","0","10"))) {
   var result=calc(TaxRegime.OLD,new PrepaidTax(n(c.credit()),BigDecimal.ZERO,BigDecimal.ZERO,true)).breakdown().prepaidTax();
   assertEquals(0,n(c.payable()).compareTo(result.outstandingPayable()),c.toString());
   assertEquals(0,n(c.excess()).compareTo(result.excessPaid()),c.toString());
  }
 }
 @Test void creditsDoNotAlterLiabilityAndWorkForBothRegimes() {
  for(var regime:TaxRegime.values()) {
   var noCredits=calc(regime,null); var withCredits=calc(regime,new PrepaidTax(n("10000"),n("2000"),n("1000"),true));
   assertEquals(0,noCredits.estimatedTax().compareTo(withCredits.estimatedTax()));
   assertEquals(0,n("13000").compareTo(withCredits.breakdown().prepaidTax().total()));
  }
 }
 @Test void negativeAndUnconfirmedCreditsAreRejected() {
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->calc(TaxRegime.OLD,new PrepaidTax(n("-1"),BigDecimal.ZERO,BigDecimal.ZERO,true)));
  assertThrows(org.springframework.web.server.ResponseStatusException.class,()->calc(TaxRegime.OLD,new PrepaidTax(BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,false)));
 }
}
