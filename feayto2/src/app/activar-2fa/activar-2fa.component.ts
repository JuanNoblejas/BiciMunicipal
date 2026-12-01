import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import QRCode from 'qrcode';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-activar-2fa',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './activar-2fa.component.html',
  styleUrl: './activar-2fa.component.css',
})
export class Activar2faComponent {
  private fb = inject(FormBuilder);
  private usuarioService = inject(UsuarioService);
  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });
  qrUrl = '';
  qrImage = '';
  errorMessage = '';
  isSubmitting = false;

  activar(): void {
    this.errorMessage = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.isSubmitting = true;
    this.usuarioService.activar2FA(this.form.getRawValue().email).subscribe({
      next: (url) => {
        this.qrUrl = url;
        QRCode.toDataURL(url, { width: 220, margin: 2 })
          .then((image) => {
            this.qrImage = image;
            this.isSubmitting = false;
          })
          .catch(() => {
            this.errorMessage = 'No se pudo generar la imagen del QR.';
            this.isSubmitting = false;
          });
      },
      error: (error: HttpErrorResponse) => {
        this.errorMessage = error.error?.message || 'No se pudo activar el 2FA.';
        this.isSubmitting = false;
      },
    });
  }
}
