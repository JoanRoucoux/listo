package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Counting;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Shopping;
import com.roucoux.listo.domain.model.ShoppingList;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ShoppingListRepositoryPort {

    ShoppingList findActive(UUID storeId);

    Optional<ShoppingList> findList(UUID householdId, UUID listId);

    Optional<ShoppingList> findListOfItem(UUID householdId, UUID itemId);

    boolean hasFinished(UUID householdId);

    List<ShoppingList> findActiveListsShowing(UUID householdId, UUID articleId);

    List<ShoppingList> findFinished(UUID storeId, int limit);

    List<ListItem> findTakenItems(Collection<UUID> listIds);

    List<Shopping> findTimed(UUID householdId, int minimumTaken);

    Map<UUID, Integer> countLeft(Collection<UUID> storeIds);

    List<ListItem> findItems(UUID listId);

    void keepCountingOfFinished(UUID householdId, UUID articleId, Counting counting);

    void save(ShoppingList list);

    void save(ListItem item);

    void deleteItem(UUID itemId);

    Optional<UUID> findMutatedArticle(UUID householdId, UUID mutationId);

    boolean hasMutation(UUID householdId, UUID mutationId);

    void saveMutation(UUID householdId, UUID mutationId, UUID articleId, Instant appliedAt);

    void deleteMutationsBefore(UUID householdId, Instant limit);
}
