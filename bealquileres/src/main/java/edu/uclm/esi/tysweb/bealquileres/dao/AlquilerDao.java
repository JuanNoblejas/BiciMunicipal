package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

public interface AlquilerDao extends JpaRepository<Alquiler, Long> {

    // RN-ALQ-02: ¿el ciudadano tiene alguna bicicleta sin devolver?
    boolean existsByEmailCiudadanoAndHoraFinIsNull(String emailCiudadano);

    // ¿La bicicleta está alquilada ahora mismo?
    boolean existsByVehiculoAndHoraFinIsNull(Vehiculo vehiculo);

    // Bicicletas que van de camino a una estación: ocupan un hueco en ella
    // cuando lleguen (RN-EST-03).
    long countByEstacionDestinoAndHoraFinIsNull(Estacion estacion);

    // Alquileres en curso (para volver a enviarlos al simulador si se reinicia).
    List<Alquiler> findByHoraFinIsNull();
}
