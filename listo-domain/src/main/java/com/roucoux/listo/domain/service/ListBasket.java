package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

final class ListBasket {

    private final UUID listId;
    private final Map<UUID, ListItem> before = new LinkedHashMap<>();
    private final Map<UUID, ListItem> items = new LinkedHashMap<>();
    private final Map<Key, Integer> sharesBefore = new LinkedHashMap<>();
    private final Map<Key, Integer> shares = new LinkedHashMap<>();

    private record Key(UUID itemId, UUID recipeId) {}

    ListBasket(UUID listId, List<ListItem> found, List<Share> foundShares) {
        this.listId = listId;
        found.forEach(item -> before.put(item.id(), item));
        items.putAll(before);
        foundShares.forEach(share -> sharesBefore.put(new Key(share.itemId(), share.recipeId()), share.quantity()));
        shares.putAll(sharesBefore);
    }

    boolean brought(UUID recipeId) {
        return shares.keySet().stream().anyMatch(key -> key.recipeId().equals(recipeId));
    }

    void giveBack(UUID recipeId) {
        List<Key> owned = shares.keySet().stream()
                .filter(key -> key.recipeId().equals(recipeId))
                .toList();
        for (Key key : owned) {
            int share = shares.remove(key);
            ListItem item = items.get(key.itemId());
            if (!item.isTaken()) {
                items.put(item.id(), item.withQuantity(Math.max(0, item.quantity() - share)));
            }
        }
    }

    void add(UUID articleId, int quantity, UUID recipeId, UUID memberId, Instant now) {
        ListItem found = items.values().stream()
                .filter(item -> item.articleId().equals(articleId))
                .findFirst()
                .orElse(null);
        ListItem item;
        int brought;
        if (found == null) {
            item = ListItem.create(listId, articleId, quantity, memberId, now);
            brought = quantity;
        } else {
            item = found.addedAgain(quantity, memberId, now);
            if (found.isTaken()) {
                shares.keySet().removeIf(key -> key.itemId().equals(found.id()));
                brought = quantity;
            } else {
                brought = item.quantity() - found.quantity();
            }
        }
        items.put(item.id(), item);
        if (recipeId != null && brought > 0) {
            shares.merge(new Key(item.id(), recipeId), brought, Integer::sum);
        }
    }

    boolean anythingTaken() {
        return items.values().stream().anyMatch(ListItem::isTaken);
    }

    boolean changed() {
        return !kept().equals(before) || !shares.equals(sharesBefore);
    }

    boolean movedRecipes() {
        Map<UUID, ListItem> kept = kept();
        Set<UUID> before = sharesBefore.keySet().stream().map(Key::recipeId).collect(Collectors.toSet());
        Set<UUID> after = shares.keySet().stream()
                .filter(key -> kept.containsKey(key.itemId()))
                .map(Key::recipeId)
                .collect(Collectors.toSet());
        return !before.equals(after);
    }

    void save(ShoppingListRepositoryPort lists, ListRecipeRepositoryPort listRecipes) {
        Map<UUID, ListItem> kept = kept();
        kept.values().stream()
                .filter(item -> !item.equals(before.get(item.id())))
                .forEach(lists::save);
        sharesBefore.keySet().stream()
                .filter(key -> !shares.containsKey(key) || !kept.containsKey(key.itemId()))
                .forEach(key -> listRecipes.deleteShare(key.itemId(), key.recipeId()));
        shares.entrySet().stream()
                .filter(entry -> !entry.getValue().equals(sharesBefore.get(entry.getKey())))
                .forEach(entry -> listRecipes.saveShare(
                        new Share(entry.getKey().itemId(), entry.getKey().recipeId(), entry.getValue())));
        before.keySet().stream().filter(id -> !kept.containsKey(id)).forEach(lists::deleteItem);
    }

    private Map<UUID, ListItem> kept() {
        Map<UUID, ListItem> kept = new LinkedHashMap<>(items);
        kept.values().removeIf(item -> item.quantity() == 0);
        return kept;
    }
}
