package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.AccountRestMapper;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.domain.port.in.ListPasskeysUseCase;
import com.roucoux.listo.generated.api.AccountApi;
import com.roucoux.listo.generated.model.Passkey;
import com.roucoux.listo.generated.model.RecoveryCode;
import com.roucoux.listo.infrastructure.auth.PasskeyAuthentication;
import com.roucoux.listo.infrastructure.auth.SessionAccess;
import com.roucoux.listo.infrastructure.transaction.AccountTransaction;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AccountController implements AccountApi {

    private final FindMemberUseCase members;
    private final ListPasskeysUseCase passkeys;
    private final AccountTransaction account;
    private final AccountRestMapper mapper;
    private final SessionAccess access;
    private final HttpServletRequest request;

    AccountController(
            FindMemberUseCase members,
            ListPasskeysUseCase passkeys,
            AccountTransaction account,
            AccountRestMapper mapper,
            SessionAccess access,
            HttpServletRequest request) {
        this.members = members;
        this.passkeys = passkeys;
        this.account = account;
        this.mapper = mapper;
        this.access = access;
        this.request = request;
    }

    @Override
    public ResponseEntity<List<Passkey>> listPasskeys() {
        String currentId =
                CurrentMember.authentication() instanceof PasskeyAuthentication passkey ? passkey.credentialId() : null;
        return ResponseEntity.ok(
                mapper.toPasskeys(passkeys.list(CurrentMember.authentication().getName()), currentId));
    }

    @Override
    public ResponseEntity<Void> deletePasskey(String passkeyId) {
        Member member = CurrentMember.of(members);
        account.deletePasskey(member.id(), passkeyId, () -> access.endOtherSessions(member.username(), request));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<RecoveryCode> replaceRecoveryCode() {
        return ResponseEntity.ok(mapper.toRecoveryCode(
                account.replaceRecoveryCode(CurrentMember.of(members).id())));
    }
}
