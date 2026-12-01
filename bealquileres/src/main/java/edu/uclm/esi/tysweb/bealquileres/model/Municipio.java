package edu.uclm.esi.tysweb.bealquileres.model;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Municipio {
    @Id @Column(length = 36)
    private String id;

    @Column(unique = true, nullable = false)
    private String name;

    // Coordenadas del centro del municipio, tal y como las indicó el empleado al
    // registrarse en beusu. El simulador las usa para centrar el mapa.
    private Double latitude;
    private Double longitude;

    public Municipio() {
        this.id = UUID.randomUUID().toString();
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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

}
