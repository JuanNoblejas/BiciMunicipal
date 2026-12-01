package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

public interface FeatureDao extends JpaRepository<Feature, String> {

    // Número de puntos de interés cargados de un municipio.
    long countByMunicipio(Municipio municipio);

    // Centro aproximado del municipio: media de las coordenadas de sus puntos de
    // interés. Se usa en el mapa si el municipio no tiene coordenadas guardadas.
    @Query("SELECT AVG(f.latitude) FROM Feature f WHERE f.municipio = :municipio")
    Double mediaLatitud(@Param("municipio") Municipio municipio);

    @Query("SELECT AVG(f.longitude) FROM Feature f WHERE f.municipio = :municipio")
    Double mediaLongitud(@Param("municipio") Municipio municipio);

    // Busca puntos de interés del municipio cuya calle contenga el texto indicado
    // (como mucho 50, ordenados por calle). Spring genera la consulta a partir
    // del nombre del método, como en el libro (Figura 363).
    List<Feature> findTop50ByMunicipioAndNameContainingIgnoreCaseOrderByNameAsc(
            Municipio municipio, String calle);
}
