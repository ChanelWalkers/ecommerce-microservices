package com.tiendat.productservice.dto.event;

import lombok.Builder;

@Builder
public record PaymentFailedEvent(
        String eventId,
        String orderId
) {
}
