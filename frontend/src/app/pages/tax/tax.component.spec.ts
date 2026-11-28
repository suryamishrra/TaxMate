import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterTestingModule } from '@angular/router/testing';
import { of } from 'rxjs';
import { ApiService } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';
import { TaxComponent } from './tax.component';

describe('TaxComponent', () => {
  let component: TaxComponent;
  let fixture: ComponentFixture<TaxComponent>;
  let api: jasmine.SpyObj<ApiService>;

  beforeEach(async () => {
    api = jasmine.createSpyObj<ApiService>('ApiService', ['listDocuments', 'calculateTax', 'calculateApprovedSalaryTax', 'compareTax', 'compareApprovedSalaryTax']);
    api.listDocuments.and.returnValue(of([]));
    api.calculateTax.and.returnValue(of({} as any));
    api.calculateApprovedSalaryTax.and.returnValue(of({} as any));
    await TestBed.configureTestingModule({
      imports: [TaxComponent, RouterTestingModule],
      providers: [
        { provide: ApiService, useValue: api },
        { provide: AuthService, useValue: jasmine.createSpyObj('AuthService', ['logout']) },
      ]
    }).compileComponents();
    fixture = TestBed.createComponent(TaxComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
    component.scope = { residentUnder60: true, ordinaryIncomeOnly: true, noUnsupportedIncome: true, deductionEligibilityConfirmed: true };
  });

  it('requires explicit scope confirmations before calculation', () => {
    component.scope.residentUnder60 = false;
    component.salaryIncome = 1000000; component.otherIncome = 0;
    component.calculate();
    expect(api.calculateTax).not.toHaveBeenCalled();
    expect(component.error).toContain('Confirm');
  });

  it('sends manual salary and other income through the manual endpoint', () => {
    component.salaryIncome = 900000;
    component.otherIncome = 100000;
    component.regime = 'OLD';
    component.deductions = 50000;
    component.calculate();
    expect(api.calculateTax).toHaveBeenCalledWith({
      scope: component.scope, financialYear: 'FY_2025_26', regime: 'OLD', grossIncome: 1000000,
      salaryIncome: 900000, deductions: 50000
    });
    expect(api.calculateApprovedSalaryTax).not.toHaveBeenCalled();
  });

  it('requires confirmation and sends separately entered prepaid credits', () => {
    component.salaryIncome = 900000; component.otherIncome = 100000;
    component.prepaidEnabled = true; component.tds = 10000; component.advanceTax = 2000; component.selfAssessmentTax = 1000;
    component.calculate(); expect(api.calculateTax).not.toHaveBeenCalled();
    component.prepaidConfirmed = true; component.calculate();
    expect(api.calculateTax).toHaveBeenCalledWith(jasmine.objectContaining({ prepaidTax: { tds: 10000, advanceTax: 2000, selfAssessmentTax: 1000, confirmed: true } }));
  });

  it('compares the same annual income across both regimes', () => {
    api.compareTax.and.returnValue(of({} as any));
    component.salaryIncome = 900000; component.otherIncome = 100000; component.deductions = 50000;
    component.compare();
    expect(api.compareTax).toHaveBeenCalledWith({ scope: component.scope, financialYear: 'FY_2025_26', grossIncome: 1000000, salaryIncome: 900000, deductions: 50000 });
  });

  it('compares an approved document only after annual salary confirmation', () => {
    api.compareApprovedSalaryTax.and.returnValue(of({} as any));
    component.mode = 'approved'; component.otherIncome = 100000; component.deductions = 50000;
    component.documents = [{ id: 7, originalName: 'salary.pdf', type: 'Salary Slip', contentType: 'application/pdf', size: 10,
      uploadedAt: '', extractionStatus: 'APPROVED', approvedSalary: { grossSalary: 1200000, financialYear: '2025-2026', approvedAt: '' } }];
    component.selectedDocumentId = 7;
    component.compare();
    expect(api.compareApprovedSalaryTax).not.toHaveBeenCalled();
    component.annualGrossSalaryConfirmed = true; component.compare();
    expect(api.compareApprovedSalaryTax).toHaveBeenCalledWith(7, { scope: component.scope, financialYear: 'FY_2025_26', otherIncome: 100000, deductions: 50000, annualGrossSalaryConfirmed: true });
  });

  it('requires annual confirmation before calling the approved salary endpoint', () => {
    component.mode = 'approved';
    component.documents = [{
      id: 7, originalName: 'salary.pdf', type: 'Salary Slip', contentType: 'application/pdf', size: 10,
      uploadedAt: '', extractionStatus: 'APPROVED', approvedSalary: { grossSalary: 1200000, financialYear: '2025-2026', approvedAt: '' }
    }];
    component.selectedDocumentId = 7;
    component.calculate();
    expect(api.calculateApprovedSalaryTax).not.toHaveBeenCalled();
    expect(component.error).toContain('full year');

    component.annualGrossSalaryConfirmed = true;
    component.calculate();
    expect(api.calculateApprovedSalaryTax).toHaveBeenCalledWith(7, {
      scope: component.scope, financialYear: 'FY_2025_26', regime: 'NEW', deductions: 0,
      annualGrossSalaryConfirmed: true
    });
    expect(api.calculateTax).not.toHaveBeenCalled();
  });
});
