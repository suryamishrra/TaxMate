import { CommonModule } from '@angular/common';
import { Component, Input } from '@angular/core';

export interface ChartValue { label: string; value: number; }

/** Bars are individually focusable; the same values are available in a semantic table. */
@Component({
  selector: 'app-financial-chart', standalone: true, imports: [CommonModule],
  template: `
    <section class="visualization" [attr.aria-label]="title">
      <div class="bars">
        @for (item of values; track $index; let i = $index) {
          <div class="row">
            <span>{{item.label}}</span>
            <button type="button" class="bar" [attr.aria-label]="item.label + ': ' + (item.value | currency:'INR')" [attr.aria-pressed]="selected === i" (click)="selected = selected === i ? null : i" (focus)="focused = i" (blur)="focused = null" (mouseenter)="focused = i" (mouseleave)="focused = null">
              <span class="fill" [style.width.%]="width(item.value)"></span>
            </button>
            @if (selected === i || focused === i) { <span role="status" class="tooltip">{{item.label}}: {{item.value | currency:'INR'}}</span> }
          </div>
        }
      </div>
      <details><summary>View {{title}} data table</summary>
        <table><caption>{{title}}</caption><thead><tr><th scope="col">Item</th><th scope="col">Amount</th></tr></thead><tbody>@for (item of values; track $index) { <tr><th scope="row">{{item.label}}</th><td>{{item.value | currency:'INR'}}</td></tr> }</tbody></table>
      </details>
    </section>`,
  styles: [`:host{display:block;min-width:0}.bars{display:grid;gap:.7rem}.row{display:grid;grid-template-columns:minmax(8rem,14rem) minmax(0,1fr);gap:.5rem;align-items:center}.bar{display:block;width:100%;height:1.6rem;background:#e5edf8;border:1px solid #6882a8;border-radius:.3rem;padding:2px;cursor:pointer}.fill{display:block;background:#174bb3;height:100%;min-width:2px;border-radius:.15rem}.bar:focus-visible,summary:focus-visible{outline:3px solid #1a4fcb;outline-offset:3px}.tooltip{grid-column:1/-1;color:#162b50;background:#edf3ff;padding:.4rem;border-radius:.3rem}table{border-collapse:collapse;margin:.5rem 0;max-width:100%}th,td{text-align:left;padding:.4rem;border:1px solid #b6c4d7}summary{cursor:pointer;margin-top:.6rem}@media(max-width:600px){.row{grid-template-columns:1fr}}`]
})
export class FinancialChartComponent {
  @Input({required: true}) title = '';
  @Input({required: true}) values: ChartValue[] = [];
  selected: number | null = null;
  focused: number | null = null;
  width(value: number): number { const max = Math.max(0, ...this.values.map(item => item.value)); return max ? Math.max(0, Math.min(100, value / max * 100)) : 0; }
}
