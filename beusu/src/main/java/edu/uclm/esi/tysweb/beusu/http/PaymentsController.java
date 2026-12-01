package edu.uclm.esi.tysweb.beusu.http;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;

import java.time.LocalDateTime;

import edu.uclm.esi.tysweb.beusu.dao.PagoDao;
import edu.uclm.esi.tysweb.beusu.dto.CompraBealquileres;
import edu.uclm.esi.tysweb.beusu.model.Pago;
import edu.uclm.esi.tysweb.beusu.model.User;
import edu.uclm.esi.tysweb.beusu.services.BealquileresClient;
import edu.uclm.esi.tysweb.beusu.services.UserService;

/**
 * Controlador de pagos (libro, capítulo 25, Figuras 648, 651 y 666).
 * Pago único de 100 euros del alta del ciudadano (RN-CIU-02).
 *
 * Flujo:
 *  1) prepay: el frontend pide pagar; pedimos a Stripe una preautorización y
 *     devolvemos al frontend su client_secret.
 *  2) El frontend envía los datos de la tarjeta directamente a Stripe.
 *  3) confirm: el frontend nos avisa de que el pago ha ido bien. Nosotros NO nos
 *     fiamos y preguntamos a Stripe si el pago está realmente completado (así se
 *     evita el fraude descrito en el anexo 11.3 del enunciado, sin webhook).
 */
@RestController
@RequestMapping("payments")
@CrossOrigin(origins = {"http://localhost:4200", "http://localhost:4300"},
        allowCredentials = "true")
public class PaymentsController {

    // RN-CIU-02: el alta del ciudadano cuesta 100 euros.
    private static final long PRECIO_ALTA_CIUDADANO = 100;

    private final UserService userService;
    private final BealquileresClient bealquileresClient;
    private final PagoDao pagoDao;

    // La clave secreta se lee de application.properties en lugar de estar escrita
    // en el código (como recomienda el libro al explicar la Figura 651).
    public PaymentsController(UserService userService, BealquileresClient bealquileresClient,
                              PagoDao pagoDao,
                              @Value("${stripe.secret-key:}") String stripeSecretKey,
                              @Value("${stripe.connect-timeout-ms:10000}") int connectTimeoutMs,
                              @Value("${stripe.read-timeout-ms:30000}") int readTimeoutMs) {
        this.userService = userService;
        this.bealquileresClient = bealquileresClient;
        this.pagoDao = pagoDao;
        Stripe.apiKey = stripeSecretKey;
        // RC-PER-02: tiempos máximos de espera configurables con el sistema de pagos.
        Stripe.setConnectTimeout(connectTimeoutMs);
        Stripe.setReadTimeout(readTimeoutMs);
    }

    /**
     * Comprar bicicletas (anexo 11.3, mensajes 2.3 a 2.3.7): el empleado ya ha
     * prerreservado las bicicletas en bealquileres y pide pagar esa compra.
     * El importe NO lo envía el frontend: beusu se lo pregunta a bealquileres.
     */
    @GetMapping("/prepayCompra")
    public String prepayCompra(@RequestParam(required = false) String sessionToken,
                               @RequestParam(required = false) String idCompra) {
        User user = this.userService.validateSession(sessionToken);
        if (user.isCiudadano())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo los empleados de ayuntamiento compran bicicletas");

        CompraBealquileres compra = this.bealquileresClient.getCompra(sessionToken, idCompra);
        if (!"PRERRESERVADA".equals(compra.estado()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esa compra ya está pagada");
        if (compra.caducada())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La prerreserva ha caducado (30 minutos): vuelve a empezar la compra");

        try {
            PaymentIntentCreateParams params = new PaymentIntentCreateParams.Builder()
                    .setCurrency("eur")
                    .setAmount(compra.importe() * 100)   // en céntimos
                    .build();
            PaymentIntent intent = PaymentIntent.create(params);
            // Guardamos qué pago de Stripe corresponde a esta compra.
            this.pagoDao.save(new Pago(intent.getId(), user.getId(), compra.id(), compra.importe()));
            return intent.getClientSecret();
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo contactar con el sistema de pagos");
        }
    }

    /**
     * Comprar bicicletas (anexo 11.3, mensaje 4.3): el frontend avisa de que Stripe
     * ha cobrado. No nos fiamos: preguntamos a Stripe si el pago está completado y,
     * solo entonces, pedimos a bealquileres la asignación definitiva (RN-COM-03).
     * Así se evita el fraude del anexo (llamar a confirm sin haber pagado).
     */
    @GetMapping("/confirmCompra")
    public void confirmCompra(@RequestParam(required = false) String sessionToken,
                              @RequestParam(required = false) String idCompra) {
        User user = this.userService.validateSession(sessionToken);
        Pago pago = this.pagoDao.findTopByUserIdAndIdCompraOrderByHoraCreacionDesc(user.getId(), idCompra)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "No hay ningún pago iniciado para esa compra"));
        if (pago.isConfirmado())
            return;

        try {
            PaymentIntent intent = PaymentIntent.retrieve(pago.getId());
            if (!"succeeded".equals(intent.getStatus()))
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "El pago no se ha completado");
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo contactar con el sistema de pagos");
        }
        // Si bealquileres no puede asignar las bicicletas, el pago queda sin confirmar
        // y se puede volver a intentar (bealquileres responde igual si ya estaba asignada).
        this.bealquileresClient.confirmarCompra(idCompra);
        pago.setHoraConfirmacion(LocalDateTime.now());
        this.pagoDao.save(pago);
    }

    @GetMapping("/prepay")
    public String prepay(@RequestParam(required = false) String sessionToken) {
        User user = this.userService.validateSession(sessionToken);
        if (!user.isCiudadano())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "El pago del alta solo lo realizan los ciudadanos");
        if (user.isPagado())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El alta ya está pagada");

        // Stripe necesita el importe en céntimos de euro.
        long total = PRECIO_ALTA_CIUDADANO * 100;
        try {
            PaymentIntentCreateParams params = new PaymentIntentCreateParams.Builder()
                    .setCurrency("eur")
                    .setAmount(total)
                    .build();
            PaymentIntent intent = PaymentIntent.create(params);
            // Guardamos el id del pago para comprobarlo en confirm.
            this.userService.guardarIdPago(user, intent.getId());
            return intent.getClientSecret();
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo contactar con el sistema de pagos");
        }
    }

    @GetMapping("/confirm")
    public void confirm(@RequestParam(required = false) String sessionToken) {
        User user = this.userService.validateSession(sessionToken);
        // Como en la Figura 666: si no hubo prepay, no hay nada que confirmar.
        if (user.getIdPago() == null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No hay ningún pago iniciado");
        if (user.isPagado())
            return;

        try {
            PaymentIntent intent = PaymentIntent.retrieve(user.getIdPago());
            if (!"succeeded".equals(intent.getStatus()))
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "El pago no se ha completado");
        } catch (StripeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No se pudo contactar con el sistema de pagos");
        }
        this.userService.confirmarPago(user);
    }
}
