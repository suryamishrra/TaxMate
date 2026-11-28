package taxmate_backend.dashboard;

import java.math.BigDecimal;
import java.util.List;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.service.TaxService;
import taxmate_backend.tax.TaxRuleRegistry;

/** Aggregates saved, owner-scoped estimates; never recalculates tax or infers missing inputs. */
@Service
public class DashboardAnalytics {
 private final TaxService tax;
 private final ObjectMapper mapper;
 public DashboardAnalytics(TaxService tax, ObjectMapper mapper) { this.tax=tax; this.mapper=mapper; }
 public record Comparison(SavedCalculationResponse oldRegime, SavedCalculationResponse newRegime, BigDecimal difference, String lowerRegime) {}
 public record Analytics(List<String> financialYears, String selectedFinancialYear, List<SavedCalculationResponse> calculations, Comparison comparison, BigDecimal confirmedAnnualSalary, BigDecimal confirmedDeductions, BigDecimal remaining80CUpperBound, int page, boolean hasNext) {}
 public Analytics forUser(AppUser user, String financialYear) { return forUser(user, financialYear, 0); }
 public Analytics forUser(AppUser user, String financialYear, int page) {
  if(page<0 || page>10000) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid page");
  List<String> years=tax.historyYears(user).stream().map(Enum::name).toList();
  String selected=financialYear==null && !years.isEmpty()?years.get(years.size()-1):financialYear;
  FinancialYear year=null; try { if(selected!=null) year=FinancialYear.valueOf(selected); } catch(IllegalArgumentException ignored) { }
  List<SavedCalculationResponse> window=year==null?List.of():tax.historyPage(user,year,page,20);
  boolean hasNext=window.size()==20 && !tax.historyPage(user,year,page+1,20).isEmpty();
  List<SavedCalculationResponse> filtered=window.subList(0,Math.min(20,window.size()));
  Comparison comparison=null;
  outer: for (SavedCalculationResponse a:filtered) {
   JsonNode key=key(a); if(key==null) continue;
   for(SavedCalculationResponse b:filtered) {
    if(a.regime()==b.regime() || a.ruleVersion()==null || !a.ruleVersion().equals(b.ruleVersion()) || a.financialYear()!=b.financialYear() || !a.source().equals(b.source()) || !java.util.Objects.equals(a.sourceDocumentId(),b.sourceDocumentId())) continue;
    if(!key.equals(key(b))) continue;
    SavedCalculationResponse old=a.regime()==TaxRegime.OLD?a:b, fresh=a.regime()==TaxRegime.NEW?a:b;
    BigDecimal delta=old.calculation().estimatedTax().subtract(fresh.calculation().estimatedTax());
    comparison=new Comparison(old,fresh,delta.abs(),delta.signum()<0?"OLD":delta.signum()>0?"NEW":"EQUAL"); break outer;
   }
  }
  // Only the requested page is retained. Candidate rows are fetched in fixed-size,
  // owner/year/version/input-filtered batches and compared using the existing JSON rule.
  if(comparison==null) {
   java.util.Set<String> searched=new java.util.HashSet<>();
   outer: for(SavedCalculationResponse anchor:filtered) {
    JsonNode normalized=key(anchor);
    if(normalized==null || anchor.ruleVersion()==null) continue;
    String fingerprint=anchor.regime()+"|"+anchor.source()+"|"+anchor.sourceDocumentId()+"|"+anchor.ruleVersion()+"|"+normalized.toString();
    if(!searched.add(fingerprint)) continue;
    for(int batch=0;;batch++) {
     List<SavedCalculationResponse> candidates=tax.comparisonCandidates(user,anchor,batch);
     for(SavedCalculationResponse candidate:candidates) if(normalized.equals(key(candidate))) {
      SavedCalculationResponse old=anchor.regime()==TaxRegime.OLD?anchor:candidate, fresh=anchor.regime()==TaxRegime.NEW?anchor:candidate;
      BigDecimal delta=old.calculation().estimatedTax().subtract(fresh.calculation().estimatedTax());
      comparison=new Comparison(old,fresh,delta.abs(),delta.signum()<0?"OLD":delta.signum()>0?"NEW":"EQUAL"); break outer;
     }
     if(candidates.size()<64) break;
    }
   }
  }
  BigDecimal salary=null;
  for(SavedCalculationResponse c:filtered) {
   if(!"APPROVED_SALARY".equals(c.source()) || c.inputSnapshot()==null) continue;
   try { JsonNode root=mapper.readTree(c.inputSnapshot()); if(root.path("request").path("annualGrossSalaryConfirmed").asBoolean(false) && root.path("approvedAnnualSalary").isNumber()) { salary=root.path("approvedAnnualSalary").decimalValue(); break; } } catch(Exception ignored) { /* legacy or malformed snapshots are unavailable */ }
  }
  BigDecimal capacity=null, deductions=null;
  for(SavedCalculationResponse c:filtered) if(c.regime()==TaxRegime.OLD && c.ruleVersion()!=null && c.calculation().eligibleDeductions()!=null) { deductions=c.calculation().eligibleDeductions(); capacity=TaxRuleRegistry.SECTION_80C_SHARED_LIMIT.subtract(c.inputDeductions().min(TaxRuleRegistry.SECTION_80C_SHARED_LIMIT)).max(BigDecimal.ZERO); break; }
  return new Analytics(years,selected,filtered,comparison,salary,deductions,capacity,page,hasNext);
 }
 private JsonNode key(SavedCalculationResponse c) {
  if(c.inputSnapshot()==null) return null;
  try { JsonNode parsed=mapper.readTree(c.inputSnapshot()); if(!(parsed instanceof ObjectNode root)) return null;
   JsonNode request=root.has("request")?root.get("request"):root;
   if(!(request instanceof ObjectNode obj) || !obj.has("scope") || !obj.has("deductions")) return null;
   ObjectNode copy=root.deepCopy(); if(copy.has("request")) { if(!(copy.get("request") instanceof ObjectNode nested)) return null; nested.remove("regime"); } else copy.remove("regime");
   return copy;
  } catch(Exception ignored) {return null;}
 }
}
