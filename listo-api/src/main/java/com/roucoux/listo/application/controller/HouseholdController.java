package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.HouseholdRestMapper;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.ListMembersUseCase;
import com.roucoux.listo.generated.api.HouseholdApi;
import com.roucoux.listo.generated.model.Household;
import com.roucoux.listo.generated.model.HouseholdCreation;
import com.roucoux.listo.generated.model.HouseholdMember;
import com.roucoux.listo.generated.model.Invitation;
import com.roucoux.listo.infrastructure.transaction.HouseholdTransaction;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class HouseholdController implements HouseholdApi {

    private final FindMemberUseCase members;
    private final ListMembersUseCase listing;
    private final HouseholdTransaction households;
    private final HouseholdRestMapper mapper;

    HouseholdController(
            FindMemberUseCase members,
            ListMembersUseCase listing,
            HouseholdTransaction households,
            HouseholdRestMapper mapper) {
        this.members = members;
        this.listing = listing;
        this.households = households;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<Household> createHousehold(HouseholdCreation creation) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toHousehold(households.create(
                        CurrentMember.of(members).id(),
                        creation.getName(),
                        creation.getStoreName(),
                        mapper.toAisles(Bodies.withoutNull(creation.getAisles())))));
    }

    @Override
    public ResponseEntity<List<HouseholdMember>> listMembers() {
        Member caller = CurrentMember.of(members);
        return ResponseEntity.ok(mapper.toMembers(listing.members(caller.id()), caller.id()));
    }

    @Override
    public ResponseEntity<Invitation> createInvitation() {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(mapper.toInvitation(
                        households.invite(CurrentMember.of(members).id())));
    }
}
