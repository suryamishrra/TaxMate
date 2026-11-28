package taxmate_backend.dashboard;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import taxmate_backend.service.UserService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardAnalyticsController {
 private final UserService users; private final DashboardAnalytics analytics; private final taxmate_backend.service.DocumentService documents; private final DashboardActivityService activity;
 public DashboardAnalyticsController(UserService users, DashboardAnalytics analytics, taxmate_backend.service.DocumentService documents, DashboardActivityService activity) {this.users=users;this.analytics=analytics;this.documents=documents;this.activity=activity;}
 @GetMapping("/analytics") public DashboardAnalytics.Analytics analytics(Authentication auth, @RequestParam(required=false) String financialYear, @RequestParam(defaultValue="0") int page) {return analytics.forUser(users.current(auth.getName()),financialYear,page);}
 @GetMapping("/activity") public java.util.Map<String,Object> activity(Authentication auth, @RequestParam(required=false) String financialYear, @RequestParam(defaultValue="0") int page, @RequestParam(required=false) String before) {return activity.page(users.current(auth.getName()),financialYear,page,before);}
 @GetMapping("/documents") public java.util.Map<String,Object> documents(Authentication auth, @RequestParam(defaultValue="0") int page) {
  if(page<0 || page>10000) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid page");
  return documents.recentMetadataPage(users.current(auth.getName()),page);
 }
}
