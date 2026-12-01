import { AfterViewInit, Component, OnDestroy } from '@angular/core';
import { CommonModule } from '@angular/common';
import * as L from 'leaflet';
import { environment } from '../../environments/environment';
import { UsuarioService } from '../services/usuario.service';
import { Estacion } from '../services/estacion.service';

// Mensaje que envía bealquileres por el WebSocket.
interface MensajeMapa {
  tipo: string;                 // "mapa" o "error"
  detail?: string;              // texto del error
  municipio: string;
  latitud: number;
  longitud: number;
  estaciones: Estacion[];
  bicicletas: { matricula: string; latitudActual: number; longitudActual: number;
                nombreDestino: string; kmh: number; }[];
  simuladorDisponible: boolean;
}

/**
 * Caso de uso Consultar mapa.
 *  1. El empleado elige "Consultar mapa": se abre un WebSocket con bealquileres
 *     (RT-LOC-02), que comprueba su sesión y obtiene su municipio (paso 2).
 *  3. Se dibuja el mapa de OpenStreetMap (RT-LOC-01) con las estaciones.
 *  4-5. Cada mensaje del WebSocket trae la posición de las bicicletas según el
 *     simulador, y se mueven los marcadores.
 */
@Component({
  selector: 'app-consultar-mapa',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './consultar-mapa.component.html',
  styleUrl: './consultar-mapa.component.scss'
})
export class ConsultarMapaComponent implements AfterViewInit, OnDestroy {
  private map?: L.Map;
  private ws?: WebSocket;
  private marcadoresBicis = new Map<string, L.Marker>();
  private capaEstaciones = L.layerGroup();

  municipio = '';
  numeroBicicletas = 0;
  numeroEstaciones = 0;
  simuladorDisponible = true;
  conectado = false;
  errorMessage = '';

  constructor(private usuarioService: UsuarioService) {}

  ngAfterViewInit(): void {
    // Paso 3: mapa de OpenStreetMap (como en el MapaComponent del proyecto).
    this.map = L.map('mapa-municipio');
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors'
    }).addTo(this.map);
    this.capaEstaciones.addTo(this.map);

    // Paso 1: WebSocket con bealquileres (libro, capítulo 21). El token va en la url.
    const token = this.usuarioService.getCookie('sessionToken') || '';
    this.ws = new WebSocket(`${environment.bealquileresWsUrl}?sessionToken=${token}`);
    this.ws.onopen = () => this.conectado = true;
    this.ws.onclose = () => this.conectado = false;
    this.ws.onmessage = (event) => this.recibir(JSON.parse(event.data));
  }

  private recibir(mensaje: MensajeMapa): void {
    if (mensaje.tipo === 'error') {
      this.errorMessage = mensaje.detail || 'No se pudo abrir el mapa.';
      return;
    }
    // La primera vez colocamos el mapa en el centro del municipio.
    if (!this.municipio) {
      this.map!.setView([mensaje.latitud, mensaje.longitud], 14);
      setTimeout(() => this.map!.invalidateSize());
    }
    this.municipio = mensaje.municipio;
    this.simuladorDisponible = mensaje.simuladorDisponible;
    this.dibujarEstaciones(mensaje.estaciones);
    this.dibujarBicicletas(mensaje.bicicletas);
  }

  private dibujarEstaciones(estaciones: Estacion[]): void {
    this.numeroEstaciones = estaciones.length;
    this.capaEstaciones.clearLayers();
    for (const e of estaciones) {
      L.circleMarker([e.latitud, e.longitud], { radius: 10, color: '#176b87', fillOpacity: 0.6 })
        .bindTooltip(`${e.direccion}: ${e.bicicletas}/${e.capacidad} bicicletas`)
        .addTo(this.capaEstaciones);
    }
  }

  // Pasos 4 y 5: mover, crear o quitar los marcadores de las bicicletas.
  private dibujarBicicletas(bicicletas: MensajeMapa['bicicletas']): void {
    this.numeroBicicletas = bicicletas.length;
    const actuales = new Set<string>();
    for (const b of bicicletas) {
      actuales.add(b.matricula);
      const marcador = this.marcadoresBicis.get(b.matricula);
      if (marcador) {
        marcador.setLatLng([b.latitudActual, b.longitudActual]);
      } else {
        const nuevo = L.marker([b.latitudActual, b.longitudActual], { icon: this.iconoBici(b.matricula) })
          .bindTooltip(`Bicicleta ${b.matricula} hacia ${b.nombreDestino}`)
          .addTo(this.map!);
        this.marcadoresBicis.set(b.matricula, nuevo);
      }
    }
    for (const [matricula, marcador] of this.marcadoresBicis) {
      if (!actuales.has(matricula)) {
        marcador.remove();
        this.marcadoresBicis.delete(matricula);
      }
    }
  }

  // Mismo icono que el MapaComponent del proyecto.
  private iconoBici(matricula: string): L.DivIcon {
    return L.divIcon({
      className: 'bicycle-marker',
      html: `<div class="bicycle-icon">🚴🏼‍♀️</div><div class="bicycle-label">${matricula}</div>`,
      iconSize: [60, 48],
      iconAnchor: [30, 20]
    });
  }

  // Al salir de la opción se cierra el WebSocket y se destruye el mapa.
  ngOnDestroy(): void {
    this.ws?.close();
    this.map?.remove();
  }
}
