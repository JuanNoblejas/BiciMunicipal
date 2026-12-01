package edu.uclm.esi.tysweb.bealquileres.http;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.bealquileres.dto.AlquilarRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.AlquilerDto;
import edu.uclm.esi.tysweb.bealquileres.dto.DejarRequest;
import edu.uclm.esi.tysweb.bealquileres.dto.EstacionCercanaDto;
import edu.uclm.esi.tysweb.bealquileres.services.AlquilerService;

// Caso de uso Alquilar (lo usa feusu, el frontend del ciudadano).
@RestController
@RequestMapping("/api/alquileres")
@CrossOrigin("*")
public class AlquilerController {

    @Autowired
    private AlquilerService service;

    // Clave secreta que comparten los backends (la misma que usa beusu).
    @Value("${bealquileres.clave-backends}")
    private String claveBackends;

    // Pasos 2 y 3: estación en la que está el ciudadano (según sus coordenadas)
    // y bicicletas que puede alquilar en ella.
    @GetMapping("/estacionCercana")
    public EstacionCercanaDto estacionCercana(
            @RequestParam(required = false) Double latitud,
            @RequestParam(required = false) Double longitud,
            @RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return this.service.estacionCercana(sessionToken, latitud, longitud);
    }

    // Pasos 4 a 8. synchronized, como en Comprar y Ubicar bicicletas: los alquileres
    // se atienden de uno en uno, así dos ciudadanos no pueden alquilar a la vez la
    // misma bicicleta (RC-CON-01). La transacción termina dentro de service.alquilar,
    // así que el siguiente ya ve la bicicleta fuera de la estación.
    @PostMapping("/alquilar")
    public synchronized AlquilerDto alquilar(
            @RequestBody(required = false) AlquilarRequest request,
            @RequestHeader(value = "sessionToken", required = false) String sessionToken) {
        return this.service.alquilar(sessionToken, request);
    }

    // Caso de uso Dejar: lo llama el SIMULADOR cuando la bicicleta llega a su destino
    // (RN-ALQ-03). Como confirmarCompra, va protegida con la clave que comparten los
    // backends: ni el ciudadano ni nadie más puede "devolver" una bicicleta sin que
    // haya llegado.
    @PostMapping("/dejar/{idAlquiler}")
    public AlquilerDto dejar(@PathVariable Long idAlquiler,
                             @RequestBody(required = false) DejarRequest request,
                             @RequestHeader(value = "Authorization", required = false) String authorization) {
        if (authorization == null || !authorization.equals("Bearer " + this.claveBackends))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el simulador puede registrar la devolución de una bicicleta");
        return this.service.dejar(idAlquiler, request);
    }
}
