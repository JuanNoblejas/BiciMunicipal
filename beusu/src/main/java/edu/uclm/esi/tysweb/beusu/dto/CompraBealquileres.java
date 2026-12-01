package edu.uclm.esi.tysweb.beusu.dto;

// Datos de una compra de bicicletas que devuelve bealquileres.
public record CompraBealquileres(String id, String municipio, int cantidad, long importe,
        String estado, boolean caducada) {
}
