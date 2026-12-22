package com.roucoux.listo.infrastructure.transaction;

import com.roucoux.listo.domain.model.RecoveryCode;
import com.roucoux.listo.domain.port.in.DeletePasskeyUseCase;
import com.roucoux.listo.domain.port.in.ReplaceRecoveryCodeUseCase;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AccountTransaction {

    private final ReplaceRecoveryCodeUseCase replacing;
    private final DeletePasskeyUseCase deleting;

    AccountTransaction(ReplaceRecoveryCodeUseCase replacing, DeletePasskeyUseCase deleting) {
        this.replacing = replacing;
        this.deleting = deleting;
    }

    @Transactional
    public RecoveryCode replaceRecoveryCode(UUID memberId) {
        return replacing.replace(memberId);
    }

    @Transactional
    public void deletePasskey(UUID memberId, String passkeyId, Runnable whileLocked) {
        deleting.delete(memberId, passkeyId);
        whileLocked.run();
    }
}
