import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { switchMap } from 'rxjs/operators';
import { ApiService, DashboardSummary, DashboardAnalytics, DashboardActivity, RecommendationAnalysis, DocumentRecord, ProfileRecord, SavedTaxCalculationRecord } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';
import { FinancialChartComponent } from '../../components/financial-chart/financial-chart.component';

interface WorkflowStep { title: string; state: 'Complete' | 'In progress' | 'Pending'; }

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FinancialChartComponent],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.css'
})
export class DashboardComponent implements OnInit {
  loading = true;
  error = '';
  summary: DashboardSummary | null = null;
  analytics: DashboardAnalytics | null = null;
  financialYear = "";
  page = 0;
  documentPage = 0;
  hasMoreDocuments = false;
  activityPage = 0;
  hasMoreActivity = false;
  activityCursors: string[] = [""];
  nextActivityCursor = "";
  activities: DashboardActivity[] = [];
  chartCalculationId: number | null = null;
  profile: ProfileRecord | null = null;
  documents: DocumentRecord[] = [];
  savedCalculations: SavedTaxCalculationRecord[] = [];
  selectedCalculation: SavedTaxCalculationRecord | null = null;
  selectedCalculationId: number | null = null;
  insightAmount: number | null = null;
  insightBaselineConfirmed = false;
  insightNoOtherShared = false;
  insightLoading = false;
  insightError = "";
  insight: RecommendationAnalysis | null = null;
  detailsLoading = false;
  detailsError = '';

  constructor(private api: ApiService, private auth: AuthService, private router: Router) {}

  ngOnInit(): void { this.load(); }

  get pendingReviewCount(): number {
    return this.summary?.pendingReviewCount ?? this.documents.filter(doc => doc.extractionStatus === 'REVIEW_REQUIRED').length;
  }

  get workflowSteps(): WorkflowStep[] {
    const hasReviewedDocument = this.summary?.hasReviewedDocument ?? this.documents.some(doc => doc.extractionStatus === 'APPROVED' || doc.extractionStatus === 'REJECTED');
    const hasWorkInProgress = this.summary?.hasWorkInProgress ?? this.documents.some(doc => doc.extractionStatus === 'REVIEW_REQUIRED' || doc.extractionStatus === 'PROCESSING');
    return [
      { title: 'Profile', state: this.summary?.profileComplete ? 'Complete' : 'Pending' },
      { title: 'Documents', state: this.summary?.documentCount ? 'Complete' : 'Pending' },
      { title: 'OCR Review', state: hasReviewedDocument ? 'Complete' : hasWorkInProgress ? 'In progress' : 'Pending' },
      { title: 'Tax Estimate', state: this.savedCalculations.length ? 'Complete' : 'Pending' },
      { title: 'Recommendations', state: 'Pending' }
    ];
  }

  get compatibleHistory(): SavedTaxCalculationRecord[] {
    const latest = this.chartCalculation;
    if (!latest?.inputSnapshot || !latest.ruleVersion) return [];
    return this.savedCalculations.filter(item => item.regime === latest.regime && item.ruleVersion === latest.ruleVersion && item.financialYear === latest.financialYear && item.source === latest.source && item.sourceDocumentId === latest.sourceDocumentId && item.inputSnapshot === latest.inputSnapshot).slice(0, 5);
  }

  get chartCalculation(): SavedTaxCalculationRecord | null { return this.savedCalculations.find(item => item.id === this.chartCalculationId) || this.savedCalculations[0] || null; }

  get historyValues(): {label: string; value: number}[] {
    return this.compatibleHistory.map(item => ({label: `Estimate #${item.id} · ${item.createdAt}`, value: item.calculation.estimatedTax}));
  }

  get completedSteps(): number { return this.workflowSteps.filter(step => step.state === 'Complete').length; }
  get userName(): string { return this.profile?.fullName?.trim() || 'there'; }
  get userInitial(): string { return this.profile?.fullName?.trim().charAt(0).toUpperCase() || '•'; }

  load(): void {
    this.loading = true;
    this.error = '';
    this.api.getDashboardSummary().pipe(
      switchMap(summary => this.api.getDashboardAnalytics(this.financialYear || undefined, this.page).pipe(
        switchMap(analytics => forkJoin({
          summary: of(summary), analytics: of(analytics),
          documents: this.api.getDashboardDocuments(this.documentPage),
          profile: summary.profileComplete ? this.api.getProfile() : of(null),
          activity: this.api.getDashboardActivity(analytics.selectedFinancialYear || undefined, this.activityPage, this.activityCursors[this.activityPage] || "")
        }))
      ))
    ).subscribe({
      next: data => {
        this.summary = data.summary;
        this.documents = data.documents.items;
        this.hasMoreDocuments = data.documents.hasNext;
        this.activities = data.activity.items;
        this.hasMoreActivity = data.activity.hasNext;
        this.nextActivityCursor = data.activity.nextCursor;
        this.profile = data.profile;
        this.analytics = data.analytics;
        this.financialYear = data.analytics.selectedFinancialYear || "";
        this.savedCalculations = data.analytics.calculations;
        this.chartCalculationId = this.savedCalculations[0]?.id ?? null;
        this.loading = false;
      },
      error: err => this.handleError(err)
    });
  }

  changeYear(event: Event): void { this.insight = null; this.insightError = ""; this.insightAmount = null; this.insightBaselineConfirmed = false; this.insightNoOtherShared = false; this.page = 0; this.activityPage = 0; this.activityCursors = [""]; this.financialYear = (event.target as HTMLSelectElement).value; this.load(); }

  changeActivityPage(delta: number): void { if (delta > 0) this.activityCursors[this.activityPage + 1] = this.nextActivityCursor; this.activityPage = Math.max(0, this.activityPage + delta); this.load(); }

  changeDocumentPage(delta: number): void { this.documentPage = Math.max(0, this.documentPage + delta); this.load(); }

  changePage(delta: number): void { this.page = Math.max(0, this.page + delta); this.load(); }

  bar(value: number, maximum: number): number { return maximum > 0 ? Math.max(0, Math.min(100, value / maximum * 100)) : 0; }

  generateInsights(): void {
    const saved = this.savedCalculations.find(item => item.regime === 'OLD');
    if (!saved || this.insightAmount === null || !Number.isFinite(Number(this.insightAmount)) || this.insightAmount < 0 || !this.insightBaselineConfirmed || !this.insightNoOtherShared) {
      this.insightError = 'Select an old-regime estimate, enter its eligible 80C amount and confirm both conditions.'; return;
    }
    this.insightError = ''; this.insight = null; this.insightLoading = true;
    this.api.generateRecommendations({ calculationId: saved.id, baselineConfirmed: true, eligible80C: Number(this.insightAmount), noOtherSharedDeductions: true }).subscribe({
      next: value => { this.insight = value; this.insightLoading = false; },
      error: error => { this.insightLoading = false; this.insightError = error?.error?.message || 'Could not load tax-saving scenarios. Please try again.'; }
    });
  }

  logout(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }

  viewCalculation(id: number): void {
    if (this.selectedCalculationId === id) {
      this.selectedCalculation = null;
      this.selectedCalculationId = null;
      this.detailsError = '';
      return;
    }
    this.selectedCalculationId = id;
    this.selectedCalculation = null;
    this.detailsLoading = true;
    this.detailsError = '';
    this.api.getSavedTaxCalculation(id).subscribe({
      next: calculation => {
        this.selectedCalculation = calculation;
        this.detailsLoading = false;
      },
      error: error => {
        this.detailsLoading = false;
        if (error?.status === 401) {
          this.handleError(error);
          return;
        }
        this.selectedCalculationId = null;
        this.detailsError = error?.error?.message || 'Could not load this calculation. Please try again.';
      }
    });
  }

  originalInputs(saved: SavedTaxCalculationRecord): unknown {
    if (!saved.inputSnapshot) return null;
    try { return JSON.parse(saved.inputSnapshot); } catch { return null; }
  }

  private handleError(error: any): void {
    this.loading = false;
    if (error?.status === 401) {
      this.auth.logout();
      this.router.navigate(['/login']);
      return;
    }
    this.error = error?.error?.message || (error?.status === 0
      ? 'TaxMate could not reach the server. Check your connection and try again.'
      : 'Your dashboard could not be loaded. Please try again.');
  }
}
