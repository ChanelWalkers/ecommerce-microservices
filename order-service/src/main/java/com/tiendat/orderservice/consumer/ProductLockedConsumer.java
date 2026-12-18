package com.tiendat.orderservice.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiendat.orderservice.dto.request.ProductLockedRequest;
import com.tiendat.orderservice.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ProductLockedConsumer {
    private final OrderService orderService;

    @KafkaListener(topics = "product_locked", groupId = "product_service")
    public  void handleProductLockedEvent(String request) throws JsonProcessingException {
        ObjectMapper objectMapper = new ObjectMapper();
        ProductLockedRequest lockRequest =objectMapper.readValue(request, ProductLockedRequest.class);
        orderService.changeStatus(lockRequest);
    }
}
