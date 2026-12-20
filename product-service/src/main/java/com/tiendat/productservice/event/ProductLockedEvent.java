package com.tiendat.productservice.event;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductLockedEvent {
    private String orderId;
    private String eventId;
}
