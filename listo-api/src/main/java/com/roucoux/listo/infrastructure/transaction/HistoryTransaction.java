package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.PastList;
import com.roucoux.listo.domain.model.Recap;
import com.roucoux.listo.domain.port.in.GetRecapUseCase;
import com.roucoux.listo.domain.port.in.ListPastListsUseCase;
import com.roucoux.listo.domain.port.in.ListUsualArticlesUseCase;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class HistoryTransaction {

    private final ListPastListsUseCase past;
    private final GetRecapUseCase recaps;
    private final ListUsualArticlesUseCase usual;

    HistoryTransaction(ListPastListsUseCase past, GetRecapUseCase recaps, ListUsualArticlesUseCase usual) {
        this.past = past;
        this.recaps = recaps;
        this.usual = usual;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<PastList> pastLists(UUID memberId, UUID storeId) {
        return past.pastLists(memberId, storeId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Recap recap(UUID memberId, UUID listId) {
        return recaps.recap(memberId, listId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Article> usualArticles(UUID memberId, UUID storeId) {
        return usual.usualArticles(memberId, storeId);
    }
}
