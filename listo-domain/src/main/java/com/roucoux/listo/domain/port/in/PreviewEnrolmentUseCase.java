package com.roucoux.listo.domain.port.in;

import com.roucoux.listo.domain.model.EnrolmentPreview;

public interface PreviewEnrolmentUseCase {

    EnrolmentPreview preview(String token);
}
