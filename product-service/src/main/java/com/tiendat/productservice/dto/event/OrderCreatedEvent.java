package com.tiendat.productservice.dto.event;

import java.util.List;

public record OrderCreatedEvent(
        String eventId,
        String orderId,
        List<OrderItemEventResponse> items,
        Integer totalAmount
) {
}
