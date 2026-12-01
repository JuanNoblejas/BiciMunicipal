import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { VehiculoDto } from '../model/VehiculoDto';
import { environment } from '../../environments/environment';

@Injectable({
  providedIn: 'root'
})
export class VehiculoService {

  private readonly urlAlquileres= `${environment.bealquileresUrl}/vehiculos`;

  constructor() { }

  private http = inject(HttpClient);

  createVehicles(numberOfVehicles: number) {
    return this.http.post(`${this.urlAlquileres}/createVehicles`, numberOfVehicles)
  }

  getVehiculos() {
    console.log(`${this.urlAlquileres}/getVehiculos`)
    return this.http.get<VehiculoDto[]>(`${this.urlAlquileres}/getVehiculos`)
  }

  // Ubicar bicicletas: bicicletas asignadas al municipio del empleado.
  getMisVehiculos(sessionToken: string) {
    return this.http.get<BicicletaMunicipio[]>(`${this.urlAlquileres}/getMisVehiculos`,
      { headers: { sessionToken } });
  }

  // Caso de uso Ubicar bicicletas.
  ubicarVehiculos(sessionToken: string, idEstacion: number, idsVehiculos: number[]) {
    return this.http.post<BicicletaMunicipio[]>(`${this.urlAlquileres}/ubicarVehiculos`,
      { idEstacion, idsVehiculos },
      { headers: { sessionToken } });
  }

  // Caso de uso Gestionar bicicleta: activa / no activa y observación.
  gestionarVehiculo(sessionToken: string, id: number, activo: boolean, observacion: string | null) {
    return this.http.put<BicicletaMunicipio>(`${this.urlAlquileres}/gestionarVehiculo/${id}`,
      { activo, observacion },
      { headers: { sessionToken } });
  }

  // Comprar bicicletas: precio de cada bicicleta (RN-COM-04).
  getPrecio() {
    return this.http.get<number>(`${this.urlAlquileres}/getPrecio`);
  }

  // Comprar bicicletas: prerreserva temporal. No se envía el municipio:
  // bealquileres lo obtiene de beusu a partir del token.
  asignarVehiculos(cantidad: number, sessionToken: string) {
    return this.http.post<Compra>(
      `${this.urlAlquileres}/asignarVehiculos`,
      { cantidad },
      { headers: { sessionToken } },
    );
  }
}

// Bicicleta asignada al municipio del empleado.
export interface BicicletaMunicipio {
  id: number;
  matricula: string;
  bateria: number;
  activo: boolean;
  idEstacion: number | null;
  estacion: string | null;
  latitud: number | null;
  longitud: number | null;
  observacion: string | null;
}

// Compra de bicicletas que devuelve bealquileres.
export interface Compra {
  id: string;
  municipio: string;
  cantidad: number;
  importe: number;
  horaPrerreserva: string;
  estado: string;
  caducada: boolean;
}
