import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService, ProfileRecord } from '../../services/api.service';
import { AuthService } from '../../services/auth.service';

@Component({ selector: 'app-profile', standalone: true, imports: [CommonModule, FormsModule, RouterLink], templateUrl: './profile.component.html', styleUrl: './profile.component.css' })
export class ProfileComponent implements OnInit {
  profile: ProfileRecord = this.emptyProfile();
  loading = true;
  saving = false;
  exists = false;
  loaded = false;
  error = '';
  success = '';
  readonly today = new Date().toLocaleDateString('en-CA');
  constructor(private api: ApiService, private auth: AuthService, private router: Router) {}
  ngOnInit(): void { this.load(); }
  load(): void {
    this.loading = true; this.loaded = false; this.error = ''; this.success = '';
    this.api.getProfile().subscribe({
      next: profile => { this.profile = profile; this.exists = true; this.loaded = true; this.loading = false; },
      error: error => { this.loading = false; if (error.status === 404) { this.exists = false; this.loaded = true; this.profile = this.emptyProfile(); } else this.handleError(error); }
    });
  }
  save(): void {
    this.error = ''; this.success = '';
    const profile: ProfileRecord = { ...this.profile, fullName: this.profile.fullName.trim(),
      pan: this.optional(this.profile.pan)?.toUpperCase() ?? null, dateOfBirth: this.optional(this.profile.dateOfBirth),
      taxpayerType: this.optional(this.profile.taxpayerType), residentialStatus: this.optional(this.profile.residentialStatus),
      occupation: this.optional(this.profile.occupation), incomeType: this.optional(this.profile.incomeType), phone: this.optional(this.profile.phone) };
    if (!profile.fullName) { this.error = 'Full name is required.'; return; }
    if (profile.dateOfBirth && profile.dateOfBirth >= this.today) { this.error = 'Date of birth must be in the past.'; return; }
    this.saving = true;
    this.api.saveProfile(profile).subscribe({ next: result => { this.profile = result; this.exists = true; this.saving = false; this.success = 'Profile saved successfully.'; }, error: error => { this.saving = false; this.handleError(error); } });
  }
  logout(): void { this.auth.logout(); this.router.navigate(['/login']); }
  private optional(value: string | null): string | null { return value?.trim() || null; }
  private emptyProfile(): ProfileRecord { return { fullName: '', pan: null, dateOfBirth: null, taxpayerType: null, residentialStatus: null, occupation: null, incomeType: null, phone: null }; }
  private handleError(error: any): void {
    if (error.status === 401 || error.status === 403) { this.auth.logout(); this.router.navigate(['/login']); return; }
    const fields = error?.error?.fields;
    this.error = fields ? Object.values(fields).join(' ') : error?.error?.message || 'Could not load or save your profile. Please try again.';
  }
}
