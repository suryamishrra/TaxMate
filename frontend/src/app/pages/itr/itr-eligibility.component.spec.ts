import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterTestingModule } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import { ApiService } from '../../services/api.service';
import { ItrEligibilityComponent } from './itr-eligibility.component';

describe('ItrEligibilityComponent', () => {
 let fixture: ComponentFixture<ItrEligibilityComponent>;
 let component: ItrEligibilityComponent;
 let api: jasmine.SpyObj<ApiService>;
 beforeEach(async () => {
  api=jasmine.createSpyObj<ApiService>('ApiService',['assessItrEligibility','listItrDrafts','getSavedTaxCalculations','listDocuments','getProfile','getItrDraft','createItrDraft','updateItrDraft','downloadItrDraft','downloadItrDraftText']);
  api.listItrDrafts.and.returnValue(of([]));api.getSavedTaxCalculations.and.returnValue(of([]));api.listDocuments.and.returnValue(of([]));api.getProfile.and.returnValue(throwError(()=>({status:404})));
  await TestBed.configureTestingModule({imports:[ItrEligibilityComponent,RouterTestingModule],providers:[{provide:ApiService,useValue:api}]}).compileComponents();
  fixture=TestBed.createComponent(ItrEligibilityComponent);component=fixture.componentInstance;
 });
 it('sends unanswered questions as null and displays the server result',()=>{
  api.assessItrEligibility.and.returnValue(of({outcome:'ADDITIONAL_INFORMATION_REQUIRED',statutoryScreen:'NOT_ESTABLISHED',reasons:['Residential status is required.'],disclaimer:'Preliminary only.'}));
  fixture.detectChanges();component.submit();fixture.detectChanges();
  expect(api.assessItrEligibility).toHaveBeenCalled();expect(api.assessItrEligibility.calls.mostRecent().args[0]['capitalGains']).toBeNull();
  expect((fixture.nativeElement as HTMLElement).textContent).toContain('Residential status is required.');
 });
 it('clears prior declarations for a new draft or different calculation',()=>{
  component.totalIncome=100;component.answers['individual']=true;component.form.annualSalary=100;component.form.annualSalaryConfirmed=true;component.form.tds=0;component.form.prepaidConfirmed=true;
  component.changeCalculation();expect(component.form.annualSalary).toBeNull();expect(component.form.annualSalaryConfirmed).toBeFalse();expect(component.form.tds).toBeNull();expect(component.form.prepaidConfirmed).toBeFalse();
  component.newDraft();expect(component.totalIncome).toBeNull();expect(component.answers['individual']).toBeUndefined();
 });
 it('rejects negative values and reports API errors',()=>{
  component.totalIncome=-1;component.submit();expect(api.assessItrEligibility).not.toHaveBeenCalled();
  component.totalIncome=0;api.assessItrEligibility.and.returnValue(throwError(()=>({status:503})));component.submit();expect(component.error).toContain('unavailable');
 });
 it('invalidates displayed readiness when unsaved values or eligibility answers change',()=>{
  const d={id:4,version:1,input:{...component.blank(),calculationId:1,questionnaire:{residency:'RESIDENT_ORDINARY',totalIncome:100,houseProperties:0,agriculturalIncome:0,individual:true}}} as any;
  api.getItrDraft.and.returnValue(of(d));component.openDraft(4);expect(component.hasUnsavedChanges).toBeFalse();
  component.form.annualSalary=100;expect(component.hasUnsavedChanges).toBeTrue();component.openDraft(4);expect(component.hasUnsavedChanges).toBeFalse();
  component.answers['individual']=false;expect(component.hasUnsavedChanges).toBeTrue();
 });

});
