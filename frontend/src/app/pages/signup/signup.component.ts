import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpClient } from '@angular/common/http';

@Component({
  selector: 'app-signup',
  standalone: true,
  imports: [FormsModule, RouterLink],
  templateUrl: './signup.component.html',
  styleUrl: './signup.component.css'
})
export class SignupComponent {

  fullName = '';
  email = '';
  password = '';
  loading = false;

  constructor(
    private http: HttpClient,
    private router: Router
  ) {}

  signup(): void {
    if (!this.fullName || !this.email || !this.password) {
      alert('Please fill all fields.');
      return;
    }

    this.loading = true;

    this.http.post('http://localhost:8080/api/auth/register', {
      fullName: this.fullName,
      email: this.email,
      password: this.password
    }).subscribe({
      next: () => {
        this.loading = false;
        alert('Account created successfully!');
        this.router.navigate(['/login']);
      },
      error: (error) => {
        this.loading = false;
        console.error(error);
        alert(error?.error?.message || 'Registration failed.');
      }
    });
  }
}