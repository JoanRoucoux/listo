package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.RecoveryCodeRefusedException;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryCode;
import com.roucoux.listo.domain.model.RecoveryEntry;
import com.roucoux.listo.domain.model.RecoveryStart;
import com.roucoux.listo.domain.port.in.ReplaceRecoveryCodeUseCase;
import com.roucoux.listo.domain.port.in.StartRecoveryUseCase;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import java.util.UUID;
import java.util.random.RandomGenerator;

public class RecoveryService implements StartRecoveryUseCase, ReplaceRecoveryCodeUseCase {

    private final MemberRepositoryPort members;
    private final RandomGenerator random;

    public RecoveryService(MemberRepositoryPort members, RandomGenerator random) {
        this.members = members;
        this.random = random;
    }

    @Override
    public RecoveryStart recover(String typedCode) {
        String hash = RecoveryCode.parse(typedCode).hash();
        Member member = members.findByRecoveryCodeHash(hash).orElseThrow(RecoveryCodeRefusedException::new);
        return new RecoveryStart(member, new RecoveryEntry(hash));
    }

    @Override
    public RecoveryCode replace(UUID memberId) {
        Member member = members.lockById(memberId).orElseThrow();
        RecoveryCode code = RecoveryCode.generate(random);
        members.save(member.withRecoveryCodeHash(code.hash()));
        return code;
    }
}
