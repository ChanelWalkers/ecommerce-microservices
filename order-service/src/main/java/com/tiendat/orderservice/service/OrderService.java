package com.tiendat.orderservice.service;

import com.tiendat.orderservice.dto.request.CreateOrderRequest;
import com.tiendat.orderservice.dto.request.ProductLockedRequest;
import com.tiendat.orderservice.dto.response.OrderResponse;

public interface OrderService {
    OrderResponse createOrder(CreateOrderRequest request);
    OrderResponse getOrderById(String orderId);
    void changeStatus(ProductLockedRequest request);
    void confirmOrder(String orderId);
    void cancelOrder(String orderId);
}
