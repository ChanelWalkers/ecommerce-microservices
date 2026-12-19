package com.tiendat.orderservice.event;

public record PaymentCompletedEvent(
        String eventId,
        String orderId
) {
}
