package edu.uclm.esi.tysweb.bealquileres.http;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dto.CrearEstacionRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionDto;
import edu.uclm.esi.tysweb.bealquileres.dto.PuntoDeInteresDto;
import edu.uclm.esi.tysweb.bealquileres.services.EstacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/estaciones")
@CrossOrigin("*")
@Tag(
    name = "Estaciones",
    description = "Estaciones de recarga de bicicletas de cada municipio"
)
public class EstacionController {

    private final EstacionService service;

    public EstacionController(EstacionService service) {
        this.service = service;
    }

    @GetMapping("/buscarPuntos")
    @Operation(summary = "Busca puntos de interés del municipio del empleado por el nombre de la calle")
    public List<PuntoDeInteresDto> buscarPuntos(
            @RequestHeader(value = "sessionToken", required = false) String sessionToken,
            @RequestParam(required = false) String calle) {
        return this.service.buscarPuntos(sessionToken, calle);
    }

    // Caso de uso Ubicar estación.
    @PostMapping("/crear")
    @Operation(summary = "Crea una estación de recarga en un punto de interés del municipio del empleado")
    public EstacionDto crear(
            @RequestHeader(value = "sessionToken", required = false) String sessionToken,
            @RequestBody(required = false) CrearEstacionRequest request) {
        try {
            return this.service.crear(sessionToken, request);
        } catch (DataIntegrityViolationException e) {
            // Dos peticiones simultáneas para el mismo punto: la base de datos rechaza
            // la segunda porque feature_id es único (libro, Figura 352).
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya hay una estación en ese punto de interés");
        }
    }

    @GetMapping("/getEstaciones")
    @Operation(summary = "Estaciones del municipio del empleado")
    public List<EstacionDto> getEstaciones(
            @RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return this.service.getEstaciones(sessionToken);
    }
}
