import { ChangeDetectorRef, Component, NgZone, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { Compra, VehiculoService } from '../services/vehiculo.service';
import { PaymentsService } from '../services/payments.service';
import { UsuarioService } from '../services/usuario.service';
import { environment } from '../../environments/environment';

// El tipo Stripe viene del script que cargamos en index.html (libro, Figura 661).
declare let Stripe: any;

/**
 * Caso de uso Comprar bicicletas (anexo 11.3 del enunciado y libro, capítulo 25).
 *  1. Al cargarse, pide el precio de cada bicicleta.
 *  2. "Ir al pago": prerreserva las bicicletas en bealquileres y pide a beusu
 *     la preautorización del pago (client_secret).
 *  3. Muestra el formulario de la tarjeta (Stripe Elements).
 *  4. "Pagar": envía la tarjeta directamente a Stripe y, si todo va bien,
 *     avisa a beusu, que lo comprueba y asigna las bicicletas.
 */
@Component({
  selector: 'app-comprar-bicicletas',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './comprar-bicicletas.component.html',
  styleUrl: './comprar-bicicletas.component.scss'
})
export class ComprarBicicletasComponent implements OnInit {
  // Objeto de Stripe con nuestra clave publicable (libro, Figura 660).
  stripe = Stripe(environment.stripePublicKey);
  private card: any;
  private clientSecret = '';

  precio = 0;
  cantidad = 1;
  compra?: Compra;
  mostrarFormulario = false;
  pagando = false;
  message = '';
  errorMessage = '';

  constructor(
    private vehiculoService: VehiculoService,
    private paymentsService: PaymentsService,
    private usuarioService: UsuarioService,
    private cdr: ChangeDetectorRef,
    private ngZone: NgZone,
  ) {}

  // Paso 1: precio de cada bicicleta (1200 euros, RN-COM-04).
  ngOnInit(): void {
    this.vehiculoService.getPrecio().subscribe({
      next: (precio) => this.precio = precio,
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  // Paso 2: prerreserva en bealquileres y preautorización del pago en beusu.
  irAlPago(): void {
    this.limpiarMensajes();
    this.vehiculoService.asignarVehiculos(this.cantidad, this.token()).subscribe({
      next: (compra) => {
        this.compra = compra;
        this.paymentsService.prepayCompra(this.token(), compra.id).subscribe({
          next: (clientSecret) => {
            this.clientSecret = clientSecret;
            this.showForm();
          },
          error: (error: HttpErrorResponse) => this.mostrarError(error),
        });
      },
      error: (error: HttpErrorResponse) => this.mostrarError(error),
    });
  }

  // Paso 3: formulario de la tarjeta (libro, Figura 663).
  private showForm(): void {
    this.mostrarFormulario = true;
    // Pedimos a Angular que pinte YA el <div id="card-element">: si no, Stripe
    // no lo encuentra al montar el formulario y el campo de la tarjeta no aparece.
    this.cdr.detectChanges();
    let elements = this.stripe.elements();
    this.card = elements.create('card');
    this.card.mount('#card-element');
  }

  // Paso 4: pago directo a Stripe y confirmación en beusu (libro, Figura 665).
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
        self.paymentsService.confirmCompra(self.token(), self.compra!.id).subscribe({
          next: () => {
            self.pagando = false;
            self.mostrarFormulario = false;
            self.message = `Pago completado: ${self.compra!.cantidad} bicicletas asignadas a ${self.compra!.municipio}.`;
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
    this.errorMessage = error.error?.detail || 'No se pudo completar la operación.';
  }

  private limpiarMensajes(): void {
    this.message = '';
    this.errorMessage = '';
  }

  private token(): string {
    return this.usuarioService.getCookie('sessionToken') || '';
  }
}
