package edu.uclm.esi.tysweb.bealquileres.http;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.bealquileres.services.MapaService;
import edu.uclm.esi.tysweb.bealquileres.http.VehiculoSimulador;

import java.util.List;


@RestController
@RequestMapping("/mapa")
@CrossOrigin("*")
public class MapaController{
    @Autowired
    private MapaService mapaService;
    @GetMapping("/getVehiculos/{city}")
        public List<VehiculoSimulador> getVehiculos(@PathVariable("city") String city){
            return this.mapaService.getVehiculos(city);
    }
       


}
