import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

// Servicio de pagos del frontend (libro, capítulo 25, Figuras 658 y 665).
// Habla con el PaymentsController de beusu.
@Injectable({
  providedIn: 'root'
})
export class PaymentsService {
  private readonly urlPayments = `${environment.beusuUrl}/payments`;
  private http = inject(HttpClient);

  // beusu pide a Stripe la preautorización y nos devuelve el client_secret.
  prepayCompra(sessionToken: string, idCompra: string) {
    return this.http.get(`${this.urlPayments}/prepayCompra`, {
      params: { sessionToken, idCompra },
      responseType: 'text',
    });
  }

  // Avisamos a beusu de que Stripe ha cobrado; beusu lo comprueba con Stripe.
  confirmCompra(sessionToken: string, idCompra: string) {
    return this.http.get(`${this.urlPayments}/confirmCompra`, {
      params: { sessionToken, idCompra },
    });
  }
}
