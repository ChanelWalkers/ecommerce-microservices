package com.tiendat.productservice.dto.event;

import lombok.Builder;

@Builder
public record StockReleasedEvent(
        String eventId,
        String orderId
) {
}
