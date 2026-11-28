package taxmate_backend.repository;

import java.util.List;
import java.util.Optional;
import java.math.BigDecimal;

import taxmate_backend.dto.TaxDtos.FinancialYear;
import taxmate_backend.dto.TaxDtos.TaxRegime;

import org.springframework.data.jpa.repository.JpaRepository;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.SavedTaxCalculation;

@org.springframework.transaction.annotation.Transactional(readOnly = true)
public interface SavedTaxCalculationRepository extends JpaRepository<SavedTaxCalculation, Long> {
    List<SavedTaxCalculation> findByUserOrderByCreatedAtDesc(AppUser user);
    @org.springframework.data.jpa.repository.Query("select distinct c.financialYear from SavedTaxCalculation c where c.user = :user order by c.financialYear")
    List<FinancialYear> findFinancialYears(@org.springframework.data.repository.query.Param("user") AppUser user);
    List<SavedTaxCalculation> findByUserAndFinancialYearOrderByCreatedAtDescIdDesc(AppUser user, FinancialYear financialYear, org.springframework.data.domain.Pageable page);
    @org.springframework.data.jpa.repository.Query("select c from SavedTaxCalculation c where c.user=:user and c.financialYear=:year and c.regime=:regime and c.ruleVersion=:version and c.source=:source and ((c.sourceDocumentId=:documentId) or (c.sourceDocumentId is null and :documentId is null)) and c.grossIncome=:gross and c.salaryIncome=:salary and c.inputDeductions=:deductions order by c.createdAt desc,c.id desc")
    List<SavedTaxCalculation> comparisonCandidates(@org.springframework.data.repository.query.Param("user") AppUser user, @org.springframework.data.repository.query.Param("year") FinancialYear year, @org.springframework.data.repository.query.Param("regime") TaxRegime regime, @org.springframework.data.repository.query.Param("version") String version, @org.springframework.data.repository.query.Param("source") String source, @org.springframework.data.repository.query.Param("documentId") Long documentId, @org.springframework.data.repository.query.Param("gross") BigDecimal gross, @org.springframework.data.repository.query.Param("salary") BigDecimal salary, @org.springframework.data.repository.query.Param("deductions") BigDecimal deductions, org.springframework.data.domain.Pageable page);
    Optional<SavedTaxCalculation> findByIdAndUser(Long id, AppUser user);
    Optional<SavedTaxCalculation> findTopByUserAndFinancialYearAndRegimeAndGrossIncomeAndSalaryIncomeAndInputDeductionsOrderByCreatedAtDesc(
            AppUser user, FinancialYear financialYear, TaxRegime regime, BigDecimal grossIncome,
            BigDecimal salaryIncome, BigDecimal inputDeductions);
}
