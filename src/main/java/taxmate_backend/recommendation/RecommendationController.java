package taxmate_backend.recommendation;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import taxmate_backend.recommendation.RecommendationDtos.*;
import taxmate_backend.service.UserService;
@RestController @RequestMapping("/api/recommendations")
public class RecommendationController {
 private final RecommendationEngine engine; private final UserService users;
 public RecommendationController(RecommendationEngine engine,UserService users){this.engine=engine;this.users=users;}
 @GetMapping("/capabilities") public Map<String,Object> capabilities(){return Map.of("categories",java.util.List.of("SECTION_80C","REGIME_COMPARISON"),"financialYear","FY_2025_26","taxRuleVersion","FY2025-26-estimate-v4","recommendationRuleVersion","recommendations-2025-26-v1");}
 @PostMapping("/generate") public Analysis generate(Authentication auth,@Valid @RequestBody ContextRequest request){return engine.generate(users.current(auth.getName()),request);}
 @PostMapping("/simulate") public Analysis simulate(Authentication auth,@Valid @RequestBody SimulationRequest request){return engine.simulate(users.current(auth.getName()),request);}
}
