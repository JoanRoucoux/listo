package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.Member;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.util.List;

final class Scenario {

    static final String FOUNDER = "founder-token";

    final InMemory store = new InMemory();
    final SecureRandom random = new SecureRandom();
    final EnrolmentService enrolment = new EnrolmentService(store, store, store, store, store.clock, random, FOUNDER);
    final RecoveryService recovery = new RecoveryService(store, random);
    final HouseholdService household = new HouseholdService(store, store, store, store, store, store.clock, random);
    final StoreService stores = new StoreService(store, store, store, store, store, store.clock);
    final CatalogueService catalogue =
            new CatalogueService(store, store, store, store, store, store, store, store.clock);
    final ShoppingListService lists =
            new ShoppingListService(store, store, store, store, store, store, store, store.clock);
    final ListAdditionService additions =
            new ListAdditionService(store, store, store, store, store, store, store, store.clock);
    static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    final RecipeService recipes =
            new RecipeService(store, store, store, store, store, store, store, store, store.clock, PARIS);
    final HistoryService history = new HistoryService(store, store, store, store);
    final MenuService menus = new MenuService(store, store, store, store, store, store, store.clock, PARIS);
    final NotebookService notebooks = new NotebookService(store, store, store.clock, PARIS);
    final PasskeyService passkeys = new PasskeyService(store, store);
    final SessionService sessions = new SessionService(store, store, store, store);
    final RegistrationService registrations = new RegistrationService(store, store);
    final MemberService members = new MemberService(store);

    Completion founder(String firstName) {
        Member member = enrolment.start(FOUNDER, firstName);
        store.addPasskey(member.username(), "key-" + member.username());
        return enrolment.complete(member.id(), null, "key-" + member.username());
    }

    Completion founderWithHousehold(String firstName) {
        Completion completion = founder(firstName);
        household.create(completion.member().id(), "Maison", "Marché", List.of(Aisle.FRESH, Aisle.BAKERY));
        return completion;
    }

    IssuedInvitation invite(Completion from) {
        return household.invite(from.member().id());
    }
}
