import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { UsuarioService } from '../services/usuario.service';
import { MapaComponent } from '../mapa/mapa.component';
import { CrearVehiculosComponent } from '../crear-vehiculos/crear-vehiculos.component';
import { EspecificarMunicipioComponent } from '../especificar-municipio/especificar-municipio.component';
import { UbicarEstacionComponent } from '../ubicar-estacion/ubicar-estacion.component';
import { ComprarBicicletasComponent } from '../comprar-bicicletas/comprar-bicicletas.component';
import { UbicarBicicletasComponent } from '../ubicar-bicicletas/ubicar-bicicletas.component';
import { GestionarBicicletaComponent } from '../gestionar-bicicleta/gestionar-bicicleta.component';
import { ConsultarMapaComponent } from '../consultar-mapa/consultar-mapa.component';
import { DobleFactorComponent } from '../doble-factor/doble-factor.component';

// Opción del menú: número que la identifica, icono, texto y descripción para la portada.
interface Opcion {
  id: number;
  icono: string;
  texto: string;
  descripcion: string;
}

@Component({
  selector: 'app-menu',
  standalone: true,
  imports: [CommonModule, MapaComponent, CrearVehiculosComponent, EspecificarMunicipioComponent,
    UbicarEstacionComponent, ComprarBicicletasComponent, UbicarBicicletasComponent,
    GestionarBicicletaComponent, ConsultarMapaComponent, DobleFactorComponent],
  templateUrl: './menu.component.html',
  styleUrl: './menu.component.scss',
})
export class MenuComponent {
  readonly usuarioService = inject(UsuarioService);
  selectedOption = 0;
  isLoggingOut = false;

  // Mismas opciones y en el mismo orden que antes (0 = portada).
  readonly opciones: Opcion[] = [
    { id: 6, icono: '🏛️', texto: 'Especificar municipio', descripcion: 'Carga los puntos de interés de tu municipio desde idee.es.' },
    { id: 1, icono: '➕', texto: 'Crear vehículos', descripcion: 'Da de alta bicicletas nuevas en el sistema.' },
    { id: 7, icono: '💳', texto: 'Comprar bicicletas', descripcion: 'Compra bicicletas para tu municipio y págalas con tarjeta.' },
    { id: 2, icono: '📍', texto: 'Ubicar estaciones', descripcion: 'Crea estaciones de recarga en los puntos de interés.' },
    { id: 8, icono: '🚲', texto: 'Ubicar bicicletas', descripcion: 'Lleva tus bicicletas a una estación.' },
    { id: 3, icono: '🔧', texto: 'Gestionar estación', descripcion: 'Gestión de las estaciones.' },
    { id: 4, icono: '⚙️', texto: 'Gestionar vehículos', descripcion: 'Activa o desactiva bicicletas y anota observaciones.' },
    { id: 9, icono: '🗺️', texto: 'Consultar mapa', descripcion: 'Estaciones y bicicletas en circulación, al momento.' },
    { id: 5, icono: '🚦', texto: 'Gestionar tráfico', descripcion: 'Lanza simulaciones de tráfico de bicicletas.' },
    { id: 10, icono: '🔐', texto: 'Doble factor', descripcion: 'Protege tu cuenta con Google Authenticator.' },
  ];

  select(option: number): void {
    this.selectedOption = option;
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
