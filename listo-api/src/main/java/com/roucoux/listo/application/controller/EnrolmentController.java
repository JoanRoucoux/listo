package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.EnrolmentRestMapper;
import com.roucoux.listo.domain.model.Completion;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.model.RecoveryStart;
import com.roucoux.listo.domain.port.in.PreviewEnrolmentUseCase;
import com.roucoux.listo.domain.port.in.StartRecoveryUseCase;
import com.roucoux.listo.generated.api.EnrolmentApi;
import com.roucoux.listo.generated.model.EnrolmentLink;
import com.roucoux.listo.generated.model.EnrolmentPreview;
import com.roucoux.listo.generated.model.EnrolmentStart;
import com.roucoux.listo.generated.model.RecoveryCode;
import com.roucoux.listo.infrastructure.auth.EnrollingAuthentication;
import com.roucoux.listo.infrastructure.auth.RecoveryThrottle;
import com.roucoux.listo.infrastructure.auth.SessionAccess;
import com.roucoux.listo.infrastructure.transaction.EnrolmentTransaction;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;

@RestController
class EnrolmentController implements EnrolmentApi {

    private final PreviewEnrolmentUseCase previews;
    private final StartRecoveryUseCase recoveries;
    private final EnrolmentTransaction enrolments;
    private final EnrolmentRestMapper mapper;
    private final SessionAccess access;
    private final RecoveryThrottle throttle;
    private final HttpServletRequest request;
    private final HttpServletResponse response;

    EnrolmentController(
            PreviewEnrolmentUseCase previews,
            StartRecoveryUseCase recoveries,
            EnrolmentTransaction enrolments,
            EnrolmentRestMapper mapper,
            SessionAccess access,
            RecoveryThrottle throttle,
            HttpServletRequest request,
            HttpServletResponse response) {
        this.previews = previews;
        this.recoveries = recoveries;
        this.enrolments = enrolments;
        this.mapper = mapper;
        this.access = access;
        this.throttle = throttle;
        this.request = request;
        this.response = response;
    }

    @Override
    public ResponseEntity<EnrolmentPreview> previewEnrolment(EnrolmentLink link) {
        return ResponseEntity.ok(mapper.toPreview(previews.preview(link.getToken())));
    }

    @Override
    public ResponseEntity<Void> startEnrolment(EnrolmentStart start) {
        Member member = enrolments.start(start.getToken(), start.getFirstName());
        access.openLimited(member, null, request, response);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> startRecovery(RecoveryCode code) {
        RecoveryStart start = recoveries.recover(code.getCode());
        throttle.recordSuccess(request.getRemoteAddr());
        access.openLimited(start.member(), start.entry(), request, response);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<RecoveryCode> completeEnrolment() {
        Authentication authentication = CurrentMember.authentication();
        String passkeyId = access.ownPasskey(authentication, request);
        Completion completion = enrolments.complete(
                CurrentMember.id(),
                authentication instanceof EnrollingAuthentication limited ? limited.recovery() : null,
                passkeyId,
                member -> access.endOtherSessions(member.username(), request));
        access.openFull(completion.member(), passkeyId, request, response);
        return ResponseEntity.ok(mapper.toRecoveryCode(completion.recoveryCode()));
    }
}
