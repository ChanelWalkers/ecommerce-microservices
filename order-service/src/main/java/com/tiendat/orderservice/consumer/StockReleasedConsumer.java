package com.tiendat.orderservice.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiendat.orderservice.event.OrderCancelledEvent;
import com.tiendat.orderservice.event.StockReleasedEvent;
import com.tiendat.orderservice.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class StockReleasedConsumer {
    private final OrderService orderService;

    @KafkaListener(topics = "stock_released", groupId = "order-service")
    public void handleStockReleased(String req) throws JsonProcessingException {
        ObjectMapper objectMapper = new ObjectMapper();
        StockReleasedEvent event = objectMapper.readValue(req, StockReleasedEvent.class);
        orderService.cancelOrder(event.orderId());
    }
}
