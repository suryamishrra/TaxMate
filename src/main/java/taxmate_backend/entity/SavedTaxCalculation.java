package taxmate_backend.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.*;
import taxmate_backend.dto.TaxDtos.CalculationResponse;
import taxmate_backend.dto.TaxDtos.FinancialYear;
import taxmate_backend.dto.TaxDtos.TaxRegime;

@Entity
@Table(name = "saved_tax_calculations", indexes = @Index(name = "idx_tax_calc_user_created", columnList = "user_id, created_at"))
public class SavedTaxCalculation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "user_id", nullable = false) private AppUser user;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private FinancialYear financialYear;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private TaxRegime regime;
    @Column(nullable = false, length = 30) private String source;
    private Long sourceDocumentId;
    @Column(length = 80) private String ruleVersion;
    @Column(length = 10) private String assessmentYear;
    @Column(columnDefinition = "text") private String inputSnapshot;
    @Column(columnDefinition = "text") private String breakdownJson;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal grossIncome;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal salaryIncome;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal inputDeductions;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal standardDeduction;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal eligibleDeductions;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal taxableIncome;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal taxBeforeRebate;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal rebate;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal surcharge;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal taxBeforeCess;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal healthAndEducationCess;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal estimatedTax;
    @Lob @Column(nullable = false) private String assumptionsJson;
    @Lob @Column(nullable = false) private String limitationsJson;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();

    protected SavedTaxCalculation() {}

    public SavedTaxCalculation(AppUser user, String source, Long sourceDocumentId, BigDecimal inputDeductions,
            CalculationResponse result, String assumptionsJson, String limitationsJson) {
        this.user = user;
        this.source = source;
        this.sourceDocumentId = sourceDocumentId;
        this.financialYear = result.financialYear();
        this.regime = result.regime();
        this.grossIncome = result.grossIncome();
        this.salaryIncome = result.salaryIncome();
        this.inputDeductions = inputDeductions;
        this.standardDeduction = result.standardDeduction();
        this.eligibleDeductions = result.eligibleDeductions();
        this.taxableIncome = result.taxableIncome();
        this.taxBeforeRebate = result.taxBeforeRebate();
        this.rebate = result.rebate();
        this.surcharge = result.surcharge();
        this.taxBeforeCess = result.taxBeforeCess();
        this.healthAndEducationCess = result.healthAndEducationCess();
        this.estimatedTax = result.estimatedTax();
        this.assumptionsJson = assumptionsJson;
        this.limitationsJson = limitationsJson;
    }

    public void setRuleSnapshot(String version, String assessmentYear, String inputSnapshot) {
        this.ruleVersion = version; this.assessmentYear = assessmentYear; this.inputSnapshot = inputSnapshot;
    }
    public void setBreakdownJson(String value) { breakdownJson = value; }
    public String getBreakdownJson() { return breakdownJson; }
    public String getRuleVersion() { return ruleVersion; }
    public String getAssessmentYear() { return assessmentYear; }
    public String getInputSnapshot() { return inputSnapshot; }
    public Long getId() { return id; }
    public AppUser getUser() { return user; }
    public FinancialYear getFinancialYear() { return financialYear; }
    public TaxRegime getRegime() { return regime; }
    public String getSource() { return source; }
    public Long getSourceDocumentId() { return sourceDocumentId; }
    public BigDecimal getGrossIncome() { return grossIncome; }
    public BigDecimal getSalaryIncome() { return salaryIncome; }
    public BigDecimal getInputDeductions() { return inputDeductions; }
    public BigDecimal getStandardDeduction() { return standardDeduction; }
    public BigDecimal getEligibleDeductions() { return eligibleDeductions; }
    public BigDecimal getTaxableIncome() { return taxableIncome; }
    public BigDecimal getTaxBeforeRebate() { return taxBeforeRebate; }
    public BigDecimal getRebate() { return rebate; }
    public BigDecimal getSurcharge() { return surcharge; }
    public BigDecimal getTaxBeforeCess() { return taxBeforeCess; }
    public BigDecimal getHealthAndEducationCess() { return healthAndEducationCess; }
    public BigDecimal getEstimatedTax() { return estimatedTax; }
    public String getAssumptionsJson() { return assumptionsJson; }
    public String getLimitationsJson() { return limitationsJson; }
    public Instant getCreatedAt() { return createdAt; }
}
