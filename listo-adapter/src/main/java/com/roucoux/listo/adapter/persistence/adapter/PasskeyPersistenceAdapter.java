package com.roucoux.listo.adapter.persistence.adapter;

import com.roucoux.listo.adapter.persistence.repository.PasskeyJpaRepository;
import com.roucoux.listo.adapter.persistence.repository.PasskeyUserJpaRepository;
import com.roucoux.listo.domain.model.Passkey;
import com.roucoux.listo.domain.port.out.PasskeyRepositoryPort;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class PasskeyPersistenceAdapter implements PasskeyRepositoryPort {

    private final PasskeyJpaRepository passkeys;
    private final PasskeyUserJpaRepository users;

    PasskeyPersistenceAdapter(PasskeyJpaRepository passkeys, PasskeyUserJpaRepository users) {
        this.passkeys = passkeys;
        this.users = users;
    }

    @Override
    public List<Passkey> findPasskeysOf(String username) {
        return passkeys.findByUsername(username).stream()
                .map(found -> new Passkey(
                        found.credentialId(), found.label(), instant(found.created()), instant(found.lastUsed())))
                .toList();
    }

    @Override
    @Transactional
    public void delete(String passkeyId) {
        passkeys.deleteById(passkeyId);
    }

    @Override
    @Transactional
    public void forgetUser(String username) {
        passkeys.deleteAll(passkeys.findByUsername(username));
        users.findByName(username).ifPresent(users::delete);
    }

    private static Instant instant(Timestamp stored) {
        return stored == null ? null : stored.toInstant();
    }
}
