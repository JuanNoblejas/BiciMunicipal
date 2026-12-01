package edu.uclm.esi.tysweb.beusu.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * Pago de una compra de bicicletas (caso de uso Comprar bicicletas, anexo 11.3).
 * Guarda qué pago de Stripe corresponde a qué compra de bealquileres, para poder
 * comprobarlo en Stripe cuando el frontend diga que se ha pagado.
 */
@Entity
public class Pago {
    // Identificador del pago en Stripe (PaymentIntent, "pi_...").
    @Id
    private String id;

    // Empleado que paga.
    @Column(nullable = false)
    private String userId;

    // Compra de bealquileres que se paga.
    @Column(nullable = false)
    private String idCompra;

    // Importe en euros.
    private long importe;

    private LocalDateTime horaCreacion;

    // null mientras el pago no se ha confirmado.
    private LocalDateTime horaConfirmacion;

    protected Pago() {
    }

    public Pago(String id, String userId, String idCompra, long importe) {
        this.id = id;
        this.userId = userId;
        this.idCompra = idCompra;
        this.importe = importe;
        this.horaCreacion = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getIdCompra() { return idCompra; }
    public long getImporte() { return importe; }
    public LocalDateTime getHoraCreacion() { return horaCreacion; }
    public LocalDateTime getHoraConfirmacion() { return horaConfirmacion; }
    public boolean isConfirmado() { return horaConfirmacion != null; }
    public void setHoraConfirmacion(LocalDateTime horaConfirmacion) {
        this.horaConfirmacion = horaConfirmacion;
    }
}
