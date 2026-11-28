package taxmate_backend;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import taxmate_backend.dto.TaxDtos.CalculationResponse;
import taxmate_backend.dto.TaxDtos.FinancialYear;
import taxmate_backend.dto.TaxDtos.TaxRegime;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.SavedTaxCalculation;
import taxmate_backend.entity.SavedTaxRecommendation;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.repository.SavedTaxRecommendationRepository;
import taxmate_backend.repository.UserRepository;

@DataJpaTest
class SavedTaxCalculationRepositoryTests {
    @Autowired SavedTaxCalculationRepository calculations;
    @Autowired SavedTaxRecommendationRepository recommendations;
    @Autowired UserRepository users;

    @Test
    void savesHistoryAndScopesListAndItemLookupToItsOwner() {
        AppUser owner = users.save(new AppUser("owner@example.com", "hash", "Owner"));
        AppUser anotherUser = users.save(new AppUser("another@example.com", "hash", "Another"));
        CalculationResponse result = new CalculationResponse(FinancialYear.FY_2025_26, TaxRegime.NEW,
                new BigDecimal("1500000"), new BigDecimal("1500000"), new BigDecimal("75000"), BigDecimal.ZERO,
                new BigDecimal("1425000"), new BigDecimal("127500"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("127500"), new BigDecimal("5100"), new BigDecimal("132600"),
                List.of("FY 2025-26"), List.of("Estimate only"));
        SavedTaxCalculation saved = calculations.saveAndFlush(new SavedTaxCalculation(owner, "APPROVED_SALARY", 17L,
                BigDecimal.ZERO, result, "[\"FY 2025-26\"]", "[\"Estimate only\"]"));

        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());
        assertEquals(new BigDecimal("132600"), saved.getEstimatedTax());
        assertEquals(List.of(saved), calculations.findByUserOrderByCreatedAtDesc(owner));
        assertTrue(calculations.findByIdAndUser(saved.getId(), owner).isPresent());
        assertTrue(calculations.findByIdAndUser(saved.getId(), anotherUser).isEmpty());
        assertTrue(calculations.findByUserOrderByCreatedAtDesc(anotherUser).isEmpty());

        SavedTaxRecommendation recommendation = recommendations.saveAndFlush(new SavedTaxRecommendation(owner,
                FinancialYear.FY_2025_26, TaxRegime.NEW, new BigDecimal("1500000"), saved,
                "[{\"title\":\"Test recommendation\"}]"));
        assertEquals(owner, recommendation.getUser());
        assertEquals(saved.getId(), recommendation.getCalculation().getId());
        assertNotNull(recommendation.getCreatedAt());
    }
}
