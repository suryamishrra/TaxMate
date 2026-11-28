package taxmate_backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.SavedTaxCalculation;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.repository.SavedTaxRecommendationRepository;
import taxmate_backend.service.TaxService;
import taxmate_backend.tax.TaxRuleRegistry;

/** Values independently calculated from the Income Tax Department's AY 2026-27 slab table. */
class TaxRuleRegistryTests {
    private final TaxpayerScope scope = new TaxpayerScope(true, true, true, true);
    @Test void officialSlabFixturesBeforeRebateAndCess() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        record Fixture(TaxRegime regime, long income, long slabTax) {}
        var fixtures = List.of(new Fixture(TaxRegime.OLD, 250000, 0), new Fixture(TaxRegime.OLD, 500000, 12500),
                new Fixture(TaxRegime.OLD, 1000000, 112500), new Fixture(TaxRegime.NEW, 400000, 0),
                new Fixture(TaxRegime.NEW, 800000, 20000), new Fixture(TaxRegime.NEW, 1200000, 60000),
                new Fixture(TaxRegime.NEW, 1600000, 120000), new Fixture(TaxRegime.NEW, 2000000, 200000),
                new Fixture(TaxRegime.NEW, 2400000, 300000));
        for (var f : fixtures) {
            var request = new CalculationRequest(FinancialYear.FY_2025_26, f.regime(), BigDecimal.valueOf(f.income()), BigDecimal.ZERO, BigDecimal.ZERO, scope);
            assertEquals(0, BigDecimal.valueOf(f.slabTax()).compareTo(service.calculate(request).taxBeforeRebate()), f.toString());
        }
    }

    @Test void statutorySlabTaxImmediatelyAroundEachBoundary() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        record Fixture(TaxRegime regime, long threshold, String below, String at, String above) {}
        var fixtures = List.of(new Fixture(TaxRegime.OLD,250000,"0","0","0.5"),new Fixture(TaxRegime.OLD,500000,"12499.5","12500","12502"),new Fixture(TaxRegime.OLD,1000000,"112498","112500","112503"),
          new Fixture(TaxRegime.NEW,400000,"0","0","0.5"),new Fixture(TaxRegime.NEW,800000,"19999.5","20000","20001"),new Fixture(TaxRegime.NEW,1200000,"59999","60000","60001.5"),new Fixture(TaxRegime.NEW,1600000,"119998.5","120000","120002"),new Fixture(TaxRegime.NEW,2000000,"199998","200000","200002.5"),new Fixture(TaxRegime.NEW,2400000,"299997.5","300000","300003"));
        for (var f:fixtures) {
            long[] amounts={f.threshold()-10,f.threshold(),f.threshold()+10}; String[] expected={f.below(),f.at(),f.above()};
            for(int i=0;i<amounts.length;i++) {
                var request=new CalculationRequest(FinancialYear.FY_2025_26,f.regime(),BigDecimal.valueOf(amounts[i]),BigDecimal.ZERO,BigDecimal.ZERO,scope);
                assertEquals(0,new BigDecimal(expected[i]).compareTo(service.calculate(request).taxBeforeRebate()),f.toString()+" income="+amounts[i]);
            }
        }
    }

    @Test void officialBasicCalculatorRepresentativeResults() {
        // Compared against the Income Tax Department basic calculator on 26 Nov 2026;
        // inputs are already-taxable ordinary income, resident individual below 60.
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        record Fixture(long gross, long eligible80C, long oldTax, long newTax) {}
        for (var f:List.of(new Fixture(600000,0,33800,0),new Fixture(1000000,100000,96200,0),new Fixture(2000000,0,429000,208000),new Fixture(6000000,0,1844700,1578720),new Fixture(5000000,0,1365000,1123200),new Fixture(10000000,0,3217500,2951520))) {
            for (var regime:TaxRegime.values()) {
                var r=service.calculate(new CalculationRequest(FinancialYear.FY_2025_26,regime,BigDecimal.valueOf(f.gross()),BigDecimal.ZERO,BigDecimal.valueOf(f.eligible80C()),scope));
                long expected=regime==TaxRegime.OLD?f.oldTax():f.newTax();
                assertEquals(0,BigDecimal.valueOf(expected).compareTo(r.estimatedTax()),f.toString()+regime);
            }
        }
    }

    @Test void incomeAndLiabilityRoundToTenAfterIgnoringPaise() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        for (var fixture : List.of(new String[]{"500004.99", "500000"}, new String[]{"500005.00", "500010"}, new String[]{"500006.01", "500010"})) {
            var r = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.OLD, new BigDecimal(fixture[0]), BigDecimal.ZERO, BigDecimal.ZERO, scope));
            assertEquals(0, new BigDecimal(fixture[1]).compareTo(r.taxableIncome()));
        }
        var low = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.OLD, new BigDecimal("600010"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        var high = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.OLD, new BigDecimal("600030"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        assertEquals(0, new BigDecimal("33800").compareTo(low.estimatedTax()));
        assertEquals(0, new BigDecimal("33810").compareTo(high.estimatedTax()));
    }

    @Test void hypotheticalCalculationDoesNotPersist() {
        var calculations = mock(SavedTaxCalculationRepository.class);
        var recommendations = mock(SavedTaxRecommendationRepository.class);
        var service = new TaxService(calculations, recommendations, new ObjectMapper());
        service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.OLD, new BigDecimal("1000000"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        verifyNoInteractions(calculations, recommendations);
    }

    @Test void surchargeReliefIncludesSurchargeAtPreviousThreshold() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        var old = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.OLD, new BigDecimal("10000010"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        var fresh = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.NEW, new BigDecimal("10000010"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        assertEquals(0, new BigDecimal("281257").compareTo(old.surcharge()));
        assertEquals(0, new BigDecimal("3217510").compareTo(old.estimatedTax()));
        assertEquals(0, new BigDecimal("258007").compareTo(fresh.surcharge()));
        assertEquals(0, new BigDecimal("2951530").compareTo(fresh.estimatedTax()));
        assertEquals(0, fresh.breakdown().surchargeBeforeRelief().subtract(fresh.surcharge()).compareTo(fresh.breakdown().surchargeMarginalRelief()));
        var aboveFive = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.NEW, new BigDecimal("50000010"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        assertEquals(0, aboveFive.breakdown().surchargeBeforeRelief().compareTo(aboveFive.surcharge()));
    }

    @Test void newRegimeRebateMarginalReliefCeasesAround1270590() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        var below = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.NEW, new BigDecimal("1270580"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        var above = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.NEW, new BigDecimal("1270590"), BigDecimal.ZERO, BigDecimal.ZERO, scope));
        // 60,000 + 15% of 70,580 = 70,587; excess over 12 lakh is 70,580, so relief is 7.
        assertEquals(0, new BigDecimal("7").compareTo(below.breakdown().rebateMarginalRelief()));
        assertEquals(0, new BigDecimal("73400").compareTo(below.estimatedTax()));
        // 60,000 + 15% of 70,590 = 70,588.50, less than excess 70,590, so no relief.
        assertEquals(0, BigDecimal.ZERO.compareTo(above.breakdown().rebateMarginalRelief()));
        assertEquals(0, new BigDecimal("73410").compareTo(above.estimatedTax()));
    }

    @Test void newRebateThresholdAndRepresentativeRelief() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        record Fixture(String income,String slab,String ordinaryRebate,String marginal,String liability) {}
        for (var f:List.of(new Fixture("1199990","59999","59999","0","0"),new Fixture("1200000","60000","60000","0","0"),
                           new Fixture("1200010","60001.5","0","59991.5","10"),new Fixture("1250000","67500","0","17500","52000"),
                           new Fixture("1270570","70585.5","0","15.5","73390"))) {
            var r=service.calculate(new CalculationRequest(FinancialYear.FY_2025_26,TaxRegime.NEW,new BigDecimal(f.income()),BigDecimal.ZERO,BigDecimal.ZERO,scope));
            assertEquals(0,new BigDecimal(f.slab()).compareTo(r.taxBeforeRebate()),f.toString());
            assertEquals(0,new BigDecimal(f.ordinaryRebate()).compareTo(r.breakdown().section87ARebate()),f.toString());
            assertEquals(0,new BigDecimal(f.marginal()).compareTo(r.breakdown().rebateMarginalRelief()),f.toString());
            assertEquals(0,new BigDecimal(f.liability()).compareTo(r.estimatedTax()),f.toString());
        }
    }

    @Test void surchargeReliefAtEachActualRateChange() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        record Fixture(TaxRegime regime, long threshold, long surchargeAtThreshold, long surchargeJustAbove) {}
        var fixtures = List.of(new Fixture(TaxRegime.OLD, 5000000, 0, 7), new Fixture(TaxRegime.OLD, 10000000, 281250, 281257),
                new Fixture(TaxRegime.OLD, 20000000, 871875, 871882), new Fixture(TaxRegime.OLD, 50000000, 3703125, 3703132),
                new Fixture(TaxRegime.NEW, 5000000, 0, 7), new Fixture(TaxRegime.NEW, 10000000, 258000, 258007),
                new Fixture(TaxRegime.NEW, 20000000, 837000, 837007));
        for (var f : fixtures) {
            var at = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, f.regime(), BigDecimal.valueOf(f.threshold()), BigDecimal.ZERO, BigDecimal.ZERO, scope));
            var above = service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, f.regime(), BigDecimal.valueOf(f.threshold()+10), BigDecimal.ZERO, BigDecimal.ZERO, scope));
            assertEquals(0, BigDecimal.valueOf(f.surchargeAtThreshold()).compareTo(at.surcharge()), f.toString());
            assertEquals(0, BigDecimal.valueOf(f.surchargeJustAbove()).compareTo(above.surcharge()), f.toString());
        }
    }

    @Test void newRegimeDoesNotInventARateChangeAtFiveCrore() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        for (String[] f:List.of(new String[]{"49999990","3644999.25"},new String[]{"50000000","3645000"},new String[]{"50000010","3645000.75"})) {
            var result=service.calculate(new CalculationRequest(FinancialYear.FY_2025_26,TaxRegime.NEW,new BigDecimal(f[0]),BigDecimal.ZERO,BigDecimal.ZERO,scope));
            assertEquals(0,new BigDecimal(f[1]).compareTo(result.surcharge()));
            assertEquals(0,BigDecimal.ZERO.compareTo(result.breakdown().surchargeMarginalRelief()));
        }
    }

    @Test void incomeRoundingControlsRebateEligibility() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        for (var regime:TaxRegime.values()) {
            String threshold=regime==TaxRegime.OLD?"500004.99":"1200004.99";
            String above=regime==TaxRegime.OLD?"500005.00":"1200005.00";
            var belowResult=service.calculate(new CalculationRequest(FinancialYear.FY_2025_26,regime,new BigDecimal(threshold),BigDecimal.ZERO,BigDecimal.ZERO,scope));
            var aboveResult=service.calculate(new CalculationRequest(FinancialYear.FY_2025_26,regime,new BigDecimal(above),BigDecimal.ZERO,BigDecimal.ZERO,scope));
            assertEquals(0,BigDecimal.ZERO.compareTo(belowResult.estimatedTax()));
            assertEquals(0,new BigDecimal(regime==TaxRegime.OLD?"13000":"10").compareTo(aboveResult.estimatedTax()));
        }
    }

    @Test void unsupportedOrMissingScopeIsRejectedByPureCalculation() {
        var service = new TaxService(mock(SavedTaxCalculationRepository.class), mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        var unsupported = new TaxpayerScope(false, true, true, true);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.NEW, new BigDecimal("1000000"), BigDecimal.ZERO, BigDecimal.ZERO, unsupported)));
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.calculate(new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.NEW, new BigDecimal("1000000"), BigDecimal.ZERO, BigDecimal.ZERO)));
    }

    @Test void verifiedScenarioComparisonIsPureAndDeterministic() {
        var calculations = mock(SavedTaxCalculationRepository.class);
        var recommendations = mock(SavedTaxRecommendationRepository.class);
        var service = new TaxService(calculations, recommendations, new ObjectMapper());
        var base = new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.OLD, new BigDecimal("2000000"), new BigDecimal("2000000"), new BigDecimal("50000"), scope);
        var scenario = new CalculationRequest(FinancialYear.FY_2025_26, TaxRegime.OLD, new BigDecimal("2000000"), new BigDecimal("2000000"), new BigDecimal("150000"), scope);
        var current = service.calculate(base);
        var hypothetical = service.calculate(scenario);
        assertEquals(0, new BigDecimal("397800").compareTo(current.estimatedTax()));
        assertEquals(0, new BigDecimal("366600").compareTo(hypothetical.estimatedTax()));
        assertEquals(0, new BigDecimal("31200").compareTo(current.estimatedTax().subtract(hypothetical.estimatedTax())));
        assertEquals(new BigDecimal("50000"), base.deductions());
        assertEquals(current, service.calculate(base));
        verifyNoInteractions(calculations, recommendations);
    }

    @Test void comparisonSavesVersionAndOriginalInputs() {
        var repository = mock(SavedTaxCalculationRepository.class);
        var service = new TaxService(repository, mock(SavedTaxRecommendationRepository.class), new ObjectMapper());
        var request = new ComparisonRequest(FinancialYear.FY_2025_26, new BigDecimal("1000000.50"), new BigDecimal("900000.25"), new BigDecimal("40000"), scope);
        var result = service.compare(new AppUser("synthetic@example.test", "hash", "Test"), request);
        var captor = org.mockito.ArgumentCaptor.forClass(SavedTaxCalculation.class);
        verify(repository, times(2)).save(captor.capture());
        assertEquals(TaxRuleRegistry.forYear(FinancialYear.FY_2025_26, TaxRegime.OLD).version(), result.ruleVersion());
        for (var saved : captor.getAllValues()) {
            assertEquals("2026-27", saved.getAssessmentYear());
            assertEquals(result.ruleVersion(), saved.getRuleVersion());
            assertTrue(saved.getInputSnapshot().contains("1000000.50"));
        }
    }
}
