import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { EstadoMunicipio, MunicipioService } from '../services/municipio.service';
import { UsuarioService } from '../services/usuario.service';

@Component({
  selector: 'app-especificar-municipio',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './especificar-municipio.component.html',
  styleUrl: './especificar-municipio.component.scss'
})
export class EspecificarMunicipioComponent implements OnInit {
  estado?: EstadoMunicipio;
  cargando = false;
  message = '';
  errorMessage = '';

  constructor(
    private service: MunicipioService,
    private usuarioService: UsuarioService,
  ) {}

  // Al abrir la opción, preguntamos si el municipio ya está cargado.
  ngOnInit(): void {
    this.service.getMunicipio(this.token()).subscribe({
      next: (estado) => this.estado = estado,
      error: (error: HttpErrorResponse) =>
        this.errorMessage = error.error?.detail || 'No se pudo consultar el municipio.',
    });
  }

  cargar(): void {
    this.message = '';
    this.errorMessage = '';
    this.cargando = true;
    this.service.load(this.token()).subscribe({
      next: (estado) => {
        this.cargando = false;
        this.estado = estado;
        this.message = `Se han cargado ${estado.puntosDeInteres} puntos de interés.`;
      },
      error: (error: HttpErrorResponse) => {
        this.cargando = false;
        this.errorMessage = error.error?.detail || 'No se pudieron cargar los puntos de interés.';
      },
    });
  }

  private token(): string {
    return this.usuarioService.getCookie('sessionToken') || '';
  }
}
