package edu.uclm.esi.tysweb.beusu.dao;

import edu.uclm.esi.tysweb.beusu.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserDao extends JpaRepository<User, String> {
    Optional<User> findByEmail(String email);
    Optional<User> findBySessionToken(String sessionToken);
    Optional<User> findByTokenCreacion(String tokenCreacion);
    Optional<User> findByTokenRecuperacion(String tokenRecuperacion);
}
