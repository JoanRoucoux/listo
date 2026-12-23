package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "store_aisle", uniqueConstraints = @UniqueConstraint(columnNames = {"store_id", "position"}))
@IdClass(StoreAisleEntity.Key.class)
public class StoreAisleEntity {

    public record Key(UUID storeId, String aisle) implements Serializable {}

    @Id
    private UUID storeId;

    @Id
    @Column(length = 20)
    private String aisle;

    @Column(nullable = false)
    private int position;

    protected StoreAisleEntity() {}

    public StoreAisleEntity(UUID storeId, String aisle, int position) {
        this.storeId = storeId;
        this.aisle = aisle;
        this.position = position;
    }

    public UUID storeId() {
        return storeId;
    }

    public String aisle() {
        return aisle;
    }
}
