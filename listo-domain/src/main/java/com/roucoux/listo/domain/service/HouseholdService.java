package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.HouseholdExistsException;
import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.Invitation;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.ListEvent;
import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Names;
import com.roucoux.listo.domain.model.SecretToken;
import com.roucoux.listo.domain.model.ShoppingList;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.in.CreateHouseholdUseCase;
import com.roucoux.listo.domain.port.in.CreateInvitationUseCase;
import com.roucoux.listo.domain.port.in.GetStoreUseCase;
import com.roucoux.listo.domain.port.in.ListMembersUseCase;
import com.roucoux.listo.domain.port.in.OrderAislesUseCase;
import com.roucoux.listo.domain.port.out.ArticleRepositoryPort;
import com.roucoux.listo.domain.port.out.HouseholdRepositoryPort;
import com.roucoux.listo.domain.port.out.InvitationRepositoryPort;
import com.roucoux.listo.domain.port.out.ListEventPort;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.ShoppingListRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.random.RandomGenerator;

public class HouseholdService
        implements CreateHouseholdUseCase,
                ListMembersUseCase,
                CreateInvitationUseCase,
                GetStoreUseCase,
                OrderAislesUseCase {

    private final MemberRepositoryPort members;
    private final HouseholdRepositoryPort households;
    private final InvitationRepositoryPort invitations;
    private final ArticleRepositoryPort articles;
    private final ShoppingListRepositoryPort lists;
    private final ListEventPort events;
    private final Clock clock;
    private final RandomGenerator random;

    public HouseholdService(
            MemberRepositoryPort members,
            HouseholdRepositoryPort households,
            InvitationRepositoryPort invitations,
            ArticleRepositoryPort articles,
            ShoppingListRepositoryPort lists,
            ListEventPort events,
            Clock clock,
            RandomGenerator random) {
        this.members = members;
        this.households = households;
        this.invitations = invitations;
        this.articles = articles;
        this.lists = lists;
        this.events = events;
        this.clock = clock;
        this.random = random;
    }

    @Override
    public Household create(UUID memberId, String name, String storeName, List<Aisle> aisles) {
        Member member = members.lockById(memberId).orElseThrow();
        if (member.householdId() != null) {
            throw new HouseholdExistsException();
        }
        Household household = new Household(UUID.randomUUID(), Names.normalize(name), clock.instant());
        households.save(household);
        Store store =
                new Store(UUID.randomUUID(), household.id(), Names.normalize(storeName), household.createdAt(), aisles);
        households.save(store);
        articles.copyStarterCatalogue(household.id());
        lists.save(ShoppingList.open(store.id(), household.createdAt()));
        members.save(member.joining(household.id()));
        return household;
    }

    @Override
    public List<Member> members(UUID memberId) {
        return members.findByHousehold(householdOf(memberId));
    }

    @Override
    public IssuedInvitation invite(UUID memberId) {
        UUID householdId = householdOf(memberId);
        SecretToken token = SecretToken.generate(random);
        Instant now = clock.instant();
        Instant expiresAt = now.plus(Invitation.VALIDITY);
        invitations.save(
                new Invitation(UUID.randomUUID(), token.hash(), householdId, memberId, now, expiresAt, null, null));
        return new IssuedInvitation(token, expiresAt);
    }

    @Override
    public Store store(UUID memberId) {
        return households.findStoreOf(householdOf(memberId)).orElseThrow();
    }

    @Override
    public Store order(UUID memberId, List<Aisle> aisles) {
        Member author = Memberships.housedMember(members, memberId);
        Store store = households.lockStoreOf(author.householdId()).orElseThrow();
        if (store.aisles().equals(aisles)) {
            return store;
        }
        households.replaceAisles(store.id(), aisles);
        ShoppingList list = lists.findActive(store.id());
        boolean anythingTaken = lists.findItems(list.id()).stream().anyMatch(ListItem::isTaken);
        ShoppingList changed = list.changed(anythingTaken, clock.instant());
        lists.save(changed);
        events.publish(
                new ListEvent(ListEvent.Type.STORE_CHANGED, author.householdId(), changed, author, null, null, null));
        return new Store(store.id(), store.householdId(), store.name(), store.createdAt(), aisles);
    }

    private UUID householdOf(UUID memberId) {
        return Memberships.householdOf(members, memberId);
    }
}
