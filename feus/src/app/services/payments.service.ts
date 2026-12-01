import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { environment } from '../../environments/environment';

// Servicio de pagos del frontend (libro, capítulo 25, Figuras 658 y 665).
// Pago único de 100 euros del alta del ciudadano (RN-CIU-02).
@Injectable({ providedIn: 'root' })
export class PaymentsService {
  private readonly urlPayments = `${environment.beusuUrl}/payments`;
  private http = inject(HttpClient);

  // beusu pide a Stripe la preautorización y nos devuelve el client_secret.
  prepay(sessionToken: string) {
    return this.http.get(`${this.urlPayments}/prepay`, {
      params: { sessionToken },
      responseType: 'text',
    });
  }

  // Avisamos a beusu de que Stripe ha cobrado; beusu lo comprueba con Stripe.
  confirm(sessionToken: string) {
    return this.http.get(`${this.urlPayments}/confirm`, {
      params: { sessionToken },
    });
  }
}
