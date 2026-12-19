package com.tiendat.productservice.dto.event;

import lombok.Builder;

@Builder
public record OrderItemEventResponse(
        String productId,
        Integer price,
        Integer quantity
) {
}