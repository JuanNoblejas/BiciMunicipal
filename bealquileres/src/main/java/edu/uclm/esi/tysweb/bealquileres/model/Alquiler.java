package edu.uclm.esi.tysweb.bealquileres.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Alquiler: "vínculo temporal entre un ciudadano y una bicicleta desde su
 * retirada hasta su devolución" (glosario del enunciado).
 * Mientras horaFin es null, el alquiler está en curso: la bicicleta va desde
 * la estación de origen hacia la de destino (la mueve el simulador).
 * El ciudadano se guarda por su email, porque los usuarios están en beusu.
 */
@Entity
public class Alquiler {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String emailCiudadano;

    @ManyToOne
    @JoinColumn(name = "vehiculo_id", nullable = false)
    private Vehiculo vehiculo;

    @ManyToOne
    @JoinColumn(name = "estacion_origen_id", nullable = false)
    private Estacion estacionOrigen;

    @ManyToOne
    @JoinColumn(name = "estacion_destino_id", nullable = false)
    private Estacion estacionDestino;

    @Column(nullable = false)
    private LocalDateTime horaInicio;

    // null mientras la bicicleta no se haya devuelto (caso de uso Dejar).
    private LocalDateTime horaFin;

    public Long getId() {
        return id;
    }

    public String getEmailCiudadano() {
        return emailCiudadano;
    }

    public void setEmailCiudadano(String emailCiudadano) {
        this.emailCiudadano = emailCiudadano;
    }

    public Vehiculo getVehiculo() {
        return vehiculo;
    }

    public void setVehiculo(Vehiculo vehiculo) {
        this.vehiculo = vehiculo;
    }

    public Estacion getEstacionOrigen() {
        return estacionOrigen;
    }

    public void setEstacionOrigen(Estacion estacionOrigen) {
        this.estacionOrigen = estacionOrigen;
    }

    public Estacion getEstacionDestino() {
        return estacionDestino;
    }

    public void setEstacionDestino(Estacion estacionDestino) {
        this.estacionDestino = estacionDestino;
    }

    public LocalDateTime getHoraInicio() {
        return horaInicio;
    }

    public void setHoraInicio(LocalDateTime horaInicio) {
        this.horaInicio = horaInicio;
    }

    public LocalDateTime getHoraFin() {
        return horaFin;
    }

    public void setHoraFin(LocalDateTime horaFin) {
        this.horaFin = horaFin;
    }
}
