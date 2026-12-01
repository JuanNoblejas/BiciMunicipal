import { CommonModule } from '@angular/common';
import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { UsuarioService } from '../services/usuario.service';
import { PagarAltaComponent } from '../pagar-alta/pagar-alta.component';
import { AlquilarComponent } from '../alquilar/alquilar.component';
import { DobleFactorComponent } from '../doble-factor/doble-factor.component';

// Menú del ciudadano. Si todavía no ha pagado el alta, se le ofrece el pago (RN-CIU-02).
// Cada vez que entra se le muestra la firma que hizo al registrarse.
@Component({
  selector: 'app-menu',
  standalone: true,
  imports: [CommonModule, PagarAltaComponent, AlquilarComponent, DobleFactorComponent],
  templateUrl: './menu.component.html',
  styleUrl: './menu.component.scss',
})
export class MenuComponent implements OnInit, OnDestroy {
  readonly usuarioService = inject(UsuarioService);
  isLoggingOut = false;
  // Dirección local (blob:) de la imagen de la firma que devuelve beusu.
  firmaUrl = '';

  ngOnInit(): void {
    this.usuarioService.getFirma().subscribe({
      next: (imagen) => this.firmaUrl = URL.createObjectURL(imagen),
      // Las cuentas creadas antes de esta función no tienen firma: no se muestra nada.
      error: () => this.firmaUrl = '',
    });
  }

  ngOnDestroy(): void {
    if (this.firmaUrl) URL.revokeObjectURL(this.firmaUrl);
  }

  // Inicial del nombre para el círculo del usuario en la barra superior.
  inicial(nombre?: string): string {
    return (nombre || '?').charAt(0).toUpperCase();
  }

  logout(): void {
    this.isLoggingOut = true;
    this.usuarioService.logout().subscribe({
      next: () => this.isLoggingOut = false,
      error: () => this.usuarioService.limpiarSesion(),
    });
  }
}
