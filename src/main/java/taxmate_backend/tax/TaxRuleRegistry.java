package taxmate_backend.tax;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import taxmate_backend.dto.TaxDtos.FinancialYear;
import taxmate_backend.dto.TaxDtos.TaxRegime;

/** Immutable normal-rate rules for the current limited estimate, not filing rules. */
public final class TaxRuleRegistry {
    private TaxRuleRegistry() {}
    public static final BigDecimal SECTION_80C_SHARED_LIMIT = new BigDecimal("150000");
    public record Slab(BigDecimal lower, BigDecimal upper, BigDecimal rate) {}
    public record RuleSet(FinancialYear year, String assessmentYear, String version, TaxRegime regime,
            LocalDate effectiveFrom, LocalDate effectiveTo, BigDecimal standardDeduction,
            BigDecimal rebateThreshold, BigDecimal rebateMaximum, List<Slab> slabs, List<String> sources) {}
    private static BigDecimal n(String value) { return new BigDecimal(value); }
    private static Slab slab(String low, String high, String rate) { return new Slab(n(low), high == null ? null : n(high), n(rate)); }
    private static final List<String> SOURCES = List.of("https://www.incometax.gov.in/iec/foportal/help/individual/return-applicable-1");
    private static final RuleSet OLD = new RuleSet(FinancialYear.FY_2025_26, "2026-27", "FY2025-26-estimate-v4", TaxRegime.OLD,
            LocalDate.of(2025, 4, 1), LocalDate.of(2026, 3, 31), n("50000"), n("500000"), n("12500"),
            List.of(slab("0", "250000", "0"), slab("250000", "500000", ".05"), slab("500000", "1000000", ".20"), slab("1000000", null, ".30")), SOURCES);
    private static final RuleSet NEW = new RuleSet(FinancialYear.FY_2025_26, "2026-27", "FY2025-26-estimate-v4", TaxRegime.NEW,
            LocalDate.of(2025, 4, 1), LocalDate.of(2026, 3, 31), n("75000"), n("1200000"), n("60000"),
            List.of(slab("0", "400000", "0"), slab("400000", "800000", ".05"), slab("800000", "1200000", ".10"), slab("1200000", "1600000", ".15"), slab("1600000", "2000000", ".20"), slab("2000000", "2400000", ".25"), slab("2400000", null, ".30")), SOURCES);
    public static RuleSet forYear(FinancialYear year, TaxRegime regime) {
        if (year != FinancialYear.FY_2025_26 || regime == null) throw new IllegalArgumentException("Unsupported financial year or regime");
        return regime == TaxRegime.OLD ? OLD : NEW;
    }
}
