import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

export interface Estacion {
  id: number;
  direccion: string;
  latitud: number;
  longitud: number;
  capacidad: number;
  bicicletas: number;
}

export interface BicicletaDisponible {
  id: number;
  matricula: string;
  bateria: number;
  autonomiaKm: number;
}

// Respuesta de bealquileres con la estación en la que está el ciudadano.
export interface EstacionCercana {
  municipio: string;
  estacion: Estacion;
  distanciaMetros: number;
  bicicletas: BicicletaDisponible[];
  destinos: Estacion[];
}

export interface Alquiler {
  id: number;
  idBicicleta: number;
  matricula: string;
  bateria: number;
  estacionOrigen: string;
  estacionDestino: string;
  horaInicio: string;
}

// Caso de uso Alquilar: habla con el AlquilerController de bealquileres.
@Injectable({ providedIn: 'root' })
export class AlquilerService {
  private readonly url = `${environment.bealquileresUrl}/alquileres`;
  private http = inject(HttpClient);

  // Pasos 2 y 3: estación en la que está el ciudadano y sus bicicletas.
  estacionCercana(latitud: number, longitud: number, sessionToken: string) {
    return this.http.get<EstacionCercana>(`${this.url}/estacionCercana`, {
      params: { latitud, longitud },
      headers: { sessionToken },
    });
  }

  // Pasos 4 a 8: alquilar la bicicleta elegida para ir a la estación elegida.
  alquilar(idBicicleta: number, idEstacionDestino: number, sessionToken: string) {
    return this.http.post<Alquiler>(`${this.url}/alquilar`,
      { idBicicleta, idEstacionDestino },
      { headers: { sessionToken } });
  }
}
