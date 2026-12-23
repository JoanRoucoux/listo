package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "store", indexes = @Index(columnList = "household_id"))
public class StoreEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID householdId;

    @Column(nullable = false, length = 40)
    private String name;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(length = 80)
    private String foldedName;

    private Instant removedAt;

    private Instant orderedAt;

    protected StoreEntity() {}

    public StoreEntity(UUID id, UUID householdId, String name, String foldedName, Instant createdAt) {
        this.id = id;
        this.householdId = householdId;
        this.name = name;
        this.foldedName = foldedName;
        this.createdAt = createdAt;
    }

    public void rename(String newName, String newFoldedName) {
        name = newName;
        foldedName = newFoldedName;
    }

    public void remove(Instant instant) {
        removedAt = instant;
    }

    public void ordered(Instant instant) {
        if (orderedAt == null) {
            orderedAt = instant;
        }
    }

    public Instant orderedAt() {
        return orderedAt;
    }

    public UUID id() {
        return id;
    }

    public UUID householdId() {
        return householdId;
    }

    public String name() {
        return name;
    }

    public String foldedName() {
        return foldedName;
    }

    public Instant createdAt() {
        return createdAt;
    }
}
