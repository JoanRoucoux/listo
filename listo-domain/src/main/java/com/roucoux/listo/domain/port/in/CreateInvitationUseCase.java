package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.IssuedInvitation;
import java.util.UUID;

public interface CreateInvitationUseCase {

    IssuedInvitation invite(UUID memberId);
}
