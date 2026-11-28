package taxmate_backend.assistant;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import com.fasterxml.jackson.databind.JsonNode;

@Service
public class AssistantService {
 private final RestClient client;
 private final String secret;
 @Value("${taxmate.assistant.controlled-enabled:false}") private boolean controlledEnabled;
 private static final Set<String> STATUSES=Set.of("INSUFFICIENT_APPROVED_EVIDENCE","UNSUPPORTED_YEAR","CLARIFICATION_REQUIRED","CONFLICTING_EVIDENCE","OUT_OF_SCOPE","GENERATION_DISABLED","PROVIDER_UNAVAILABLE","INVALID_REQUEST","STALE_EVIDENCE","PENDING_EVIDENCE","REVOKED_EVIDENCE","MISSING_EVIDENCE");
 public record Reply(String status,String message,String navigation,List<Object> citations,String evidenceVersion) { public Reply(String status,String message,String navigation,List<Object> citations){this(status,message,navigation,citations,null);} }
 public AssistantService(@Value("${taxmate.assistant.url:http://127.0.0.1:8000}") String url,
   @Value("${taxmate.assistant.token:}") String secret,
   @Value("${taxmate.assistant.connect-timeout-ms:2000}") int connect,
   @Value("${taxmate.assistant.response-timeout-ms:5000}") int read){
  URI uri=URI.create(url);
  if(!"http".equals(uri.getScheme()) || !Set.of("localhost","127.0.0.1","::1","[::1]").contains(uri.getHost()) || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null || (uri.getPath()!=null && !uri.getPath().isEmpty() && !uri.getPath().equals("/")) || connect<1 || read<1)throw new IllegalArgumentException("Invalid assistant service configuration");
  var factory=new SimpleClientHttpRequestFactory(){@Override protected void prepareConnection(java.net.HttpURLConnection connection,String method) throws java.io.IOException {super.prepareConnection(connection,method);connection.setInstanceFollowRedirects(false);}};factory.setConnectTimeout(connect);factory.setReadTimeout(read);
  this.client=RestClient.builder().baseUrl(url).requestFactory(factory).build();this.secret=secret;
 }
 public Map<String,Object> capabilities(){
  if(secret.length()<32)return fallback();
  try {
   JsonNode n=client.get().uri("/internal/assistant/capabilities").header("X-Assistant-Token",secret).retrieve().body(JsonNode.class);
   if(n==null || !Set.of("unconfigured","unavailable","invalid","available").contains(n.path("retrievalAvailability").asText()) || !n.path("generationAvailable").isBoolean() || n.path("generationAvailable").asBoolean() || !n.path("personalizedExplanationAvailable").isBoolean() || n.path("personalizedExplanationAvailable").asBoolean() || !n.path("providerConfiguration").isTextual() || !Set.of("configured","disabled","invalid").contains(n.path("providerConfiguration").asText()) || !(n.path("approvedEvidenceAvailable").isBoolean() || n.path("approvedEvidenceAvailable").isNull()))return fallback();
   Map<String,Object> out=new java.util.LinkedHashMap<>();out.put("retrievalAvailability",n.path("retrievalAvailability").asText());out.put("approvedEvidenceAvailable",n.path("approvedEvidenceAvailable").isNull()?null:n.path("approvedEvidenceAvailable").asBoolean());out.put("providerConfiguration",n.path("providerConfiguration").asText());out.put("generationAvailable",false);out.put("personalizedExplanationAvailable",false);out.put("supportedFinancialYears",List.of("FY_2025_26"));return out;
  }catch(Exception ex){return fallback();}
 }
 private Map<String,Object> fallback(){Map<String,Object> m=new java.util.LinkedHashMap<>();m.put("retrievalAvailability","unavailable");m.put("approvedEvidenceAvailable",null);m.put("providerConfiguration","unknown");m.put("generationAvailable",false);m.put("personalizedExplanationAvailable",false);m.put("supportedFinancialYears",List.of("FY_2025_26"));return m;}
 public Reply chat(String question,String year){
  return chat(question,year,null,null,null,null,null);
 }
 public Reply chat(String question,String year,String assessmentYear,List<String> topics,Boolean resident,Boolean under60,Boolean ordinaryIncomeOnly){
  if(!"FY_2025_26".equals(year))return reply("UNSUPPORTED_YEAR");
  String lower=question.toLowerCase(java.util.Locale.ROOT);
  if(lower.matches(".*\\b(calculate|calculator|compute)\\b.*\\b(tax|income)\\b.*"))return new Reply("NAVIGATION","Use the tax calculator for a supported estimate.","/tax",List.of());
  if(lower.matches(".*\\b(saving|savings|recommendation|recommendations)\\b.*"))return new Reply("NAVIGATION","Explore conditional scenarios in Tax Saving.","/recommendations",List.of());
  if(lower.matches(".*\\b(upload|document|ocr)\\b.*"))return new Reply("NAVIGATION","Manage documents and OCR review in Documents.","/documents",List.of());
  if(secret.length()<32)return reply("PROVIDER_UNAVAILABLE");
  String id=UUID.randomUUID().toString();
  try{
   Map<String,Object> payload=new java.util.LinkedHashMap<>();payload.put("question",question);payload.put("financialYear",year);payload.put("requestId",id);
   if(controlledEnabled){if(assessmentYear!=null)payload.put("assessmentYear",assessmentYear);if(topics!=null)payload.put("topics",topics);if(resident!=null)payload.put("resident",resident);if(under60!=null)payload.put("under60",under60);if(ordinaryIncomeOnly!=null)payload.put("ordinaryIncomeOnly",ordinaryIncomeOnly);}
   JsonNode n=client.post().uri("/internal/assistant/chat").header("X-Assistant-Token",secret).body(payload).retrieve().body(JsonNode.class);
   if(controlledEnabled && n!=null && id.equals(n.path("requestId").asText()) && n.path("status").asText().equals("CONTROLLED_EVIDENCE"))return controlledReply(n);
   if(n==null || !id.equals(n.path("requestId").asText()) || !STATUSES.contains(n.path("status").asText()) || !n.path("citations").isArray() || n.path("citations").size()!=0 || n.has("answer"))return reply("PROVIDER_UNAVAILABLE");
   return reply(n.path("status").asText());
  }catch(Exception ex){return reply("PROVIDER_UNAVAILABLE");}
 }
 private Reply controlledReply(JsonNode n){
  if(!n.path("evidenceVersion").asText().matches("[a-f0-9]{64}") || !n.path("answer").isTextual() || n.path("answer").asText().isBlank() || n.path("answer").asText().length()>15000 || !n.path("citations").isArray() || n.path("citations").size()<1 || n.path("citations").size()>12)return reply("PROVIDER_UNAVAILABLE");
  List<Object> safe=new java.util.ArrayList<>();
  for(JsonNode c:n.path("citations")){try{String title=c.path("title").asText(),location=c.path("location").asText(),url=c.path("url").asText();URI uri=URI.create(url);String host=uri.getHost();if(title.isBlank()||title.length()>300||location.isBlank()||location.length()>300||!"https".equals(uri.getScheme())||host==null||!(host.endsWith(".gov.in")||host.endsWith(".nic.in"))||uri.getUserInfo()!=null||uri.getPort()!=-1&&uri.getPort()!=443) return reply("PROVIDER_UNAVAILABLE");safe.add(Map.of("title",title,"location",location,"url",url));}catch(Exception ex){return reply("PROVIDER_UNAVAILABLE");}}
  return new Reply("CONTROLLED_EVIDENCE","Experimental: project-owner-reviewed statutory evidence; not independently professionally validated.\n\n"+n.path("answer").asText(),null,safe,n.path("evidenceVersion").asText());
 }
 public Map<String,String> evidenceVersion(){
  if(!controlledEnabled||secret.length()<32)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"Evidence unavailable");
  try{JsonNode n=client.get().uri("/internal/assistant/evidence-version").header("X-Assistant-Token",secret).retrieve().body(JsonNode.class);String value=n.path("version").asText();if(!value.matches("[a-f0-9]{64}"))throw new IllegalStateException();return Map.of("version",value);}
  catch(Exception ex){throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,"Evidence unavailable");}
 }
 private Reply reply(String status){return new Reply(status,switch(status){case "UNSUPPORTED_YEAR"->"Only FY 2025–26 is supported.";case "INSUFFICIENT_APPROVED_EVIDENCE"->"Verified knowledge is not currently available to answer this question.";case "STALE_EVIDENCE"->"Evidence index is out of date; please try again later.";case "PENDING_EVIDENCE"->"Evidence for this topic is pending review.";case "REVOKED_EVIDENCE"->"Evidence for this topic is no longer approved.";case "MISSING_EVIDENCE"->"Evidence for this topic is unavailable.";case "GENERATION_DISABLED"->"Tax-answer generation is currently disabled.";case "CLARIFICATION_REQUIRED"->"Please clarify your question.";case "CONFLICTING_EVIDENCE"->"The available evidence needs review.";case "OUT_OF_SCOPE"->"This question is outside the supported scope.";default->"The assistant service is temporarily unavailable.";},null,List.of());}
}
