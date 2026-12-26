package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.entity.AppliedMutationEntity;
import com.roucoux.listo.adapter.persistence.entity.ListItemEntity;
import com.roucoux.listo.adapter.persistence.entity.ShoppingListEntity;
import com.roucoux.listo.adapter.persistence.repository.AppliedMutationJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ListItemJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.ShoppingListJpaRepository;
import com.roucoux.listo.domain.model.Counting;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Shopping;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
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
    public List<ShoppingList> findActiveListsShowing(UUID householdId, UUID articleId) {
        return lists.findActiveShowing(householdId, articleId).stream()
                .map(ShoppingListPersistenceAdapter::toList)
                .toList();
    }

    @Override
    public ShoppingList findActive(UUID storeId) {
        return lists.findByStoreIdAndFinishedAtIsNull(storeId)
                .map(ShoppingListPersistenceAdapter::toList)
                .orElseThrow();
    }

    @Override
    public Optional<ShoppingList> findList(UUID householdId, UUID listId) {
        return lists.findOfHousehold(householdId, listId).map(ShoppingListPersistenceAdapter::toList);
    }

    @Override
    public Optional<ShoppingList> findListOfItem(UUID householdId, UUID itemId) {
        return lists.findHolding(householdId, itemId).map(ShoppingListPersistenceAdapter::toList);
    }

    @Override
    public boolean hasFinished(UUID householdId) {
        return lists.hasFinished(householdId);
    }

    @Override
    public List<ShoppingList> findFinished(UUID storeId, int limit) {
        return lists.findByStoreIdAndFinishedAtNotNullOrderByFinishedAtDescIdDesc(storeId, Limit.of(limit)).stream()
                .map(ShoppingListPersistenceAdapter::toList)
                .toList();
    }

    @Override
    public List<ListItem> findTakenItems(Collection<UUID> listIds) {
        return items.findByListIdInAndTakenAtNotNullOrderByAddedAtAscIdAsc(listIds).stream()
                .map(ShoppingListPersistenceAdapter::toItem)
                .toList();
    }

    @Override
    public List<Shopping> findTimed(UUID householdId, int minimumTaken) {
        return lists.findTimed(householdId, minimumTaken).stream()
                .map(timed -> new Shopping(timed.startedAt(), timed.finishedAt()))
                .toList();
    }

    @Override
    public Map<UUID, Integer> countLeft(Collection<UUID> storeIds) {
        return lists.countLeft(storeIds).stream()
                .collect(Collectors.toMap(
                        ShoppingListJpaRepository.Left::storeId, left -> Math.toIntExact(left.items())));
    }

    @Override
    public List<ListItem> findItems(UUID listId) {
        return items.findByListIdOrderByAddedAtAscIdAsc(listId).stream()
                .map(ShoppingListPersistenceAdapter::toItem)
                .toList();
    }

    private static ListItem toItem(ListItemEntity found) {
        return new ListItem(
                found.id(),
                found.listId(),
                found.articleId(),
                found.quantity(),
                found.addedBy(),
                found.addedAt(),
                found.takenBy(),
                found.takenAt(),
                found.carried(),
                found.unit() == null ? null : new Counting(Unit.ofCode(found.unit()), found.packWord()));
    }

    static ShoppingList toList(ShoppingListEntity found) {
        return new ShoppingList(
                found.id(),
                found.storeId(),
                found.revision(),
                found.createdAt(),
                found.startedAt(),
                found.finishedAt(),
                found.carried(),
                found.carriedAgain(),
                found.completeRecipes());
    }

    @Override
    public void keepCountingOfFinished(UUID householdId, UUID articleId, Counting counting) {
        items.keepCountingOfFinished(householdId, articleId, counting.unit().code(), counting.packWord());
    }

    @Override
    public void save(ShoppingList list) {
        lists.saveAndFlush(new ShoppingListEntity(
                list.id(),
                list.storeId(),
                list.revision(),
                list.createdAt(),
                list.startedAt(),
                list.finishedAt(),
                list.carried(),
                list.carriedAgain(),
                list.completeRecipes()));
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
                item.takenAt(),
                item.carried()));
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
    public boolean hasMutation(UUID householdId, UUID mutationId) {
        return mutations.existsById(new AppliedMutationEntity.Key(householdId, mutationId));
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
