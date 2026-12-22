package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.Member;

public interface StartEnrolmentUseCase {

    Member start(String token, String firstName);
}
