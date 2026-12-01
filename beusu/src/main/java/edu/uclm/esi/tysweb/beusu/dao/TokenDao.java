package edu.uclm.esi.tysweb.beusu.dao;

import edu.uclm.esi.tysweb.beusu.model.Token;
import org.springframework.data.jpa.repository.JpaRepository;
import edu.uclm.esi.tysweb.beusu.model.User;

public interface TokenDao extends JpaRepository<Token, String> {
    void deleteByUser(User user);
}
