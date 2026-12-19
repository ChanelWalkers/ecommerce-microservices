package com.tiendat.orderservice.event;

import lombok.Builder;

@Builder
public record OrderConfirmedEvent(
        String eventId,
        String orderId
) {
}
