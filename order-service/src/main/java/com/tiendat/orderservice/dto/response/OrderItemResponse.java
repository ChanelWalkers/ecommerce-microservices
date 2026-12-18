package com.tiendat.orderservice.dto.response;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItemResponse {
    private String id;
    private String productId;
    private Integer price;
    private Integer quantity;
    private LocalDateTime createdDate;
}