package edu.uclm.esi.tysweb.bealquileres.http;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import edu.uclm.esi.tysweb.bealquileres.dto.MunicipioDto;
import edu.uclm.esi.tysweb.bealquileres.services.MunicipioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/municipios")
@CrossOrigin("*")
@Tag(
    name = "Municipios",
    description = "Operaciones relacionadas con la gestión de municipios por parte de los ayuntamientos"
)
public class MunicipioController {

    private final MunicipioService municipioService;

    public MunicipioController(MunicipioService municipioService) {
        this.municipioService = municipioService;
    }
    @GetMapping("/getNumeroDeDirecciones") @Operation(summary = "Devuelve el número de direcciones del municipio pasado como parámetro")
    public Integer getNumeroDeCalles(@RequestParam @Parameter(description = "Nombre de la ciudad") String municipio) {
        return this.municipioService.getNumeroDeDirecciones(municipio);
    }

    // Caso de uso Especificar municipio. El municipio no se recibe del frontend:
    // bealquileres lo obtiene de beusu a partir del token (apartado 9.1).
    @PostMapping("/load")
    @Operation(summary = "Carga en la base de datos los puntos de interés del municipio del empleado")
    public MunicipioDto load(@RequestHeader(value = "sessionToken", required = false)
                             @Parameter(description = "Token de sesión devuelto por beusu") String sessionToken) {
        try {
            return municipioService.load(sessionToken);
        } catch (DataIntegrityViolationException e) {
            // Dos cargas simultáneas del mismo municipio: la base de datos rechaza
            // la segunda porque el nombre del municipio es único (libro, Figura 352).
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Los puntos de interés de este municipio ya están cargados");
        }
    }

    @GetMapping("/getMunicipio")
    @Operation(summary = "Indica si el municipio del empleado tiene sus puntos de interés cargados")
    public MunicipioDto getMunicipio(@RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return municipioService.getMunicipio(sessionToken);
    }
}
