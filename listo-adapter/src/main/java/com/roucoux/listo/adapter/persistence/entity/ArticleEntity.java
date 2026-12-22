package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

@Entity
@Table(name = "article", uniqueConstraints = @UniqueConstraint(columnNames = {"household_id", "folded_name"}))
public class ArticleEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID householdId;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, length = 120)
    private String foldedName;

    @Column(nullable = false, length = 20)
    private String aisle;

    @Column(nullable = false, length = 10)
    private String unit;

    @Column(length = 20)
    private String packWord;

    @Column(nullable = false)
    private int usualQuantity;

    @Column(nullable = false)
    private int uses;

    protected ArticleEntity() {}

    public ArticleEntity(
            UUID id,
            UUID householdId,
            String name,
            String foldedName,
            String aisle,
            String unit,
            String packWord,
            int usualQuantity,
            int uses) {
        this.id = id;
        this.householdId = householdId;
        this.name = name;
        this.foldedName = foldedName;
        this.aisle = aisle;
        this.unit = unit;
        this.packWord = packWord;
        this.usualQuantity = usualQuantity;
        this.uses = uses;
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

    public String aisle() {
        return aisle;
    }

    public String unit() {
        return unit;
    }

    public String packWord() {
        return packWord;
    }

    public int usualQuantity() {
        return usualQuantity;
    }

    public int uses() {
        return uses;
    }
}
