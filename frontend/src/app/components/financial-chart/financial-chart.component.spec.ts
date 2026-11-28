import { ComponentFixture, TestBed } from '@angular/core/testing';
import { FinancialChartComponent } from './financial-chart.component';

describe('FinancialChartComponent', () => {
 let fixture: ComponentFixture<FinancialChartComponent>;
 beforeEach(() => { TestBed.configureTestingModule({ imports: [FinancialChartComponent] }); fixture = TestBed.createComponent(FinancialChartComponent); fixture.componentInstance.title='Tax estimates'; fixture.componentInstance.values=[{label:'Old',value:100},{label:'New',value:0}]; fixture.detectChanges(); });
 it('provides keyboard-focusable bars, a toggleable value and a data table', () => {
  const root = fixture.nativeElement as HTMLElement; const buttons=root.querySelectorAll<HTMLButtonElement>('button');
  expect(buttons.length).toBe(2); expect(buttons[0].getAttribute('aria-label')).toContain('Old'); buttons[0].click(); fixture.detectChanges(); expect(root.querySelector('[role=status]')?.textContent).toContain('100');
  expect(root.querySelector('table caption')?.textContent).toContain('Tax estimates'); expect(root.querySelectorAll('tbody tr').length).toBe(2);
 });
});
