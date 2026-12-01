import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-recuperar-contrasena',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  template: `
    <form [formGroup]="form" (ngSubmit)="submit()">
      <label>Correo electrónico <input type="email" formControlName="email"></label>
      <button type="submit" [disabled]="loading">Solicitar enlace</button>
    </form>
    <p *ngIf="message" role="status">{{ message }}</p>
    <p *ngIf="error" role="alert">{{ error }}</p>
  `,
})
export class RecuperarContrasenaComponent {
  private readonly service = inject(UsuarioService);
  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });
  loading = false;
  message = '';
  error = '';

  submit(): void {
    this.message = '';
    this.error = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading = true;
    this.service.solicitarNuevaContrasena(this.form.getRawValue().email).subscribe({
      next: () => {
        this.loading = false;
        this.message = 'Si el correo existe, recibirás instrucciones para cambiar la contraseña.';
      },
      error: () => {
        this.loading = false;
        this.error = 'No se pudo solicitar el cambio de contraseña.';
      },
    });
  }
}
