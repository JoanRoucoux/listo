package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.ListNotFoundException;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.PastItem;
import com.roucoux.listo.domain.model.PastList;
import com.roucoux.listo.domain.model.Recap;
import com.roucoux.listo.domain.model.Shopping;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.in.GetRecapUseCase;
import com.roucoux.listo.domain.port.in.ListPastListsUseCase;
import com.roucoux.listo.domain.port.in.ListUsualArticlesUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class HistoryService implements ListPastListsUseCase, GetRecapUseCase, ListUsualArticlesUseCase {

    private static final int LISTS_SHOWN = 20;
    private static final int LISTS_WEIGHED = 6;
    private static final int TIMES_TAKEN = 2;
    private static final int USUAL_ARTICLES = 12;
    private static final int ITEMS_FOR_A_RECORD = 5;

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final ArticleRepositoryPort articles;
    private final ShoppingListRepositoryPort lists;

    public HistoryService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists) {
        this.members = members;
        this.households = households;
        this.articles = articles;
        this.lists = lists;
    }

    @Override
    public List<PastList> pastLists(UUID memberId, UUID storeId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        Store store = Stores.target(households, householdId, storeId);
        return past(householdId, lists.findFinished(store.id(), LISTS_SHOWN));
    }

    @Override
    public Recap recap(UUID memberId, UUID listId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        ShoppingList list = lists.findList(householdId, listId)
                .filter(found -> found.finishedAt() != null)
                .orElseThrow(ListNotFoundException::new);
        Integer record = lists.findTimed(householdId, ITEMS_FOR_A_RECORD).stream()
                .map(Shopping::minutes)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null);
        return new Recap(
                past(householdId, List.of(list)).getFirst(),
                record,
                Objects.requireNonNullElse(list.carried(), 0),
                Objects.requireNonNullElse(list.completeRecipes(), 0));
    }

    @Override
    public List<Article> usualArticles(UUID memberId, UUID storeId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        Store store = Stores.target(households, householdId, storeId);
        Map<UUID, Long> times = lists
                .findTakenItems(lists.findFinished(store.id(), LISTS_WEIGHED).stream()
                        .map(ShoppingList::id)
                        .toList())
                .stream()
                .collect(Collectors.groupingBy(ListItem::articleId, Collectors.counting()));
        List<UUID> often = times.keySet().stream()
                .filter(articleId -> times.get(articleId) >= TIMES_TAKEN)
                .toList();
        return articles.findKeptArticlesById(householdId, often).stream()
                .sorted(Comparator.<Article>comparingLong(article -> times.get(article.id()))
                        .thenComparingInt(Article::uses)
                        .reversed()
                        .thenComparing(article -> ArticleName.fold(article.name())))
                .limit(USUAL_ARTICLES)
                .toList();
    }

    private List<PastList> past(UUID householdId, List<ShoppingList> finished) {
        List<ListItem> taken =
                lists.findTakenItems(finished.stream().map(ShoppingList::id).toList());
        Map<UUID, Article> known =
                articles
                        .findArticlesById(
                                householdId,
                                taken.stream()
                                        .map(ListItem::articleId)
                                        .distinct()
                                        .toList())
                        .stream()
                        .collect(Collectors.toMap(Article::id, Function.identity()));
        Map<UUID, List<PastItem>> items = taken.stream()
                .collect(Collectors.groupingBy(
                        ListItem::listId,
                        Collectors.mapping(
                                item -> new PastItem(
                                        known.get(item.articleId()).boughtAs(item.boughtAs()), item.quantity()),
                                Collectors.toList())));
        return finished.stream()
                .map(list -> new PastList(
                        list.id(),
                        list.storeId(),
                        list.finishedAt(),
                        new Shopping(list.startedAt(), list.finishedAt()).minutes(),
                        items.getOrDefault(list.id(), List.of())))
                .toList();
    }
}
