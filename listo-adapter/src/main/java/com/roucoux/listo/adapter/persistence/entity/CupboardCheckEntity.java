package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "cupboard_check")
public class CupboardCheckEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID householdId;

    @Column(nullable = false)
    private Instant checkedAt;

    @Column(nullable = false)
    private int skipped;

    protected CupboardCheckEntity() {}

    public CupboardCheckEntity(UUID id, UUID householdId, Instant checkedAt, int skipped) {
        this.id = id;
        this.householdId = householdId;
        this.checkedAt = checkedAt;
        this.skipped = skipped;
    }

    public UUID id() {
        return id;
    }

    public UUID householdId() {
        return householdId;
    }

    public Instant checkedAt() {
        return checkedAt;
    }

    public int skipped() {
        return skipped;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    @Transient
    public boolean isNew() {
        return true;
    }
}
