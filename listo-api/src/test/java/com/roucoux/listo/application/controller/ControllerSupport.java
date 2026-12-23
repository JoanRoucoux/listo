package com.roucoux.listo.application.controller;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import com.roucoux.listo.application.mapper.AccountRestMapper;
import com.roucoux.listo.application.mapper.CatalogueRestMapper;
import com.roucoux.listo.application.mapper.EnrolmentRestMapper;
import com.roucoux.listo.application.mapper.HistoryRestMapper;
import com.roucoux.listo.application.mapper.HouseholdRestMapper;
import com.roucoux.listo.application.mapper.MenuRestMapper;
import com.roucoux.listo.application.mapper.NotebookRestMapper;
import com.roucoux.listo.application.mapper.RecipeRestMapper;
import com.roucoux.listo.application.mapper.SessionRestMapper;
import com.roucoux.listo.application.mapper.ShoppingListRestMapper;
import com.roucoux.listo.application.mapper.StoreRestMapper;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.port.in.AddItemUseCase;
import com.roucoux.listo.domain.port.in.AddToListUseCase;
import com.roucoux.listo.domain.port.in.ChangeItemUseCase;
import com.roucoux.listo.domain.port.in.ChangeMealUseCase;
import com.roucoux.listo.domain.port.in.CompleteEnrolmentUseCase;
import com.roucoux.listo.domain.port.in.CookRecipeUseCase;
import com.roucoux.listo.domain.port.in.CopyWeekUseCase;
import com.roucoux.listo.domain.port.in.CreateHouseholdUseCase;
import com.roucoux.listo.domain.port.in.CreateInvitationUseCase;
import com.roucoux.listo.domain.port.in.CreateRecipeUseCase;
import com.roucoux.listo.domain.port.in.CreateStoreUseCase;
import com.roucoux.listo.domain.port.in.DeletePasskeyUseCase;
import com.roucoux.listo.domain.port.in.DescribeSessionUseCase;
import com.roucoux.listo.domain.port.in.EditArticleUseCase;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.FinishListUseCase;
import com.roucoux.listo.domain.port.in.GetListUseCase;
import com.roucoux.listo.domain.port.in.GetMenuUseCase;
import com.roucoux.listo.domain.port.in.GetNotebookUseCase;
import com.roucoux.listo.domain.port.in.GetRecapUseCase;
import com.roucoux.listo.domain.port.in.GetStoreUseCase;
import com.roucoux.listo.domain.port.in.ImportRecipeUseCase;
import com.roucoux.listo.domain.port.in.ListArticlesUseCase;
import com.roucoux.listo.domain.port.in.ListMembersUseCase;
import com.roucoux.listo.domain.port.in.ListPasskeysUseCase;
import com.roucoux.listo.domain.port.in.ListPastListsUseCase;
import com.roucoux.listo.domain.port.in.ListPastWeeksUseCase;
import com.roucoux.listo.domain.port.in.ListRecipesUseCase;
import com.roucoux.listo.domain.port.in.ListStoresUseCase;
import com.roucoux.listo.domain.port.in.ListUsualArticlesUseCase;
import com.roucoux.listo.domain.port.in.OrderAislesUseCase;
import com.roucoux.listo.domain.port.in.PlanMealUseCase;
import com.roucoux.listo.domain.port.in.PreviewEnrolmentUseCase;
import com.roucoux.listo.domain.port.in.RegisterPasskeyUseCase;
import com.roucoux.listo.domain.port.in.RemoveArticleUseCase;
import com.roucoux.listo.domain.port.in.RemoveItemUseCase;
import com.roucoux.listo.domain.port.in.RemoveMealUseCase;
import com.roucoux.listo.domain.port.in.RemoveRecipeUseCase;
import com.roucoux.listo.domain.port.in.RemoveStoreUseCase;
import com.roucoux.listo.domain.port.in.RenameStoreUseCase;
import com.roucoux.listo.domain.port.in.ReplaceRecoveryCodeUseCase;
import com.roucoux.listo.domain.port.in.StartEnrolmentUseCase;
import com.roucoux.listo.domain.port.in.StartRecoveryUseCase;
import com.roucoux.listo.domain.port.in.TakeItemUseCase;
import com.roucoux.listo.domain.port.in.UpdateRecipeUseCase;
import com.roucoux.listo.domain.port.in.WithdrawRecipeUseCase;
import com.roucoux.listo.infrastructure.auth.Authorities;
import com.roucoux.listo.infrastructure.auth.EnrollingAuthentication;
import com.roucoux.listo.infrastructure.auth.ImportThrottle;
import com.roucoux.listo.infrastructure.auth.PasskeyAuthentication;
import com.roucoux.listo.infrastructure.auth.SessionAccess;
import com.roucoux.listo.infrastructure.auth.SessionWatch;
import com.roucoux.listo.infrastructure.config.SecurityConfig;
import com.roucoux.listo.infrastructure.live.ListStreams;
import com.roucoux.listo.infrastructure.transaction.AccountTransaction;
import com.roucoux.listo.infrastructure.transaction.CatalogueTransaction;
import com.roucoux.listo.infrastructure.transaction.EnrolmentTransaction;
import com.roucoux.listo.infrastructure.transaction.HistoryTransaction;
import com.roucoux.listo.infrastructure.transaction.HouseholdTransaction;
import com.roucoux.listo.infrastructure.transaction.MenuTransaction;
import com.roucoux.listo.infrastructure.transaction.NotebookTransaction;
import com.roucoux.listo.infrastructure.transaction.RecipeTransaction;
import com.roucoux.listo.infrastructure.transaction.ShoppingListTransaction;
import com.roucoux.listo.infrastructure.transaction.StoreTransaction;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@Import({
    SecurityConfig.class,
    ControllerSupport.ClockConfig.class,
    SessionRestMapper.class,
    EnrolmentRestMapper.class,
    AccountRestMapper.class,
    HouseholdRestMapper.class,
    StoreRestMapper.class,
    ShoppingListRestMapper.class,
    CatalogueRestMapper.class,
    EnrolmentTransaction.class,
    AccountTransaction.class,
    HouseholdTransaction.class,
    ShoppingListTransaction.class,
    StoreTransaction.class,
    RecipeTransaction.class,
    RecipeRestMapper.class,
    MenuTransaction.class,
    MenuRestMapper.class,
    HistoryTransaction.class,
    CatalogueTransaction.class,
    HistoryRestMapper.class,
    NotebookTransaction.class,
    NotebookRestMapper.class,
    ImportThrottle.class
})
abstract class ControllerSupport {

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfig {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    static final UUID ALEX_ID = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    FindMemberUseCase members;

    @MockitoBean
    PreviewEnrolmentUseCase previews;

    @MockitoBean
    StartEnrolmentUseCase starting;

    @MockitoBean
    CompleteEnrolmentUseCase completing;

    @MockitoBean
    StartRecoveryUseCase recoveries;

    @MockitoBean
    ReplaceRecoveryCodeUseCase replacing;

    @MockitoBean
    DescribeSessionUseCase sessions;

    @MockitoBean
    ListPasskeysUseCase passkeys;

    @MockitoBean
    DeletePasskeyUseCase deleting;

    @MockitoBean
    CreateHouseholdUseCase creating;

    @MockitoBean
    ListMembersUseCase listing;

    @MockitoBean
    CreateInvitationUseCase inviting;

    @MockitoBean
    GetStoreUseCase stores;

    @MockitoBean
    ListStoresUseCase listingStores;

    @MockitoBean
    CreateStoreUseCase creatingStores;

    @MockitoBean
    RenameStoreUseCase renaming;

    @MockitoBean
    RemoveStoreUseCase removingStores;

    @MockitoBean
    AddItemUseCase adding;

    @MockitoBean
    ChangeItemUseCase changing;

    @MockitoBean
    RemoveItemUseCase removing;

    @MockitoBean
    TakeItemUseCase taking;

    @MockitoBean
    FinishListUseCase finishing;

    @MockitoBean
    GetListUseCase reading;

    @MockitoBean
    ListArticlesUseCase articles;

    @MockitoBean
    EditArticleUseCase editingArticles;

    @MockitoBean
    RemoveArticleUseCase removingArticles;

    @MockitoBean
    OrderAislesUseCase ordering;

    @MockitoBean
    RegisterPasskeyUseCase registrations;

    @MockitoBean
    AddToListUseCase addingSeveral;

    @MockitoBean
    WithdrawRecipeUseCase withdrawing;

    @MockitoBean
    ListRecipesUseCase readingRecipes;

    @MockitoBean
    CreateRecipeUseCase creatingRecipes;

    @MockitoBean
    UpdateRecipeUseCase updatingRecipes;

    @MockitoBean
    RemoveRecipeUseCase removingRecipes;

    @MockitoBean
    CookRecipeUseCase cooking;

    @MockitoBean
    GetMenuUseCase readingMenu;

    @MockitoBean
    PlanMealUseCase planningMeals;

    @MockitoBean
    ChangeMealUseCase changingMeals;

    @MockitoBean
    RemoveMealUseCase removingMeals;

    @MockitoBean
    ListPastWeeksUseCase pastWeeks;

    @MockitoBean
    CopyWeekUseCase copyingWeeks;

    @MockitoBean
    ListPastListsUseCase pastLists;

    @MockitoBean
    GetRecapUseCase recaps;

    @MockitoBean
    ListUsualArticlesUseCase usualArticles;

    @MockitoBean
    ImportRecipeUseCase importing;

    @MockitoBean
    SessionAccess access;

    @MockitoBean
    ListStreams listStreams;

    @MockitoBean
    GetNotebookUseCase notebooks;

    @MockitoBean
    SessionWatch watch;

    @MockitoBean
    WebAuthnRelyingPartyOperations relyingParty;

    @MockitoBean
    PublicKeyCredentialUserEntityRepository userEntities;

    @MockitoBean
    UserCredentialRepository credentials;

    Member enrolledAlex() {
        Member alex = new Member(ALEX_ID, "Alex", "Alex", null, "a".repeat(64), NOW, NOW);
        when(members.findByUsername("Alex")).thenReturn(Optional.of(alex));
        return alex;
    }

    Member unenrolledAlex() {
        Member alex = new Member(ALEX_ID, "Alex", "Alex", null, null, NOW, null);
        when(members.findByUsername("Alex")).thenReturn(Optional.of(alex));
        return alex;
    }

    private void open() {
        when(registrations.isOpen(
                        argThat(claim -> claim != null && claim.memberId().equals(ALEX_ID))))
                .thenReturn(true);
    }

    RequestPostProcessor member() {
        enrolledAlex();
        open();
        return authentication(new PasskeyAuthentication(
                ALEX_ID,
                ImmutablePublicKeyCredentialUserEntity.builder()
                        .name("Alex")
                        .id(Bytes.random())
                        .displayName("Alex")
                        .build(),
                List.of(new SimpleGrantedAuthority(Authorities.MEMBER)),
                "current-key"));
    }

    RequestPostProcessor enrolling() {
        unenrolledAlex();
        open();
        return authentication(new EnrollingAuthentication("Alex", ALEX_ID, null));
    }

    RequestPostProcessor recovering(RecoveryEntry entry) {
        enrolledAlex();
        open();
        return authentication(new EnrollingAuthentication("Alex", ALEX_ID, entry));
    }
}
