import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-verificar-2fa',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './verificar-2fa.component.html',
  styleUrl: './verificar-2fa.component.css',
})
export class Verificar2faComponent {
  private fb = inject(FormBuilder);
  private usuarioService = inject(UsuarioService);
  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
  });
  token = '';
  errorMessage = '';
  isSubmitting = false;

  verificar(): void {
    this.errorMessage = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.isSubmitting = true;
    const { email, code } = this.form.getRawValue();
    this.usuarioService.verificar2FACode(email, code).subscribe({
      next: (token) => {
        this.token = token;
        this.usuarioService.guardarToken(token);
        this.isSubmitting = false;
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = error.error?.message || 'Código 2FA no válido.';
        this.isSubmitting = false;
      },
    });
  }
}
