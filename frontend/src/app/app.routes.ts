import { Routes } from '@angular/router';
import { LoginComponent } from './pages/login/login.component';
import { DashboardComponent } from './pages/dashboard/dashboard.component';
import { DocumentsComponent } from './pages/documents/documents.component';
import { SignupComponent } from './pages/signup/signup.component';
import { ProfileComponent } from './pages/profile/profile.component';
import { RecommendationsComponent } from './pages/recommendations/recommendations.component';
import { AssistantComponent } from './pages/assistant/assistant.component';
import { ItrEligibilityComponent } from './pages/itr/itr-eligibility.component';
import { TaxComponent } from './pages/tax/tax.component';
export const routes: Routes = [
  {
    path: '',
    redirectTo: 'login',
    pathMatch: 'full'
  },
  {
    path: 'login',
    component: LoginComponent
  },
  {
    path: 'signup',
    component: SignupComponent
  },
  {
    path: 'dashboard',
    component: DashboardComponent
  },
  { path: 'itr', component: ItrEligibilityComponent },
  { path: 'assistant', component: AssistantComponent },
  { path: 'recommendations', component: RecommendationsComponent },
  { path: 'profile', component: ProfileComponent },
  {
    path: 'documents',
    component: DocumentsComponent
  },
  {
    path: 'tax',
    component: TaxComponent
  },
  {
    path: '**',
    redirectTo: 'login'
  }
];
