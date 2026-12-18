package com.tiendat.productservice.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class OrderItemResponse {
    private String id;
    private String productId;
    private Integer price;
    private Integer quantity;
    private LocalDateTime createdDate;
}
