import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-recuperar-contrasena',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  templateUrl: './recuperar-contrasena.component.html',
  styleUrl: './recuperar-contrasena.component.scss',
})
export class RecuperarContrasenaComponent {
  private readonly service = inject(UsuarioService);

  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });

  message = '';
  errorMessage = '';
  isSubmitting = false;

  submit(): void {
    this.message = '';
    this.errorMessage = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.isSubmitting = true;
    this.service.solicitarNuevaContrasena(this.form.getRawValue().email).subscribe({
      next: () => {
        this.isSubmitting = false;
        // Mensaje neutro: el mismo exista o no el correo (RC-SEC-03).
        this.message =
          'Si el correo indicado pertenece a una cuenta, recibirás un mensaje con instrucciones.';
        this.form.reset();
      },
      error: () => {
        this.isSubmitting = false;
        this.errorMessage = 'No se pudo enviar la solicitud. Inténtalo más tarde.';
      },
    });
  }
}
