package com.tiendat.orderservice.event;

import lombok.Builder;

import java.util.List;

@Builder
public record OrderCreatedEvent(
        String eventId,
        String orderId,
        List<OrderItemEventResponse> items,
        Integer totalAmount
) {
}
