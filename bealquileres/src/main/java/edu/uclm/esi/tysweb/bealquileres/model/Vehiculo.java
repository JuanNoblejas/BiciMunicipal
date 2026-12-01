package edu.uclm.esi.tysweb.bealquileres.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;

@Entity 
public class Vehiculo {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Double latitud;
    private Double longitud;

    private Double distanciaTotal = 0.0;
    private Double bateria = 100.0;

    private Boolean activo = true;

    // Compra de bicicletas (anexo 11.3: "se asigna valor a dos campos de cada
    // Vehiculo: municipio y hora de prerreserva"):
    //  - libre:          municipio == null
    //  - prerreservada:  municipio != null y horaPrerreserva != null (30 min, RN-COM-02)
    //  - asignada:       municipio != null y horaPrerreserva == null (RN-COM-03)
    @ManyToOne
    @JoinColumn(name = "municipio_id")
    private Municipio municipio;

    private LocalDateTime horaPrerreserva;

    // Compra a la que pertenece la bicicleta.
    @ManyToOne
    @JoinColumn(name = "compra_id")
    private Compra compra;

    // Observación del empleado sobre el estado de la bicicleta, por ejemplo
    // "pinchada" o "robada" (caso de uso Gestionar bicicleta).
    @Column(length = 255)
    private String observacion;

    // Caso de uso Dejar: cuándo llegó a la estación en la que está. Desde ese
    // momento la batería se está cargando (RN-BIC-03).
    private LocalDateTime horaLlegada;

    public LocalDateTime getHoraLlegada() {
        return horaLlegada;
    }

    public void setHoraLlegada(LocalDateTime horaLlegada) {
        this.horaLlegada = horaLlegada;
    }

    // RN-BIC-03: una batería descargada tarda 4 horas en cargarse al 100 %, es
    // decir, gana un 25 % por hora mientras la bicicleta está en una estación.
    public double getBateriaActual() {
        if (this.estacion == null || this.horaLlegada == null)
            return this.bateria;
        double horas = java.time.Duration.between(this.horaLlegada, LocalDateTime.now()).toSeconds() / 3600.0;
        return Math.min(100, this.bateria + horas * 25);
    }

    public String getObservacion() {
        return observacion;
    }

    public void setObservacion(String observacion) {
        this.observacion = observacion;
    }

    // Estación de recarga en la que está la bicicleta (null si no está en ninguna).
    // Caso de uso Ubicar bicicletas.
    @ManyToOne
    @JoinColumn(name = "estacion_id")
    private Estacion estacion;

    public Estacion getEstacion() {
        return estacion;
    }

    public void setEstacion(Estacion estacion) {
        this.estacion = estacion;
    }

    public Municipio getMunicipio() {
        return municipio;
    }

    public void setMunicipio(Municipio municipio) {
        this.municipio = municipio;
    }

    public LocalDateTime getHoraPrerreserva() {
        return horaPrerreserva;
    }

    public void setHoraPrerreserva(LocalDateTime horaPrerreserva) {
        this.horaPrerreserva = horaPrerreserva;
    }

    public Compra getCompra() {
        return compra;
    }

    public void setCompra(Compra compra) {
        this.compra = compra;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Double getLatitud() {
        return latitud;
    }

    public void setLatitud(Double latitud) {
        this.latitud = latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public void setLongitud(Double longitud) {
        this.longitud = longitud;
    }

    public Double getDistanciaTotal() {
        return distanciaTotal;
    }

    public void setDistanciaTotal(Double distanciaTotal) {
        this.distanciaTotal = distanciaTotal;
    }

    public Double getBateria() {
        return bateria;
    }

    public void setBateria(Double bateria) {
        this.bateria = bateria;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public String getMatricula() {
        return String.format("%04d", this.id);
    }

}
