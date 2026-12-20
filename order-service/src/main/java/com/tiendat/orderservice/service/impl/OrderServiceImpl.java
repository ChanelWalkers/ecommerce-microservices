package com.tiendat.orderservice.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiendat.orderservice.clients.ProductClient;
import com.tiendat.orderservice.dto.ProductDTO;
import com.tiendat.orderservice.dto.request.CreateOrderItemRequest;
import com.tiendat.orderservice.dto.request.CreateOrderRequest;
import com.tiendat.orderservice.dto.request.ProductFilter;
import com.tiendat.orderservice.dto.request.ProductLockedRequest;
import com.tiendat.orderservice.dto.response.OrderItemResponse;
import com.tiendat.orderservice.dto.response.OrderResponse;
import com.tiendat.orderservice.entity.Order;
import com.tiendat.orderservice.entity.OrderItem;
import com.tiendat.orderservice.entity.OutboxEvent;
import com.tiendat.orderservice.event.OrderCancelledEvent;
import com.tiendat.orderservice.event.OrderConfirmedEvent;
import com.tiendat.orderservice.event.OrderCreatedEvent;
import com.tiendat.orderservice.event.OrderItemEventResponse;
import com.tiendat.orderservice.exception.BusinessException;
import com.tiendat.orderservice.mapper.OrderMapper;
import com.tiendat.orderservice.repository.OrderItemRepository;
import com.tiendat.orderservice.repository.OrderRepository;
import com.tiendat.orderservice.repository.OutboxRepository;
import com.tiendat.orderservice.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final ProductClient productClient;
    private final OrderItemRepository orderItemRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final TransactionTemplate transactionTemplate;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        Map<String, Integer> quantityByProductId = new LinkedHashMap<>();
        for (CreateOrderItemRequest item : request.getItems()) {
            quantityByProductId.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }
        List<String> productIds = new ArrayList<>(quantityByProductId.keySet());

        List<ProductDTO> productDtoList = productClient.getProductByIds(new ProductFilter(productIds));

        Map<String, ProductDTO> mapProductDTO = productDtoList.stream()
                .collect(Collectors.toMap(ProductDTO::getId, Function.identity()));


        Order order = new Order();
        order.setIsDeleted(Boolean.FALSE);
        order.setStatus("NEW");
        order.setTotalAmount(0);
        order.setCustomerId(request.getCustomerId());
//        Order savedOrder = orderRepository.save(order);

        List<OrderItem> orderItems = new ArrayList<>();
        int totalAmount = 0;
        for (Map.Entry<String, Integer> entry : quantityByProductId.entrySet()) {
            String productId = entry.getKey();
            int totalQty = entry.getValue();

            ProductDTO productDTO = mapProductDTO.get(productId);
            if (productDTO == null) {
                throw new BusinessException("Khong tim thay san pham voi id = " + productId);
            }
            if (totalQty > productDTO.getStock()) {
                throw new BusinessException("Product with id = " + productId + " not enough");
            }

            OrderItem item = new OrderItem();
            item.setProductId(productId);
            item.setQuantity(totalQty);
            item.setPrice(productDTO.getPrice());
            item.setIsDeleted(Boolean.FALSE);
            item.setOrder(order);

            orderItems.add(item);
            totalAmount += productDTO.getPrice() * totalQty;
        }

//        orderItemRepository.saveAll(orderItems);
        order.setItems(orderItems);
        order.setTotalAmount(totalAmount);

        Order orderCreated = orderRepository.save(order);
        List<OrderItemResponse> orderItemResponses = orderItems.stream()
                .map(it -> OrderItemResponse.builder()
                        .id(it.getId())
                        .createdDate(it.getCreatedDate())
                        .productId(it.getProductId())
                        .price(it.getPrice())
                        .quantity(it.getQuantity())
                        .build())
                .toList();

        OrderResponse response = OrderResponse.builder()
                .id(orderCreated.getId())
                .createdDate(orderCreated.getCreatedDate())
                .status(orderCreated.getStatus())
                .customerId(orderCreated.getCustomerId())
                .totalAmount(orderCreated.getTotalAmount())
                .items(orderItemResponses)
                .build();

        List<OrderItemEventResponse> items = orderItems.stream()
                .map(it -> OrderItemEventResponse.builder()
                        .productId(it.getProductId())
                        .quantity(it.getQuantity())
                        .price(it.getPrice())
                        .build())
                .toList();

        String eventId = UUID.randomUUID().toString();

        OrderCreatedEvent event = OrderCreatedEvent.builder()
                .eventId(eventId)
                .orderId(orderCreated.getId())
                .items(items)
                .totalAmount(totalAmount)
                .build();

        String payload;

        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Lỗi serialize OrderCreatedEvent cho orderId=" + orderCreated.getId(), e);
        }

        OutboxEvent outboxEvent = OutboxEvent.builder()
                .id(eventId)
                .aggregateType("Order")
                .aggregateId(orderCreated.getId())
                .eventType("order_created")
                .payload(payload)
                .createdAt(LocalDateTime.now())
                .build();

        outboxRepository.save(outboxEvent);
        return response;
    }

    @Override
    public OrderResponse getOrderById(String orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Order not found"));
        return orderMapper.toResponse(order);
    }

    @Transactional
    @Override
    public void changeStatus(ProductLockedRequest request) {
        Order order = orderRepository.findByIdAndIsDeletedFalse(request.getOrderId())
                .orElseThrow(() -> new BusinessException("Order not found"));
        if (!"NEW".equals(order.getStatus())) {
            return;
        }
        order.setStatus("PENDING");
        orderRepository.save(order);
    }

    @Override
    public void confirmOrder(String orderId) {
        Boolean updated = transactionTemplate.execute(status -> {
            Order order = orderRepository.findByIdAndIsDeletedFalse(orderId)
                    .orElseThrow(() -> new BusinessException("Order not found"));

            if (!"PENDING".equals(order.getStatus())) {
                return false;
            }

            order.setStatus("CONFIRMED");
            orderRepository.save(order);
            String eventId = UUID.randomUUID().toString();
            OrderConfirmedEvent event = OrderConfirmedEvent.builder()
                    .eventId(eventId)
                    .orderId(orderId)
                    .build();

            String payload;

            try {
                payload = objectMapper.writeValueAsString(event);
            }catch (JsonProcessingException ex) {
                throw new IllegalStateException("Lỗi serialize OrderConfirmedEvent cho orderId=" + orderId, ex);
            }

            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .aggregateId(orderId)
                    .id(eventId)
                    .aggregateType("ORDER")
                    .eventType("order_confirmed")
                    .createdAt(LocalDateTime.now())
                    .payload(payload)
                    .build();

            outboxRepository.save(outboxEvent);
            return true;
        });


    }

    @Override
    public void cancelOrder(String orderId) {
        Boolean updated = transactionTemplate.execute(status -> {
            Order order = orderRepository.findByIdAndIsDeletedFalse(orderId)
                    .orElseThrow(() -> new BusinessException("Order not found"));

            if (!"PENDING".equals(order.getStatus())) {
                return false;
            }

            order.setStatus("CANCELLED");
            orderRepository.save(order);
            return true;
        });

        if (Boolean.TRUE.equals(updated)) {
            OrderCancelledEvent event = OrderCancelledEvent.builder()
                    .eventId(UUID.randomUUID().toString())
                    .orderId(orderId)
                    .build();
            kafkaTemplate.send("order_cancelled", orderId, event);
        }
    }

    @Transactional
    protected OrderResponse saveOrderToDatabase(CreateOrderRequest request, Map<String, ProductDTO> mapProductDTO) {
        Order order = new Order();
        order.setIsDeleted(Boolean.FALSE);
        order.setStatus("NEW");
        order.setCustomerId(request.getCustomerId());

        List<OrderItem> orderItems = new ArrayList<>();
        int totalAmount = 0;

        for (CreateOrderItemRequest orderItem : request.getItems()) {
            ProductDTO productDTO = mapProductDTO.get(orderItem.getProductId());
            Integer price = productDTO.getPrice();

            OrderItem item = new OrderItem();
            item.setPrice(price);
            item.setQuantity(orderItem.getQuantity());
            item.setProductId(orderItem.getProductId());
            item.setIsDeleted(Boolean.FALSE);

            item.setOrder(order);
            orderItems.add(item);

            totalAmount += (price * orderItem.getQuantity());
        }

        order.setTotalAmount(totalAmount);
        order.setItems(orderItems);

        Order savedOrder = orderRepository.save(order);

        return orderMapper.toResponse(savedOrder);
    }
}


