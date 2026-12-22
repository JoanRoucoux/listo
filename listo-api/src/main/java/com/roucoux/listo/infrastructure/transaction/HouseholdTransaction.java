package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.Store;
import com.roucoux.listo.domain.port.in.CreateHouseholdUseCase;
import com.roucoux.listo.domain.port.in.CreateInvitationUseCase;
import com.roucoux.listo.domain.port.in.OrderAislesUseCase;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class HouseholdTransaction {

    private final CreateHouseholdUseCase creating;
    private final CreateInvitationUseCase inviting;

    private final OrderAislesUseCase ordering;

    HouseholdTransaction(
            CreateHouseholdUseCase creating, CreateInvitationUseCase inviting, OrderAislesUseCase ordering) {
        this.ordering = ordering;
        this.creating = creating;
        this.inviting = inviting;
    }

    @Transactional
    public Household create(UUID memberId, String name, String storeName, List<Aisle> aisles) {
        return creating.create(memberId, name, storeName, aisles);
    }

    @Transactional
    public IssuedInvitation invite(UUID memberId) {
        return inviting.invite(memberId);
    }

    @Transactional
    public Store order(UUID memberId, List<Aisle> aisles) {
        return ordering.order(memberId, aisles);
    }
}
