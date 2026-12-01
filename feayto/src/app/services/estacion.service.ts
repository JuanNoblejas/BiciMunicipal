import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

// Punto de interés (dirección) del municipio.
export interface PuntoDeInteres {
  id: string;
  calle: string;
  numero: string;
  codigoPostal: string;
  latitud: number;
  longitud: number;
}

// Estación de recarga.
export interface Estacion {
  id: number;
  direccion: string;
  latitud: number;
  longitud: number;
  capacidad: number;
  bicicletas: number;   // bicicletas que hay ahora en la estación
}

@Injectable({
  providedIn: 'root'
})
export class EstacionService {
  private readonly urlEstaciones = `${environment.bealquileresUrl}/estaciones`;
  private http = inject(HttpClient);

  buscarPuntos(sessionToken: string, calle: string) {
    return this.http.get<PuntoDeInteres[]>(`${this.urlEstaciones}/buscarPuntos`,
      { headers: { sessionToken }, params: { calle } });
  }

  // Caso de uso Ubicar estación.
  crear(sessionToken: string, idPuntoDeInteres: string, capacidad: number) {
    return this.http.post<Estacion>(`${this.urlEstaciones}/crear`,
      { idPuntoDeInteres, capacidad },
      { headers: { sessionToken } });
  }

  getEstaciones(sessionToken: string) {
    return this.http.get<Estacion[]>(`${this.urlEstaciones}/getEstaciones`,
      { headers: { sessionToken } });
  }
}
