package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PathVariable;

import edu.uclm.esi.tysweb.bealquileres.dto.AsignarVehiculoRequestDto;
import edu.uclm.esi.tysweb.bealquileres.dto.BicicletaMunicipioDto;
import edu.uclm.esi.tysweb.bealquileres.dto.CompraDto;
import edu.uclm.esi.tysweb.bealquileres.dto.GestionarVehiculoRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.UbicarVehiculosRequest;
import org.springframework.web.bind.annotation.PutMapping;
import edu.uclm.esi.tysweb.bealquileres.dto.VehiculoDto;
import edu.uclm.esi.tysweb.bealquileres.services.VehiculoService;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/vehiculos")
@CrossOrigin("*")
@Tag(
    name = "Vehículos",
    description = "Operaciones relacionadas con la gestión de vehículos"
)
public class VehiculoController {

    @Autowired
    private VehiculoService service;

    // Clave secreta que comparten beusu y bealquileres (libro, capítulo 31,
    // secciones 2 y 3: proteger una operación que solo debe llamar otro backend).
    @Value("${bealquileres.clave-backends}")
    private String claveBackends;

    // Comprar bicicletas: el frontend pide el precio al cargar el componente (anexo 11.3).
    @GetMapping("/getPrecio")
    public long getPrecio() {
        return this.service.getPrecio();
    }

    // Comprar bicicletas: prerreserva temporal de bicicletas para el municipio.
    // El municipio NO se toma del cuerpo de la petición, sino de beusu (apartado 9.1).
    // synchronized (como en el libro, capítulo 22): las prerreservas se atienden de
    // una en una, así dos compras simultáneas no pueden coger las mismas bicicletas
    // (RC-CON-03). Como la transacción termina dentro de service.asignarVehiculos,
    // cuando se libera el bloqueo los cambios ya están guardados.
    @PostMapping("/asignarVehiculos")
    public synchronized CompraDto asignarVehiculos(@RequestBody(required = false) AsignarVehiculoRequestDto request,
                                 @RequestHeader(value = "sessionToken", required = false) String sessionToken){
        Integer cantidad = request == null ? null : request.cantidad();
        return this.service.asignarVehiculos(sessionToken, cantidad);
    }

    // Ubicar bicicletas, paso 1: bicicletas asignadas al municipio del empleado.
    @GetMapping("/getMisVehiculos")
    public List<BicicletaMunicipioDto> getMisVehiculos(
            @RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return this.service.getMisVehiculos(sessionToken);
    }

    // Caso de uso Ubicar bicicletas. synchronized, como asignarVehiculos: dos
    // ubicaciones simultáneas en la misma estación no pueden superar su capacidad
    // (RC-CON-02), porque se atienden de una en una y cada una ve ya guardada la anterior.
    @PostMapping("/ubicarVehiculos")
    public synchronized List<BicicletaMunicipioDto> ubicarVehiculos(
            @RequestBody(required = false) UbicarVehiculosRequest request,
            @RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return this.service.ubicarVehiculos(sessionToken, request);
    }

    // Caso de uso Gestionar bicicleta: activa / no activa y observación.
    @PutMapping("/gestionarVehiculo/{id}")
    public BicicletaMunicipioDto gestionarVehiculo(@PathVariable Long id,
            @RequestBody(required = false) GestionarVehiculoRequest request,
            @RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return this.service.gestionarVehiculo(sessionToken, id, request);
    }

    @GetMapping("/getCompra/{idCompra}")
    public CompraDto getCompra(@PathVariable String idCompra,
                               @RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return this.service.getCompra(sessionToken, idCompra);
    }

    // Comprar bicicletas, paso 6: asignación definitiva tras confirmarse el pago.
    // Solo la puede llamar beusu, que envía la clave compartida en la cabecera
    // Authorization. Así nadie puede quedarse las bicicletas sin pagar llamando a
    // esta operación directamente (anexo 11.3).
    @PostMapping("/confirmarCompra/{idCompra}")
    public CompraDto confirmarCompra(@PathVariable String idCompra,
                                     @RequestHeader(value = "Authorization", required = false) String authorization) {
        if (authorization == null || !authorization.equals("Bearer " + this.claveBackends))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo beusu puede confirmar una compra");
        return this.service.confirmarCompra(idCompra);
    }
    @PostMapping("/createVehicles")
    public void createVehicles(@RequestBody Integer numberOfVehicles) {
        if (numberOfVehicles == null || numberOfVehicles < 1 || numberOfVehicles > 1000)
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE, "Demasiados vehículos. Se admiten hasta 5");

        this.service.createVehicles(numberOfVehicles);
    }

    @GetMapping("/getVehiculos")
    private List<VehiculoDto> getVehiculos() {
        return this.service.getVehiculos();
    }
}