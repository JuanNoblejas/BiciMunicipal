import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import QRCode from 'qrcode';
import { UsuarioService } from '../services/usuario.service';

/**
 * Doble factor (Google Authenticator).
 *  1. "Activar": beusu genera un secreto y devuelve una URL otpauth://, que aquí
 *     se convierte en un código QR (librería qrcode).
 *  2. El usuario lo escanea con Google Authenticator y escribe el código de
 *     6 dígitos que le aparece. Si es correcto, beusu deja el 2FA activado.
 *  A partir de entonces, el login pide ese código además de la contraseña.
 */
@Component({
  selector: 'app-doble-factor',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './doble-factor.component.html',
})
export class DobleFactorComponent {
  readonly usuarioService = inject(UsuarioService);
  qrImage = '';
  secreto = '';
  codigo = '';
  enviando = false;
  message = '';
  errorMessage = '';

  // Paso 1: pedir a beusu el secreto y dibujar el QR.
  activar(): void {
    this.limpiar();
    this.enviando = true;
    this.usuarioService.activar2FA().subscribe({
      next: (url) => {
        // La clave también se muestra por si no se puede escanear el QR.
        this.secreto = new URLSearchParams(url.substring(url.indexOf('?'))).get('secret') || '';
        QRCode.toDataURL(url, { width: 220, margin: 2 })
          .then((imagen: string) => {
            this.qrImage = imagen;
            this.enviando = false;
          })
          .catch(() => {
            this.errorMessage = 'No se pudo dibujar el código QR; escribe la clave a mano en la app.';
            this.enviando = false;
          });
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  // Paso 2: confirmar con el código que muestra Google Authenticator.
  confirmar(): void {
    this.limpiar();
    if (!/^\d{6}$/.test(this.codigo)) {
      this.errorMessage = 'Escribe los 6 dígitos que aparecen en la app.';
      return;
    }
    this.enviando = true;
    this.usuarioService.confirmar2FA(this.codigo).subscribe({
      next: () => {
        this.enviando = false;
        this.qrImage = '';
        this.codigo = '';
        this.message = 'Doble factor activado. La próxima vez que entres te pediremos el código.';
        // Volvemos a pedir los datos del usuario: ahora fa2Activated es true.
        this.usuarioService.autoLogin().subscribe();
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  private mostrarError(error: HttpErrorResponse): void {
    this.enviando = false;
    this.errorMessage = error.error?.detail || 'No se pudo completar la operación.';
  }

  private limpiar(): void {
    this.message = '';
    this.errorMessage = '';
  }
}
