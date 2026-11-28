package taxmate_backend.itr;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import taxmate_backend.dto.TaxDtos.*;
import taxmate_backend.entity.AppUser;
import taxmate_backend.repository.DocumentRepository;
import taxmate_backend.repository.ProfileRepository;
import taxmate_backend.repository.SavedTaxCalculationRepository;
import taxmate_backend.service.TaxService;

/** Preparation records contain user declarations, never government-verified facts. */
@Service
public class ItrDraftService {
 public enum Availability { UNKNOWN, DECLARED_AVAILABLE, UPLOADED, NOT_AVAILABLE }
 public record DocumentDeclaration(String kind, Availability availability, Long documentId) {}
 public record DraftInput(Long calculationId,ItrEligibility.Questionnaire questionnaire,Boolean profileConfirmed,
   Boolean annualSalaryConfirmed,BigDecimal annualSalary,BigDecimal deductions,Boolean prepaidConfirmed,
   BigDecimal tds,BigDecimal advanceTax,BigDecimal selfAssessmentTax,Boolean officialFieldsReviewed,
   List<DocumentDeclaration> documents) {}
 public record DraftRequest(Long expectedVersion,DraftInput input) {}
 public record ProfileView(String fullName,String pan,String dateOfBirth,String residentialStatus) {}
 public record DocumentCheck(String kind,Availability availability,Long documentId,boolean currentlyAccessible,String explanation) {}
 public record DraftView(Long id,long version,String schemaVersion,Instant createdAt,Instant updatedAt,String financialYear,String assessmentYear,
   DraftInput input,ProfileView profile,SavedCalculationResponse calculation,ItrEligibility.Result eligibility,
   String readiness,List<String> issues,List<String> discrepancies,List<DocumentCheck> documentChecklist,List<String> limitations,List<String> sources) {}
 private static final Set<String> KINDS=Set.of("FORM_16","SALARY_RECORD","FORM_26AS","AIS_TIS","DEDUCTION_PROOF","TAX_PAYMENT_RECORDS");
 private final ItrDraftRepository drafts; private final SavedTaxCalculationRepository calculations; private final ProfileRepository profiles;
 private final DocumentRepository documents; private final TaxService tax; private final ItrEligibility eligibility; private final ObjectMapper mapper;
 public ItrDraftService(ItrDraftRepository drafts,SavedTaxCalculationRepository calculations,ProfileRepository profiles,DocumentRepository documents,TaxService tax,ItrEligibility eligibility,ObjectMapper mapper){this.drafts=drafts;this.calculations=calculations;this.profiles=profiles;this.documents=documents;this.tax=tax;this.eligibility=eligibility;this.mapper=mapper;}
 private ResponseStatusException bad(String reason){return new ResponseStatusException(HttpStatus.BAD_REQUEST,reason);}
 private ItrDraft owned(AppUser u,long id){return drafts.findByIdAndUser(id,u).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Preparation draft not found"));}
 private String json(DraftInput input){try{return mapper.writeValueAsString(input);}catch(JsonProcessingException e){throw bad("Invalid draft data");}}
 private DraftInput parse(String json){try{return mapper.readValue(json,DraftInput.class);}catch(JsonProcessingException e){throw new IllegalStateException("Cannot read saved preparation draft",e);}}
 private void validate(AppUser u,DraftInput input){
  if(input==null || input.calculationId()==null || input.calculationId()<=0)throw bad("Select a saved calculation.");
  for(BigDecimal x:new BigDecimal[]{input.annualSalary(),input.deductions(),input.tds(),input.advanceTax(),input.selfAssessmentTax()}) if(x!=null && (x.signum()<0 || x.precision()>19 || x.scale()>2 || x.compareTo(new BigDecimal("99999999999999999.99"))>0))throw bad("Enter non-negative amounts with at most two decimal places.");
  Set<String> seen=new java.util.HashSet<>(); if(input.documents()!=null){if(input.documents().size()>KINDS.size())throw bad("Too many document declarations.");for(DocumentDeclaration d:input.documents()){
   if(d==null || d.kind()==null || !KINDS.contains(d.kind()) || d.availability()==null || !seen.add(d.kind()))throw bad("Invalid or duplicate document declaration.");
   if(d.availability()==Availability.UPLOADED){if(d.documentId()==null || documents.findByIdAndUser(d.documentId(),u).filter(doc->!"DELETING".equals(doc.getExtractionStatus())).isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Document not found");}
   else if(d.documentId()!=null)throw bad("Only uploaded declarations may reference a document.");
  }}
 }
 @Transactional public DraftView create(AppUser u,DraftInput input){validate(u,input);var c=calculations.findByIdAndUser(input.calculationId(),u).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Saved calculation not found"));return view(u,drafts.saveAndFlush(new ItrDraft(u,c,json(input))));}
 @Transactional public DraftView update(AppUser u,long id,DraftRequest request){if(request==null || request.expectedVersion()==null)throw bad("Draft version is required.");ItrDraft d=owned(u,id);if(d.getVersion()!=request.expectedVersion())throw new ResponseStatusException(HttpStatus.CONFLICT,"Draft changed. Reload before saving.");validate(u,request.input());var c=calculations.findByIdAndUser(request.input().calculationId(),u).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Saved calculation not found"));d.update(c,json(request.input()));return view(u,drafts.saveAndFlush(d));}
 @Transactional(readOnly=true) public DraftView get(AppUser u,long id){return view(u,owned(u,id));}
 @Transactional(readOnly=true) public List<Map<String,Object>> list(AppUser u){return drafts.findByUserOrderByUpdatedAtDescIdDesc(u).stream().map(d->Map.<String,Object>of("id",d.getId(),"version",d.getVersion(),"updatedAt",d.getUpdatedAt(),"calculationId",d.getCalculation().getId())).toList();}
 private void compare(String label,BigDecimal reported,BigDecimal saved,List<String> issues,List<String> mismatches){if(reported==null)issues.add("Confirm " + label + ".");else if(saved==null)issues.add("Saved " + label + " is unavailable; review official records.");else if(reported.compareTo(saved)!=0)mismatches.add(label+" differs from the saved calculation; review both values without automatic correction.");}
 private DraftView view(AppUser u,ItrDraft draft){
  DraftInput input=parse(draft.getDataJson());SavedCalculationResponse c=tax.historyItem(u,draft.getCalculation().getId());ItrEligibility.Result e=eligibility.assess(input.questionnaire());
  List<String> issues=new ArrayList<>(), differences=new ArrayList<>();
  if(c.financialYear()!=FinancialYear.FY_2025_26 || !"2026-27".equals(c.assessmentYear()) || !"FY2025-26-estimate-v4".equals(c.ruleVersion()) || c.inputSnapshot()==null)issues.add("Select a compatible FY 2025–26 / AY 2026–27 calculation with the current rule snapshot.");
  var profile=profiles.findByUser(u).map(p->new ProfileView(p.getFullName(),p.getPan(),p.getDateOfBirth()==null?null:p.getDateOfBirth().toString(),p.getResidentialStatus())).orElse(null);
  if(profile==null || profile.fullName()==null || profile.fullName().isBlank() || profile.pan()==null || !profile.pan().matches("[A-Z]{5}[0-9]{4}[A-Z]") || profile.dateOfBirth()==null)issues.add("Complete a valid name, PAN and date of birth in your profile.");
  if(profile!=null && profile.dateOfBirth()!=null) {
   LocalDate birth=LocalDate.parse(profile.dateOfBirth()), yearEnd=LocalDate.of(2026,3,31);
   if(birth.isAfter(yearEnd)) issues.add("Date of birth must not be after the financial year.");
   else if(input.questionnaire()!=null && Boolean.TRUE.equals(input.questionnaire().under60()) && !birth.isAfter(yearEnd.minusYears(60))) differences.add("Profile date of birth conflicts with the under-60 declaration for FY 2025–26.");
  }
  if(!Boolean.TRUE.equals(input.profileConfirmed()))issues.add("Review and confirm your profile information.");
  if(!Boolean.TRUE.equals(input.annualSalaryConfirmed()))issues.add("Confirm that the salary amount is for the full financial year.");
  compare("annual salary",input.annualSalary(),c.calculation().salaryIncome(),issues,differences);
  compare("declared 80C deductions",input.deductions(),c.inputDeductions(),issues,differences);
  if(input.questionnaire()!=null)compare("total income",input.questionnaire().totalIncome(),c.calculation().taxableIncome(),issues,differences);
  var prepaid=c.calculation().breakdown()==null?null:c.calculation().breakdown().prepaidTax();
  if(!Boolean.TRUE.equals(input.prepaidConfirmed()))issues.add("Confirm all prepaid tax amounts, including explicit zeros where applicable.");
  compare("TDS",input.tds(),prepaid==null?null:prepaid.tds(),issues,differences);compare("advance tax",input.advanceTax(),prepaid==null?null:prepaid.advanceTax(),issues,differences);compare("self-assessment tax",input.selfAssessmentTax(),prepaid==null?null:prepaid.selfAssessmentTax(),issues,differences);
  if(!Boolean.TRUE.equals(input.officialFieldsReviewed()))issues.add("Confirm that you will review the remaining official form fields, filing declarations, contact details and bank information on the government portal.");
  List<DocumentCheck> checklist=new ArrayList<>();
  for(String kind:List.of("FORM_16","SALARY_RECORD","FORM_26AS","AIS_TIS","DEDUCTION_PROOF","TAX_PAYMENT_RECORDS")) {
   boolean relevant=!kind.equals("DEDUCTION_PROOF") || input.deductions()==null || input.deductions().signum()>0;
   if(kind.equals("TAX_PAYMENT_RECORDS"))relevant=input.tds()==null || input.advanceTax()==null || input.selfAssessmentTax()==null || input.tds().signum()>0 || input.advanceTax().signum()>0 || input.selfAssessmentTax().signum()>0;
   DocumentDeclaration d=input.documents()==null?null:input.documents().stream().filter(x->kind.equals(x.kind())).findFirst().orElse(null);Availability a=d==null?Availability.UNKNOWN:d.availability();Long id=d==null?null:d.documentId();
   boolean access=a==Availability.UPLOADED && id!=null && documents.findByIdAndUser(id,u).filter(x->!"DELETING".equals(x.getExtractionStatus())).isPresent();
   String description=access?"Uploaded, ownership checked; contents not independently verified.":a==Availability.DECLARED_AVAILABLE?"User declares availability; not independently verified.":a==Availability.UPLOADED?"Previously referenced upload is no longer available.":relevant?"Availability not confirmed.":"Conditionally not needed based on entered amounts; verify applicability.";
   if(relevant && !(access || a==Availability.DECLARED_AVAILABLE))issues.add("Review document availability: " + kind.replace('_',' ') + ".");
   checklist.add(new DocumentCheck(kind,a,id,access,description));
  }
  if(e.outcome()!=ItrEligibility.Outcome.ELIGIBLE_WITHIN_SUPPORTED_SCOPE)issues.add("Eligibility screen is not within the supported scope or needs more information.");
  // Internal readiness is not an official form validation or filing decision.
  String readiness=e.outcome()==ItrEligibility.Outcome.OUTSIDE_SUPPORTED_SCOPE?"OUTSIDE_SUPPORTED_SCOPE":issues.isEmpty() && differences.isEmpty()?"READY_FOR_USER_REVIEW":"PREPARATION_INCOMPLETE";
  return new DraftView(draft.getId(),draft.getVersion(),draft.getSchemaVersion(),draft.getCreatedAt(),draft.getUpdatedAt(),"FY_2025_26","2026-27",input,profile,c,e,readiness,List.copyOf(issues),List.copyOf(differences),List.copyOf(checklist),List.of("Internal preparation readiness is not official form validation or a filing eligibility certification. This is not a filed return, government upload file or acknowledgement.","Tax estimates exclude unsupported income and filing adjustments; excess is not a guaranteed refund.","No government records are retrieved or independently verified."),List.of("https://www.incometax.gov.in/iec/foportal/sites/default/files/2026-04/Notification%20No.45_2026.pdf","https://www.incometax.gov.in/iec/foportal/help/all-topics/e-filing-services/file-itr-1-sahaj-online"));
 }
}
