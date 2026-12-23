package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.port.in.AddItemUseCase;
import com.roucoux.listo.domain.port.in.ChangeItemUseCase;
import com.roucoux.listo.domain.port.in.FinishListUseCase;
import com.roucoux.listo.domain.port.in.GetListUseCase;
import com.roucoux.listo.domain.port.in.RemoveItemUseCase;
import com.roucoux.listo.domain.port.in.TakeItemUseCase;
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

    ShoppingListTransaction(
            GetListUseCase reading,
            AddItemUseCase adding,
            ChangeItemUseCase changing,
            RemoveItemUseCase removing,
            TakeItemUseCase taking,
            FinishListUseCase finishing) {
        this.reading = reading;
        this.adding = adding;
        this.changing = changing;
        this.removing = removing;
        this.taking = taking;
        this.finishing = finishing;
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
    public ListContent finish(UUID memberId, UUID listId, Set<UUID> forgottenItemIds) {
        return finishing.finish(memberId, listId, forgottenItemIds);
    }
}
