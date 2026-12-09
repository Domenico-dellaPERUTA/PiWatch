import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../services/auth';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './login.html',
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly credentials = { username: '', password: '' };
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);

  submit(): void {
    if (this.loading() || !this.credentials.username || !this.credentials.password) {
      return;
    }

    this.loading.set(true);
    this.error.set(null);

    this.auth
      .login(this.credentials.username, this.credentials.password)
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          void this.router.navigate(['/']);
        },
        error: (error: unknown) => {
          const status = error instanceof HttpErrorResponse ? error.status : 0;
          this.error.set(
            status === 401
              ? 'Credenziali non valide.'
              : 'Backend non raggiungibile. Controlla che sia avviato.',
          );
        },
      });
  }
}
