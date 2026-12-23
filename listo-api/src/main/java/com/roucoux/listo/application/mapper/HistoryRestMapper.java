package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.PastItem;
import com.roucoux.listo.domain.model.PastList;
import com.roucoux.listo.domain.model.Recap;
import com.roucoux.listo.generated.model.Aisle;
import com.roucoux.listo.generated.model.ListRecap;
import com.roucoux.listo.generated.model.Unit;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class HistoryRestMapper {

    public List<com.roucoux.listo.generated.model.PastList> toPastLists(List<PastList> lists) {
        return lists.stream().map(HistoryRestMapper::toPastList).toList();
    }

    public ListRecap toRecap(Recap recap) {
        PastList list = recap.list();
        var dto = new ListRecap(
                list.id(),
                list.storeId(),
                list.finishedAt().atOffset(ZoneOffset.UTC),
                recap.carried(),
                recap.completeRecipes(),
                list.items().stream().map(HistoryRestMapper::toItem).toList());
        dto.setMinutes(list.minutes());
        dto.setRecordMinutes(recap.recordMinutes());
        return dto;
    }

    private static com.roucoux.listo.generated.model.PastList toPastList(PastList list) {
        var dto = new com.roucoux.listo.generated.model.PastList(
                list.id(),
                list.storeId(),
                list.finishedAt().atOffset(ZoneOffset.UTC),
                list.items().stream().map(HistoryRestMapper::toItem).toList());
        dto.setMinutes(list.minutes());
        return dto;
    }

    private static com.roucoux.listo.generated.model.PastItem toItem(PastItem item) {
        Article article = item.article();
        var dto = new com.roucoux.listo.generated.model.PastItem(
                article.id(),
                article.name(),
                Aisle.fromValue(article.aisle().code()),
                Unit.fromValue(article.unit().code()),
                item.quantity());
        dto.setPackWord(article.packWord());
        return dto;
    }
}
