package com.roucoux.listo.domain.port.out;

import com.roucoux.listo.domain.model.Passkey;
import java.util.List;

public interface PasskeyRepositoryPort {

    List<Passkey> findPasskeysOf(String username);

    void delete(String passkeyId);

    void forgetUser(String username);
}
