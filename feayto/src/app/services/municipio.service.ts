import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

// Estado del municipio del empleado que devuelve bealquileres.
export interface EstadoMunicipio {
  municipio: string;
  cargado: boolean;
  puntosDeInteres: number;
  latitud: number;
  longitud: number;
}

@Injectable({
  providedIn: 'root'
})
export class MunicipioService {
  private readonly urlMunicipios = `${environment.bealquileresUrl}/municipios`;
  private http = inject(HttpClient);

  // ¿Están cargados los puntos de interés del municipio del empleado?
  getMunicipio(sessionToken: string) {
    return this.http.get<EstadoMunicipio>(`${this.urlMunicipios}/getMunicipio`,
      { headers: { sessionToken } });
  }

  // Caso de uso Especificar municipio. No se envía el municipio:
  // bealquileres lo obtiene de beusu a partir del token.
  load(sessionToken: string) {
    return this.http.post<EstadoMunicipio>(`${this.urlMunicipios}/load`, null,
      { headers: { sessionToken } });
  }
}
