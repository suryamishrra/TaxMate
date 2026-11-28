package taxmate_backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class WorkflowIsolationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired taxmate_backend.repository.DocumentRepository documents;
    @Autowired taxmate_backend.repository.UserRepository users;

    private String register(String email) throws Exception {
        String body = mapper.writeValueAsString(java.util.Map.of("fullName", "User", "email", email, "password", "password123"));
        String response = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(response).get("token").asText();
    }

    @Test
    void isolatesProfilesDocumentsAndCalculations() throws Exception {
        String one = register("isolation-one@example.test");
        String two = register("isolation-two@example.test");
        mvc.perform(get("/api/profile")).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/profile").header("Authorization", one)).andExpect(status().isNotFound());
        mvc.perform(put("/api/profile").header("Authorization", one).contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"First User\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("First User"));
        mvc.perform(get("/api/profile").header("Authorization", two)).andExpect(status().isNotFound());
        mvc.perform(put("/api/profile").header("Authorization", one).contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"Edited User\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Edited User"));
        byte[] png = new byte[] {(byte)0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        MockMultipartFile file = new MockMultipartFile("file", "test.png", "image/png", png);
        String document = mvc.perform(multipart("/api/documents").file(file).param("type", "Salary Slip").header("Authorization", one))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long documentId = mapper.readTree(document).get("id").asLong();
        mvc.perform(get("/api/documents/{id}", documentId).header("Authorization", two)).andExpect(status().isNotFound());
        mvc.perform(get("/api/documents/{id}/download", documentId).header("Authorization", two)).andExpect(status().isNotFound());
        mvc.perform(post("/api/tax/approved-salary/{id}/calculate", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"regime\":\"NEW\",\"deductions\":0,\"annualGrossSalaryConfirmed\":true}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/tax/approved-salary/{id}/compare", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"otherIncome\":0,\"deductions\":0,\"annualGrossSalaryConfirmed\":true}"))
                .andExpect(status().isConflict());
        var stored = documents.findById(documentId).orElseThrow();
        stored.setExtraction("{\"fields\":{\"grossSalary\":1}}", "{}", "REVIEW_REQUIRED");
        documents.saveAndFlush(stored);
        mvc.perform(put("/api/documents/{id}/salary-review", documentId).header("Authorization", two).contentType(MediaType.APPLICATION_JSON)
                .content("{\"financialYear\":\"2025-2026\",\"grossSalary\":1200000}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/documents/{id}/salary-review", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"financialYear\":\"2025-2026\",\"grossSalary\":1200000}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.extractionStatus").value("APPROVED"));
        mvc.perform(get("/api/documents/{id}", documentId).header("Authorization", one))
                .andExpect(status().isOk()).andExpect(jsonPath("$.approvedSalary.grossSalary").value(1200000));
        mvc.perform(post("/api/tax/approved-salary/{id}/calculate", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"regime\":\"NEW\",\"deductions\":0,\"annualGrossSalaryConfirmed\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.grossIncome").value(1200000));
        mvc.perform(post("/api/tax/calculate").header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"financialYear\":\"FY_2025_26\",\"regime\":\"NEW\",\"grossIncome\":1000000,\"salaryIncome\":1000000,\"deductions\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/tax/calculate").header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":{\"residentUnder60\":false,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"regime\":\"NEW\",\"grossIncome\":1000000,\"salaryIncome\":1000000,\"deductions\":0}"))
                .andExpect(status().isBadRequest());
        String compareBody = "{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"otherIncome\":100000,\"deductions\":50000,\"annualGrossSalaryConfirmed\":true}";
        mvc.perform(post("/api/tax/approved-salary/{id}/compare", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"otherIncome\":0,\"deductions\":0,\"annualGrossSalaryConfirmed\":false}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/tax/approved-salary/{id}/compare", documentId).header("Authorization", two).contentType(MediaType.APPLICATION_JSON).content(compareBody))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/tax/approved-salary/{id}/compare", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON).content(compareBody))
                .andExpect(status().isOk()).andExpect(jsonPath("$.oldRegime.grossIncome").value(1300000)).andExpect(jsonPath("$.newRegime.grossIncome").value(1300000));
        mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "bad.png", "image/png", "bad".getBytes())).param("type", "Salary Slip").header("Authorization", one))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/tax/calculate").header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"regime\":\"NEW\",\"grossIncome\":1000000,\"salaryIncome\":1000000,\"deductions\":0}"))
                .andExpect(status().isOk());
        String prepaidBody="{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"regime\":\"OLD\",\"grossIncome\":600010,\"salaryIncome\":0,\"deductions\":0,\"prepaidTax\":{\"tds\":33797,\"advanceTax\":0,\"selfAssessmentTax\":0,\"confirmed\":true}}";
        mvc.perform(post("/api/tax/calculate").header("Authorization",one).contentType(MediaType.APPLICATION_JSON).content(prepaidBody))
                .andExpect(status().isOk()).andExpect(jsonPath("$.breakdown.prepaidTax.outstandingPayable").value(10));
        mvc.perform(post("/api/tax/recommendations").header("Authorization",one).contentType(MediaType.APPLICATION_JSON).content(prepaidBody))
                .andExpect(status().isGone());
        String history = mvc.perform(get("/api/tax/calculations").header("Authorization", one)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode rows = mapper.readTree(history);
        long calculationId = rows.get(0).get("id").asLong();
        mvc.perform(get("/api/tax/calculations/{id}", calculationId).header("Authorization", one)).andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleVersion").value("FY2025-26-estimate-v4"))
                .andExpect(jsonPath("$.calculation.breakdown.prepaidTax.outstandingPayable").value(10))
                .andExpect(jsonPath("$.calculation.breakdown.liabilityBeforeFinalRounding").value(33802.08));
        mvc.perform(get("/api/assistant/capabilities")).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/assistant/evidence-version")).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/assistant/evidence-version").header("Authorization","Bearer invalid-token")).andExpect(status().is4xxClientError());
        mvc.perform(post("/api/assistant/approve").header("Authorization",one).contentType(MediaType.APPLICATION_JSON).content("{}" )).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/assistant/research").header("Authorization",one)).andExpect(status().is4xxClientError());
        mvc.perform(get("/api/assistant/capabilities").header("Authorization",one)).andExpect(status().isOk()).andExpect(jsonPath("$.generationAvailable").value(false));
        mvc.perform(post("/api/assistant/chat").header("Authorization",one).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"  \",\"financialYear\":\"FY_2025_26\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/assistant/chat").header("Authorization",one).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"What is 80C?\",\"financialYear\":\"FY_2024_25\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UNSUPPORTED_YEAR"));
        mvc.perform(post("/api/assistant/chat").header("Authorization",one).contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"What is 80C?\",\"financialYear\":\"FY_2025_26\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROVIDER_UNAVAILABLE"));
        mvc.perform(get("/api/assistant/calculations").header("Authorization",two)).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/assistant/calculations/{id}",calculationId).header("Authorization",two)).andExpect(status().isNotFound());
        mvc.perform(get("/api/assistant/calculations/{id}/explanation",calculationId).header("Authorization",two)).andExpect(status().isNotFound());
        mvc.perform(get("/api/assistant/calculations/{id}",calculationId).header("Authorization",one)).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(calculationId)).andExpect(jsonPath("$.inputSnapshot").doesNotExist());
        String recommendationContext = "{\"calculationId\":"+calculationId+",\"baselineConfirmed\":true,\"eligible80C\":0,\"noOtherSharedDeductions\":true}";
        mvc.perform(post("/api/recommendations/generate").contentType(MediaType.APPLICATION_JSON).content(recommendationContext)).andExpect(status().is4xxClientError());
        mvc.perform(post("/api/recommendations/generate").header("Authorization",two).contentType(MediaType.APPLICATION_JSON).content(recommendationContext)).andExpect(status().isNotFound());
        mvc.perform(post("/api/recommendations/generate").header("Authorization",one).contentType(MediaType.APPLICATION_JSON).content(recommendationContext))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recommendations[0].type").value("REGIME_COMPARISON"));
        mvc.perform(post("/api/recommendations/simulate").header("Authorization",one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"context\":"+recommendationContext+",\"additional80C\":10000}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recommendations[0].type").value("SECTION_80C"));
        var afterSim=mvc.perform(get("/api/tax/calculations").header("Authorization",one)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertEquals(rows.size(),mapper.readTree(afterSim).size());
        mvc.perform(get("/api/tax/calculations/{id}", calculationId).header("Authorization", two)).andExpect(status().isNotFound());
        mvc.perform(get("/api/tax/calculations").header("Authorization", two)).andExpect(status().isOk()).andExpect(content().json("[]"));
        String secondDocument = mvc.perform(multipart("/api/documents").file(new MockMultipartFile("file", "retry.png", "image/png", png)).param("type", "Salary Slip").header("Authorization", one))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long retryId = mapper.readTree(secondDocument).get("id").asLong();
        var currentUser = users.findByEmail("isolation-one@example.test").orElseThrow();
        var oldTime = java.time.Instant.now().minusSeconds(600);
        org.junit.jupiter.api.Assertions.assertEquals(1, documents.claimOcr(retryId, currentUser, oldTime, "old-attempt"));
        org.junit.jupiter.api.Assertions.assertEquals(1, documents.recoverStale(currentUser, java.time.Instant.now().minusSeconds(180), java.time.Instant.now()));
        org.junit.jupiter.api.Assertions.assertEquals(1, documents.claimOcr(retryId, currentUser, java.time.Instant.now(), "new-attempt"));
        org.junit.jupiter.api.Assertions.assertEquals(0, documents.finishOcr(retryId, currentUser, "old-attempt", "{}", "{}", java.time.Instant.now()));
        org.junit.jupiter.api.Assertions.assertEquals(0, documents.failOcr(retryId, currentUser, "old-attempt", "old error", java.time.Instant.now()));
        org.junit.jupiter.api.Assertions.assertEquals(0, documents.recoverStale(currentUser, java.time.Instant.now().minusSeconds(180), java.time.Instant.now()));
        org.junit.jupiter.api.Assertions.assertEquals(1, documents.failOcr(retryId, currentUser, "new-attempt", "Retry", java.time.Instant.now()));
        var processing = documents.findById(retryId).orElseThrow();
        processing.markProcessing(); documents.saveAndFlush(processing);
        mvc.perform(delete("/api/documents/{id}", retryId).header("Authorization", one)).andExpect(status().isConflict());
        processing.markFailed(); documents.saveAndFlush(processing);
        java.nio.file.Path syntheticFile = java.nio.file.Path.of(System.getProperty("java.io.tmpdir"), "taxmate-test-uploads", processing.getStoredName());
        java.nio.file.Files.delete(syntheticFile);
        java.nio.file.Files.createDirectory(syntheticFile);
        java.nio.file.Files.writeString(syntheticFile.resolve("child"), "synthetic");
        mvc.perform(delete("/api/documents/{id}", retryId).header("Authorization", one)).andExpect(status().isInternalServerError());
        org.junit.jupiter.api.Assertions.assertEquals("DELETING", documents.findById(retryId).orElseThrow().getExtractionStatus());
        mvc.perform(get("/api/documents/{id}", retryId).header("Authorization", one)).andExpect(status().isNotFound());
        mvc.perform(post("/api/documents/{id}/extract", retryId).header("Authorization", one)).andExpect(status().isNotFound());
        java.nio.file.Files.delete(syntheticFile.resolve("child"));
        mvc.perform(delete("/api/documents/{id}", retryId).header("Authorization", one)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/documents/{id}", documentId)).andExpect(status().is4xxClientError());
        mvc.perform(delete("/api/documents/{id}", documentId).header("Authorization", two)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/documents/{id}", documentId).header("Authorization", one)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/documents/{id}", documentId).header("Authorization", one)).andExpect(status().isNotFound());
        mvc.perform(get("/api/documents/{id}", documentId).header("Authorization", one)).andExpect(status().isNotFound());
        mvc.perform(post("/api/tax/approved-salary/{id}/calculate", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":{\"residentUnder60\":true,\"ordinaryIncomeOnly\":true,\"noUnsupportedIncome\":true,\"deductionEligibilityConfirmed\":true},\"financialYear\":\"FY_2025_26\",\"regime\":\"NEW\",\"deductions\":0,\"annualGrossSalaryConfirmed\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/tax/approved-salary/{id}/compare", documentId).header("Authorization", one).contentType(MediaType.APPLICATION_JSON).content(compareBody))
                .andExpect(status().isNotFound());
        String afterDeletion = mvc.perform(get("/api/tax/calculations").header("Authorization", one)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(java.util.stream.StreamSupport.stream(mapper.readTree(afterDeletion).spliterator(), false)
                .anyMatch(row -> row.path("source").asText().equals("APPROVED_SALARY") && row.path("grossIncome").asInt() == 1200000));

    }
}
