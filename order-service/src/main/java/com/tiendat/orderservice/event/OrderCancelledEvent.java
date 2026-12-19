package com.tiendat.orderservice.event;

import lombok.Builder;

@Builder
public record OrderCancelledEvent(
        String eventId,
        String orderId
) {
}
