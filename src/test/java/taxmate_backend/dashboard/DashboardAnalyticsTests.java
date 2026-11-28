package taxmate_backend.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.service.TaxService;

class DashboardAnalyticsTests {
 private final TaxService tax=mock(TaxService.class);
 private final DashboardAnalytics dashboard=new DashboardAnalytics(tax,new ObjectMapper());
 private final AppUser user=mock(AppUser.class);
 { when(tax.historyYears(user)).thenReturn(List.of(FinancialYear.FY_2025_26)); }
 private BigDecimal n(String value){return new BigDecimal(value);}
 private SavedCalculationResponse saved(long id, TaxRegime regime, String snapshot, String version, String source, BigDecimal salary) {
  var result=new CalculationResponse(FinancialYear.FY_2025_26,regime,n("1000000"),salary,n("50000"),n("100000"),n("850000"),n("100"),n("0"),n("0"),n("100"),n("4"),regime==TaxRegime.OLD?n("104"):n("52"),List.of(),List.of(),null);
  return new SavedCalculationResponse(id,source,null,FinancialYear.FY_2025_26,regime,n("1000000"),salary,n("100000"),result,Instant.now(),version,"2026-27",snapshot);
 }
 @Test void emptyAndYearFilterDoNotInventValues(){when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of());var result=dashboard.forUser(user,null);assertNull(result.confirmedAnnualSalary());assertNull(result.comparison());assertNull(result.remaining80CUpperBound());assertTrue(result.calculations().isEmpty());}
 @Test void comparesOnlySameCompleteSnapshotsAndVersion(){
  String old="{\"regime\":\"OLD\",\"scope\":{},\"deductions\":100000,\"grossIncome\":1000000}";
  String newer=old.replace("OLD","NEW");
  var a=saved(1,TaxRegime.OLD,old,"v4","MANUAL",n("900000"));var b=saved(2,TaxRegime.NEW,newer,"v4","MANUAL",n("900000"));
  when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of(a,b));var result=dashboard.forUser(user,"FY_2025_26");assertEquals("NEW",result.comparison().lowerRegime());assertEquals(0,n("52").compareTo(result.comparison().difference()));assertEquals(0,n("50000").compareTo(result.remaining80CUpperBound()));assertNull(result.confirmedAnnualSalary());
  when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of(a,saved(3,TaxRegime.NEW,newer.replace("1000000","800000"),"v4","MANUAL",n("900000"))));assertNull(dashboard.forUser(user,null).comparison());
  when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of(a,saved(4,TaxRegime.NEW,newer,"v3","MANUAL",n("900000"))));assertNull(dashboard.forUser(user,null).comparison());
  assertTrue(dashboard.forUser(user,"FY_2024_25").calculations().isEmpty());
 }
 @Test void findsCompatibleCounterpartOutsideTheCurrentPage() {
  String old="{\"regime\":\"OLD\",\"scope\":{},\"deductions\":100000,\"grossIncome\":1000000}";
  var anchor=saved(1,TaxRegime.OLD,old,"v4","MANUAL",n("900000"));
  var incompatible=saved(2,TaxRegime.NEW,old.replace("OLD","NEW").replace("1000000","800000"),"v4","MANUAL",n("900000"));
  var counterpart=saved(3,TaxRegime.NEW,old.replace("OLD","NEW"),"v4","MANUAL",n("900000"));
  when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of(anchor));
  when(tax.comparisonCandidates(user,anchor,0)).thenReturn(List.of(incompatible,counterpart));
  var result=dashboard.forUser(user,"FY_2025_26");
  assertNotNull(result.comparison()); assertEquals(3L,result.comparison().newRegime().id());
  verify(tax).comparisonCandidates(user,anchor,0);
 }
 @Test void remainingCapacityUsesConfirmedInputNotOnlyAmountAppliedToIncome() {
  var base=saved(1,TaxRegime.OLD,"{}","v4","MANUAL",n("900000"));
  var c=new SavedCalculationResponse(base.id(),base.source(),null,base.financialYear(),base.regime(),base.grossIncome(),base.salaryIncome(),n("150000"),base.calculation(),base.createdAt(),base.ruleVersion(),base.assessmentYear(),base.inputSnapshot());
  when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of(c));
  assertEquals(0,BigDecimal.ZERO.compareTo(dashboard.forUser(user,null).remaining80CUpperBound()));
 }
 @Test void salaryRequiresAnnualConfirmationInApprovedSnapshot(){
  String confirmed="{\"request\":{\"annualGrossSalaryConfirmed\":true,\"scope\":{},\"deductions\":0},\"approvedAnnualSalary\":900000}";
  when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of(saved(1,TaxRegime.OLD,confirmed,"v4","APPROVED_SALARY",n("900000"))));assertEquals(0,n("900000").compareTo(dashboard.forUser(user,null).confirmedAnnualSalary()));
  when(tax.historyPage(eq(user),eq(FinancialYear.FY_2025_26),eq(0),eq(20))).thenReturn(List.of(saved(2,TaxRegime.OLD,confirmed.replace("true","false"),"v4","APPROVED_SALARY",n("900000"))));assertNull(dashboard.forUser(user,null).confirmedAnnualSalary());
 }
}
