import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { UserSession, UsuarioService } from '../services/usuario.service';

// Caso de uso Login del ciudadano (análogo al del empleado, enunciado 6.2.1),
// con el segundo paso del doble factor si la cuenta lo tiene activado.
@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './login.component.html',
})
export class LoginComponent {
  private readonly service = inject(UsuarioService);
  private readonly router = inject(Router);
  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    pwd: ['', Validators.required],
    // Código de Google Authenticator: solo se pide si la cuenta tiene doble factor.
    code: [''],
  });
  errorMessage = '';
  isSubmitting = false;
  pedirCodigo = false;

  submit(): void {
    this.errorMessage = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const { email, pwd, code } = this.form.getRawValue();
    this.isSubmitting = true;

    if (this.pedirCodigo) {
      // Segundo paso del login con doble factor.
      this.service.login2FA(email, pwd, code).subscribe({
        next: (user) => this.entrar(user),
        error: (error: HttpErrorResponse) => this.mostrarError(error),
      });
      return;
    }

    this.service.login({ email, pwd }).subscribe({
      next: (user) => {
        if (user.requiere2FA) {
          // La contraseña es correcta, pero falta el código de la app.
          this.isSubmitting = false;
          this.pedirCodigo = true;
          return;
        }
        this.entrar(user);
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  // Vuelve al primer paso (por ejemplo, para entrar con otra cuenta).
  cancelarCodigo(): void {
    this.pedirCodigo = false;
    this.form.reset();
  }

  private entrar(user: UserSession): void {
    this.isSubmitting = false;
    if (!user.ciudadano) {
      // Los empleados del ayuntamiento tienen su propia aplicación (feayto).
      this.errorMessage = 'Esta cuenta es de un empleado del ayuntamiento: entra por el portal del ayuntamiento.';
      this.pedirCodigo = false;
      return;
    }
    void this.router.navigate(['/menu']);
  }

  private mostrarError(error: HttpErrorResponse): void {
    this.isSubmitting = false;
    this.errorMessage = error.error?.detail || 'No se pudo iniciar sesión.';
  }
}
