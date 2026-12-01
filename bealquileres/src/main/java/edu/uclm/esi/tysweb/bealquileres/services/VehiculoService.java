package edu.uclm.esi.tysweb.bealquileres.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dao.AlquilerDao;
import edu.uclm.esi.tysweb.bealquileres.dao.CompraDao;
import edu.uclm.esi.tysweb.bealquileres.dao.EstacionDao;
import edu.uclm.esi.tysweb.bealquileres.dto.BicicletaMunicipioDto;
import edu.uclm.esi.tysweb.bealquileres.dto.GestionarVehiculoRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.UbicarVehiculosRequest;
import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import edu.uclm.esi.tysweb.bealquileres.dao.MunicipioDao;
import edu.uclm.esi.tysweb.bealquileres.dao.VehiculoDao;
import edu.uclm.esi.tysweb.bealquileres.dto.CompraDto;
import edu.uclm.esi.tysweb.bealquileres.dto.UserSessionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.model.Compra;
import edu.uclm.esi.tysweb.bealquileres.model.EstadoCompra;
import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VehiculoService {

    // RN-COM-04: cada bicicleta cuesta 1200 euros.
    public static final long PRECIO_BICICLETA = 1200;

    @Autowired
    private VehiculoDao dao;
    @Autowired
    private UserClient userClient;
    @Autowired
    private MunicipioDao municipioDao;
    @Autowired
    private CompraDao compraDao;
    @Autowired
    private EstacionDao estacionDao;
    @Autowired
    private AlquilerDao alquilerDao;

    // RN-COM-02: la prerreserva dura 30 minutos (valor configurable).
    @Value("${bealquileres.prerreserva.minutos:30}")
    private int minutosPrerreserva;

    public void createVehicles(Integer numberOfVehicles) {
        List<Vehiculo> vehiculos = new ArrayList<>();
        for (int i=0; i<numberOfVehicles; i++)
            vehiculos.add(new Vehiculo());
        this.dao.saveAll(vehiculos);
    }

    public List<VehiculoDto> getVehiculos() {
        return this.dao.findAll().stream()
            .map(v -> new VehiculoDto(v.getId(), v.getMatricula(),
                v.getLatitud(), v.getLongitud(), v.getDistanciaTotal(), v.getBateria(),
                v.getActivo(), v.getMunicipio() == null ? null : v.getMunicipio().getName()
                )).toList();
    }

    public long getPrecio() {
        return PRECIO_BICICLETA;
    }

    /**
     * Comprar bicicletas, pasos 1 a 4 (prerreserva).
     *  2. Comprobar que hay suficientes bicicletas sin municipio (RN-COM-01).
     *  3. Obtener de beusu el municipio del empleado (apartado 9.1).
     *  4. Prerreservarlas temporalmente para el municipio (RN-COM-02).
     * Concurrencia (RC-CON-03): el controlador llama a este método desde un
     * método synchronized, así que dos prerreservas no pueden coger las mismas bicis.
     */
    @Transactional
    public CompraDto asignarVehiculos(String sessionToken, Integer cantidad) {
        UserSessionDto empleado = this.userClient.validarEmpleado(sessionToken);
        Municipio municipio = this.municipioDao.findByName(empleado.municipio());
        if (municipio == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Primero hay que cargar los puntos de interés de tu municipio");
        if (cantidad == null || cantidad < 1 || cantidad > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La cantidad tiene que estar entre 1 y 100");

        LocalDateTime ahora = LocalDateTime.now();
        List<Vehiculo> libres = this.dao.findLibres(ahora.minusMinutes(this.minutosPrerreserva));
        if (libres.size() < cantidad)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Solo hay " + libres.size() + " bicicletas disponibles");

        Compra compra = new Compra();
        compra.setMunicipio(municipio);
        compra.setEmailEmpleado(empleado.email());
        compra.setCantidad(cantidad);
        compra.setImporte(cantidad * PRECIO_BICICLETA);
        compra.setHoraPrerreserva(ahora);
        compra.setEstado(EstadoCompra.PRERRESERVADA);
        // Usamos el objeto que devuelve save (la Compra crea su id en el constructor).
        compra = this.compraDao.save(compra);

        for (Vehiculo bici : libres.subList(0, cantidad)) {
            bici.setMunicipio(municipio);
            bici.setHoraPrerreserva(ahora);
            bici.setCompra(compra);
        }
        this.dao.saveAll(libres.subList(0, cantidad));
        return toDto(compra);
    }

    // Datos de una compra del empleado. La usa feayto y también beusu, que
    // pregunta el importe antes de pedir el pago a Stripe.
    @Transactional(readOnly = true)
    public CompraDto getCompra(String sessionToken, String idCompra) {
        UserSessionDto empleado = this.userClient.validarEmpleado(sessionToken);
        Compra compra = this.findCompra(idCompra);
        if (!compra.getMunicipio().getName().equals(empleado.municipio())
                || !compra.getEmailEmpleado().equals(empleado.email()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Esa compra no es tuya");
        return toDto(compra);
    }

    /**
     * Comprar bicicletas, paso 6: el pago se ha confirmado y las bicicletas quedan
     * asignadas definitivamente al municipio (RN-COM-03). Solo lo llama beusu
     * (el controlador comprueba la clave compartida entre backends).
     */
    @Transactional
    public CompraDto confirmarCompra(String idCompra) {
        Compra compra = this.findCompra(idCompra);
        if (compra.getEstado() == EstadoCompra.PAGADA)
            return toDto(compra);

        // Si la prerreserva caducó y otra compra se llevó alguna de sus bicicletas,
        // ya no se pueden asignar todas.
        List<Vehiculo> bicis = this.dao.findByCompra(compra);
        if (bicis.size() < compra.getCantidad())
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La prerreserva caducó y sus bicicletas ya no están disponibles");

        for (Vehiculo bici : bicis)
            bici.setHoraPrerreserva(null);   // ya no es provisional: asignada
        this.dao.saveAll(bicis);
        compra.setEstado(EstadoCompra.PAGADA);
        compra = this.compraDao.save(compra);
        return toDto(compra);
    }

    // Ubicar bicicletas, paso 1: bicicletas asignadas al municipio del empleado.
    @Transactional(readOnly = true)
    public List<BicicletaMunicipioDto> getMisVehiculos(String sessionToken) {
        Municipio municipio = this.municipioDelEmpleado(sessionToken);
        return this.dao.findByMunicipioAndHoraPrerreservaIsNullOrderById(municipio).stream()
                .map(this::toBicicletaDto)
                .toList();
    }

    /**
     * Caso de uso Gestionar bicicleta.
     *  1. El empleado selecciona una bicicleta (debe pertenecer a su municipio).
     *  2. Modifica su estado (activa / no activa) y, si procede, una observación.
     *  3. bealquileres actualiza la información.
     * RN-BIC-04: una bicicleta no activa no se ofrecerá para alquilar.
     */
    @Transactional
    public BicicletaMunicipioDto gestionarVehiculo(String sessionToken, Long id,
                                                  GestionarVehiculoRequest request) {
        Municipio municipio = this.municipioDelEmpleado(sessionToken);
        if (request == null || request.activo() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Indica si la bicicleta está activa o no");
        String observacion = request.observacion() == null ? null : request.observacion().trim();
        if (observacion != null && observacion.length() > 255)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La observación no puede tener más de 255 caracteres");

        Vehiculo bici = this.dao.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe la bicicleta " + id));
        // Precondición: la bicicleta pertenece al municipio del empleado.
        if (bici.getMunicipio() == null || !bici.getMunicipio().getId().equals(municipio.getId())
                || bici.getHoraPrerreserva() != null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "La bicicleta " + bici.getMatricula() + " no pertenece a tu municipio");

        bici.setActivo(request.activo());
        bici.setObservacion(observacion == null || observacion.isEmpty() ? null : observacion);
        bici = this.dao.save(bici);
        return this.toBicicletaDto(bici);
    }

    private BicicletaMunicipioDto toBicicletaDto(Vehiculo v) {
        return new BicicletaMunicipioDto(v.getId(), v.getMatricula(), v.getBateria(),
                v.getActivo(),
                v.getEstacion() == null ? null : v.getEstacion().getId(),
                v.getEstacion() == null ? null
                        : v.getEstacion().getFeature().getName() + ", "
                          + v.getEstacion().getFeature().getNumber(),
                v.getLatitud(), v.getLongitud(), v.getObservacion());
    }

    /**
     * Caso de uso Ubicar bicicletas.
     *  4. Comprobar que las bicicletas son del municipio y que la estación tiene
     *     capacidad suficiente (RN-EST-02, RN-EST-03).
     *  5. Actualizar la ubicación de las bicicletas con las coordenadas de la estación.
     * Concurrencia (RC-CON-02): el controlador llama a este método desde un método
     * synchronized, así que dos ubicaciones simultáneas no pueden superar la capacidad.
     */
    @Transactional
    public List<BicicletaMunicipioDto> ubicarVehiculos(String sessionToken, UbicarVehiculosRequest request) {
        Municipio municipio = this.municipioDelEmpleado(sessionToken);
        if (request == null || request.idEstacion() == null
                || request.idsVehiculos() == null || request.idsVehiculos().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Elige una estación y al menos una bicicleta");

        Estacion estacion = this.estacionDao.findById(request.idEstacion())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe esa estación"));
        if (!estacion.getMunicipio().getId().equals(municipio.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Esa estación no es de tu municipio");

        // Las bicicletas tienen que estar asignadas definitivamente a este municipio.
        List<Vehiculo> bicis = new ArrayList<>();
        for (Long id : request.idsVehiculos()) {
            Vehiculo bici = this.dao.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "No existe la bicicleta " + id));
            if (bici.getMunicipio() == null || !bici.getMunicipio().getId().equals(municipio.getId())
                    || bici.getHoraPrerreserva() != null)
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "La bicicleta " + bici.getMatricula() + " no está asignada a tu municipio");
            // Una bicicleta alquilada está circulando: no se puede ubicar hasta que llegue.
            if (this.alquilerDao.existsByVehiculoAndHoraFinIsNull(bici))
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "La bicicleta " + bici.getMatricula() + " está alquilada");
            bicis.add(bici);
        }

        // RN-EST-03: no se puede superar la capacidad. Las bicicletas que ya estaban
        // en esta estación no ocupan un hueco nuevo; las alquiladas que vienen hacia
        // ella sí cuentan, porque ocuparán su hueco al llegar.
        long nuevas = bicis.stream()
                .filter(b -> b.getEstacion() == null || !b.getEstacion().getId().equals(estacion.getId()))
                .count();
        long ocupadas = this.dao.countByEstacion(estacion)
                + this.alquilerDao.countByEstacionDestinoAndHoraFinIsNull(estacion);
        long huecos = estacion.getCapacidad() - ocupadas;
        if (nuevas > huecos)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La estación solo tiene " + huecos + " huecos libres (capacidad "
                    + estacion.getCapacidad() + ")");

        // Paso 5: las bicicletas toman las coordenadas de la estación.
        for (Vehiculo bici : bicis) {
            bici.setEstacion(estacion);
            bici.setLatitud(estacion.getFeature().getLatitude());
            bici.setLongitud(estacion.getFeature().getLongitude());
        }
        this.dao.saveAll(bicis);
        return this.getMisVehiculos(sessionToken);
    }

    // Comprueba el token con beusu y devuelve el municipio del empleado, que debe
    // tener sus puntos de interés cargados.
    private Municipio municipioDelEmpleado(String sessionToken) {
        UserSessionDto empleado = this.userClient.validarEmpleado(sessionToken);
        Municipio municipio = this.municipioDao.findByName(empleado.municipio());
        if (municipio == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Primero hay que cargar los puntos de interés de tu municipio");
        return municipio;
    }

    private Compra findCompra(String idCompra) {
        return this.compraDao.findById(idCompra == null ? "" : idCompra)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe esa compra"));
    }

    private CompraDto toDto(Compra compra) {
        boolean caducada = compra.getEstado() == EstadoCompra.PRERRESERVADA
                && compra.getHoraPrerreserva().plusMinutes(this.minutosPrerreserva)
                        .isBefore(LocalDateTime.now());
        return new CompraDto(compra.getId(), compra.getMunicipio().getName(),
                compra.getCantidad(), compra.getImporte(), compra.getHoraPrerreserva(),
                compra.getEstado().name(), caducada);
    }
}
