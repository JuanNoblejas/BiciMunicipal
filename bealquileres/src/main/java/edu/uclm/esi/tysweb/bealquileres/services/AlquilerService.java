package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.AlquilerDao;
import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.AlquilarRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.AlquilerDto;
import edu.uclm.esi.tysweb.bealquileres.dto.BicicletaDisponibleDto;
import edu.uclm.esi.tysweb.bealquileres.dto.DejarRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionCercanaDto;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UserSessionDto;
import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.model.Feature;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

/**
 * Caso de uso Alquilar (enunciado 6.2.2).
 *  2. Con la localización del ciudadano se determina la estación en la que está.
 *  3. Se muestran sus bicicletas activas con su batería.
 *  4. El ciudadano elige una bicicleta (y la estación a la que va).
 *  5. Se comprueba que ha pagado el alta y que ha devuelto todas las bicicletas.
 *  6. Se libera la bicicleta.
 *  8. Se pide al simulador que simule la ruta.
 */
@Service
public class AlquilerService {

    // RN-BIC-01: con la batería al 100 % la autonomía es de 50 km.
    public static final double AUTONOMIA_KM = 50;

    private final UserClient userClient;
    private final simuladorClient simuladorClient;
    private final EstacionDao estacionDao;
    private final VehiculoDao vehiculoDao;
    private final AlquilerDao alquilerDao;

    // Distancia máxima a la que puede estar el ciudadano de una estación para
    // considerar que "se encuentra" en ella (paso 2). Configurable.
    @Value("${bealquileres.alquiler.distancia-maxima-metros:100}")
    private double distanciaMaximaMetros;

    public AlquilerService(UserClient userClient, simuladorClient simuladorClient,
                           EstacionDao estacionDao, VehiculoDao vehiculoDao, AlquilerDao alquilerDao) {
        this.userClient = userClient;
        this.simuladorClient = simuladorClient;
        this.estacionDao = estacionDao;
        this.vehiculoDao = vehiculoDao;
        this.alquilerDao = alquilerDao;
    }

    // Pasos 2 y 3. Se busca entre las estaciones de TODOS los municipios, porque el
    // ciudadano puede alquilar en cualquiera (RN-CIU-01).
    @Transactional(readOnly = true)
    public EstacionCercanaDto estacionCercana(String sessionToken, Double latitud, Double longitud) {
        this.userClient.validarCiudadano(sessionToken);
        if (latitud == null || longitud == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Faltan las coordenadas");

        Estacion masCercana = null;
        double menorDistancia = Double.MAX_VALUE;
        for (Estacion estacion : this.estacionDao.findAll()) {
            Feature f = estacion.getFeature();
            double d = distanciaMetros(latitud, longitud, f.getLatitude(), f.getLongitude());
            if (d < menorDistancia) {
                menorDistancia = d;
                masCercana = estacion;
            }
        }
        if (masCercana == null || menorDistancia > this.distanciaMaximaMetros)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No estás en ninguna estación de recarga (la más cercana está a "
                    + (masCercana == null ? "-" : Math.round(menorDistancia) + " m") + ")");

        // Paso 3: solo las bicicletas activas que están en la estación (RN-BIC-04, RN-ALQ-01).
        List<BicicletaDisponibleDto> bicicletas = this.vehiculoDao
                .findByEstacionAndActivoTrueOrderById(masCercana).stream()
                .map(v -> new BicicletaDisponibleDto(v.getId(), v.getMatricula(), v.getBateriaActual(),
                        Math.round(v.getBateriaActual() * AUTONOMIA_KM) / 100.0))
                .toList();

        // Destinos posibles: las otras estaciones del mismo municipio con hueco.
        Estacion origen = masCercana;
        List<EstacionDto> destinos = this.estacionDao.findByMunicipio(origen.getMunicipio()).stream()
                .filter(e -> !e.getId().equals(origen.getId()))
                .filter(e -> this.huecosLibres(e) > 0)
                .map(this::toDto)
                .toList();

        return new EstacionCercanaDto(origen.getMunicipio().getName(), this.toDto(origen),
                Math.round(menorDistancia), bicicletas, destinos);
    }

    /**
     * Pasos 4 a 8. El controlador lo llama desde un método synchronized: si dos
     * ciudadanos piden la misma bicicleta a la vez, el segundo ya verá que no está
     * en la estación y recibirá un 409 (RC-CON-01).
     * Todo va en una transacción: si el simulador falla al final, se deshace el
     * alquiler y la bicicleta vuelve a estar en su estación (RC-REL-01).
     */
    @Transactional
    public AlquilerDto alquilar(String sessionToken, AlquilarRequest request) {
        UserSessionDto ciudadano = this.userClient.validarCiudadano(sessionToken);
        if (request == null || request.idBicicleta() == null || request.idEstacionDestino() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Elige una bicicleta y la estación a la que vas");

        // Paso 5 (RN-ALQ-02): pago único de 100 euros y ninguna bicicleta sin devolver.
        if (!ciudadano.pagado())
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Antes de alquilar tienes que pagar el alta de 100 €");
        if (this.alquilerDao.existsByEmailCiudadanoAndHoraFinIsNull(ciudadano.email()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Tienes una bicicleta sin devolver: no puedes alquilar otra hasta que llegue a su destino");

        Vehiculo bici = this.vehiculoDao.findById(request.idBicicleta())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe la bicicleta " + request.idBicicleta()));
        // RN-ALQ-01 y RN-BIC-04: tiene que estar en una estación y activa.
        if (bici.getEstacion() == null || !Boolean.TRUE.equals(bici.getActivo()))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La bicicleta " + bici.getMatricula() + " ya no está disponible");
        Estacion origen = bici.getEstacion();

        Estacion destino = this.estacionDao.findById(request.idEstacionDestino())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe la estación de destino"));
        if (destino.getId().equals(origen.getId()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La estación de destino tiene que ser distinta de la de origen");
        if (!destino.getMunicipio().getId().equals(origen.getMunicipio().getId()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La estación de destino tiene que estar en el mismo municipio");
        // RN-EST-03: al llegar no se puede superar la capacidad del destino.
        if (this.huecosLibres(destino) <= 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La estación de destino está llena; elige otra");

        // Paso 6: la bicicleta sale de la estación y queda alquilada.
        Alquiler alquiler = new Alquiler();
        alquiler.setEmailCiudadano(ciudadano.email());
        alquiler.setVehiculo(bici);
        alquiler.setEstacionOrigen(origen);
        alquiler.setEstacionDestino(destino);
        alquiler.setHoraInicio(LocalDateTime.now());
        alquiler = this.alquilerDao.save(alquiler);
        // Sale con la batería que haya cargado en la estación (RN-BIC-03).
        bici.setBateria(bici.getBateriaActual());
        bici.setEstacion(null);
        bici.setHoraLlegada(null);
        this.vehiculoDao.save(bici);

        // Paso 8: el simulador mueve la bicicleta. Si falla, lanza un 502 y la
        // transacción se deshace entera.
        this.simuladorClient.simularAlquiler(alquiler.getId(), bici.getId(),
                origen.getMunicipio().getName(),
                origen.getFeature().getId(), destino.getFeature().getId(), bici.getBateria());

        return new AlquilerDto(alquiler.getId(), bici.getId(), bici.getMatricula(), bici.getBateria(),
                this.direccion(origen), this.direccion(destino), alquiler.getHoraInicio());
    }

    /**
     * Caso de uso Dejar (enunciado 6.3.2). Lo dispara el simulador, no el ciudadano
     * (RN-ALQ-03):
     *  1. La bicicleta llega a la estación de destino.
     *  2. El simulador informa a bealquileres.
     *  3. Se registra que el ciudadano ha devuelto la bicicleta: el alquiler se
     *     cierra y la bicicleta queda en la estación de destino con la batería
     *     que le ha dejado el simulador (RN-BIC-02).
     * Se puede llamar varias veces (el simulador reintenta si no le contestamos):
     * si el alquiler ya estaba cerrado, no se cambia nada.
     */
    @Transactional
    public AlquilerDto dejar(Long idAlquiler, DejarRequest request) {
        Alquiler alquiler = this.alquilerDao.findById(idAlquiler)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe el alquiler " + idAlquiler));
        Vehiculo bici = alquiler.getVehiculo();
        Estacion destino = alquiler.getEstacionDestino();

        if (alquiler.getHoraFin() == null) {
            alquiler.setHoraFin(LocalDateTime.now());
            this.alquilerDao.save(alquiler);

            bici.setEstacion(destino);
            bici.setLatitud(destino.getFeature().getLatitude());
            bici.setLongitud(destino.getFeature().getLongitude());
            bici.setHoraLlegada(LocalDateTime.now());
            if (request != null && request.bateria() != null)
                bici.setBateria(Math.max(0, Math.min(100, request.bateria())));
            if (request != null && request.distanciaMetros() != null)
                bici.setDistanciaTotal(bici.getDistanciaTotal() + request.distanciaMetros() / 1000);
            this.vehiculoDao.save(bici);
        }
        return new AlquilerDto(alquiler.getId(), bici.getId(), bici.getMatricula(), bici.getBateria(),
                this.direccion(alquiler.getEstacionOrigen()), this.direccion(destino), alquiler.getHoraInicio());
    }

    /**
     * Si el simulador se reinicia, pierde las bicicletas que estaba moviendo y esos
     * alquileres no terminarían nunca (el ciudadano no podría volver a alquilar).
     * Por eso, cada cierto tiempo se le vuelven a enviar los alquileres en curso.
     * El simulador ignora los que ya está simulando o que ya han llegado, así que
     * normalmente no cambia nada (RC-DISP-01, RC-DISP-02).
     */
    @Scheduled(fixedDelayString = "${bealquileres.alquiler.reanudar-ms:60000}",
               initialDelayString = "${bealquileres.alquiler.reanudar-ms:60000}")
    @Transactional(readOnly = true)
    public void reanudarAlquileres() {
        for (Alquiler alquiler : this.alquilerDao.findByHoraFinIsNull()) {
            try {
                this.simuladorClient.simularAlquiler(alquiler.getId(), alquiler.getVehiculo().getId(),
                        alquiler.getEstacionOrigen().getMunicipio().getName(),
                        alquiler.getEstacionOrigen().getFeature().getId(),
                        alquiler.getEstacionDestino().getFeature().getId(),
                        alquiler.getVehiculo().getBateria());
            } catch (ResponseStatusException e) {
                // El simulador sigue sin estar disponible: se volverá a intentar.
                return;
            }
        }
    }

    // Huecos que quedan en una estación contando las bicicletas que ya están en ella
    // y las que van de camino (alquiladas con ese destino).
    private long huecosLibres(Estacion estacion) {
        return estacion.getCapacidad()
                - this.vehiculoDao.countByEstacion(estacion)
                - this.alquilerDao.countByEstacionDestinoAndHoraFinIsNull(estacion);
    }

    // Distancia en metros entre dos coordenadas (fórmula del semiverseno).
    static double distanciaMetros(double lat1, double lon1, double lat2, double lon2) {
        double radioTierra = 6371000;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return radioTierra * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private String direccion(Estacion estacion) {
        return estacion.getFeature().getName() + ", " + estacion.getFeature().getNumber();
    }

    private EstacionDto toDto(Estacion estacion) {
        Feature f = estacion.getFeature();
        return new EstacionDto(estacion.getId(), this.direccion(estacion),
                f.getLatitude(), f.getLongitude(), estacion.getCapacidad(),
                this.vehiculoDao.countByEstacion(estacion));
    }
}
