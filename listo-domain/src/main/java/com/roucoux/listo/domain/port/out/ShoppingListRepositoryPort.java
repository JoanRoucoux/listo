package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ShoppingList;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ShoppingListRepositoryPort {

    ShoppingList findActive(UUID storeId);

    boolean hasFinished(UUID storeId);

    List<ListItem> findItems(UUID listId);

    void save(ShoppingList list);

    void save(ListItem item);

    void deleteItem(UUID itemId);

    Optional<UUID> findMutatedArticle(UUID householdId, UUID mutationId);

    void saveMutation(UUID householdId, UUID mutationId, UUID articleId, Instant appliedAt);

    void deleteMutationsBefore(UUID householdId, Instant limit);
}
