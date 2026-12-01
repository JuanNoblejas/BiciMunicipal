import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { BicicletaMunicipio, VehiculoService } from '../services/vehiculo.service';
import { Estacion, EstacionService } from '../services/estacion.service';
import { UsuarioService } from '../services/usuario.service';

/**
 * Caso de uso Ubicar bicicletas.
 *  1. El empleado selecciona una o varias bicicletas asignadas a su municipio.
 *  2. Selecciona una estación de recarga.
 *  3. Solicita la operación (bealquileres comprueba la capacidad).
 */
@Component({
  selector: 'app-ubicar-bicicletas',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './ubicar-bicicletas.component.html',
  styleUrl: './ubicar-bicicletas.component.scss'
})
export class UbicarBicicletasComponent implements OnInit {
  bicicletas: BicicletaMunicipio[] = [];
  estaciones: Estacion[] = [];
  seleccionadas = new Set<number>();
  idEstacion?: number;
  message = '';
  errorMessage = '';

  constructor(
    private vehiculoService: VehiculoService,
    private estacionService: EstacionService,
    private usuarioService: UsuarioService,
  ) {}

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.vehiculoService.getMisVehiculos(this.token()).subscribe({
      next: (bicis) => this.bicicletas = bicis,
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
    this.estacionService.getEstaciones(this.token()).subscribe({
      next: (estaciones) => this.estaciones = estaciones,
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  // Paso 1: marcar o desmarcar una bicicleta.
  cambiarSeleccion(id: number): void {
    if (this.seleccionadas.has(id))
      this.seleccionadas.delete(id);
    else
      this.seleccionadas.add(id);
  }

  // Paso 3: solicitar la operación.
  ubicar(): void {
    this.message = '';
    this.errorMessage = '';
    if (!this.idEstacion || this.seleccionadas.size === 0) {
      this.errorMessage = 'Elige al menos una bicicleta y una estación.';
      return;
    }
    const ids = Array.from(this.seleccionadas);
    this.vehiculoService.ubicarVehiculos(this.token(), this.idEstacion, ids).subscribe({
      next: () => {
        this.message = `${ids.length} bicicleta(s) ubicadas en la estación.`;
        this.seleccionadas.clear();
        this.cargar();
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  private mostrarError(error: HttpErrorResponse): void {
    this.errorMessage = error.error?.detail || 'No se pudo completar la operación.';
  }

  private token(): string {
    return this.usuarioService.getCookie('sessionToken') || '';
  }
}
