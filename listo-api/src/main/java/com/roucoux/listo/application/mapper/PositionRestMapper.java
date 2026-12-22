package com.roucoux.listo.application.mapper;

import com.roucoux.listo.domain.model.Position;
import com.roucoux.listo.generated.model.PositionResponse;
import java.time.ZoneOffset;
import org.springframework.stereotype.Component;

@Component
public class PositionRestMapper {
    public PositionResponse toResponse(Position position) {
        PositionResponse response = new PositionResponse();
        response.setId(position.id());
        response.setIsin(position.isin());
        response.setQuantity(position.quantity());
        response.setPrice(position.price());
        response.setStatus(PositionResponse.StatusEnum.valueOf(position.status().name()));
        response.setCreatedAt(position.createdAt().atOffset(ZoneOffset.UTC));
        return response;
    }
}
