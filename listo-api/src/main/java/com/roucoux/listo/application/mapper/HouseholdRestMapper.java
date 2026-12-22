package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Aisle;
import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.IssuedInvitation;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.generated.model.HouseholdMember;
import com.roucoux.listo.generated.model.Invitation;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class HouseholdRestMapper {

    public com.roucoux.listo.generated.model.Household toHousehold(Household household) {
        return new com.roucoux.listo.generated.model.Household(household.id(), household.name());
    }

    public List<Aisle> toAisles(Collection<com.roucoux.listo.generated.model.Aisle> aisles) {
        return aisles.stream().map(aisle -> Aisle.ofCode(aisle.getValue())).toList();
    }

    public List<HouseholdMember> toMembers(List<Member> members, UUID callerId) {
        return members.stream()
                .map(member -> new HouseholdMember(
                        member.id(),
                        member.firstName(),
                        member.id().equals(callerId),
                        member.enrolledAt().atOffset(ZoneOffset.UTC)))
                .toList();
    }

    public Invitation toInvitation(IssuedInvitation invitation) {
        return new Invitation(invitation.token().value(), invitation.expiresAt().atOffset(ZoneOffset.UTC));
    }
}
