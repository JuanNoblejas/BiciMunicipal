import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Alquiler, AlquilerService, EstacionCercana } from '../services/alquiler.service';
import { UsuarioService } from '../services/usuario.service';

/**
 * Caso de uso Alquilar (enunciado 6.2.2).
 *  2. Se obtiene la localización con la API Geolocation del navegador (RT-LOC-03),
 *     como en los apuntes de APIs (getCurrentPosition). Las coordenadas se pueden
 *     cambiar a mano por otras de prueba (RT-LOC-04). bealquileres dice en qué
 *     estación está el ciudadano.
 *  3. Se muestran las bicicletas activas de la estación con su batería.
 *  4. El ciudadano elige una bicicleta y la estación a la que va.
 *  7. Se le informa de que ya puede usarla.
 */
@Component({
  selector: 'app-alquilar',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './alquilar.component.html',
  styleUrl: './alquilar.component.scss',
})
export class AlquilarComponent implements OnInit {
  latitud?: number;
  longitud?: number;
  mensajeUbicacion = '';

  estacion?: EstacionCercana;
  idBicicleta?: number;
  idDestino?: number;
  alquiler?: Alquiler;

  buscando = false;
  alquilando = false;
  errorMessage = '';

  constructor(
    private alquilerService: AlquilerService,
    private usuarioService: UsuarioService,
  ) {}

  ngOnInit(): void {
    this.obtenerUbicacion();
  }

  // Paso 2: pedimos las coordenadas al navegador.
  obtenerUbicacion(): void {
    if (!navigator.geolocation) {
      this.mensajeUbicacion = 'Tu navegador no permite obtener la ubicación: escribe unas coordenadas de prueba.';
      return;
    }
    this.mensajeUbicacion = 'Obteniendo tu ubicación...';
    navigator.geolocation.getCurrentPosition(
      (position) => {
        this.latitud = position.coords.latitude;
        this.longitud = position.coords.longitude;
        this.mensajeUbicacion = 'Ubicación obtenida del navegador. Puedes cambiarla por otra de prueba.';
      },
      () => {
        this.mensajeUbicacion = 'No se pudo obtener tu ubicación: escribe unas coordenadas de prueba.';
      },
      // Si el navegador no contesta en 10 s, se avisa en vez de esperar para siempre.
      { timeout: 10000 },
    );
  }

  // Paso 2 (cont.): bealquileres busca la estación en la que estamos.
  buscarEstacion(): void {
    this.errorMessage = '';
    this.estacion = undefined;
    this.alquiler = undefined;
    this.idBicicleta = undefined;
    this.idDestino = undefined;
    if (this.latitud == null || this.longitud == null) {
      this.errorMessage = 'Escribe la latitud y la longitud.';
      return;
    }
    this.buscando = true;
    this.alquilerService.estacionCercana(this.latitud, this.longitud, this.token()).subscribe({
      next: (estacion) => {
        this.buscando = false;
        this.estacion = estacion;
      },
      error: (error: HttpErrorResponse) => {
        this.buscando = false;
        this.mostrarError(error);
      },
    });
  }

  // Pasos 4 a 8.
  alquilar(): void {
    this.errorMessage = '';
    if (this.idBicicleta == null || this.idDestino == null) {
      this.errorMessage = 'Elige una bicicleta y la estación a la que vas.';
      return;
    }
    this.alquilando = true;
    this.alquilerService.alquilar(this.idBicicleta, this.idDestino, this.token()).subscribe({
      next: (alquiler) => {
        this.alquilando = false;
        this.alquiler = alquiler;
        this.estacion = undefined;
      },
      error: (error: HttpErrorResponse) => {
        this.alquilando = false;
        this.mostrarError(error);
      },
    });
  }

  private mostrarError(error: HttpErrorResponse): void {
    this.errorMessage = error.error?.detail || 'No se pudo completar la operación.';
  }

  private token(): string {
    return this.usuarioService.getToken() || '';
  }
}
