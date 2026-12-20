package com.tiendat.productservice.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.module.paramnames.ParameterNamesModule;
import com.tiendat.productservice.dto.event.OrderCreatedEvent;
import com.tiendat.productservice.dto.request.LockProductItem;
import com.tiendat.productservice.dto.request.LockProductRequest;
import com.tiendat.productservice.dto.response.OrderResponse;
import com.tiendat.productservice.event.ProductLockedEvent;
import com.tiendat.productservice.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.BackOff;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class OrderCreatedConsumer {
    private final ProductService productService;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    // retry 10 lan neu khong duoc thi doc message moi
    @KafkaListener(topics = "order_created")
    @RetryableTopic(
            attempts = "4",
            backOff = @BackOff(delay = 2000, multiplier = 2.0),
            exclude = {NullPointerException.class, IllegalArgumentException.class}
    )
    public void handleOrderCreatedEvent(String orderResponse) throws JsonProcessingException {
        ObjectMapper objectMapper = new ObjectMapper();
//                .registerModule(new ParameterNamesModule())
//                .registerModule(new Jdk8Module())
//                .registerModule(new JavaTimeModule());
        OrderCreatedEvent response = objectMapper.readValue(orderResponse, OrderCreatedEvent.class);

        List<LockProductItem> productItems = response.items().stream()
                .map(it -> new LockProductItem(it.productId(), it.quantity()))
                .toList();

        productService.lock(new LockProductRequest(productItems, response.orderId()));

//        kafkaTemplate.send("product_locked", new ProductLockedEvent(response.orderId()));

        log.info("order created: {}", response);
    }
}
