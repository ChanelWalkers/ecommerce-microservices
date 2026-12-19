package com.tiendat.orderservice.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiendat.orderservice.event.OrderConfirmedEvent;
import com.tiendat.orderservice.event.PaymentCompletedEvent;
import com.tiendat.orderservice.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentCompletedConsumer {
    private final OrderService orderService;

    @KafkaListener(topics = "payment_completed", groupId = "order_service")
    public void handlePaymentSuccess(String request) throws JsonProcessingException {
        ObjectMapper objectMapper = new ObjectMapper();
        PaymentCompletedEvent event = objectMapper.readValue(request, PaymentCompletedEvent.class);
        orderService.confirmOrder(event.orderId());
    }
}
