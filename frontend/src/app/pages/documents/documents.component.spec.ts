import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';

import { DocumentsComponent } from './documents.component';

describe('DocumentsComponent', () => {
  let component: DocumentsComponent;
  let fixture: ComponentFixture<DocumentsComponent>;
  let httpTesting: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DocumentsComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])]
    })
    .compileComponents();

    fixture = TestBed.createComponent(DocumentsComponent);
    httpTesting = TestBed.inject(HttpTestingController);
    component = fixture.componentInstance;
    fixture.detectChanges();
    httpTesting.expectOne('http://localhost:8080/api/documents').flush([]);
  });

  it('requires confirmation before deleting and removes the document after success', () => {
    const doc = { id: 42, originalName: 'synthetic.png', type: 'Salary Slip', contentType: 'image/png', size: 8, uploadedAt: '', extractionStatus: 'APPROVED' };
    component.documents = [doc];
    const confirmation = spyOn(window, 'confirm').and.returnValue(false);
    component.delete(doc);
    httpTesting.expectNone('http://localhost:8080/api/documents/42');
    confirmation.and.returnValue(true);
    component.delete(doc);
    const request = httpTesting.expectOne('http://localhost:8080/api/documents/42');
    expect(request.request.method).toBe('DELETE');
    request.flush(null, { status: 204, statusText: 'No Content' });
    expect(component.documents).toEqual([]);
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
