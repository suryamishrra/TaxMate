package taxmate_backend.itr;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest @AutoConfigureMockMvc
class ItrDraftWorkflowTests {
 @Autowired MockMvc mvc; @Autowired ObjectMapper mapper;
 String register(String email) throws Exception {String s=mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsString(java.util.Map.of("fullName","Synthetic","email",email,"password","password123")))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();return "Bearer "+mapper.readTree(s).get("token").asText();}
 @Test void draftIsOwnerScopedVersionedAndExportedAsIncomplete() throws Exception {
  String a=register("itr-draft-a@example.test"), b=register("itr-draft-b@example.test");
  mvc.perform(get("/api/itr/drafts")).andExpect(status().is4xxClientError());
  String input="{\"financialYear\":\"FY_2025_26\",\"regime\":\"OLD\",\"grossIncome\":1200000,\"salaryIncome\":1200000,\"deductions\":100000,\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true}}";
  mvc.perform(post("/api/tax/calculate").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(input)).andExpect(status().isOk());
  String history=mvc.perform(get("/api/tax/calculations").header("Authorization",a)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();long calc=mapper.readTree(history).get(0).get("id").asLong();
  byte[] png={(byte)0x89,'P','N','G',13,10,26,10};
  var file=new MockMultipartFile("file","synthetic.png","image/png",png);
  String uploadedB=mvc.perform(multipart("/api/documents").file(file).param("type","Salary Slip").header("Authorization",b)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
  long otherDoc=mapper.readTree(uploadedB).get("id").asLong();
  String foreignInput="{\"calculationId\":"+calc+",\"documents\":[{\"kind\":\"FORM_16\",\"availability\":\"UPLOADED\",\"documentId\":"+otherDoc+"}]}";
  mvc.perform(post("/api/itr/drafts").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(foreignInput)).andExpect(status().isNotFound());
  String draftInput="{\"calculationId\":"+calc+",\"annualSalary\":1100000,\"documents\":[]}";
  mvc.perform(post("/api/itr/drafts").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content("{\"calculationId\":"+calc+",\"documents\":[{\"availability\":\"UNKNOWN\"}]}")).andExpect(status().isBadRequest());
  mvc.perform(post("/api/itr/drafts").header("Authorization",b).contentType(MediaType.APPLICATION_JSON).content(draftInput)).andExpect(status().isNotFound());
  String response=mvc.perform(post("/api/itr/drafts").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(draftInput)).andExpect(status().isOk()).andExpect(jsonPath("$.readiness").value("PREPARATION_INCOMPLETE")).andExpect(jsonPath("$.discrepancies[0]").exists()).andReturn().getResponse().getContentAsString();
  long id=mapper.readTree(response).get("id").asLong();long version=mapper.readTree(response).get("version").asLong();
  mvc.perform(get("/api/itr/drafts/{id}",id).header("Authorization",b)).andExpect(status().isNotFound());
  mvc.perform(get("/api/itr/drafts/{id}/summary",id).header("Authorization",b)).andExpect(status().isNotFound());
  mvc.perform(get("/api/itr/drafts/{id}/summary",id).header("Authorization",a)).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(header().string("Content-Disposition",org.hamcrest.Matchers.containsString("attachment"))).andExpect(jsonPath("$.limitations[0]",org.hamcrest.Matchers.containsString("not a filed return")));
  mvc.perform(put("/api/itr/drafts/{id}",id).header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":"+(version+1)+",\"input\":"+draftInput+"}")).andExpect(status().isConflict());
  mvc.perform(put("/api/itr/drafts/{id}",id).header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":"+version+",\"input\":"+draftInput+"}")).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(version+1));
  String uploadedA=mvc.perform(multipart("/api/documents").file(file).param("type","Salary Slip").header("Authorization",a)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();long ownedDoc=mapper.readTree(uploadedA).get("id").asLong();
  String withDoc="{\"calculationId\":"+calc+",\"documents\":[{\"kind\":\"FORM_16\",\"availability\":\"UPLOADED\",\"documentId\":"+ownedDoc+"}]}";
  String saved=mvc.perform(post("/api/itr/drafts").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(withDoc)).andExpect(status().isOk()).andExpect(jsonPath("$.documentChecklist[0].currentlyAccessible").value(true)).andReturn().getResponse().getContentAsString();long docDraft=mapper.readTree(saved).get("id").asLong();
  mvc.perform(delete("/api/documents/{id}",ownedDoc).header("Authorization",a)).andExpect(status().isNoContent());
  mvc.perform(get("/api/itr/drafts/{id}",docDraft).header("Authorization",a)).andExpect(status().isOk()).andExpect(jsonPath("$.documentChecklist[0].currentlyAccessible").value(false)).andExpect(jsonPath("$.calculation.id").value(calc));

 }
 @Test void readinessRequiresCompleteMatchingDeclarationsAndInvalidatesOnEdit() throws Exception {
  String a=register("itr-ready@example.test");
  mvc.perform(put("/api/profile").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Synthetic Taxpayer\",\"pan\":\"ABCDE1234F\",\"dateOfBirth\":\"1990-01-01\"}")).andExpect(status().isOk());
  String calculation="{\"financialYear\":\"FY_2025_26\",\"regime\":\"OLD\",\"grossIncome\":1200000,\"salaryIncome\":1200000,\"deductions\":100000,\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"prepaidTax\":{\"tds\":0,\"advanceTax\":0,\"selfAssessmentTax\":0,\"confirmed\":true}}";
  mvc.perform(post("/api/tax/calculate").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(calculation)).andExpect(status().isOk());
  var history=mapper.readTree(mvc.perform(get("/api/tax/calculations").header("Authorization",a)).andReturn().getResponse().getContentAsString());long calc=history.get(0).get("id").asLong();
  var input=mapper.createObjectNode();input.put("calculationId",calc);input.put("profileConfirmed",true);input.put("annualSalaryConfirmed",true);input.put("annualSalary",1200000);input.put("deductions",100000);input.put("prepaidConfirmed",true);input.put("tds",0);input.put("advanceTax",0);input.put("selfAssessmentTax",0);input.put("officialFieldsReviewed",true);
  var q=input.putObject("questionnaire");q.put("residency","RESIDENT_ORDINARY");q.put("individual",true);q.put("under60",true);q.put("totalIncome",1050000);q.put("salaryOrPension",true);q.put("houseProperties",0);q.put("agriculturalIncome",0);q.put("otherEligibilityConditionsReviewed",true);
  for(String key:new String[]{"capitalGains","businessOrProfession","specialRateOtherIncome","companyDirector","unlistedShares","foreignAsset","foreignIncome","foreignSigningAuthority","tds194N","deferredEsop","carryForwardLoss","section5aApportionment"})q.put(key,false);
  var docs=input.putArray("documents");for(String kind:new String[]{"FORM_16","SALARY_RECORD","FORM_26AS","AIS_TIS","DEDUCTION_PROOF"}){var d=docs.addObject();d.put("kind",kind);d.put("availability","DECLARED_AVAILABLE");}
  String response=mvc.perform(post("/api/itr/drafts").header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(input.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.readiness").value("READY_FOR_USER_REVIEW")).andReturn().getResponse().getContentAsString();
  var saved=mapper.readTree(response);long id=saved.get("id").asLong();long version=saved.get("version").asLong();
  mvc.perform(get("/api/itr/drafts/{id}/summary.txt",id).header("Authorization",a)).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("not official form validation")));
  input.put("annualSalary",1100000);var request=mapper.createObjectNode();request.put("expectedVersion",version);request.set("input",input);
  mvc.perform(put("/api/itr/drafts/{id}",id).header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(request.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.readiness").value("PREPARATION_INCOMPLETE")).andExpect(jsonPath("$.discrepancies[0]").exists());
  input.put("annualSalary",1200000);input.putNull("tds");request.put("expectedVersion",version+1);
  mvc.perform(put("/api/itr/drafts/{id}",id).header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(request.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.readiness").value("PREPARATION_INCOMPLETE"));
  input.put("tds",0);input.put("officialFieldsReviewed",false);request.put("expectedVersion",version+2);
  mvc.perform(put("/api/itr/drafts/{id}",id).header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(request.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.readiness").value("PREPARATION_INCOMPLETE"));
  input.put("officialFieldsReviewed",true);q.put("capitalGains",true);request.put("expectedVersion",version+3);
  mvc.perform(put("/api/itr/drafts/{id}",id).header("Authorization",a).contentType(MediaType.APPLICATION_JSON).content(request.toString())).andExpect(status().isOk()).andExpect(jsonPath("$.readiness").value("OUTSIDE_SUPPORTED_SCOPE"));
 }

}
