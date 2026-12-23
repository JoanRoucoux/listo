package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.Notebook;
import com.roucoux.listo.domain.port.in.GetNotebookUseCase;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.NotebookFactsPort;
import java.time.Clock;
import java.time.ZoneId;
import java.util.UUID;

public class NotebookService implements GetNotebookUseCase {

    private final MemberRepositoryPort members;
    private final NotebookFactsPort facts;
    private final Clock clock;
    private final ZoneId zone;

    public NotebookService(MemberRepositoryPort members, NotebookFactsPort facts, Clock clock, ZoneId zone) {
        this.members = members;
        this.facts = facts;
        this.clock = clock;
        this.zone = zone;
    }

    @Override
    public Notebook notebook(UUID memberId) {
        UUID householdId = Memberships.householdOf(members, memberId);
        return Stickers.of(facts.read(householdId), clock.instant(), zone);
    }
}
