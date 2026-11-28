import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingModule } from '@angular/router/testing';
import { of, throwError, map } from 'rxjs';
import { ApiService, DashboardSummary, DocumentRecord, ProfileRecord, SavedTaxCalculationRecord, TaxCalculationResponse } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';
import { DashboardComponent } from './dashboard.component';

describe('DashboardComponent', () => {
  let component: DashboardComponent;
  let fixture: ComponentFixture<DashboardComponent>;
  let api: jasmine.SpyObj<ApiService>;
  let auth: jasmine.SpyObj<AuthService>;
  let router: Router;

  const summary: DashboardSummary = { profileComplete: true, documentCount: 1, workflow: ['Profile', 'Documents', 'Review OCR', 'Tax estimate', 'Recommendations'] };
  const profile: ProfileRecord = { fullName: 'Mira Patel', pan: null, dateOfBirth: null, taxpayerType: null, residentialStatus: null, occupation: null, incomeType: null, phone: null };
  const docs: DocumentRecord[] = [{
    id: 12, originalName: 'salary-slip.pdf', type: 'Salary Slip', contentType: 'application/pdf', size: 300,
    uploadedAt: '2026-10-20T10:00:00Z', extractionStatus: 'APPROVED', approvedAt: '2026-10-21T12:00:00Z'
  }];
  const calculation: TaxCalculationResponse = {
    financialYear: 'FY_2025_26', regime: 'OLD', grossIncome: 1000000, salaryIncome: 900000,
    standardDeduction: 50000, eligibleDeductions: 100000, taxableIncome: 850000,
    taxBeforeRebate: 82500, rebate: 0, surcharge: 0, taxBeforeCess: 82500,
    healthAndEducationCess: 3300, estimatedTax: 85800, assumptions: ['FY 2025-26'], limitations: ['Estimate only']
  };
  const savedCalculations: SavedTaxCalculationRecord[] = [
    { id: 15, source: 'MANUAL', sourceDocumentId: null, financialYear: 'FY_2025_26', regime: 'OLD', grossIncome: 1000000, salaryIncome: 900000, inputDeductions: 100000, calculation, createdAt: '2026-10-22T12:00:00Z' },
    { id: 14, source: 'MANUAL', sourceDocumentId: null, financialYear: 'FY_2025_26', regime: 'NEW', grossIncome: 800000, salaryIncome: 750000, inputDeductions: 0, calculation: { ...calculation, regime: 'NEW', estimatedTax: 12000 }, createdAt: '2026-10-21T12:00:00Z' }
  ];

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['getDashboardSummary', 'getDashboardAnalytics', 'getDashboardActivity', 'getDashboardDocuments', 'getProfile', 'listDocuments', 'getSavedTaxCalculations', 'getSavedTaxCalculation', 'generateRecommendations']);
    api.getDashboardSummary.and.returnValue(of(summary));
    api.getDashboardAnalytics.and.callFake(() => api.getSavedTaxCalculations().pipe(map(calculations => ({ page: 0, hasNext: false, financialYears: calculations.length ? ["FY_2025_26"] : [], selectedFinancialYear: calculations.length ? "FY_2025_26" : null, calculations, comparison: null, confirmedAnnualSalary: null, confirmedDeductions: null, remaining80CUpperBound: null }))));
    api.getDashboardActivity.and.callFake(() => api.listDocuments().pipe(map(items => ({page:0,hasNext:false,nextCursor:"",items: items.map(doc => ({kind:'APPROVAL', recordId:doc.id, occurredAt:doc.approvedAt || doc.uploadedAt, label:doc.approvedAt ? 'Salary values approved' : 'Document uploaded', detail:doc.originalName}))}))));
    api.getDashboardDocuments.and.callFake(() => api.listDocuments().pipe(map(items => ({ items, page: 0, hasNext: false }))));
    api.getProfile.and.returnValue(of(profile));
    api.listDocuments.and.returnValue(of(docs));
    api.getSavedTaxCalculations.and.returnValue(of([]));
    api.getSavedTaxCalculation.and.returnValue(of(savedCalculations[0]));
    auth = jasmine.createSpyObj<AuthService>('AuthService', ['logout']);

    await TestBed.configureTestingModule({
      imports: [DashboardComponent, RouterTestingModule],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: auth }
      ]
    }).compileComponents();

    router = TestBed.inject(Router);
    spyOn(router, 'navigate').and.returnValue(Promise.resolve(true));
    fixture = TestBed.createComponent(DashboardComponent);
    component = fixture.componentInstance;
  });

  it('renders authenticated profile, documents, and the latest saved calculation history', () => {
    api.getSavedTaxCalculations.and.returnValue(of(savedCalculations));
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(api.getDashboardSummary).toHaveBeenCalled();
    expect(api.getProfile).toHaveBeenCalled();
    expect(api.listDocuments).toHaveBeenCalled();
    expect(api.getSavedTaxCalculations).toHaveBeenCalled();
    expect(page.textContent).toContain('Welcome, Mira Patel');
    expect(page.textContent).toContain('salary-slip.pdf');
    expect(page.textContent).toContain('1');
    expect(page.textContent).toContain('Salary values approved');
    expect(page.textContent).toContain('₹85,800');
    expect(page.textContent).toContain('FY 2025–26 · Old regime');
    expect(page.textContent).toContain('View details');
    expect(page.textContent).not.toContain('₹48,750');
    expect(page.textContent).not.toContain('₹18,320');

    component.viewCalculation(15);
    fixture.detectChanges();
    expect(api.getSavedTaxCalculation).toHaveBeenCalledWith(15);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Taxable income');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('₹850,000');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Detailed historical breakdown is unavailable');
  });

  it('renders stored prepaid values and original inputs without recalculation', () => {
    const saved = { ...savedCalculations[0], ruleVersion: 'FY2025-26-estimate-v4', assessmentYear: '2026-27', inputSnapshot: '{"grossIncome":1000000}',
      calculation: { ...calculation, breakdown: { assessmentYear: '2026-27', ruleVersion: 'FY2025-26-estimate-v4', sources: [], salaryIncome: 900000, ordinaryOtherIncome: 100000, grossIncome: 1000000, exemptions: 0, standardDeduction: 50000, eligible80C: 100000, taxableIncomeBeforeRounding: 850000, taxableIncomeAfterRounding: 850000, slabs: [], slabTax: 82500, section87ARebate: 0, rebateMarginalRelief: 0, surchargeBeforeRelief: 0, surchargeMarginalRelief: 0, surcharge: 0, cess: 3300, liabilityBeforeFinalRounding: 85800, estimatedLiability: 85800, prepaidTax: { tds: 10000, advanceTax: 5000, selfAssessmentTax: 0, total: 15000, outstandingPayable: 70800, excessPaid: 0 } } } };
    api.getSavedTaxCalculations.and.returnValue(of([saved]));
    api.getSavedTaxCalculation.and.returnValue(of(saved)); fixture.detectChanges();
    component.viewCalculation(saved.id); fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Original saved inputs');
    expect(page.textContent).toContain('FY2025-26-estimate-v4');
    expect(page.textContent).toContain('Estimated payable');
    expect(page.textContent).toContain('₹70,800');
  });

  it('shows empty states when the account has no profile or documents', () => {
    api.getDashboardSummary.and.returnValue(of({ profileComplete: false, documentCount: 0, workflow: [] }));
    api.listDocuments.and.returnValue(of([]));
    api.getSavedTaxCalculations.and.returnValue(of([]));
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(api.getProfile).not.toHaveBeenCalled();
    expect(page.textContent).toContain('Welcome, there');
    expect(page.textContent).toContain('No document activity yet.');
    expect(page.textContent).toContain('There is no saved tax calculation to display yet.');
    expect(page.textContent).toContain('0 of 5 completed');
  });

  it('shows a recoverable error when dashboard data cannot be loaded', () => {
    api.getSavedTaxCalculations.and.returnValue(throwError(() => ({ status: 503, error: { message: 'Service unavailable' } })));
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Service unavailable');
    expect(page.textContent).toContain('Try again');
  });

  it('requires explicit confirmations before requesting conditional insights', () => {
    api.getSavedTaxCalculations.and.returnValue(of(savedCalculations)); fixture.detectChanges();
    component.insightAmount = 100000; component.generateInsights();
    expect(api.generateRecommendations).not.toHaveBeenCalled();
    expect(component.insightError).toContain('confirm both conditions');
    api.generateRecommendations.and.returnValue(of({context: {calculationId: 15, financialYear: 'FY_2025_26', assessmentYear: '2026-27', baselineRegime: 'OLD', taxRuleVersion: 'v4', grossIncome: 1000000, salaryIncome: 900000, eligible80C: 100000, baselineLiability: 85800}, recommendationRuleVersion: 'v1', recommendations: [], disclaimer: 'Conditional'}));
    component.insightBaselineConfirmed = true; component.insightNoOtherShared = true; component.generateInsights();
    expect(api.generateRecommendations).toHaveBeenCalledWith({calculationId: 15, baselineConfirmed: true, eligible80C: 100000, noOtherSharedDeductions: true});
    expect(component.insight?.disclaimer).toBe('Conditional');
  });

  it('distinguishes a confirmed zero prepaid amount from omitted prepaid information', () => {
    const zero = { ...savedCalculations[0], calculation: { ...calculation, breakdown: { prepaidTax: { tds: 0, advanceTax: 0, selfAssessmentTax: 0, total: 0, outstandingPayable: 85800, excessPaid: 0 } } as any } };
    api.getSavedTaxCalculations.and.returnValue(of([zero, savedCalculations[1]])); fixture.detectChanges();
    let page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Confirmed prepaid tax: ₹0.00');
    expect(page.textContent).toContain('Estimated payable: ₹85,800.00');
    component.chartCalculationId = savedCalculations[1].id; fixture.detectChanges();
    page = fixture.nativeElement as HTMLElement;
    expect(page.textContent).toContain('Prepaid tax information not available');
  });

  it('clears the session and redirects when the API reports an expired session', () => {
    api.getSavedTaxCalculations.and.returnValue(throwError(() => ({ status: 401 })));
    fixture.detectChanges();
    expect(auth.logout).toHaveBeenCalled();
    expect(router.navigate).toHaveBeenCalledWith(['/login']);
  });
});
