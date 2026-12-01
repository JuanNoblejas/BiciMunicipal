package edu.uclm.esi.tysweb.bealquileres.model;

// Estados de una compra de bicicletas (enunciado, apartado 4.4).
// Una compra PRERRESERVADA cuya hora de prerreserva tiene más de 30 minutos se
// considera caducada (RN-COM-02): sus bicicletas pueden prerreservarse de nuevo.
public enum EstadoCompra {
    PRERRESERVADA,
    PAGADA
}
