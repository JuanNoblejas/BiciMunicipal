package edu.uclm.esi.tysweb.bealquileres.services;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.FeatureDao;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dto.MunicipioDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UserSessionDto;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;

@Service
public class MunicipioService {

    // Número de direcciones que se piden a idee.es en cada petición.
    private static final int TAMANO_PAGINA = 5000;

    private final CartoCiudadClient cartoCiudadClient;
    private final MunicipioDao dao;
    private final FeatureDao featureDao;
    private final UserClient userClient;

    public MunicipioService(CartoCiudadClient cartoCiudadClient, MunicipioDao dao,
                            FeatureDao featureDao, UserClient userClient) {
        this.cartoCiudadClient = cartoCiudadClient;
        this.dao = dao;
        this.featureDao = featureDao;
        this.userClient = userClient;
    }

    /**
     * Caso de uso Especificar municipio.
     *  1. El empleado solicita cargar los puntos de interés de su municipio.
     *  2. bealquileres obtiene de beusu el municipio del empleado (apartado 9.1).
     *  3. bealquileres pide a idee.es los puntos de interés y los almacena.
     *
     * @Transactional hace que la carga sea "todo o nada": si idee.es falla a mitad,
     * no queda ningún punto de interés guardado a medias (RC-REL-01).
     */
    @Transactional
    public MunicipioDto load(String sessionToken) {
        // Escenario alternativo 1: token no válido -> 401 (lo lanza UserClient).
        UserSessionDto empleado = this.userClient.validarEmpleado(sessionToken);

        // Escenario alternativo 2: el municipio ya está cargado -> 409.
        if (this.dao.findByName(empleado.municipio()) != null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Los puntos de interés de " + empleado.municipio() + " ya están cargados");

        int total = this.cartoCiudadClient.getNumeroDeDirecciones(empleado.municipio());
        if (total == 0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "idee.es no tiene puntos de interés para " + empleado.municipio());

        Municipio municipio = new Municipio();
        municipio.setName(empleado.municipio());
        municipio.setLatitude(empleado.latitud());
        municipio.setLongitude(empleado.longitud());
        // Usamos el objeto que devuelve save: es el que queda asociado a la base de
        // datos y al que deben apuntar los puntos de interés.
        municipio = this.dao.save(municipio);

        // Se piden las direcciones por páginas, como el load(offset, limit) original.
        for (int offset = 0; offset < total; offset += TAMANO_PAGINA) {
            List<Feature> features = this.cartoCiudadClient.load(municipio, offset, TAMANO_PAGINA);
            this.featureDao.saveAll(features);
        }
        return new MunicipioDto(municipio.getName(), true, total,
                municipio.getLatitude(), municipio.getLongitude());
    }

    // Indica al frontend si el municipio del empleado ya tiene sus puntos de interés.
    public MunicipioDto getMunicipio(String sessionToken) {
        UserSessionDto empleado = this.userClient.validarEmpleado(sessionToken);
        Municipio municipio = this.dao.findByName(empleado.municipio());
        if (municipio == null)
            return new MunicipioDto(empleado.municipio(), false, 0,
                    empleado.latitud(), empleado.longitud());
        return new MunicipioDto(municipio.getName(), true,
                this.featureDao.countByMunicipio(municipio),
                municipio.getLatitude(), municipio.getLongitude());
    }

    public Integer getNumeroDeDirecciones(String municipio) {
        return this.cartoCiudadClient.getNumeroDeDirecciones(municipio);
    }
}
