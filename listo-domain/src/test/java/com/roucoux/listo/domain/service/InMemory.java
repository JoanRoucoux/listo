package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Article;
import com.roucoux.listo.domain.model.ArticleName;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.model.Unit;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

final class InMemory
        implements MemberRepositoryPort,
                InvitationRepositoryPort,
                HouseholdRepositoryPort,
                PasskeyRepositoryPort,
                ArticleRepositoryPort,
                ShoppingListRepositoryPort,
                ListEventPort {

    final Map<UUID, Member> members = new LinkedHashMap<>();
    final Map<UUID, Invitation> invitations = new LinkedHashMap<>();
    final Map<UUID, Household> households = new LinkedHashMap<>();
    final Map<UUID, Store> stores = new LinkedHashMap<>();
    final Map<UUID, Instant> removed = new LinkedHashMap<>();
    final List<UUID> locks = new ArrayList<>();
    final Map<String, List<Passkey>> passkeys = new LinkedHashMap<>();
    final List<String> forgotten = new ArrayList<>();
    final MovingClock clock = new MovingClock();
    final Map<UUID, Article> articles = new LinkedHashMap<>();
    final Map<UUID, ShoppingList> lists = new LinkedHashMap<>();
    final Map<UUID, ListItem> items = new LinkedHashMap<>();
    final Map<List<UUID>, Mutation> mutations = new LinkedHashMap<>();

    final List<ListEvent> events = new ArrayList<>();

    record Mutation(UUID articleId, Instant appliedAt) {}

    @Override
    public void publish(ListEvent event) {
        events.add(event);
    }

    void addPasskey(String username, String id) {
        passkeys.computeIfAbsent(username, key -> new ArrayList<>())
                .add(new Passkey(id, "iPhone", clock.instant(), null));
    }

    List<String> passkeyIds(String username) {
        return findPasskeysOf(username).stream().map(Passkey::id).toList();
    }

    @Override
    public Optional<Member> findByUsername(String username) {
        return members.values().stream()
                .filter(member -> member.username().equals(username))
                .findFirst();
    }

    @Override
    public void lockEnrolments() {}

    @Override
    public Optional<Member> findById(UUID id) {
        return Optional.ofNullable(members.get(id));
    }

    @Override
    public Optional<Member> lockById(UUID id) {
        return findById(id);
    }

    @Override
    public Optional<Member> findByRecoveryCodeHash(String hash) {
        return members.values().stream()
                .filter(member -> hash.equals(member.recoveryCodeHash()))
                .findFirst();
    }

    @Override
    public Optional<Member> findUnenrolledFounder() {
        return members.values().stream()
                .filter(member ->
                        !member.isEnrolled() && findByMemberId(member.id()).isEmpty())
                .findFirst();
    }

    @Override
    public boolean anyEnrolled() {
        return members.values().stream().anyMatch(Member::isEnrolled);
    }

    @Override
    public boolean isUsernameTaken(String username, UUID exceptMemberId) {
        return members.values().stream()
                .anyMatch(member ->
                        member.username().equals(username) && !member.id().equals(exceptMemberId));
    }

    @Override
    public List<Member> findByHousehold(UUID householdId) {
        return members.values().stream()
                .filter(member -> Objects.equals(householdId, member.householdId()))
                .sorted(Comparator.comparing(Member::enrolledAt))
                .toList();
    }

    @Override
    public void save(Member member) {
        members.put(member.id(), member);
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        return invitations.values().stream()
                .filter(invitation -> invitation.tokenHash().equals(tokenHash))
                .findFirst();
    }

    @Override
    public Optional<Invitation> findByMemberId(UUID memberId) {
        return invitations.values().stream()
                .filter(invitation -> memberId.equals(invitation.memberId()))
                .findFirst();
    }

    @Override
    public void save(Invitation invitation) {
        invitations.put(invitation.id(), invitation);
    }

    @Override
    public Optional<Household> findHousehold(UUID id) {
        return Optional.ofNullable(households.get(id));
    }

    @Override
    public void lock(UUID householdId) {
        locks.add(householdId);
    }

    @Override
    public List<Store> findStores(UUID householdId) {
        return stores.values().stream()
                .filter(store -> store.householdId().equals(householdId) && !removed.containsKey(store.id()))
                .sorted(Comparator.comparing(Store::createdAt))
                .toList();
    }

    @Override
    public Optional<Store> findStore(UUID householdId, UUID storeId) {
        return findStores(householdId).stream()
                .filter(store -> store.id().equals(storeId))
                .findFirst();
    }

    @Override
    public boolean hasRemovedStore(UUID householdId, UUID storeId) {
        return removed.containsKey(storeId) && stores.get(storeId).householdId().equals(householdId);
    }

    @Override
    public void rename(UUID storeId, String name) {
        Store store = stores.get(storeId);
        stores.put(storeId, new Store(storeId, store.householdId(), name, store.createdAt(), store.aisles()));
    }

    @Override
    public void remove(UUID storeId, Instant removedAt) {
        removed.put(storeId, removedAt);
    }

    @Override
    public void save(Household household) {
        households.put(household.id(), household);
    }

    @Override
    public void save(Store store) {
        stores.put(store.id(), store);
    }

    @Override
    public List<Passkey> findPasskeysOf(String username) {
        return List.copyOf(passkeys.getOrDefault(username, List.of()));
    }

    @Override
    public void delete(String passkeyId) {
        passkeys.values().forEach(list -> list.removeIf(passkey -> passkey.id().equals(passkeyId)));
    }

    @Override
    public void forgetUser(String username) {
        forgotten.add(username);
        passkeys.remove(username);
    }

    @Override
    public void replaceAisles(UUID storeId, List<Aisle> aisles) {
        Store store = stores.get(storeId);
        stores.put(storeId, new Store(storeId, store.householdId(), store.name(), store.createdAt(), aisles));
    }

    @Override
    public List<Article> findArticles(UUID householdId) {
        return articles.values().stream()
                .filter(article -> article.householdId().equals(householdId))
                .sorted(Comparator.comparingInt(Article::uses)
                        .reversed()
                        .thenComparing(article -> ArticleName.fold(article.name())))
                .toList();
    }

    @Override
    public List<Article> findArticlesById(UUID householdId, Collection<UUID> ids) {
        return findArticles(householdId).stream()
                .filter(article -> ids.contains(article.id()))
                .toList();
    }

    @Override
    public Optional<Article> findArticle(UUID householdId, UUID id) {
        return Optional.ofNullable(articles.get(id))
                .filter(article -> article.householdId().equals(householdId));
    }

    @Override
    public boolean hasArticleNamed(UUID householdId, String name) {
        return findArticles(householdId).stream()
                .anyMatch(article -> ArticleName.fold(article.name()).equals(ArticleName.fold(name)));
    }

    @Override
    public void save(Article article) {
        articles.put(article.id(), article);
    }

    @Override
    public void copyStarterCatalogue(UUID householdId) {
        save(new Article(UUID.randomUUID(), householdId, "Lait", Aisle.FRESH, Unit.VOLUME, null, 100, 1));
    }

    @Override
    public ShoppingList findActive(UUID storeId) {
        return lists.values().stream()
                .filter(list -> list.storeId().equals(storeId) && list.finishedAt() == null)
                .findFirst()
                .orElseThrow();
    }

    @Override
    public boolean hasFinished(UUID householdId) {
        return lists.values().stream().anyMatch(list -> list.finishedAt() != null && belongs(list, householdId));
    }

    @Override
    public Optional<ShoppingList> findList(UUID householdId, UUID listId) {
        return Optional.ofNullable(lists.get(listId)).filter(list -> belongs(list, householdId));
    }

    @Override
    public Optional<ShoppingList> findListOfItem(UUID householdId, UUID itemId) {
        return Optional.ofNullable(items.get(itemId)).flatMap(item -> findList(householdId, item.listId()));
    }

    @Override
    public Map<UUID, Integer> countLeft(Collection<UUID> storeIds) {
        return storeIds.stream()
                .collect(Collectors.toMap(
                        Function.identity(),
                        storeId -> (int) findItems(findActive(storeId).id()).stream()
                                .filter(item -> !item.isTaken())
                                .count()));
    }

    private boolean belongs(ShoppingList list, UUID householdId) {
        return stores.get(list.storeId()).householdId().equals(householdId);
    }

    @Override
    public List<ListItem> findItems(UUID listId) {
        return items.values().stream()
                .filter(item -> item.listId().equals(listId))
                .sorted(Comparator.comparing(ListItem::addedAt))
                .toList();
    }

    @Override
    public void save(ShoppingList list) {
        lists.put(list.id(), list);
    }

    @Override
    public void save(ListItem item) {
        items.put(item.id(), item);
    }

    @Override
    public void deleteItem(UUID itemId) {
        items.remove(itemId);
    }

    @Override
    public Optional<UUID> findMutatedArticle(UUID householdId, UUID mutationId) {
        return Optional.ofNullable(mutations.get(List.of(householdId, mutationId)))
                .map(Mutation::articleId);
    }

    @Override
    public void saveMutation(UUID householdId, UUID mutationId, UUID articleId, Instant appliedAt) {
        mutations.put(List.of(householdId, mutationId), new Mutation(articleId, appliedAt));
    }

    @Override
    public void deleteMutationsBefore(UUID householdId, Instant limit) {
        mutations
                .entrySet()
                .removeIf(entry -> entry.getKey().get(0).equals(householdId)
                        && entry.getValue().appliedAt().isBefore(limit));
    }

    static final class MovingClock extends Clock {

        private Instant now = Instant.parse("2026-12-22T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
