package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Passkey;
import java.util.List;

public interface ListPasskeysUseCase {

    List<Passkey> list(String username);
}
