package taxmate_backend.assistant;
import java.math.BigDecimal;
import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import taxmate_backend.service.TaxService;
import taxmate_backend.service.UserService;

@RestController @RequestMapping("/api/assistant")
public class AssistantController {
 private final AssistantService assistant;private final TaxService tax;private final UserService users;
 public AssistantController(AssistantService assistant,TaxService tax,UserService users){this.assistant=assistant;this.tax=tax;this.users=users;}
 public record ChatRequest(@NotBlank @Size(max=2000) String question,@NotBlank @Size(max=20) String financialYear,@Size(max=20) String assessmentYear,@Size(max=6) java.util.List<@Size(max=40) String> topics,Boolean resident,Boolean under60,Boolean ordinaryIncomeOnly){}
 public record Preview(Long id,String financialYear,String regime,BigDecimal grossIncome,BigDecimal salaryIncome,BigDecimal estimatedTax,String ruleVersion){}
 @GetMapping("/capabilities") public Map<String,Object> capabilities(){return assistant.capabilities();}
 @GetMapping("/evidence-version") public org.springframework.http.ResponseEntity<Map<String,String>> evidenceVersion(){return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).body(assistant.evidenceVersion());}
 @PostMapping("/chat") public AssistantService.Reply chat(@Valid @RequestBody ChatRequest r){return assistant.chat(r.question().trim(),r.financialYear(),r.assessmentYear(),r.topics(),r.resident(),r.under60(),r.ordinaryIncomeOnly());}
 @GetMapping("/calculations") public java.util.List<Preview> calculations(Authentication auth){return tax.history(users.current(auth.getName())).stream().map(this::toPreview).toList();}
 private Preview toPreview(taxmate_backend.dto.TaxDtos.SavedCalculationResponse c){return new Preview(c.id(),c.financialYear().name(),c.regime().name(),c.grossIncome(),c.salaryIncome(),c.calculation().estimatedTax(),c.ruleVersion());}
 @GetMapping("/calculations/{id}") public Preview preview(Authentication auth,@PathVariable @Positive Long id){var c=tax.historyItem(users.current(auth.getName()),id);return toPreview(c);}
 public record Explanation(Long id,String financialYear,String assessmentYear,String regime,String ruleVersion,taxmate_backend.dto.TaxDtos.CalculationResponse calculation){}
 @GetMapping("/calculations/{id}/explanation") public Explanation explanation(Authentication auth,@PathVariable @Positive Long id){var c=tax.historyItem(users.current(auth.getName()),id);return new Explanation(c.id(),c.financialYear().name(),c.assessmentYear(),c.regime().name(),c.ruleVersion(),c.calculation());}
}
