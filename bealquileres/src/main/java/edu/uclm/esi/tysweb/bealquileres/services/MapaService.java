package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dto.MapaDto;
import edu.uclm.esi.tysweb.bealquileres.http.VehiculoSimulador;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

@Service
public class MapaService {
    @Autowired
    private simuladorClient simuladorClient;
    @Autowired
    private MunicipioDao municipioDao;
    @Autowired
    private FeatureDao featureDao;
    @Autowired
    private EstacionService estacionService;

    public List<VehiculoSimulador> getVehiculos(String city){
      return this.simuladorClient.getVehiculos(city);
    }

    /**
     * Caso de uso Consultar mapa: todo lo que necesita el mapa de feayto.
     *  3. Centro del municipio y sus estaciones (de la base de datos de alquileres).
     *  4. Ubicación de las bicicletas, que se pide al simulador.
     * Escenario alternativo: si el simulador no responde, se envía el mapa sin
     * bicicletas en circulación y con simuladorDisponible = false.
     */
    public MapaDto getMapa(String nombreMunicipio) {
        Municipio municipio = this.municipioDao.findByName(nombreMunicipio);
        if (municipio == null)
            return null;

        // Centro del mapa: el que indicó el empleado al registrarse o, si no es
        // válido (null o 0,0), la media de las coordenadas de los puntos de interés.
        Double latitud = municipio.getLatitude();
        Double longitud = municipio.getLongitude();
        if (latitud == null || longitud == null || (latitud == 0 && longitud == 0)) {
            latitud = this.featureDao.mediaLatitud(municipio);
            longitud = this.featureDao.mediaLongitud(municipio);
        }

        List<VehiculoSimulador> bicicletas;
        boolean simuladorDisponible = true;
        try {
            bicicletas = this.simuladorClient.getVehiculos(nombreMunicipio);
        } catch (ResponseStatusException e) {
            bicicletas = List.of();
            simuladorDisponible = false;
        }

        return new MapaDto("mapa", municipio.getName(), latitud, longitud,
                this.estacionService.getEstacionesDe(municipio), bicicletas, simuladorDisponible);
    }
}
