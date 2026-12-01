package edu.uclm.esi.tysweb.beusu.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.util.UUID;

@Entity
public class Token {
    @Id
    // El id aleatorio es el token que se incluye en el enlace del correo.
    private String id;

    // Fecha de creación del token, expresada como milisegundos desde epoch.
    private long time;

    // Relación del token de confirmación con la cuenta recién creada.
    @ManyToOne(optional = false)
    private User user;

    public Token() {
        // Equivale al constructor Token de la Figura 640 del libro.
        this.id = UUID.randomUUID().toString();
        this.time = System.currentTimeMillis();
    }

    public String getId() {
        return id;
    }

    public long getTime() {
        return time;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
