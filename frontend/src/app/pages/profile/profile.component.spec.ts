import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { ApiService, ProfileRecord } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';
import { ProfileComponent } from './profile.component';

describe('ProfileComponent', () => {
  let fixture: ComponentFixture<ProfileComponent>;
  let component: ProfileComponent;
  let api: jasmine.SpyObj<ApiService>;
  const profile: ProfileRecord = { fullName: 'Test User', pan: null, dateOfBirth: null, taxpayerType: null, residentialStatus: null, occupation: null, incomeType: null, phone: null };
  beforeEach(async () => {
    api = jasmine.createSpyObj('ApiService', ['getProfile', 'saveProfile']);
    api.getProfile.and.returnValue(of(profile));
    api.saveProfile.and.returnValue(of(profile));
    await TestBed.configureTestingModule({ imports: [ProfileComponent], providers: [provideRouter([]), { provide: ApiService, useValue: api }, { provide: AuthService, useValue: jasmine.createSpyObj('AuthService', ['logout']) }] }).compileComponents();
    fixture = TestBed.createComponent(ProfileComponent); component = fixture.componentInstance;
  });
  it('loads the authenticated profile and saves edits', () => {
    fixture.detectChanges();
    component.profile = { ...profile, fullName: ' Updated User ', pan: 'abcde1234f' };
    component.save();
    expect(api.saveProfile).toHaveBeenCalledWith({ ...profile, fullName: 'Updated User', pan: 'ABCDE1234F' });
    expect(component.success).toContain('saved');
  });
  it('offers a blank form for a missing profile', () => {
    api.getProfile.and.returnValue(throwError(() => ({ status: 404 })));
    fixture.detectChanges();
    expect(component.loaded).toBeTrue(); expect(component.exists).toBeFalse(); expect(component.profile.fullName).toBe('');
  });
  it('does not show a blank editable form when loading fails', () => {
    api.getProfile.and.returnValue(throwError(() => ({ status: 500 })));
    fixture.detectChanges();
    expect(component.loaded).toBeFalse(); expect(component.error).toBeTruthy();
  });
});
