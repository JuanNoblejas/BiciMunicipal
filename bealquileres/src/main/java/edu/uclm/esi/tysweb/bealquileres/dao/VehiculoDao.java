package edu.uclm.esi.tysweb.bealquileres.dao;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Compra;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

public interface VehiculoDao extends JpaRepository<Vehiculo, Long> {

    // Bicicletas que se pueden prerreservar (RN-COM-01 y RN-COM-02):
    // las que no tienen municipio y las de prerreservas que ya han caducado
    // (su hora de prerreserva es anterior a "limite", es decir, hace más de 30 min).
    @Query("SELECT v FROM Vehiculo v WHERE v.municipio IS NULL "
            + "OR (v.horaPrerreserva IS NOT NULL AND v.horaPrerreserva < :limite) "
            + "ORDER BY v.id")
    List<Vehiculo> findLibres(@Param("limite") LocalDateTime limite);

    // Bicicletas de una compra.
    List<Vehiculo> findByCompra(Compra compra);

    // Bicicletas asignadas definitivamente a un municipio (sin prerreserva pendiente).
    List<Vehiculo> findByMunicipioAndHoraPrerreservaIsNullOrderById(Municipio municipio);

    // Número de bicicletas que hay en una estación (para no superar su capacidad).
    long countByEstacion(Estacion estacion);

    // Alquilar, paso 3: bicicletas activas de una estación (RN-BIC-04, RN-ALQ-01).
    List<Vehiculo> findByEstacionAndActivoTrueOrderById(Estacion estacion);
}
