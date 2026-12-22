package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_entities")
public class PasskeyUserEntity {

    @Id
    @Column(length = 1000)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    protected PasskeyUserEntity() {}

    public PasskeyUserEntity(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }
}
