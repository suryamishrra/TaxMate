package taxmate_backend.itr;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import taxmate_backend.itr.ItrEligibility.*;

class ItrEligibilityTests {
 private final ItrEligibility service=new ItrEligibility();
 private Questionnaire input(Residency r, BigDecimal income, Boolean gains, Boolean business, Integer houses, Boolean reviewed) {
  return new Questionnaire(r,true,true,income,true,houses,gains,business,false,BigDecimal.ZERO,false,false,false,false,false,false,false,false,false,reviewed);
 }
 @Test void supportedFactsRequireCompleteDeclaration(){
  var good=input(Residency.RESIDENT_ORDINARY,new BigDecimal("1200000"),false,false,0,true);
  assertEquals(Outcome.ELIGIBLE_WITHIN_SUPPORTED_SCOPE,service.assess(good).outcome());
  assertEquals(Outcome.ELIGIBILITY_CANNOT_BE_ESTABLISHED,service.assess(input(Residency.RESIDENT_ORDINARY,new BigDecimal("1200000"),false,false,0,false)).outcome());
 }
 @Test void incomeThresholdAndUnconfirmedAmountsAreHandledConservatively(){
  assertEquals(Outcome.ELIGIBLE_WITHIN_SUPPORTED_SCOPE,service.assess(input(Residency.RESIDENT_ORDINARY,new BigDecimal("5000000"),false,false,0,true)).outcome());
  assertEquals(StatutoryScreen.IDENTIFIED_EXCLUSION,service.assess(input(Residency.RESIDENT_ORDINARY,new BigDecimal("5000000.01"),false,false,0,true)).statutoryScreen());
  assertEquals(Outcome.ADDITIONAL_INFORMATION_REQUIRED,service.assess(input(Residency.RESIDENT_ORDINARY,null,false,false,0,true)).outcome());
  assertEquals(Outcome.ADDITIONAL_INFORMATION_REQUIRED,service.assess(input(Residency.RESIDENT_ORDINARY,new BigDecimal("-1"),false,false,0,true)).outcome());
 }
 @Test void missingAndUnsupportedCasesFailClosed(){
  assertEquals(Outcome.ADDITIONAL_INFORMATION_REQUIRED,service.assess(input(null,new BigDecimal("1200000"),false,false,0,true)).outcome());
  var gains=service.assess(input(Residency.RESIDENT_ORDINARY,new BigDecimal("1200000"),true,false,0,true));assertEquals(Outcome.OUTSIDE_SUPPORTED_SCOPE,gains.outcome());assertEquals(StatutoryScreen.NOT_ESTABLISHED,gains.statutoryScreen());
  var property=service.assess(input(Residency.RESIDENT_ORDINARY,new BigDecimal("1200000"),false,false,2,true));assertEquals(Outcome.OUTSIDE_SUPPORTED_SCOPE,property.outcome());assertEquals(StatutoryScreen.NOT_ESTABLISHED,property.statutoryScreen());
  assertEquals(StatutoryScreen.IDENTIFIED_EXCLUSION,service.assess(input(Residency.NON_RESIDENT,new BigDecimal("1200000"),false,false,0,true)).statutoryScreen());
  assertEquals(StatutoryScreen.IDENTIFIED_EXCLUSION,service.assess(input(Residency.RESIDENT_ORDINARY,new BigDecimal("1200000"),false,true,0,true)).statutoryScreen());
 }
}
