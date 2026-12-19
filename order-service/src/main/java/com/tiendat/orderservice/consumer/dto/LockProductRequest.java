package com.tiendat.orderservice.consumer.dto;

import com.tiendat.orderservice.dto.request.LockProductItem;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class LockProductRequest {
    @NotEmpty
    private List<LockProductItem> items;
    private String orderId;
}
