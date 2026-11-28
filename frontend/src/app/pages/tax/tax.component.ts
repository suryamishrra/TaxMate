import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService, DocumentRecord, TaxCalculationResponse, TaxComparisonResponse, TaxRegime } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';

@Component({
  selector: 'app-tax',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './tax.component.html',
  styleUrl: './tax.component.css'
})
export class TaxComponent implements OnInit {
  prepaidEnabled = false;
  prepaidConfirmed = false;
  tds: number | null = 0; advanceTax: number | null = 0; selfAssessmentTax: number | null = 0;
  scope = { residentUnder60: false, ordinaryIncomeOnly: false, noUnsupportedIncome: false, deductionEligibilityConfirmed: false };
  mode: 'manual' | 'approved' = 'manual';
  regime: TaxRegime = 'NEW';
  salaryIncome: number | null = null;
  otherIncome: number | null = null;
  deductions: number | null = null;
  selectedDocumentId: number | null = null;
  annualGrossSalaryConfirmed = false;
  documents: DocumentRecord[] = [];
  documentsLoading = false;
  calculating = false;
  error = '';
  result: TaxCalculationResponse | null = null;
  comparison: TaxComparisonResponse | null = null;

  constructor(private api: ApiService, private auth: AuthService, private router: Router) {}

  ngOnInit(): void { this.loadApprovedDocuments(); }

  get approvedDocuments(): DocumentRecord[] {
    return this.documents.filter(doc => doc.extractionStatus === 'APPROVED' && !!doc.approvedSalary);
  }

  get selectedDocument(): DocumentRecord | undefined {
    return this.approvedDocuments.find(doc => doc.id === this.selectedDocumentId);
  }

  get documentProblem(): string {
    const salary = this.selectedDocument?.approvedSalary;
    if (!salary) return '';
    if (salary.grossSalary == null) return 'This approved salary slip has no confirmed gross salary. Update it in Documents before calculating.';
    if (!salary.financialYear) return 'This approved salary slip has no confirmed financial year. Update it in Documents before calculating.';
    if (!this.isSupportedYear(salary.financialYear)) return `This slip is for FY ${salary.financialYear}; calculations are available only for FY 2025–26.`;
    return '';
  }

  loadApprovedDocuments(): void {
    this.documentsLoading = true;
    this.api.listDocuments().subscribe({
      next: docs => { this.documents = docs; this.documentsLoading = false; },
      error: err => { this.documentsLoading = false; this.handleError(err, 'Could not load your documents.'); }
    });
  }

  setMode(mode: 'manual' | 'approved'): void {
    this.mode = mode;
    this.error = '';
    this.result = null;
  }

  calculate(): void {
    this.error = '';
    this.result = null;
    this.comparison = null;
    if (!this.scopeConfirmed()) { this.error = 'Confirm each taxpayer and income condition before calculating.'; return; }
    if (!this.prepaidValid()) return;
    if (this.mode === 'manual') {
      if (!this.validAmount(this.salaryIncome) || !this.validAmount(this.otherIncome)) {
        this.error = 'Enter salary income and other income as zero or a positive amount.';
        return;
      }
      if (this.regime === 'OLD' && !this.validAmount(this.deductions ?? 0)) {
        this.error = 'Enter an eligible 80C deduction as zero or a positive amount.';
        return;
      }
      const salaryIncome = this.salaryIncome;
      this.submit(this.api.calculateTax({
        ...this.prepaidInput(), scope: { ...this.scope }, financialYear: 'FY_2025_26', regime: this.regime,
        grossIncome: salaryIncome + this.otherIncome!, salaryIncome,
        deductions: this.regime === 'OLD' ? (this.deductions ?? 0) : 0
      }));
      return;
    }

    const document = this.selectedDocument;
    if (!document) { this.error = 'Select one of your approved salary-slip documents.'; return; }
    if (this.documentProblem) { this.error = this.documentProblem; return; }
    if (!this.annualGrossSalaryConfirmed) { this.error = 'Confirm that the approved gross salary represents a full year.'; return; }
    if (this.regime === 'OLD' && !this.validAmount(this.deductions ?? 0)) {
      this.error = 'Enter an eligible 80C deduction as zero or a positive amount.';
      return;
    }
    this.submit(this.api.calculateApprovedSalaryTax(document.id, {
      ...this.prepaidInput(), scope: { ...this.scope }, financialYear: 'FY_2025_26', regime: this.regime,
      deductions: this.regime === 'OLD' ? (this.deductions ?? 0) : 0,
      annualGrossSalaryConfirmed: true
    }));
  }

  compare(): void {
    this.error = ''; this.comparison = null; this.result = null;
    if (!this.scopeConfirmed()) { this.error = 'Confirm each taxpayer and income condition before comparing.'; return; }
    if (!this.prepaidValid()) return;
    if (!this.validAmount(this.otherIncome) || !this.validAmount(this.deductions ?? 0)) {
      this.error = 'Enter non-negative annual other income and eligible deduction amounts.'; return;
    }
    let request: ReturnType<ApiService['compareTax']>;
    if (this.mode === 'approved') {
      const document = this.selectedDocument;
      if (!document) { this.error = 'Select an approved salary-slip document.'; return; }
      if (this.documentProblem) { this.error = this.documentProblem; return; }
      if (!this.annualGrossSalaryConfirmed) { this.error = 'Confirm that the approved gross salary represents a full year.'; return; }
      request = this.api.compareApprovedSalaryTax(document.id, { ...this.prepaidInput(), scope: { ...this.scope }, financialYear: 'FY_2025_26', otherIncome: this.otherIncome, deductions: this.deductions ?? 0, annualGrossSalaryConfirmed: true });
    } else {
      if (!this.validAmount(this.salaryIncome)) { this.error = 'Enter non-negative annual salary income.'; return; }
      request = this.api.compareTax({ ...this.prepaidInput(), scope: { ...this.scope }, financialYear: 'FY_2025_26', grossIncome: this.salaryIncome + this.otherIncome,
        salaryIncome: this.salaryIncome, deductions: this.deductions ?? 0 });
    }
    this.calculating = true;
    request.subscribe({ next: result => { this.comparison = result; this.calculating = false; },
      error: err => { this.calculating = false; this.handleError(err, 'Comparison failed. Please try again.'); } });
  }

  private submit(request: ReturnType<ApiService['calculateTax']>): void {
    this.calculating = true;
    request.subscribe({
      next: response => { this.result = response; this.calculating = false; },
      error: err => { this.calculating = false; this.handleError(err, 'Tax calculation failed. Please review your inputs and try again.'); }
    });
  }

  private prepaidValid(): boolean {
    if (!this.prepaidEnabled) return true;
    if (!this.prepaidConfirmed || !this.validAmount(this.tds) || !this.validAmount(this.advanceTax) || !this.validAmount(this.selfAssessmentTax)) {
      this.error = 'Enter non-negative prepaid amounts and confirm they are complete and not duplicated.'; return false;
    }
    return true;
  }
  private prepaidInput(): { prepaidTax?: { tds: number; advanceTax: number; selfAssessmentTax: number; confirmed: true } } {
    return this.prepaidEnabled ? { prepaidTax: { tds: this.tds!, advanceTax: this.advanceTax!, selfAssessmentTax: this.selfAssessmentTax!, confirmed: true } } : {};
  }

  private scopeConfirmed(): boolean { return Object.values(this.scope).every(value => value === true); }

  private validAmount(value: number | null): value is number {
    return value !== null && value !== undefined && Number.isFinite(Number(value)) && Number(value) >= 0;
  }

  private isSupportedYear(value: string): boolean {
    return value.replace('/', '-').replace(/\s/g, '') === '2025-2026';
  }

  private handleError(error: any, fallback: string): void {
    if (error?.status === 401) {
      this.auth.logout();
      this.router.navigate(['/login']);
      return;
    }
    this.error = error?.error?.message || (error?.status === 0 ? 'Tax API is unavailable. Check your connection and try again.' : fallback);
  }
}
