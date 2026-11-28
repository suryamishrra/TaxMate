package taxmate_backend.assistant;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

class AssistantServiceTests {
 private static final String SECRET="synthetic-internal-token-0123456789012";
 @Test void actualInternalResponseIsValidatedAndContainsOnlyQuestionAndYear() throws Exception {
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);var captured=new AtomicReference<String>();
  server.createContext("/internal/assistant/chat",exchange->{try{String body=new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);captured.set(body);var node=new ObjectMapper().readTree(body);String out="{\"requestId\":\""+node.path("requestId").asText()+"\",\"status\":\"INSUFFICIENT_APPROVED_EVIDENCE\",\"citations\":[]}";byte[] b=out.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,b.length);exchange.getResponseBody().write(b);exchange.close();}catch(Exception e){throw new RuntimeException(e);}});server.start();
  try{var service=new AssistantService("http://127.0.0.1:"+server.getAddress().getPort(),SECRET,1000,1000);assertEquals("INSUFFICIENT_APPROVED_EVIDENCE",service.chat("What is 80C?","FY_2025_26").status());assertFalse(captured.get().contains("salaryIncome"));assertFalse(captured.get().contains("Authorization"));}finally{server.stop(0);}
 }
 @Test void rejectsUnexpectedResponseAndTimesOutSafely() throws Exception {
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/internal/assistant/chat",exchange->{try{byte[] b="{\"status\":\"ANSWERED\",\"answer\":\"injected\"}".getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,b.length);exchange.getResponseBody().write(b);exchange.close();}catch(Exception ignored){}});server.start();
  try{var service=new AssistantService("http://127.0.0.1:"+server.getAddress().getPort(),SECRET,100,100);assertEquals("PROVIDER_UNAVAILABLE",service.chat("What is 80C?","FY_2025_26").status());}finally{server.stop(0);}
  var unavailable=new AssistantService("http://127.0.0.1:"+server.getAddress().getPort(),SECRET,100,100);assertEquals("PROVIDER_UNAVAILABLE",unavailable.chat("What is 80C?","FY_2025_26").status());
 }
 @Test void slowInternalServiceReturnsSanitizedUnavailable() throws Exception {
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/internal/assistant/chat",exchange->{try{Thread.sleep(400);exchange.close();}catch(Exception ignored){}});server.start();
  try{var service=new AssistantService("http://127.0.0.1:"+server.getAddress().getPort(),SECRET,100,50);assertEquals("PROVIDER_UNAVAILABLE",service.chat("What is 80C?","FY_2025_26").status());}finally{server.stop(0);}
 }
 @Test void rejectsNonLocalServiceAndRoutesKnownNavigation(){assertThrows(IllegalArgumentException.class,()->new AssistantService("http://example.com",SECRET,100,100));var s=new AssistantService("http://127.0.0.1:1",SECRET,100,100);assertEquals("/tax",s.chat("calculate income tax","FY_2025_26").navigation());}
 @Test void controlledResponseRequiresExplicitFeatureFlagAndOfficialCitations() throws Exception {
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/internal/assistant/chat",exchange->{try{var node=new ObjectMapper().readTree(exchange.getRequestBody());String out="{\"requestId\":\""+node.path("requestId").asText()+"\",\"status\":\"CONTROLLED_EVIDENCE\",\"evidenceVersion\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\",\"answer\":\"reviewed statement\",\"citations\":[{\"title\":\"Act\",\"url\":\"https://egazette.gov.in/act\",\"location\":\"PDF page 9\"}]}";byte[] b=out.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,b.length);exchange.getResponseBody().write(b);exchange.close();}catch(Exception ignored){}});server.start();
  try{var service=new AssistantService("http://127.0.0.1:"+server.getAddress().getPort(),SECRET,1000,1000);assertEquals("PROVIDER_UNAVAILABLE",service.chat("cess","FY_2025_26").status());org.springframework.test.util.ReflectionTestUtils.setField(service,"controlledEnabled",true);var result=service.chat("cess","FY_2025_26","2026-27",java.util.List.of("cess"),true,true,true);assertEquals("CONTROLLED_EVIDENCE",result.status());assertEquals(1,result.citations().size());assertTrue(result.message().contains("project-owner-reviewed"));}finally{server.stop(0);}
 }
}
