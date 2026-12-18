package com.tiendat.orderservice.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateOrderItemRequest {

    @NotBlank(message = "Product ID không được để trống")
    private String productId;

//    @NotNull(message = "Giá sản phẩm không được để trống")
//    @Min(value = 0, message = "Giá sản phẩm phải lớn hơn hoặc bằng 0")
//    private Integer price;

    @NotNull(message = "Số lượng không được để trống")
    @Min(value = 1, message = "Số lượng phải lớn hơn hoặc bằng 1")
    private Integer quantity;
}