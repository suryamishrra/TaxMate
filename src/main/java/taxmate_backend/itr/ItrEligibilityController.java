package taxmate_backend.itr;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import taxmate_backend.service.UserService;

@RestController
@RequestMapping("/api/itr")
public class ItrEligibilityController {
 private final UserService users; private final ItrEligibility eligibility;
 public ItrEligibilityController(UserService users,ItrEligibility eligibility){this.users=users;this.eligibility=eligibility;}
 @PostMapping("/eligibility") public ItrEligibility.Result assess(Authentication auth,@RequestBody ItrEligibility.Questionnaire request){users.current(auth.getName());return eligibility.assess(request);}
}
