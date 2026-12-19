package com.tiendat.productservice.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiendat.productservice.dto.event.PaymentFailedEvent;
import com.tiendat.productservice.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentFailedConsumer {
    private final ProductService productService;

    @KafkaListener(topics = "payment_failed", groupId = "product-service")
    public void handlePaymentFailed(String req) throws JsonProcessingException {
        ObjectMapper objectMapper = new ObjectMapper();

        PaymentFailedEvent event = objectMapper.readValue(req, PaymentFailedEvent.class);
        productService.releaseStock(event.orderId());
    }
}
