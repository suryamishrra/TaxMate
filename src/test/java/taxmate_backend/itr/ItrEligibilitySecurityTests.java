package taxmate_backend.itr;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest @AutoConfigureMockMvc
class ItrEligibilitySecurityTests {
 @Autowired MockMvc mvc;
 @Test void unauthenticatedRequestsAreRejected() throws Exception {
  mvc.perform(post("/api/itr/eligibility").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().is4xxClientError());
 }
}
