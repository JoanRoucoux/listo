package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.HistoryRestMapper;
import com.roucoux.listo.application.mapper.ShoppingListRestMapper;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.generated.api.ListApi;
import com.roucoux.listo.generated.model.ItemAddition;
import com.roucoux.listo.generated.model.ItemQuantity;
import com.roucoux.listo.generated.model.ItemTaken;
import com.roucoux.listo.generated.model.ListAddition;
import com.roucoux.listo.generated.model.ListChange;
import com.roucoux.listo.generated.model.ListCompletion;
import com.roucoux.listo.generated.model.ListRecap;
import com.roucoux.listo.generated.model.PastList;
import com.roucoux.listo.generated.model.ShoppingList;
import com.roucoux.listo.infrastructure.transaction.HistoryTransaction;
import com.roucoux.listo.infrastructure.transaction.ShoppingListTransaction;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ListController implements ListApi {

    private final FindMemberUseCase members;
    private final ShoppingListTransaction lists;
    private final ShoppingListRestMapper mapper;
    private final HistoryTransaction history;
    private final HistoryRestMapper historyMapper;

    ListController(
            FindMemberUseCase members,
            ShoppingListTransaction lists,
            ShoppingListRestMapper mapper,
            HistoryTransaction history,
            HistoryRestMapper historyMapper) {
        this.members = members;
        this.lists = lists;
        this.mapper = mapper;
        this.history = history;
        this.historyMapper = historyMapper;
    }

    @Override
    public ResponseEntity<ShoppingList> getList(UUID storeId) {
        return ResponseEntity.ok(mapper.toList(lists.list(memberId(), storeId)));
    }

    @Override
    public ResponseEntity<ListChange> addItem(ItemAddition addition, UUID storeId) {
        if ((addition.getArticleId() == null) == (addition.getArticle() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Exactly one of articleId and article");
        }
        UUID memberId = memberId();
        ItemChange change = addition.getArticleId() != null
                ? lists.add(
                        memberId, storeId, addition.getMutationId(), addition.getArticleId(), addition.getQuantity())
                : lists.add(
                        memberId,
                        storeId,
                        addition.getMutationId(),
                        mapper.toNewArticle(addition.getArticle()),
                        addition.getQuantity());
        return changed(change);
    }

    @Override
    public ResponseEntity<ListChange> changeItem(UUID itemId, ItemQuantity quantity) {
        return changed(lists.change(memberId(), itemId, quantity.getQuantity()));
    }

    @Override
    public ResponseEntity<ListChange> removeItem(UUID itemId) {
        return changed(lists.remove(memberId(), itemId));
    }

    @Override
    public ResponseEntity<ListChange> takeItem(UUID itemId, ItemTaken taken) {
        return changed(lists.take(memberId(), itemId, taken.getTaken()));
    }

    @Override
    public ResponseEntity<ShoppingList> addToList(ListAddition addition, UUID storeId) {
        Bodies.withoutNull(addition.getRecipes());
        Bodies.withoutNull(addition.getLines());
        return ResponseEntity.ok(mapper.toList(lists.addToList(memberId(), storeId, mapper.toAddition(addition))));
    }

    @Override
    public ResponseEntity<ShoppingList> withdrawRecipe(UUID recipeId, UUID storeId) {
        return ResponseEntity.ok(mapper.toList(lists.withdraw(memberId(), storeId, recipeId)));
    }

    @Override
    public ResponseEntity<ShoppingList> finishList(ListCompletion completion) {
        return ResponseEntity.ok(mapper.toList(lists.finish(
                memberId(), completion.getListId(), Bodies.withoutNull(completion.getForgottenItemIds()))));
    }

    @Override
    public ResponseEntity<List<PastList>> listPastLists(UUID storeId) {
        return ResponseEntity.ok(historyMapper.toPastLists(history.pastLists(memberId(), storeId)));
    }

    @Override
    public ResponseEntity<ListRecap> getRecap(UUID listId) {
        return ResponseEntity.ok(historyMapper.toRecap(history.recap(memberId(), listId)));
    }

    private UUID memberId() {
        return CurrentMember.of(members).id();
    }

    private ResponseEntity<ListChange> changed(ItemChange change) {
        return ResponseEntity.ok(mapper.toChange(change));
    }
}
