package taxmate_backend.itr;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.service.UserService;

@RestController @RequestMapping("/api/itr/drafts")
public class ItrDraftController {
 private final ItrDraftService drafts; private final UserService users; private final ObjectMapper mapper;
 public ItrDraftController(ItrDraftService drafts,UserService users,ObjectMapper mapper){this.drafts=drafts;this.users=users;this.mapper=mapper;}
 private AppUser current(Authentication auth){return users.current(auth.getName());}
 private <T> ResponseEntity<T> sensitive(T value){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);}
 @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class) public ResponseEntity<Void> conflictingUpdate(){return ResponseEntity.status(409).cacheControl(CacheControl.noStore()).build();}
 @GetMapping public ResponseEntity<List<Map<String,Object>>> list(Authentication a){return sensitive(drafts.list(current(a)));}
 @GetMapping("/{id}") public ResponseEntity<ItrDraftService.DraftView> get(Authentication a,@PathVariable long id){return sensitive(drafts.get(current(a),id));}
 @PostMapping public ResponseEntity<ItrDraftService.DraftView> create(Authentication a,@RequestBody ItrDraftService.DraftInput input){return sensitive(drafts.create(current(a),input));}
 @PutMapping("/{id}") public ResponseEntity<ItrDraftService.DraftView> update(Authentication a,@PathVariable long id,@RequestBody ItrDraftService.DraftRequest request){return sensitive(drafts.update(current(a),id,request));}
 @GetMapping(value="/{id}/summary",produces=MediaType.APPLICATION_JSON_VALUE) public ResponseEntity<byte[]> summary(Authentication a,@PathVariable long id) throws JsonProcessingException {
  var view=drafts.get(current(a),id);byte[] content=mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(view);
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"taxmate-preparation-summary.json\"").contentType(MediaType.APPLICATION_JSON).body(content);
 }
 @GetMapping(value="/{id}/summary.txt",produces="text/plain;charset=UTF-8") public ResponseEntity<String> printable(Authentication a,@PathVariable long id) {
  var v=drafts.get(current(a),id); var c=v.calculation(); var b=c.calculation().breakdown();
  StringBuilder out=new StringBuilder("TAXMATE INFORMATIONAL PREPARATION SUMMARY\n");
  out.append("Internal readiness: ").append(v.readiness()).append("\nFinancial year: ").append(v.financialYear()).append("; assessment year: ").append(v.assessmentYear()).append("\n");
  out.append("Profile: ").append(v.profile()==null?"Not available":v.profile().fullName()).append("\nRegime: ").append(c.regime()).append("; rule version: ").append(c.ruleVersion()).append("\n");
  out.append("Saved salary: ").append(c.salaryIncome()).append("; reported 80C: ").append(v.input().deductions()).append("; saved taxable income: ").append(c.calculation().taxableIncome()).append("; estimated tax: ").append(c.calculation().estimatedTax()).append("\n");
  out.append("User-declared prepaid taxes (null means unknown): TDS ").append(v.input().tds()).append(", advance tax ").append(v.input().advanceTax()).append(", self-assessment tax ").append(v.input().selfAssessmentTax()).append("\n");
  out.append("Saved prepaid-tax calculation: ").append(b==null || b.prepaidTax()==null?"unknown":b.prepaidTax()).append("\n");
  out.append("\nMissing or unconfirmed:\n"); v.issues().forEach(x->out.append("- ").append(x).append("\n"));
  out.append("\nDiscrepancies:\n"); v.discrepancies().forEach(x->out.append("- ").append(x).append("\n"));
  out.append("\nDocument checklist (user declarations are not government verification):\n"); v.documentChecklist().forEach(x->out.append("- ").append(x.kind()).append(": ").append(x.explanation()).append("\n"));
  out.append("\nLimitations:\n");v.limitations().forEach(x->out.append("- ").append(x).append("\n"));
  out.append("\nOfficial sources and filing guidance:\n");v.sources().forEach(x->out.append(x).append("\n"));
  return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"taxmate-preparation-summary.txt\"").contentType(new MediaType("text","plain",java.nio.charset.StandardCharsets.UTF_8)).body(out.toString());
 }

}
