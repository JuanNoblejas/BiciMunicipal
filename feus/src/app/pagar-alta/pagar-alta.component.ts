import { ChangeDetectorRef, Component, NgZone } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { PaymentsService } from '../services/payments.service';
import { UsuarioService } from '../services/usuario.service';
import { environment } from '../../environments/environment';

// El tipo Stripe viene del script que cargamos en index.html (libro, Figura 661).
declare let Stripe: any;

/**
 * Pago único de 100 euros del alta del ciudadano (RN-CIU-02), como en el libro,
 * capítulo 25:
 *  1. "Ir al pago": beusu pide a Stripe la preautorización y nos da el client_secret.
 *  2. Se muestra el formulario de la tarjeta (Stripe Elements).
 *  3. "Pagar": la tarjeta va directamente a Stripe y, si todo va bien, avisamos
 *     a beusu, que lo comprueba con Stripe y marca la cuenta como pagada.
 */
@Component({
  selector: 'app-pagar-alta',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './pagar-alta.component.html',
})
export class PagarAltaComponent {
  // Objeto de Stripe con nuestra clave publicable (libro, Figura 660).
  stripe = Stripe(environment.stripePublicKey);
  private card: any;
  private clientSecret = '';

  mostrarFormulario = false;
  pagando = false;
  message = '';
  errorMessage = '';

  constructor(
    private paymentsService: PaymentsService,
    private usuarioService: UsuarioService,
    private cdr: ChangeDetectorRef,
    private ngZone: NgZone,
  ) {}

  // Paso 1: preautorización del pago en beusu.
  irAlPago(): void {
    this.limpiarMensajes();
    this.paymentsService.prepay(this.token()).subscribe({
      next: (clientSecret) => {
        this.clientSecret = clientSecret;
        this.showForm();
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  // Paso 2: formulario de la tarjeta (libro, Figura 663).
  private showForm(): void {
    this.mostrarFormulario = true;
    // Pedimos a Angular que pinte YA el <div id="card-element">: si no, Stripe
    // no lo encuentra al montar el formulario y el campo de la tarjeta no aparece.
    this.cdr.detectChanges();
    let elements = this.stripe.elements();
    this.card = elements.create('card');
    this.card.mount('#card-element');
  }

  // Paso 3: pago directo a Stripe y confirmación en beusu (libro, Figura 665).
  pagar(): void {
    this.limpiarMensajes();
    this.pagando = true;
    let self = this;
    this.stripe.confirmCardPayment(this.clientSecret, {
      payment_method: {
        card: this.card
      }
    // Stripe.js se carga antes que Angular, así que su respuesta llega "fuera" de
    // Angular: con ngZone.run volvemos a entrar para que la pantalla se actualice.
    }).then((response: any) => this.ngZone.run(() => {
      if (response.error) {
        self.pagando = false;
        self.errorMessage = response.error.message;
      } else if (response.paymentIntent.status === 'succeeded') {
        self.paymentsService.confirm(self.token()).subscribe({
          next: () => {
            self.pagando = false;
            self.mostrarFormulario = false;
            self.message = 'Pago completado. Ya puedes alquilar bicicletas.';
            // Volvemos a pedir los datos del usuario: ahora "pagado" es true.
            self.usuarioService.autoLogin().subscribe();
          },
          error: (error: HttpErrorResponse) => {
            self.pagando = false;
            self.mostrarError(error);
          },
        });
      }
    }));
  }

  private mostrarError(error: HttpErrorResponse): void {
    this.errorMessage = error.error?.detail || 'No se pudo completar el pago.';
  }

  private limpiarMensajes(): void {
    this.message = '';
    this.errorMessage = '';
  }

  private token(): string {
    return this.usuarioService.getToken() || '';
  }
}
