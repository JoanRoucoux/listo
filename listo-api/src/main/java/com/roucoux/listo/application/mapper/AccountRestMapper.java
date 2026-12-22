package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.model.RecoveryCode;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AccountRestMapper {

    public List<com.roucoux.listo.generated.model.Passkey> toPasskeys(List<Passkey> passkeys, String currentId) {
        return passkeys.stream()
                .map(passkey -> toPasskey(passkey, passkey.id().equals(currentId)))
                .toList();
    }

    public com.roucoux.listo.generated.model.RecoveryCode toRecoveryCode(RecoveryCode code) {
        return new com.roucoux.listo.generated.model.RecoveryCode(code.formatted());
    }

    private static com.roucoux.listo.generated.model.Passkey toPasskey(Passkey passkey, boolean current) {
        var response = new com.roucoux.listo.generated.model.Passkey(
                passkey.id(), passkey.label(), passkey.createdAt().atOffset(ZoneOffset.UTC), current);
        if (passkey.lastUsedAt() != null) {
            response.setLastUsedAt(passkey.lastUsedAt().atOffset(ZoneOffset.UTC));
        }
        return response;
    }
}
