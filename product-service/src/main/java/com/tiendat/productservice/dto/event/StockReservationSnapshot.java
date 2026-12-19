package com.tiendat.productservice.dto.event;

import com.tiendat.productservice.dto.request.LockProductItem;
import lombok.*;

import java.util.List;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class StockReservationSnapshot {
    private String orderId;
    private String status;
    private List<LockProductItem> items;
}