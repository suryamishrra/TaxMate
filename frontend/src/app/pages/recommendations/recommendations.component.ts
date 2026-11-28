import { CommonModule } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService, RecommendationAnalysis, RecommendationContextRequest, SavedTaxCalculationRecord } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';

@Component({selector:'app-recommendations',standalone:true,imports:[CommonModule,FormsModule,RouterLink],templateUrl:'./recommendations.component.html',styleUrl:'./recommendations.component.css'})
export class RecommendationsComponent implements OnInit {
 calculations: SavedTaxCalculationRecord[] = []; selectedId: number | null = null;
 eligible80C: number | null = null; additional80C: number | null = null;
 baselineConfirmed = false; noOtherSharedDeductions = false;
 loading = true; working = false; error = ''; analysis: RecommendationAnalysis | null = null;
 constructor(private api:ApiService,private auth:AuthService,private router:Router){}
 ngOnInit():void { this.load(); }
 get selected():SavedTaxCalculationRecord|undefined { return this.calculations.find(x=>x.id===this.selectedId); }
 load():void {this.loading=true;this.error='';this.api.getSavedTaxCalculations().subscribe({next:rows=>{this.calculations=rows;this.loading=false;},error:e=>{this.loading=false;this.handleError(e);}});}
 select():void {this.analysis=null;this.error='';this.baselineConfirmed=false;this.noOtherSharedDeductions=false;this.eligible80C=this.selected?.regime==='OLD' ? this.selected.inputDeductions : null;}
 generate():void {const c=this.context();if(!c)return;this.working=true;this.error='';this.api.generateRecommendations(c).subscribe({next:value=>{this.analysis=value;this.working=false;},error:e=>{this.working=false;this.analysis=null;this.handleError(e);}});}
 simulate():void {const c=this.context();if(!c)return;if(this.additional80C===null || !Number.isFinite(Number(this.additional80C)) || this.additional80C<0){this.error='Enter a non-negative hypothetical amount.';return;}this.working=true;this.error='';this.api.simulateRecommendation(c,this.additional80C).subscribe({next:value=>{this.analysis=value;this.working=false;},error:e=>{this.working=false;this.handleError(e);}});}
 private context():RecommendationContextRequest|null {if(!this.selectedId||!this.baselineConfirmed||!this.noOtherSharedDeductions||this.eligible80C===null||!Number.isFinite(Number(this.eligible80C))||this.eligible80C<0){this.error='Select a calculation, enter eligible 80C and confirm both conditions.';return null;}return {calculationId:this.selectedId,baselineConfirmed:true,eligible80C:this.eligible80C,noOtherSharedDeductions:true};}
 private handleError(e:any):void {if(e?.status===401||e?.status===403){this.auth.logout();this.router.navigate(['/login']);return;}this.error=e?.error?.message || 'Recommendations could not be loaded. Please try again.';}
}
