package com.tiendat.orderservice.mapper;

import com.tiendat.orderservice.dto.request.CreateOrderRequest;
import com.tiendat.orderservice.dto.response.OrderResponse;
import com.tiendat.orderservice.entity.Order;
import com.tiendat.orderservice.entity.OrderItem;
import org.mapstruct.*;

@Mapper(componentModel = "spring", uses = {OrderItemMapper.class})
public interface OrderMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", constant = "PENDING")
    @Mapping(target = "totalAmount", ignore = true)
    @Mapping(target = "items", source = "items")
    Order toOrder(CreateOrderRequest request);

    OrderResponse toResponse(Order entity);

    @AfterMapping
    default void linkOrderItemsAndCalculateTotal(@MappingTarget Order order) {
        if (order.getItems() != null) {
            int total = 0;
            for (OrderItem item : order.getItems()) {
                item.setOrder(order); // Gán Order cha cho từng Item

                if (item.getPrice() != null && item.getQuantity() != null) {
                    total += item.getPrice() * item.getQuantity();
                }
            }
            order.setTotalAmount(total);
        }
    }
}