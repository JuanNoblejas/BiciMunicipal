import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-confirmar-cuenta',
  standalone: true,
  imports: [CommonModule],
  template: `
    <p *ngIf="loading">Confirmando tu cuenta...</p>
    <p *ngIf="message" role="status">{{ message }}</p>
    <p *ngIf="error" role="alert">{{ error }}</p>
  `,
})
export class ConfirmarCuentaComponent {
  private readonly service = inject(UsuarioService);
  private readonly route = inject(ActivatedRoute);
  loading = true;
  message = '';
  error = '';

  constructor() {
    const token = this.route.snapshot.queryParamMap.get('token');
    if (!token) {
      this.loading = false;
      this.error = 'El enlace de confirmación no contiene un token.';
      return;
    }
    this.service.confirmarCuenta(token).subscribe({
      next: () => {
        this.loading = false;
        this.message = 'Cuenta confirmada. Ya puedes iniciar sesión.';
      },
      error: (response) => {
        this.loading = false;
        this.error = response.error?.detail || 'El enlace no es válido o ha caducado.';
      },
    });
  }
}
