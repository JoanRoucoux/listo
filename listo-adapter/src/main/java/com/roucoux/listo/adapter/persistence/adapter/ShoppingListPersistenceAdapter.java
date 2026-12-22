package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.AppliedMutationEntity;
import com.roucoux.listo.adapter.persistence.entity.ListItemEntity;
import com.roucoux.listo.adapter.persistence.entity.ShoppingListEntity;
import com.roucoux.listo.adapter.persistence.repository.AppliedMutationJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ListItemJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ShoppingListJpaRepository;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class ShoppingListPersistenceAdapter implements ShoppingListRepositoryPort {

    private final ShoppingListJpaRepository lists;
    private final ListItemJpaRepository items;
    private final AppliedMutationJpaRepository mutations;

    ShoppingListPersistenceAdapter(
            ShoppingListJpaRepository lists, ListItemJpaRepository items, AppliedMutationJpaRepository mutations) {
        this.lists = lists;
        this.items = items;
        this.mutations = mutations;
    }

    @Override
    public ShoppingList findActive(UUID storeId) {
        return lists.findByStoreIdAndFinishedAtIsNull(storeId)
                .map(found -> new ShoppingList(
                        found.id(),
                        found.storeId(),
                        found.revision(),
                        found.createdAt(),
                        found.startedAt(),
                        found.finishedAt()))
                .orElseThrow();
    }

    @Override
    public boolean hasFinished(UUID storeId) {
        return lists.existsByStoreIdAndFinishedAtNotNull(storeId);
    }

    @Override
    public List<ListItem> findItems(UUID listId) {
        return items.findByListIdOrderByAddedAtAscIdAsc(listId).stream()
                .map(found -> new ListItem(
                        found.id(),
                        found.listId(),
                        found.articleId(),
                        found.quantity(),
                        found.addedBy(),
                        found.addedAt(),
                        found.takenBy(),
                        found.takenAt()))
                .toList();
    }

    @Override
    public void save(ShoppingList list) {
        lists.saveAndFlush(new ShoppingListEntity(
                list.id(), list.storeId(), list.revision(), list.createdAt(), list.startedAt(), list.finishedAt()));
    }

    @Override
    public void save(ListItem item) {
        items.save(new ListItemEntity(
                item.id(),
                item.listId(),
                item.articleId(),
                item.quantity(),
                item.addedBy(),
                item.addedAt(),
                item.takenBy(),
                item.takenAt()));
    }

    @Override
    public void deleteItem(UUID itemId) {
        items.deleteById(itemId);
    }

    @Override
    public Optional<UUID> findMutatedArticle(UUID householdId, UUID mutationId) {
        return mutations
                .findById(new AppliedMutationEntity.Key(householdId, mutationId))
                .map(AppliedMutationEntity::articleId);
    }

    @Override
    public void saveMutation(UUID householdId, UUID mutationId, UUID articleId, Instant appliedAt) {
        mutations.save(new AppliedMutationEntity(householdId, mutationId, articleId, appliedAt));
    }

    @Override
    public void deleteMutationsBefore(UUID householdId, Instant limit) {
        mutations.deleteBefore(householdId, limit);
    }
}
