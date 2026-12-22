package com.roucoux.listo.application.controller;

import com.roucoux.listo.domain.exception.business.HouseholdMissingException;
import com.roucoux.listo.domain.model.Member;
import com.roucoux.listo.domain.port.in.FindMemberUseCase;
import com.roucoux.listo.infrastructure.auth.SessionWatch;
import com.roucoux.listo.infrastructure.live.ListStream;
import com.roucoux.listo.infrastructure.live.ListStreams;
import com.roucoux.listo.infrastructure.live.SseChannel;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
class ListEventsController {

    private static final long NO_TIMEOUT = 0L;

    private final FindMemberUseCase members;
    private final ListStreams streams;
    private final SessionWatch sessions;

    ListEventsController(FindMemberUseCase members, ListStreams streams, SessionWatch sessions) {
        this.members = members;
        this.streams = streams;
        this.sessions = sessions;
    }

    @RequestMapping(path = "/list/events", method = RequestMethod.HEAD)
    ResponseEntity<Void> refuseHead() throws HttpRequestMethodNotSupportedException {
        throw new HttpRequestMethodNotSupportedException(HttpMethod.HEAD.name(), List.of(HttpMethod.GET.name()));
    }

    @GetMapping("/list/events")
    ResponseEntity<SseEmitter> events(HttpServletRequest request) throws IOException {
        Member member = CurrentMember.of(members);
        if (member.householdId() == null) {
            throw new HouseholdMissingException();
        }
        SseEmitter emitter = new SseEmitter(NO_TIMEOUT);
        emitter.send(SseEmitter.event().comment("open"));
        ListStream stream = streams.open(
                        member.householdId(),
                        member.id(),
                        sessions.watch(CurrentMember.authentication(), request),
                        new SseChannel(emitter))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        emitter.onCompletion(stream::gone);
        emitter.onError(failure -> stream.gone());
        emitter.onTimeout(stream::close);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform")
                .body(emitter);
    }
}
