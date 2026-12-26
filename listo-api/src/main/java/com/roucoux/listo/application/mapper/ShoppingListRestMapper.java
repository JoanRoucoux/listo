package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ItemChange;
import com.roucoux.listo.domain.model.ListAddition;
import com.roucoux.listo.domain.model.ListContent;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.ListLine;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.NewArticle;
import com.roucoux.listo.domain.model.PackWord;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.generated.model.ArticleCreation;
import com.roucoux.listo.generated.model.Author;
import com.roucoux.listo.generated.model.ListChange;
import com.roucoux.listo.generated.model.ShoppingList;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Component;

@Component
public class ShoppingListRestMapper {

    public NewArticle toNewArticle(ArticleCreation article) {
        return new NewArticle(
                article.getName(),
                Aisle.ofCode(article.getAisle().getValue()),
                Unit.ofCode(article.getUnit().getValue()),
                article.getPackWord() == null
                        ? null
                        : PackWord.ofCode(article.getPackWord().getValue()));
    }

    public ListAddition toAddition(com.roucoux.listo.generated.model.ListAddition addition) {
        return new ListAddition(
                addition.getMutationId(),
                addition.getRecipes().stream()
                        .map(recipe -> new ListAddition.Servings(recipe.getRecipeId(), recipe.getServings()))
                        .toList(),
                addition.getLines().stream()
                        .map(line -> new ListAddition.Line(line.getArticleId(), line.getQuantity(), line.getRecipeId()))
                        .toList(),
                addition.getSkipped());
    }

    public ShoppingList toList(ListContent content) {
        var dto = new ShoppingList(
                content.list().id(),
                content.list().revision(),
                content.first(),
                content.lines().stream().map(this::toItem).toList());
        dto.setStartedAt(toDateTime(content.list().startedAt()));
        dto.setRecipes(content.recipes().stream()
                .map(recipe -> new com.roucoux.listo.generated.model.ListRecipe(
                        recipe.recipeId(), recipe.name(), recipe.servings()))
                .toList());
        return dto;
    }

    public ListChange toChange(ItemChange change) {
        var dto = new ListChange(change.list().id(), change.list().revision());
        dto.setStartedAt(toDateTime(change.list().startedAt()));
        if (change.line() != null) {
            dto.setItem(toItem(change.line()));
        }
        return dto;
    }

    public com.roucoux.listo.generated.model.ListEvent toEvent(ListEvent event) {
        var dto = new com.roucoux.listo.generated.model.ListEvent(
                com.roucoux.listo.generated.model.ListEvent.TypeEnum.fromValue(
                        event.type().code()),
                toAuthor(event.author()));
        if (event.list() != null) {
            dto.setStoreId(event.list().storeId());
            dto.setListId(event.list().id());
            dto.setRevision(event.list().revision());
            dto.setStartedAt(toDateTime(event.list().startedAt()));
        }
        if (event.line() != null) {
            dto.setItem(toItem(event.line()));
        }
        dto.setItemId(event.itemId());
        dto.setMutationId(event.mutationId());
        return dto;
    }

    private com.roucoux.listo.generated.model.ListItem toItem(ListLine line) {
        ListItem item = line.item();
        Article article = line.article();
        var dto = new com.roucoux.listo.generated.model.ListItem(
                item.id(),
                article.id(),
                article.name(),
                com.roucoux.listo.generated.model.Aisle.fromValue(
                        article.aisle().code()),
                com.roucoux.listo.generated.model.Unit.fromValue(article.unit().code()),
                item.quantity(),
                toAuthor(line.addedBy()),
                toDateTime(item.addedAt()));
        dto.setPackWord(article.packWord());
        dto.setRecipeIds(line.recipeIds());
        if (item.isTaken()) {
            dto.setTakenBy(toAuthor(line.takenBy()));
            dto.setTakenAt(toDateTime(item.takenAt()));
        }
        return dto;
    }

    private static Author toAuthor(Member member) {
        return new Author(member.id(), member.firstName());
    }

    private static OffsetDateTime toDateTime(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
