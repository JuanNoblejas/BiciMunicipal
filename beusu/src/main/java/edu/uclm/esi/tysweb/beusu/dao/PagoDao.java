package edu.uclm.esi.tysweb.beusu.dao;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.beusu.model.Pago;

public interface PagoDao extends JpaRepository<Pago, String> {

    // Último pago iniciado por un usuario para una compra.
    Optional<Pago> findTopByUserIdAndIdCompraOrderByHoraCreacionDesc(String userId, String idCompra);
}
