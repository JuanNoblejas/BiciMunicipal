package edu.uclm.esi.tysweb.bealquileres.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/**
 * Punto de interés (dirección) de un municipio, obtenido de idee.es.
 * Es la misma tabla "feature" que usa el simulador, con los mismos campos que
 * su clase Feature.
 */
@Entity
public class Feature {
    // Lo genera Hibernate al guardar: así no necesita consultar antes si existe,
    // lo que hace mucho más rápida la carga de miles de direcciones.
    @Id @Column(length = 36)
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    // Identificador de la dirección en idee.es.
    private String ideeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "municipio_id")
    private Municipio municipio;

    // Nombre de la vía, número y código postal.
    private String name;
    private String number;
    private String zipCode;

    private Double latitude;
    private Double longitude;

    public String getId() {
        return id;
    }

    public String getIdeeId() {
        return ideeId;
    }

    public void setIdeeId(String ideeId) {
        this.ideeId = ideeId;
    }

    public Municipio getMunicipio() {
        return municipio;
    }

    public void setMunicipio(Municipio municipio) {
        this.municipio = municipio;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    public String getZipCode() {
        return zipCode;
    }

    public void setZipCode(String zipCode) {
        this.zipCode = zipCode;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }
}
