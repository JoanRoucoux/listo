package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.port.in.AddItemUseCase;
import com.roucoux.listo.domain.port.in.AddToListUseCase;
import com.roucoux.listo.domain.port.in.ChangeItemUseCase;
import com.roucoux.listo.domain.port.in.FinishListUseCase;
import com.roucoux.listo.domain.port.in.GetListUseCase;
import com.roucoux.listo.domain.port.in.RemoveItemUseCase;
import com.roucoux.listo.domain.port.in.TakeItemUseCase;
import com.roucoux.listo.domain.port.in.WithdrawRecipeUseCase;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ShoppingListTransaction {

    private final GetListUseCase reading;
    private final AddItemUseCase adding;
    private final ChangeItemUseCase changing;
    private final RemoveItemUseCase removing;
    private final TakeItemUseCase taking;
    private final FinishListUseCase finishing;
    private final AddToListUseCase addingSeveral;
    private final WithdrawRecipeUseCase withdrawing;

    ShoppingListTransaction(
            GetListUseCase reading,
            AddItemUseCase adding,
            ChangeItemUseCase changing,
            RemoveItemUseCase removing,
            TakeItemUseCase taking,
            FinishListUseCase finishing,
            AddToListUseCase addingSeveral,
            WithdrawRecipeUseCase withdrawing) {
        this.reading = reading;
        this.adding = adding;
        this.changing = changing;
        this.removing = removing;
        this.taking = taking;
        this.finishing = finishing;
        this.addingSeveral = addingSeveral;
        this.withdrawing = withdrawing;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ListContent list(UUID memberId, UUID storeId) {
        return reading.list(memberId, storeId);
    }

    @Transactional
    public ItemChange add(UUID memberId, UUID storeId, UUID mutationId, UUID articleId, int quantity) {
        return adding.add(memberId, storeId, mutationId, articleId, quantity);
    }

    @Transactional
    public ItemChange add(UUID memberId, UUID storeId, UUID mutationId, NewArticle article, int quantity) {
        return adding.add(memberId, storeId, mutationId, article, quantity);
    }

    @Transactional
    public ItemChange change(UUID memberId, UUID itemId, int quantity) {
        return changing.change(memberId, itemId, quantity);
    }

    @Transactional
    public ItemChange remove(UUID memberId, UUID itemId) {
        return removing.remove(memberId, itemId);
    }

    @Transactional
    public ItemChange take(UUID memberId, UUID itemId, boolean taken) {
        return taking.take(memberId, itemId, taken);
    }

    @Transactional
    public ListContent addToList(UUID memberId, UUID storeId, ListAddition addition) {
        return addingSeveral.addToList(memberId, storeId, addition);
    }

    @Transactional
    public ListContent withdraw(UUID memberId, UUID storeId, UUID recipeId) {
        return withdrawing.withdraw(memberId, storeId, recipeId);
    }

    @Transactional
    public ListContent finish(UUID memberId, UUID listId, Set<UUID> forgottenItemIds) {
        return finishing.finish(memberId, listId, forgottenItemIds);
    }
}
