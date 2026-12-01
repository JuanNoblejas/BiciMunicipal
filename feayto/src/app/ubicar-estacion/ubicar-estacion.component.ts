import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Estacion, EstacionService, PuntoDeInteres } from '../services/estacion.service';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-ubicar-estacion',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './ubicar-estacion.component.html',
  styleUrl: './ubicar-estacion.component.scss'
})
export class UbicarEstacionComponent implements OnInit {
  calle = '';
  puntos: PuntoDeInteres[] = [];
  puntoSeleccionado?: PuntoDeInteres;
  capacidad = 10;
  estaciones: Estacion[] = [];
  message = '';
  errorMessage = '';

  constructor(
    private service: EstacionService,
    private usuarioService: UsuarioService,
  ) {}

  ngOnInit(): void {
    this.getEstaciones();
  }

  // Paso 1: el empleado busca el punto de interés por el nombre de la calle.
  buscar(): void {
    this.limpiarMensajes();
    this.puntoSeleccionado = undefined;
    this.service.buscarPuntos(this.token(), this.calle).subscribe({
      next: (puntos) => {
        this.puntos = puntos;
        if (puntos.length === 0)
          this.errorMessage = 'No hay ninguna dirección con ese nombre de calle.';
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  seleccionar(punto: PuntoDeInteres): void {
    this.puntoSeleccionado = punto;
  }

  // Pasos 2 y 3: bealquileres comprueba el punto y guarda la estación.
  crear(): void {
    if (!this.puntoSeleccionado)
      return;
    this.limpiarMensajes();
    this.service.crear(this.token(), this.puntoSeleccionado.id, this.capacidad).subscribe({
      next: (estacion) => {
        this.message = `Estación creada en ${estacion.direccion} con capacidad ${estacion.capacidad}.`;
        this.puntoSeleccionado = undefined;
        this.puntos = [];
        this.getEstaciones();
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  getEstaciones(): void {
    this.service.getEstaciones(this.token()).subscribe({
      next: (estaciones) => this.estaciones = estaciones,
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  private mostrarError(error: HttpErrorResponse): void {
    this.errorMessage = error.error?.detail || 'No se pudo completar la operación.';
  }

  private limpiarMensajes(): void {
    this.message = '';
    this.errorMessage = '';
  }

  private token(): string {
    return this.usuarioService.getCookie('sessionToken') || '';
  }
}
