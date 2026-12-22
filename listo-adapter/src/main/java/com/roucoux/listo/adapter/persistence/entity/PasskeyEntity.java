package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.sql.Timestamp;

@Entity
@Table(name = "user_credentials")
public class PasskeyEntity {

    @Id
    @Column(length = 1000)
    private String credentialId;

    @Column(nullable = false, length = 1000)
    private String userEntityUserId;

    @Column(nullable = false, length = 1000)
    private String label;

    @Column
    private Timestamp created;

    @Column
    private Timestamp lastUsed;

    protected PasskeyEntity() {}

    public PasskeyEntity(
            String credentialId, String userEntityUserId, String label, Timestamp created, Timestamp lastUsed) {
        this.credentialId = credentialId;
        this.userEntityUserId = userEntityUserId;
        this.label = label;
        this.created = created;
        this.lastUsed = lastUsed;
    }

    public String credentialId() {
        return credentialId;
    }

    public String userEntityUserId() {
        return userEntityUserId;
    }

    public String label() {
        return label;
    }

    public Timestamp created() {
        return created;
    }

    public Timestamp lastUsed() {
        return lastUsed;
    }
}
