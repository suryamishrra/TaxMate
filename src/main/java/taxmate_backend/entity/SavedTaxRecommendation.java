package taxmate_backend.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.*;
import taxmate_backend.dto.TaxDtos.FinancialYear;
import taxmate_backend.dto.TaxDtos.TaxRegime;

@Entity
@Table(name = "saved_tax_recommendations", indexes = @Index(name = "idx_tax_reco_user_created", columnList = "user_id, created_at"))
public class SavedTaxRecommendation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "user_id", nullable = false) private AppUser user;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private FinancialYear financialYear;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 10) private TaxRegime regime;
    @Column(nullable = false, precision = 19, scale = 2) private BigDecimal grossIncome;
    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "calculation_id", nullable = false) private SavedTaxCalculation calculation;
    @Lob @Column(nullable = false) private String recommendationsJson;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();

    protected SavedTaxRecommendation() {}

    public SavedTaxRecommendation(AppUser user, FinancialYear financialYear, TaxRegime regime,
            BigDecimal grossIncome, SavedTaxCalculation calculation, String recommendationsJson) {
        this.user = user;
        this.financialYear = financialYear;
        this.regime = regime;
        this.grossIncome = grossIncome;
        this.calculation = calculation;
        this.recommendationsJson = recommendationsJson;
    }

    public AppUser getUser() { return user; }
    public SavedTaxCalculation getCalculation() { return calculation; }
    public String getRecommendationsJson() { return recommendationsJson; }
    public Instant getCreatedAt() { return createdAt; }
}
