package com.roucoux.listo.adapter.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "list_item", uniqueConstraints = @UniqueConstraint(columnNames = {"list_id", "article_id"}))
public class ListItemEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID listId;

    @Column(nullable = false)
    private UUID articleId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private UUID addedBy;

    @Column(nullable = false)
    private Instant addedAt;

    private UUID takenBy;

    private Instant takenAt;

    @Column(nullable = false)
    private int carried;

    @Column(insertable = false, updatable = false, length = 10)
    private String unit;

    @Column(insertable = false, updatable = false, length = 20)
    private String packWord;

    protected ListItemEntity() {}

    public ListItemEntity(
            UUID id,
            UUID listId,
            UUID articleId,
            int quantity,
            UUID addedBy,
            Instant addedAt,
            UUID takenBy,
            Instant takenAt,
            int carried) {
        this.id = id;
        this.listId = listId;
        this.articleId = articleId;
        this.quantity = quantity;
        this.addedBy = addedBy;
        this.addedAt = addedAt;
        this.takenBy = takenBy;
        this.takenAt = takenAt;
        this.carried = carried;
    }

    public UUID id() {
        return id;
    }

    public UUID listId() {
        return listId;
    }

    public UUID articleId() {
        return articleId;
    }

    public int quantity() {
        return quantity;
    }

    public UUID addedBy() {
        return addedBy;
    }

    public Instant addedAt() {
        return addedAt;
    }

    public UUID takenBy() {
        return takenBy;
    }

    public Instant takenAt() {
        return takenAt;
    }

    public int carried() {
        return carried;
    }

    public String unit() {
        return unit;
    }

    public String packWord() {
        return packWord;
    }
}
