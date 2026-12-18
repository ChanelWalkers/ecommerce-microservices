package com.tiendat.orderservice.controller;

import com.tiendat.orderservice.dto.request.CreateOrderRequest;
import com.tiendat.orderservice.dto.response.BaseResponse;
import com.tiendat.orderservice.dto.response.OrderResponse;
import com.tiendat.orderservice.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/orders")
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    ResponseEntity<BaseResponse<OrderResponse>> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        var data = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new BaseResponse<>(data, "success"));
    }

    @GetMapping("/{id}")
    ResponseEntity<BaseResponse<OrderResponse>> getOrderById(@PathVariable("id") String id) {
        var data = orderService.getOrderById(id);
        return ResponseEntity.ok(new BaseResponse<>(data, "success"));
    }
}
