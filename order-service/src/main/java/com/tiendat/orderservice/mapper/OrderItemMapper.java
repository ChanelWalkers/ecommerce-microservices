package com.tiendat.orderservice.mapper;


import com.tiendat.orderservice.dto.request.CreateOrderItemRequest;
import com.tiendat.orderservice.dto.response.OrderItemResponse;
import com.tiendat.orderservice.entity.OrderItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface OrderItemMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "order", ignore = true)
    OrderItem toOrderItem(CreateOrderItemRequest request);

    OrderItemResponse toResponse(OrderItem entity);
}