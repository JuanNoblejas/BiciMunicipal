import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { BicicletaMunicipio, VehiculoService } from '../services/vehiculo.service';
import { UsuarioService } from '../services/usuario.service';

/**
 * Caso de uso Gestionar bicicleta.
 *  1. El empleado selecciona una bicicleta de su municipio.
 *  2. Modifica su estado (activa / no activa) y, si procede, una observación.
 *  3. bealquileres actualiza la información.
 */
@Component({
  selector: 'app-gestionar-bicicleta',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './gestionar-bicicleta.component.html',
  styleUrl: './gestionar-bicicleta.component.scss'
})
export class GestionarBicicletaComponent implements OnInit {
  bicicletas: BicicletaMunicipio[] = [];
  seleccionada?: BicicletaMunicipio;
  activo = true;
  observacion = '';
  message = '';
  errorMessage = '';

  constructor(
    private vehiculoService: VehiculoService,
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
  }

  // Paso 1: seleccionar la bicicleta; el formulario se rellena con sus datos.
  seleccionar(bici: BicicletaMunicipio): void {
    this.seleccionada = bici;
    this.activo = bici.activo;
    this.observacion = bici.observacion || '';
    this.message = '';
    this.errorMessage = '';
  }

  // Pasos 2 y 3: guardar el nuevo estado y la observación.
  guardar(): void {
    if (!this.seleccionada)
      return;
    this.message = '';
    this.errorMessage = '';
    this.vehiculoService.gestionarVehiculo(this.token(), this.seleccionada.id,
        this.activo, this.observacion).subscribe({
      next: (bici) => {
        this.message = `Bicicleta ${bici.matricula} actualizada.`;
        this.seleccionada = undefined;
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
