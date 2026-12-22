package com.roucoux.listo.application.controller;

import com.roucoux.listo.application.mapper.PositionRestMapper;
import com.roucoux.listo.domain.model.Position;
import com.roucoux.listo.domain.port.in.CreatePositionUseCase;
import com.roucoux.listo.domain.port.in.GetPositionUseCase;
import com.roucoux.listo.generated.api.PositionApi;
import com.roucoux.listo.generated.model.CreatePositionRequest;
import com.roucoux.listo.generated.model.PositionResponse;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PositionController implements PositionApi {
    private final CreatePositionUseCase createPosition;
    private final GetPositionUseCase getPosition;
    private final PositionRestMapper mapper;

    PositionController(
            CreatePositionUseCase createPosition, GetPositionUseCase getPosition, PositionRestMapper mapper) {
        this.createPosition = createPosition;
        this.getPosition = getPosition;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<PositionResponse> createPosition(CreatePositionRequest request) {
        Position position = createPosition.create(request.getIsin(), request.getQuantity());
        return ResponseEntity.created(URI.create("/position/" + position.id())).body(mapper.toResponse(position));
    }

    @Override
    public ResponseEntity<PositionResponse> getPositionById(UUID id) {
        return getPosition
                .byId(id)
                .map(mapper::toResponse)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
