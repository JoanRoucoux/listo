package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.EnrolmentPreview;
import com.roucoux.listo.domain.model.RecoveryCode;
import com.roucoux.listo.generated.model.EnrolmentKind;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class EnrolmentRestMapper {

    public com.roucoux.listo.generated.model.EnrolmentPreview toPreview(EnrolmentPreview preview) {
        var response = new com.roucoux.listo.generated.model.EnrolmentPreview(
                EnrolmentKind.fromValue(preview.kind().name().toLowerCase(Locale.ROOT)));
        response.setInviterFirstName(preview.inviterFirstName());
        response.setHouseholdName(preview.householdName());
        response.setFirstName(preview.firstName());
        return response;
    }

    public com.roucoux.listo.generated.model.RecoveryCode toRecoveryCode(RecoveryCode code) {
        return new com.roucoux.listo.generated.model.RecoveryCode(code.formatted());
    }
}
