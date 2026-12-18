package com.tiendat.orderservice.service.impl;

import com.tiendat.orderservice.clients.ProductClient;
import com.tiendat.orderservice.dto.ProductDTO;
import com.tiendat.orderservice.dto.request.*;
import com.tiendat.orderservice.dto.response.OrderItemResponse;
import com.tiendat.orderservice.dto.response.OrderResponse;
import com.tiendat.orderservice.entity.Order;
import com.tiendat.orderservice.entity.OrderItem;
import com.tiendat.orderservice.exception.BusinessException;
import com.tiendat.orderservice.mapper.OrderMapper;
import com.tiendat.orderservice.repository.OrderItemRepository;
import com.tiendat.orderservice.repository.OrderRepository;
import com.tiendat.orderservice.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final ProductClient productClient;
    private final OrderItemRepository orderItemRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
//        List<String> productIds = request.getItems().stream()
//                .map(CreateOrderItemRequest::getProductId)
//                .distinct()
//                .toList();
//
//        List<ProductDTO> productDtoList = productClient.getProductByIds(new ProductFilter(productIds));
//
//        Map<String, ProductDTO> mapProductDTO = productDtoList.stream()
//                .collect(Collectors.toMap(ProductDTO::getId, Function.identity()));
//
//        for (CreateOrderItemRequest orderItem : request.getItems()) {
//            if (!mapProductDTO.containsKey(orderItem.getProductId())) {
//                throw new BusinessException("Không tìm thấy sản phẩm với id = " + orderItem.getProductId());
//            }
//        }
//
//        LockProductRequest lockRequest = new LockProductRequest(
//                request.getItems().stream()
//                        .map(i -> new LockProductItem(i.getProductId(), i.getQuantity()))
//                        .toList()
//        );
//
//        productClient.lock(lockRequest);
//
//        return saveOrderToDatabase(request, mapProductDTO);
        List<String> productIds = request.getItems().stream()
                .map(CreateOrderItemRequest::getProductId)
                .distinct()
                .toList();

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
        for (CreateOrderItemRequest orderItem : request.getItems()) {
            if (!mapProductDTO.containsKey(orderItem.getProductId())) {
                throw new BusinessException("Khong tim thay san pham voi id = " + orderItem.getProductId());
            }
            ProductDTO productDTO = mapProductDTO.get(orderItem.getProductId());
            if (orderItem.getQuantity() > productDTO.getStock()) {
                throw new BusinessException("Product with id = " + orderItem.getProductId() + " not enough");
            }
            Integer price = productDTO.getPrice();
            OrderItem item = new OrderItem();
            item.setPrice(price);
            item.setOrder(order);
            item.setQuantity(orderItem.getQuantity());
            item.setProductId(orderItem.getProductId());
            item.setIsDeleted(Boolean.FALSE);
            orderItems.add(item);
            totalAmount += (price * orderItem.getQuantity());
        }

        orderItemRepository.saveAll(orderItems);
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
        kafkaTemplate.send("order_created", response);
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

        order.setStatus("PENDING");
        orderRepository.save(order);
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


