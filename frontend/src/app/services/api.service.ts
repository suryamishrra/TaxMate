import { Injectable } from '@angular/core';
import { HttpClient, HttpEvent, HttpRequest } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({
  providedIn: 'root'
})
export class ApiService {

  private baseUrl = 'http://localhost:8080/api';

  constructor(private http: HttpClient) {}

  listItrDrafts(): Observable<ItrDraftSummary[]> { return this.http.get<ItrDraftSummary[]>(`${this.baseUrl}/itr/drafts`); }
  getItrDraft(id:number): Observable<ItrDraftView> { return this.http.get<ItrDraftView>(`${this.baseUrl}/itr/drafts/${id}`); }
  createItrDraft(input:ItrDraftInput): Observable<ItrDraftView> { return this.http.post<ItrDraftView>(`${this.baseUrl}/itr/drafts`, input); }
  updateItrDraft(id:number,expectedVersion:number,input:ItrDraftInput): Observable<ItrDraftView> { return this.http.put<ItrDraftView>(`${this.baseUrl}/itr/drafts/${id}`, {expectedVersion,input}); }
  downloadItrDraftText(id:number): Observable<Blob> { return this.http.get(`${this.baseUrl}/itr/drafts/${id}/summary.txt`, {responseType:'blob'}); }
  downloadItrDraft(id:number): Observable<Blob> { return this.http.get(`${this.baseUrl}/itr/drafts/${id}/summary`, {responseType:'blob'}); }

  assessItrEligibility(request: Record<string, unknown>): Observable<ItrEligibilityResult> { return this.http.post<ItrEligibilityResult>(`${this.baseUrl}/itr/eligibility`, request); }

  assistantCapabilities(): Observable<AssistantCapabilities> { return this.http.get<AssistantCapabilities>(`${this.baseUrl}/assistant/capabilities`); }
  assistantEvidenceVersion(): Observable<{version:string}> { return this.http.get<{version:string}>(`${this.baseUrl}/assistant/evidence-version`); }
  assistantChat(question:string, financialYear:string, scope?:{assessmentYear:string;topics:string[];resident:boolean|null;under60:boolean|null;ordinaryIncomeOnly:boolean|null}): Observable<AssistantReply> { return this.http.post<AssistantReply>(`${this.baseUrl}/assistant/chat`, {question, financialYear,...scope}); }
  assistantCalculations(): Observable<AssistantPreview[]> { return this.http.get<AssistantPreview[]>(`${this.baseUrl}/assistant/calculations`); }
  assistantPreview(id:number): Observable<AssistantPreview> { return this.http.get<AssistantPreview>(`${this.baseUrl}/assistant/calculations/${id}`); }
  assistantExplanation(id:number): Observable<AssistantExplanation> { return this.http.get<AssistantExplanation>(`${this.baseUrl}/assistant/calculations/${id}/explanation`); }
  listDocuments(): Observable<DocumentRecord[]> {
    return this.http.get<DocumentRecord[]>(`${this.baseUrl}/documents`);
  }

  getDashboardSummary(): Observable<DashboardSummary> {
    return this.http.get<DashboardSummary>(`${this.baseUrl}/dashboard`);
  }

  getDashboardActivity(financialYear?: string, page = 0, before = ""): Observable<{items: DashboardActivity[]; page: number; hasNext: boolean; nextCursor: string}> {
    return this.http.get<{items: DashboardActivity[]; page: number; hasNext: boolean; nextCursor: string}>(`${this.baseUrl}/dashboard/activity`, {params: financialYear ? {financialYear, page, before} : {page, before}});
  }

  getDashboardDocuments(page = 0): Observable<{items: DocumentRecord[]; page: number; hasNext: boolean}> {
    return this.http.get<{items: DocumentRecord[]; page: number; hasNext: boolean}>(`${this.baseUrl}/dashboard/documents`, {params: {page}});
  }

  getDashboardAnalytics(financialYear?: string, page = 0): Observable<DashboardAnalytics> {
    return this.http.get<DashboardAnalytics>(`${this.baseUrl}/dashboard/analytics`, { params: financialYear ? { financialYear, page } : { page } });
  }

  getProfile(): Observable<ProfileRecord> {
    return this.http.get<ProfileRecord>(`${this.baseUrl}/profile`);
  }

  saveProfile(profile: ProfileRecord): Observable<ProfileRecord> {
    return this.http.put<ProfileRecord>(`${this.baseUrl}/profile`, profile);
  }

  getSavedTaxCalculations(): Observable<SavedTaxCalculationRecord[]> {
    return this.http.get<SavedTaxCalculationRecord[]>(`${this.baseUrl}/tax/calculations`);
  }

  getSavedTaxCalculation(id: number): Observable<SavedTaxCalculationRecord> {
    return this.http.get<SavedTaxCalculationRecord>(`${this.baseUrl}/tax/calculations/${id}`);
  }

  uploadDocument(file: File, type: string): Observable<HttpEvent<DocumentRecord>> {

    const formData = new FormData();

    formData.append('type', type);
    formData.append('file', file);

    const request = new HttpRequest(
      'POST',
      `${this.baseUrl}/documents`,
      formData,
      { reportProgress: true }
    );
    return this.http.request<DocumentRecord>(request);
  }
  deleteDocument(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/documents/${id}`);
  }
  extractDocument(id: number): Observable<DocumentRecord> {
    return this.http.post<DocumentRecord>(
    `${this.baseUrl}/documents/${id}/extract`,
    {}
    );
  }
  approveSalaryReview(id: number, review: SalaryReview): Observable<DocumentRecord> {
    return this.http.put<DocumentRecord>(`${this.baseUrl}/documents/${id}/salary-review`, review);
  }
  rejectReview(id: number): Observable<DocumentRecord> {
    return this.http.post<DocumentRecord>(`${this.baseUrl}/documents/${id}/reject`, {});
  }
  download(id: number): Observable<Blob> { return this.http.get(`${this.baseUrl}/documents/${id}/download`, { responseType: 'blob' }); }

  generateRecommendations(context: RecommendationContextRequest): Observable<RecommendationAnalysis> {
    return this.http.post<RecommendationAnalysis>(`${this.baseUrl}/recommendations/generate`, context);
  }
  simulateRecommendation(context: RecommendationContextRequest, additional80C: number): Observable<RecommendationAnalysis> {
    return this.http.post<RecommendationAnalysis>(`${this.baseUrl}/recommendations/simulate`, { context, additional80C });
  }

  compareApprovedSalaryTax(documentId: number, request: { financialYear: 'FY_2025_26'; otherIncome: number; deductions: number; annualGrossSalaryConfirmed: true; scope: TaxpayerScope; prepaidTax?: PrepaidTax }): Observable<TaxComparisonResponse> {
    return this.http.post<TaxComparisonResponse>(`${this.baseUrl}/tax/approved-salary/${documentId}/compare`, request);
  }

  compareTax(request: Omit<TaxCalculationRequest, 'regime'>): Observable<TaxComparisonResponse> {
    return this.http.post<TaxComparisonResponse>(`${this.baseUrl}/tax/compare`, request);
  }

  calculateTax(request: TaxCalculationRequest): Observable<TaxCalculationResponse> {
    return this.http.post<TaxCalculationResponse>(`${this.baseUrl}/tax/calculate`, request);
  }

  calculateApprovedSalaryTax(documentId: number, request: ApprovedSalaryTaxCalculationRequest): Observable<TaxCalculationResponse> {
    return this.http.post<TaxCalculationResponse>(`${this.baseUrl}/tax/approved-salary/${documentId}/calculate`, request);
  }
}

export interface SalaryReview { pan?: string | null; financialYear?: string | null; grossSalary?: number | null; basicSalary?: number | null; netSalary?: number | null; }
export interface DocumentRecord { id: number; originalName: string; type: string; contentType: string; size: number; uploadedAt: string; extractionStatus: string; extractionError?: string | null; extractionCompletedAt?: string | null; reviewedAt?: string | null; approvedAt?: string | null; rejectedAt?: string | null; extractionJson?: string | null; approvedSalary?: SalaryReview & { approvedAt: string } | null; }
export interface DashboardActivity { kind: string; recordId: number; occurredAt: string; label: string; detail: string; }
export interface DashboardAnalytics { page: number; hasNext: boolean; financialYears: string[]; selectedFinancialYear: string | null; calculations: SavedTaxCalculationRecord[]; confirmedAnnualSalary: number | null; confirmedDeductions: number | null; remaining80CUpperBound: number | null; comparison: { oldRegime: SavedTaxCalculationRecord; newRegime: SavedTaxCalculationRecord; difference: number; lowerRegime: "OLD" | "NEW" | "EQUAL" } | null; }
export interface DashboardSummary { profileComplete: boolean; documentCount: number; pendingReviewCount?: number; hasReviewedDocument?: boolean; hasWorkInProgress?: boolean; workflow: string[]; }
export interface ProfileRecord { fullName: string; pan: string | null; dateOfBirth: string | null; taxpayerType: string | null; residentialStatus: string | null; occupation: string | null; incomeType: string | null; phone: string | null; }
export interface SavedTaxCalculationRecord {
  id: number; source: string; sourceDocumentId: number | null; financialYear: string; regime: TaxRegime;
  grossIncome: number; salaryIncome: number; inputDeductions: number; calculation: TaxCalculationResponse; createdAt: string;
  ruleVersion?: string | null; assessmentYear?: string | null; inputSnapshot?: string | null;
}
export type TaxRegime = 'OLD' | 'NEW';
export interface TaxpayerScope { residentUnder60: boolean; ordinaryIncomeOnly: boolean; noUnsupportedIncome: boolean; deductionEligibilityConfirmed: boolean; }
export interface PrepaidTax { tds: number; advanceTax: number; selfAssessmentTax: number; confirmed: true; }
export interface TaxCalculationRequest { scope: TaxpayerScope; prepaidTax?: PrepaidTax; financialYear: 'FY_2025_26'; regime: TaxRegime; grossIncome: number; salaryIncome: number; deductions: number; }
export interface ApprovedSalaryTaxCalculationRequest { scope: TaxpayerScope; prepaidTax?: PrepaidTax; financialYear: 'FY_2025_26'; regime: TaxRegime; deductions: number; annualGrossSalaryConfirmed: true; }
export interface TaxCalculationResponse {
  financialYear: string; regime: TaxRegime; grossIncome: number; salaryIncome: number; standardDeduction: number;
  eligibleDeductions: number; taxableIncome: number; taxBeforeRebate: number; rebate: number; surcharge: number;
  taxBeforeCess: number; healthAndEducationCess: number; estimatedTax: number; assumptions: string[]; limitations: string[];
  breakdown?: TaxBreakdown | null;
}

export interface TaxComparisonResponse { oldRegime: TaxCalculationResponse; newRegime: TaxCalculationResponse; difference: number; lowerRegime: 'OLD' | 'NEW' | 'EQUAL'; ruleVersion: string; disclaimer: string; }

export interface TaxBreakdown { assessmentYear: string; ruleVersion: string; sources: string[]; salaryIncome: number; ordinaryOtherIncome: number; grossIncome: number; exemptions: number; standardDeduction: number; eligible80C: number; taxableIncomeBeforeRounding: number; taxableIncomeAfterRounding: number; slabs: { lower: number; upper: number | null; rate: number; taxableAmount: number; tax: number }[]; slabTax: number; section87ARebate: number; rebateMarginalRelief: number; surchargeBeforeRelief: number; surchargeMarginalRelief: number; surcharge: number; cess: number; liabilityBeforeFinalRounding: number; estimatedLiability: number; prepaidTax?: { tds: number; advanceTax: number; selfAssessmentTax: number; total: number; outstandingPayable: number; excessPaid: number } | null; }

export interface RecommendationContextRequest { calculationId: number; baselineConfirmed: true; eligible80C: number; noOtherSharedDeductions: true; }
export interface RecommendationAnalysis { context: { calculationId: number; financialYear: string; assessmentYear: string; baselineRegime: TaxRegime; taxRuleVersion: string; grossIncome: number; salaryIncome: number; eligible80C: number; baselineLiability: number }; recommendationRuleVersion: string; recommendations: RecommendationResult[]; disclaimer: string; }
export interface RecommendationResult { id: string; type: string; title: string; eligibilityStatus: string; existing80C: number | null; remainingCapacity: number | null; additionalDeduction: number | null; baselineLiability: number | null; scenarioLiability: number | null; estimatedReduction: number | null; explanation: string; confirmations: string[]; sources: string[]; limitations: string[]; }

export interface AssistantCapabilities { retrievalAvailability:string; approvedEvidenceAvailable:boolean|null; providerConfiguration:string; generationAvailable:boolean; personalizedExplanationAvailable:boolean; supportedFinancialYears:string[]; }
export interface AssistantReply { status:string; message:string; navigation:string|null; citations: {title:string;url:string;location:string}[]; evidenceVersion?:string|null; }
export interface AssistantPreview { id:number; financialYear:string; regime:string; grossIncome:number; salaryIncome:number; estimatedTax:number; ruleVersion:string|null; }
export interface AssistantExplanation { id:number; financialYear:string; assessmentYear:string|null; regime:string; ruleVersion:string|null; calculation:TaxCalculationResponse; }

export interface ItrEligibilityResult { outcome: string; statutoryScreen: string; reasons: string[]; disclaimer: string; }

export type ItrDocumentAvailability = 'UNKNOWN' | 'DECLARED_AVAILABLE' | 'UPLOADED' | 'NOT_AVAILABLE';
export interface ItrDocumentDeclaration {kind:string; availability:ItrDocumentAvailability; documentId:number|null;}
export interface ItrDraftInput {calculationId:number|null; questionnaire:Record<string,unknown>; profileConfirmed:boolean; annualSalaryConfirmed:boolean; annualSalary:number|null; deductions:number|null; prepaidConfirmed:boolean; tds:number|null; advanceTax:number|null; selfAssessmentTax:number|null; officialFieldsReviewed:boolean; documents:ItrDocumentDeclaration[];}
export interface ItrDraftSummary {id:number;version:number;updatedAt:string;calculationId:number;}
export interface ItrDraftView {id:number;version:number;schemaVersion:string;financialYear:string;assessmentYear:string;input:ItrDraftInput;profile:{fullName:string;pan:string|null;dateOfBirth:string|null;residentialStatus:string|null}|null;calculation:SavedTaxCalculationRecord;eligibility:ItrEligibilityResult;readiness:string;issues:string[];discrepancies:string[];documentChecklist:{kind:string;availability:ItrDocumentAvailability;documentId:number|null;currentlyAccessible:boolean;explanation:string}[];limitations:string[];sources:string[];}
