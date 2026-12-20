package com.tiendat.orderservice.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductLockedRequest {
    private String orderId;
    private String eventId;
}
