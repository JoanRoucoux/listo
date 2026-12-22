package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Household;
import com.roucoux.listo.domain.model.SessionDescription;
import com.roucoux.listo.generated.model.EnrolmentKind;
import com.roucoux.listo.generated.model.Session;
import com.roucoux.listo.generated.model.SessionEnrolment;
import com.roucoux.listo.generated.model.SessionMember;
import com.roucoux.listo.generated.model.SessionState;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class SessionRestMapper {

    public Session toSession(SessionDescription description) {
        Session session = new Session(
                stateOf(description),
                new SessionMember(
                        description.member().id(), description.member().firstName()));
        Household household = description.household();
        if (household != null) {
            session.setHousehold(new com.roucoux.listo.generated.model.Household(household.id(), household.name()));
        }
        SessionDescription.Enrolment enrolment = description.enrolment();
        if (enrolment != null) {
            session.setEnrolment(new SessionEnrolment(
                    EnrolmentKind.fromValue(enrolment.kind().name().toLowerCase(Locale.ROOT)),
                    enrolment.passkeyCreated()));
        }
        return session;
    }

    private static SessionState stateOf(SessionDescription description) {
        if (description.enrolment() != null) {
            return SessionState.ENROLLING;
        }
        return description.household() == null ? SessionState.WITHOUT_HOUSEHOLD : SessionState.READY;
    }
}
