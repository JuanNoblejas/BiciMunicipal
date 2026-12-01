package edu.uclm.esi.tysweb.bealquileres.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;

/**
 * Estación de recarga: se ubica en un punto de interés del municipio (RN-EST-01)
 * y tiene una capacidad máxima de bicicletas (RN-EST-02).
 */
@Entity
public class Estacion {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Punto de interés donde está la estación. "unique": no puede haber dos
    // estaciones en el mismo punto.
    @OneToOne
    @JoinColumn(name = "feature_id", unique = true, nullable = false)
    private Feature feature;

    @ManyToOne
    @JoinColumn(name = "municipio_id", nullable = false)
    private Municipio municipio;

    // Número máximo de bicicletas que admite la estación.
    private int capacidad;

    public Long getId() {
        return id;
    }

    public Feature getFeature() {
        return feature;
    }

    public void setFeature(Feature feature) {
        this.feature = feature;
    }

    public Municipio getMunicipio() {
        return municipio;
    }

    public void setMunicipio(Municipio municipio) {
        this.municipio = municipio;
    }

    public int getCapacidad() {
        return capacidad;
    }

    public void setCapacidad(int capacidad) {
        this.capacidad = capacidad;
    }
}
