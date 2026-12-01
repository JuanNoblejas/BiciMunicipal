package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

public interface EstacionDao extends JpaRepository<Estacion, Long> {

    // Estaciones de un municipio.
    List<Estacion> findByMunicipio(Municipio municipio);

    // ¿Hay ya una estación en este punto de interés?
    boolean existsByFeature(Feature feature);
}
