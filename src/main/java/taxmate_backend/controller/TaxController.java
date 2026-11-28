package taxmate_backend.controller;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.service.DocumentService;
import taxmate_backend.service.TaxService;
import taxmate_backend.service.UserService;

@RestController
@RequestMapping("/api/tax")
public class TaxController {
    final TaxService tax;
    final DocumentService documents;
    final UserService users;

    public TaxController(TaxService tax, DocumentService documents, UserService users) {
        this.tax = tax;
        this.documents = documents;
        this.users = users;
    }

    @PostMapping("/calculate")
    public CalculationResponse calculate(Authentication authentication, @Valid @RequestBody CalculationRequest request) {
        return tax.calculateAndSave(users.current(authentication.getName()), request);
    }

    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/approved-salary/{documentId}/calculate")
    public CalculationResponse calculateApprovedSalary(Authentication authentication, @PathVariable Long documentId,
            @Valid @RequestBody ApprovedSalaryCalculationRequest request) {
        var user = users.current(authentication.getName());
        var salary = documents.approvedAnnualSalaryForCalculation(user, documentId, request.financialYear());
        return tax.calculateApprovedSalaryAndSave(user, documentId, request, salary);
    }

    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/approved-salary/{documentId}/compare")
    public ComparisonResponse compareApprovedSalary(Authentication authentication, @PathVariable Long documentId,
            @Valid @RequestBody ApprovedSalaryComparisonRequest request) {
        var user = users.current(authentication.getName());
        var salary = documents.approvedAnnualSalaryForCalculation(user, documentId, request.financialYear());
        return tax.compareApprovedSalary(user, documentId, request, salary);
    }

    @GetMapping("/calculations")
    public List<SavedCalculationResponse> calculations(Authentication authentication) {
        return tax.history(users.current(authentication.getName()));
    }

    @GetMapping("/calculations/{id}")
    public SavedCalculationResponse calculation(Authentication authentication, @PathVariable Long id) {
        return tax.historyItem(users.current(authentication.getName()), id);
    }

    @org.springframework.transaction.annotation.Transactional
    @PostMapping("/compare")
    public ComparisonResponse compare(Authentication authentication, @Valid @RequestBody ComparisonRequest request) {
        return tax.compare(users.current(authentication.getName()), request);
    }

    @GetMapping("/capabilities")
    public java.util.Map<String, Object> capabilities() {
        return java.util.Map.of("financialYears", java.util.List.of("FY_2025_26"), "assessmentYear", "2026-27", "ruleVersion", "FY2025-26-estimate-v4", "scope", "Resident individual under 60, normal-rate income only", "limitations", "Explicit scope confirmations required; no special-rate income, senior slabs, other exemptions, interest, penalties or filing calculation");
    }

    @PostMapping("/recommendations")
    public RecommendationResponse recommendations(Authentication authentication, @Valid @RequestBody CalculationRequest request) {
        throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.GONE,
                "This legacy endpoint is retired. Select a saved calculation and use /api/recommendations/generate.");
    }
}
