import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService, ItrEligibilityResult, ItrDraftInput, ItrDraftView, ItrDraftSummary, ProfileRecord, DocumentRecord, SavedTaxCalculationRecord } from '../../services/api.service';
import { catchError, forkJoin, of, throwError } from 'rxjs';

@Component({selector:'app-itr-eligibility',standalone:true,imports:[CommonModule,FormsModule,RouterLink],templateUrl:'./itr-eligibility.component.html',styleUrl:'./itr-eligibility.component.css'})
export class ItrEligibilityComponent implements OnInit {
 residency: string | null = null;
 totalIncome: number | null = null;
 houseProperties: number | null = null;
 agriculturalIncome: number | null = null;
 answers: Record<string, boolean | null> = {};
 result: ItrEligibilityResult | null = null;
 loading = false;
 error = '';
 workspaceLoading = true;
 saving = false;
 workspaceError = '';
 message = '';
 drafts: ItrDraftSummary[] = [];
 calculations: SavedTaxCalculationRecord[] = [];
 documents: DocumentRecord[] = [];
 profile: ProfileRecord | null = null;
 draft: ItrDraftView | null = null;
 form: ItrDraftInput = this.blank();
 savedState = '';
 get hasUnsavedChanges(): boolean {return !!this.draft && this.snapshot() !== this.savedState;}
 private snapshot(): string {return JSON.stringify({...this.form,questionnaire:this.questionnaire()});}
 readonly kinds = ['FORM_16','SALARY_RECORD','FORM_26AS','AIS_TIS','DEDUCTION_PROOF','TAX_PAYMENT_RECORDS'];
 readonly questions = [
  {key:'individual',label:'Is the taxpayer an individual (not a company, firm or other entity)?'},
  {key:'under60',label:'Were you under 60? TaxMate’s current calculator has this age restriction.'},
  {key:'salaryOrPension',label:'Did you receive salary or a retirement pension taxable under Salaries? Family pension is outside this screen.'},
  {key:'capitalGains',label:'Did you have any capital gains?'},
  {key:'businessOrProfession',label:'Did you have business or professional income?'},
  {key:'specialRateOtherIncome',label:'Did you have other special-rate income, such as lottery winnings?'},
  {key:'companyDirector',label:'Were you a company director?'},
  {key:'unlistedShares',label:'Did you hold unlisted equity shares?'},
  {key:'foreignAsset',label:'Did you hold any foreign asset or financial interest?'},
  {key:'foreignIncome',label:'Did you have foreign-source income?'},
  {key:'foreignSigningAuthority',label:'Did you have signing authority over a foreign account?'},
  {key:'tds194N',label:'Was tax deducted under section 194N?'},
  {key:'deferredEsop',label:'Was tax on an eligible start-up ESOP deferred?'},
  {key:'carryForwardLoss',label:'Do you have a brought-forward loss or a loss to carry forward?'},
  {key:'section5aApportionment',label:'Does section 5A income apportionment apply?'},
  {key:'otherEligibilityConditionsReviewed',label:'Have you reviewed all other applicable official rule 12 eligibility conditions and confirmed none excludes you?'}
 ];
 constructor(private api: ApiService) {}
 blank(): ItrDraftInput {return {calculationId:null,questionnaire:{},profileConfirmed:false,annualSalaryConfirmed:false,annualSalary:null,deductions:null,prepaidConfirmed:false,tds:null,advanceTax:null,selfAssessmentTax:null,officialFieldsReviewed:false,documents:['FORM_16','SALARY_RECORD','FORM_26AS','AIS_TIS','DEDUCTION_PROOF','TAX_PAYMENT_RECORDS'].map(kind=>({kind,availability:'UNKNOWN',documentId:null}))};}
 ngOnInit(): void { this.loadWorkspace(); }
 loadWorkspace(): void {
  this.workspaceLoading=true; this.workspaceError='';
  forkJoin({drafts:this.api.listItrDrafts(),calculations:this.api.getSavedTaxCalculations(),documents:this.api.listDocuments(),profile:this.api.getProfile().pipe(catchError(e=>e?.status===404?of(null):throwError(()=>e)))})
   .subscribe({next:x=>{this.drafts=x.drafts;this.calculations=x.calculations;this.documents=x.documents;this.profile=x.profile;this.workspaceLoading=false;},error:()=>{this.workspaceLoading=false;this.workspaceError='Preparation data could not be loaded. Please check your session and try again.';}});
 }
 get selectedCalculation(): SavedTaxCalculationRecord | undefined {return this.calculations.find(c=>c.id===this.form.calculationId);}
 questionnaire(): Record<string,unknown> { const body:Record<string,unknown>={residency:this.residency,totalIncome:this.totalIncome,houseProperties:this.houseProperties,agriculturalIncome:this.agriculturalIncome};for(const q of this.questions)body[q.key]=this.answers[q.key] ?? null;return body; }
 openDraft(id:number): void {this.workspaceError='';this.api.getItrDraft(id).subscribe({next:d=>{this.draft=d;this.form={...d.input,documents:this.kinds.map(kind=>({... (d.input.documents?.find(item=>item.kind===kind) || {kind,availability:'UNKNOWN',documentId:null})}))};const q=d.input.questionnaire || {};this.residency=(q['residency'] as string|null) ?? null;this.totalIncome=(q['totalIncome'] as number|null) ?? null;this.houseProperties=(q['houseProperties'] as number|null) ?? null;this.agriculturalIncome=(q['agriculturalIncome'] as number|null) ?? null;for(const item of this.questions)this.answers[item.key]=(q[item.key] as boolean|null) ?? null;this.savedState=this.snapshot();this.message='Saved draft loaded.';},error:()=>this.workspaceError='Draft could not be loaded.'});}
 newDraft(): void {this.draft=null;this.savedState='';this.form=this.blank();this.residency=null;this.totalIncome=null;this.houseProperties=null;this.agriculturalIncome=null;this.answers={};this.result=null;this.message='New unsaved preparation draft.';}
 changeCalculation(): void {this.form.annualSalaryConfirmed=false;this.form.annualSalary=null;this.form.deductions=null;this.form.prepaidConfirmed=false;this.form.tds=null;this.form.advanceTax=null;this.form.selfAssessmentTax=null;this.form.officialFieldsReviewed=false;}
 saveDraft(): void {if(this.saving)return;this.workspaceError='';this.message='';if(!this.form.calculationId){this.workspaceError='Choose a saved calculation.';return;}this.form.questionnaire=this.questionnaire();for(const item of this.form.documents)if(item.availability!=='UPLOADED')item.documentId=null;
  this.saving=true;const call=this.draft?this.api.updateItrDraft(this.draft.id,this.draft.version,this.form):this.api.createItrDraft(this.form);
  call.subscribe({next:d=>{this.saving=false;this.draft=d;this.form=structuredClone(d.input);this.savedState=this.snapshot();this.message='Preparation draft saved. It is not a filed return.';this.loadWorkspace();},error:e=>{this.saving=false;this.workspaceError=e?.status===409?'This draft changed elsewhere. Reload it before saving.':e?.status===404?'The selected calculation or upload is unavailable.':'The draft could not be saved; check your inputs and try again.';}});
 }
 downloadReadable(): void {if(!this.draft)return;this.api.downloadItrDraftText(this.draft.id).subscribe({next:blob=>{const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download='taxmate-preparation-summary.txt';a.click();URL.revokeObjectURL(url);},error:()=>this.workspaceError='The summary could not be downloaded.'});}
 downloadDraft(): void {if(!this.draft)return;this.api.downloadItrDraft(this.draft.id).subscribe({next:blob=>{const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download='taxmate-preparation-summary.json';a.click();URL.revokeObjectURL(url);},error:()=>this.workspaceError='The summary could not be downloaded.'});}

 submit(): void {
  this.error=''; this.result=null;
  if((this.totalIncome !== null && (!Number.isFinite(this.totalIncome) || this.totalIncome<0)) || (this.agriculturalIncome !== null && (!Number.isFinite(this.agriculturalIncome) || this.agriculturalIncome<0)) || (this.houseProperties !== null && (!Number.isInteger(this.houseProperties) || this.houseProperties<0))) { this.error='Enter non-negative amounts and a whole number of house properties.'; return; }
  const body=this.questionnaire();
  this.loading=true;
  this.api.assessItrEligibility(body).subscribe({next:r=>{this.result=r;this.loading=false;},error:e=>{this.error=e?.status===401?'Your session has expired. Please sign in again.':'Eligibility screening is unavailable. Please try again.';this.loading=false;}});
 }
}
