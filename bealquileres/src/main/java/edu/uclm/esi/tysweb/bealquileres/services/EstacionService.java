package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.CrearEstacionRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.PuntoDeInteresDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UserSessionDto;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

@Service
public class EstacionService {

    private final UserClient userClient;
    private final MunicipioDao municipioDao;
    private final FeatureDao featureDao;
    private final EstacionDao estacionDao;
    private final VehiculoDao vehiculoDao;

    public EstacionService(UserClient userClient, MunicipioDao municipioDao,
                           FeatureDao featureDao, EstacionDao estacionDao,
                           VehiculoDao vehiculoDao) {
        this.vehiculoDao = vehiculoDao;
        this.userClient = userClient;
        this.municipioDao = municipioDao;
        this.featureDao = featureDao;
        this.estacionDao = estacionDao;
    }

    // Busca puntos de interés del municipio del empleado por el nombre de la calle,
    // para que pueda elegir dónde poner la estación (paso 1).
    @Transactional(readOnly = true)
    public List<PuntoDeInteresDto> buscarPuntos(String sessionToken, String calle) {
        Municipio municipio = this.municipioDelEmpleado(sessionToken);
        if (calle == null || calle.trim().length() < 3)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Escribe al menos 3 letras del nombre de la calle");
        return this.featureDao
                .findTop50ByMunicipioAndNameContainingIgnoreCaseOrderByNameAsc(municipio, calle.trim())
                .stream()
                .map(f -> new PuntoDeInteresDto(f.getId(), f.getName(), f.getNumber(),
                        f.getZipCode(), f.getLatitude(), f.getLongitude()))
                .toList();
    }

    /**
     * Caso de uso Ubicar estación.
     *  1. El empleado selecciona un punto de interés e indica la capacidad.
     *  2. Se comprueba que el punto pertenece al municipio del empleado (RN-EST-01).
     *  3. Se guarda la estación con su capacidad (RN-EST-02).
     */
    @Transactional
    public EstacionDto crear(String sessionToken, CrearEstacionRequest request) {
        Municipio municipio = this.municipioDelEmpleado(sessionToken);

        if (request == null || request.idPuntoDeInteres() == null || request.capacidad() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Indica el punto de interés y la capacidad");
        if (request.capacidad() < 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La capacidad debe ser al menos de 1 bicicleta");

        Feature feature = this.featureDao.findById(request.idPuntoDeInteres())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe ese punto de interés"));

        // RN-EST-01: el punto debe pertenecer al municipio del empleado.
        if (!feature.getMunicipio().getId().equals(municipio.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Ese punto de interés no pertenece a tu municipio");

        if (this.estacionDao.existsByFeature(feature))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya hay una estación en ese punto de interés");

        Estacion estacion = new Estacion();
        estacion.setFeature(feature);
        estacion.setMunicipio(municipio);
        estacion.setCapacidad(request.capacidad());
        estacion = this.estacionDao.save(estacion);
        return toDto(estacion);
    }

    // Estaciones del municipio del empleado.
    @Transactional(readOnly = true)
    public List<EstacionDto> getEstaciones(String sessionToken) {
        Municipio municipio = this.municipioDelEmpleado(sessionToken);
        return this.estacionDao.findByMunicipio(municipio).stream()
                .map(this::toDto)
                .toList();
    }

    // Estaciones de un municipio, con sus bicicletas (lo usa el mapa).
    @Transactional(readOnly = true)
    public List<EstacionDto> getEstacionesDe(Municipio municipio) {
        return this.estacionDao.findByMunicipio(municipio).stream()
                .map(this::toDto)
                .toList();
    }

    // Comprueba el token con beusu y devuelve el municipio del empleado.
    // RN-MUN-01: sus puntos de interés tienen que estar cargados (si no, 409).
    private Municipio municipioDelEmpleado(String sessionToken) {
        UserSessionDto empleado = this.userClient.validarEmpleado(sessionToken);
        Municipio municipio = this.municipioDao.findByName(empleado.municipio());
        if (municipio == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Primero hay que cargar los puntos de interés de tu municipio");
        return municipio;
    }

    private EstacionDto toDto(Estacion estacion) {
        Feature f = estacion.getFeature();
        return new EstacionDto(estacion.getId(), f.getName() + ", " + f.getNumber(),
                f.getLatitude(), f.getLongitude(), estacion.getCapacidad(),
                this.vehiculoDao.countByEstacion(estacion));
    }
}
