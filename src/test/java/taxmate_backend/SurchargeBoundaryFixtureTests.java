package taxmate_backend;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.repository.SavedTaxRecommendationRepository;
import taxmate_backend.service.TaxService;

class SurchargeBoundaryFixtureTests {
 @Test void independentlyDerivedReliefMatrix() throws Exception {
  var service=new TaxService(mock(SavedTaxCalculationRepository.class),mock(SavedTaxRecommendationRepository.class),new ObjectMapper());
  var source=getClass().getResourceAsStream("/surcharge-boundaries.json");
  assertNotNull(source);
  JsonNode rows=new ObjectMapper().readTree(source);
  assertEquals(49,rows.size());
  var scope=new TaxpayerScope(true,true,true,true);
  for(var row:rows) {
   var income=new BigDecimal(row.get("income").asText());
   var result=service.calculate(new CalculationRequest(FinancialYear.FY_2025_26,TaxRegime.valueOf(row.get("regime").asText()),income,BigDecimal.ZERO,BigDecimal.ZERO,scope));
   String id=row.get("id").asText();
   equal(row,"slab",result.taxBeforeRebate(),id); equal(row,"rebate",result.rebate(),id);
   equal(row,"surcharge",result.surcharge(),id); equal(row,"surchargeRelief",result.breakdown().surchargeMarginalRelief(),id);
   equal(row,"cess",result.healthAndEducationCess(),id); equal(row,"liability",result.estimatedTax(),id);
  }
 }
 private void equal(JsonNode row,String key,BigDecimal actual,String id) {
  assertEquals(0,new BigDecimal(row.get(key).asText()).compareTo(actual),id+" "+key+" actual="+actual);
 }
}
