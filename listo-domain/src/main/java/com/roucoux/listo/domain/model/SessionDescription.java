package com.roucoux.listo.domain.model;

public record SessionDescription(Member member, Household household, Enrolment enrolment) {

    public record Enrolment(EnrolmentKind kind, boolean passkeyCreated) {}
}
