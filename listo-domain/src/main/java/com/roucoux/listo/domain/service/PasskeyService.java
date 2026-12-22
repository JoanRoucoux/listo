package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.exception.business.LastPasskeyException;
import com.roucoux.listo.domain.exception.business.PasskeyNotFoundException;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.port.in.DeletePasskeyUseCase;
import com.roucoux.listo.domain.port.in.ListPasskeysUseCase;
import com.roucoux.listo.domain.port.out.MemberRepositoryPort;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import java.util.List;
import java.util.UUID;

public class PasskeyService implements ListPasskeysUseCase, DeletePasskeyUseCase {

    private final MemberRepositoryPort members;
    private final PasskeyRepositoryPort passkeys;

    public PasskeyService(MemberRepositoryPort members, PasskeyRepositoryPort passkeys) {
        this.members = members;
        this.passkeys = passkeys;
    }

    @Override
    public List<Passkey> list(String username) {
        return passkeys.findPasskeysOf(username);
    }

    @Override
    public void delete(UUID memberId, String passkeyId) {
        Member member = members.lockById(memberId).orElseThrow();
        List<Passkey> owned = passkeys.findPasskeysOf(member.username());
        if (owned.stream().noneMatch(passkey -> passkey.id().equals(passkeyId))) {
            throw new PasskeyNotFoundException();
        }
        if (owned.size() == 1) {
            throw new LastPasskeyException();
        }
        passkeys.delete(passkeyId);
    }
}
