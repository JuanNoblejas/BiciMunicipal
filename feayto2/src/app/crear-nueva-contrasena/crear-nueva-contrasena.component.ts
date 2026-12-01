import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-crear-nueva-contrasena',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  template: `
    <form [formGroup]="form" (ngSubmit)="submit()">
      <label>Nueva contraseña <input type="password" formControlName="password"></label>
      <label>Confirmar contraseña <input type="password" formControlName="passwordConfirmation"></label>
      <button type="submit" [disabled]="loading">Cambiar contraseña</button>
    </form>
    <p *ngIf="message" role="status">{{ message }}</p>
    <p *ngIf="error" role="alert">{{ error }}</p>
  `,
})
export class CrearNuevaContrasenaComponent {
  private readonly service = inject(UsuarioService);
  private readonly route = inject(ActivatedRoute);
  private readonly token = this.route.snapshot.queryParamMap.get('token') || '';
  readonly form = inject(FormBuilder).nonNullable.group({
    password: ['', [Validators.required, Validators.minLength(8)]],
    passwordConfirmation: ['', Validators.required],
  });
  loading = false;
  message = '';
  error = '';

  submit(): void {
    this.message = '';
    this.error = '';
    const value = this.form.getRawValue();
    if (!this.token || this.form.invalid || value.password !== value.passwordConfirmation) {
      this.error = 'La contraseña y su confirmación deben ser válidas e iguales.';
      return;
    }
    this.loading = true;
    this.service.crearNuevaContrasena(this.token, value.password, value.passwordConfirmation).subscribe({
      next: () => {
        this.loading = false;
        this.message = 'Contraseña actualizada. Ya puedes iniciar sesión.';
      },
      error: (response) => {
        this.loading = false;
        this.error = response.error?.detail || 'El enlace no es válido o ha caducado.';
      },
    });
  }
}
