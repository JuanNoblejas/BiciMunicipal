package edu.uclm.esi.tysweb.bealquileres.model;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Compra de bicicletas de un municipio (caso de uso Comprar bicicletas).
 * Agrupa las bicicletas prerreservadas y guarda el importe que hay que pagar.
 */
@Entity
public class Compra {
    @Id @Column(length = 36)
    private String id;

    @ManyToOne
    @JoinColumn(name = "municipio_id", nullable = false)
    private Municipio municipio;

    // Empleado que hizo la compra (según beusu).
    private String emailEmpleado;

    private int cantidad;

    // Importe total en euros (cantidad x 1200, RN-COM-04).
    private long importe;

    private LocalDateTime horaPrerreserva;

    @Enumerated(EnumType.STRING)
    private EstadoCompra estado;

    public Compra() {
        this.id = UUID.randomUUID().toString();
    }

    public String getId() {
        return id;
    }

    public Municipio getMunicipio() {
        return municipio;
    }

    public void setMunicipio(Municipio municipio) {
        this.municipio = municipio;
    }

    public String getEmailEmpleado() {
        return emailEmpleado;
    }

    public void setEmailEmpleado(String emailEmpleado) {
        this.emailEmpleado = emailEmpleado;
    }

    public int getCantidad() {
        return cantidad;
    }

    public void setCantidad(int cantidad) {
        this.cantidad = cantidad;
    }

    public long getImporte() {
        return importe;
    }

    public void setImporte(long importe) {
        this.importe = importe;
    }

    public LocalDateTime getHoraPrerreserva() {
        return horaPrerreserva;
    }

    public void setHoraPrerreserva(LocalDateTime horaPrerreserva) {
        this.horaPrerreserva = horaPrerreserva;
    }

    public EstadoCompra getEstado() {
        return estado;
    }

    public void setEstado(EstadoCompra estado) {
        this.estado = estado;
    }
}
