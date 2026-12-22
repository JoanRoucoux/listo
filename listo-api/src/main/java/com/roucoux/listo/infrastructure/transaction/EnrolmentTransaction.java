package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.port.in.CompleteEnrolmentUseCase;
import com.roucoux.listo.domain.port.in.StartEnrolmentUseCase;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class EnrolmentTransaction {

    private final StartEnrolmentUseCase starting;
    private final CompleteEnrolmentUseCase completing;

    EnrolmentTransaction(StartEnrolmentUseCase starting, CompleteEnrolmentUseCase completing) {
        this.starting = starting;
        this.completing = completing;
    }

    @Transactional
    public Member start(String token, String firstName) {
        return starting.start(token, firstName);
    }

    @Transactional
    public Completion complete(
            UUID memberId, RecoveryEntry recovery, String ownPasskeyId, Consumer<Member> whileLocked) {
        Completion completion = completing.complete(memberId, recovery, ownPasskeyId);
        whileLocked.accept(completion.member());
        return completion;
    }
}
