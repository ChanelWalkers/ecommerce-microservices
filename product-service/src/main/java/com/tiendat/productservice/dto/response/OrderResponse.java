package com.tiendat.productservice.dto.response;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponse {
    private String id;
    private String customerId;
    private String status;
    private Integer totalAmount;
    private LocalDateTime createdDate;
    private List<OrderItemResponse> items;
}