package com.tiendat.orderservice.event;

import lombok.Builder;

@Builder
public record StockReleasedEvent(
        String eventId,
        String orderId
) {
}
