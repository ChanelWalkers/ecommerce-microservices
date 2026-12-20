package com.tiendat.productservice.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tiendat.productservice.dto.event.StockReleasedEvent;
import com.tiendat.productservice.dto.event.StockReservationSnapshot;
import com.tiendat.productservice.dto.request.CreateProductReq;
import com.tiendat.productservice.dto.request.LockProductItem;
import com.tiendat.productservice.dto.request.LockProductRequest;
import com.tiendat.productservice.dto.request.ProductFilter;
import com.tiendat.productservice.entity.OutboxEvent;
import com.tiendat.productservice.entity.Product;
import com.tiendat.productservice.event.ProductLockedEvent;
import com.tiendat.productservice.exception.ApplicationException;
import com.tiendat.productservice.mapper.ProductMapper;
import com.tiendat.productservice.repository.CategoryRepository;
import com.tiendat.productservice.repository.OutboxRepository;
import com.tiendat.productservice.repository.ProductRepository;
import com.tiendat.productservice.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductMapper productMapper;
    private final RedissonClient redissonClient;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final OutboxRepository outboxRepository;

    @Override
    public Product create(CreateProductReq req) {
        var existedCategoryOptional = categoryRepository.findByIdAndIsDeletedFalse(req.getCategoryId());
        if (existedCategoryOptional.isEmpty()) {
            throw new ApplicationException("Category not found");
        }
        Product creatingProduct = productMapper.fromCreateRequest(req);
        creatingProduct.setIsDeleted(Boolean.FALSE);
        return productRepository.save(creatingProduct);
    }

    @Cacheable(value = "products", key = "#productFilter.ids",condition = "#productFilter.ids != null")
    @Override
    public List<Product> search(ProductFilter productFilter) {
        List<Product> products = productRepository.findByIdInAndIsDeletedFalse(productFilter.getIds());
        return products;
    }

    @Override
    @Transactional
    public void lock(LockProductRequest req) {
        List<LockProductItem> items = req.getItems();

        List<String> sortedIds = items.stream()
                .map(LockProductItem::getProductId)
                .sorted()
                .toList();
        // User A: [101, 102]
        // User B: [102, 101]

        // [1, 2]
        // [2, 3]

        // Atomic Update, Optimistic

        String lockKey = "lock:products" + String.join(",", sortedIds);
        // default MySQL: 151 connections trong Connection Pool
        // default: 10.000 connections  Redis
        RLock lock = redissonClient.getLock(lockKey); // Always Multi lock
        try {
            if (lock.tryLock(10, 5, TimeUnit.SECONDS)) {
                Map<String, Integer> productMap = items.stream()
                        .collect(Collectors.toMap(LockProductItem::getProductId, LockProductItem::getQuantity));

                List<Product> products = productRepository.findByIdInAndIsDeletedFalse(new ArrayList<>(productMap.keySet()));

                products.forEach(product -> {
                    int requestQty = productMap.get(product.getId());
                    if (product.getStock() < requestQty || product.getStock() < 0) {
                        throw new RuntimeException("Sản phẩm ID " + product.getId() + " không đủ số lượng tồn kho");
                    }
                    product.setStock(product.getStock() - productMap.get(product.getId()));
                });
                productRepository.saveAll(products);

                if(req.getOrderId() != null && !req.getOrderId().isBlank()) {
                    String payload;

                    String eventId = UUID.randomUUID().toString();

                    ProductLockedEvent event = ProductLockedEvent.builder()
                            .eventId(eventId)
                            .orderId(req.getOrderId())
                            .build();

                    try {
                        payload = objectMapper.writeValueAsString(event);
                    } catch (JsonProcessingException e) {
                        throw new IllegalStateException("Lỗi serialize ProductLockedEvent cho orderId=" + req.getOrderId(), e);
                    }

                    OutboxEvent outboxEvent = OutboxEvent.builder()
                            .id(eventId)
                            .aggregateId(req.getOrderId())
                            .eventType("product_locked")
                            .createdAt(LocalDateTime.now())
                            .aggregateType("PRODUCT")
                            .payload(payload)
                            .build();

                    outboxRepository.save(outboxEvent);
                    saveReservationSnapshot(items, req.getOrderId());
                }



            } else {
                throw new RuntimeException("Server busy, please try again later");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Process interrupt");
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Cacheable(cacheNames = "cacheById",key = "#id")
    @Override
    public Product getById(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Not found"));
    }

    @Override
    public void releaseStock(String orderId) {
        String lockKey = "lock:release_stock:" + orderId;
        RLock lock = redissonClient.getLock(lockKey);
        boolean released = false;

        try {
            if (!lock.tryLock(10, 5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Không thể lấy lock hoàn kho cho orderId=" + orderId);
            }

            String key = "stock_reservation:" + orderId;
            String json = redisTemplate.opsForValue().get(key);
            if (json == null || json.isBlank()) {
                throw new IllegalStateException("Không tìm thấy stock reservation snapshot cho orderId=" + orderId);
            }

            StockReservationSnapshot snapshot = objectMapper.readValue(json, StockReservationSnapshot.class);

            if (!"RESERVED".equals(snapshot.getStatus())) {
                return;
            }

            transactionTemplate.executeWithoutResult(status -> {
                Map<String, Integer> qtyMap = snapshot.getItems().stream()
                        .collect(Collectors.toMap(LockProductItem::getProductId, LockProductItem::getQuantity));

                List<Product> products = productRepository.findByIdInAndIsDeletedFalse(new ArrayList<>(qtyMap.keySet()));
                if (products.size() != qtyMap.size()) {
                    throw new IllegalStateException("Thiếu sản phẩm khi hoàn kho cho orderId=" + orderId);
                }

                products.forEach(p -> p.setStock(p.getStock() + qtyMap.get(p.getId())));
                productRepository.saveAll(products);
            });

            snapshot.setStatus("RELEASED");
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(snapshot));
            released = true;

        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị gián đoạn khi đợi lock hoàn kho cho orderId=" + orderId, ex);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Lỗi JSON snapshot Redis cho orderId=" + orderId, ex);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }

        if (released) {
            StockReleasedEvent event = StockReleasedEvent.builder()
                    .eventId(UUID.randomUUID().toString())
                    .orderId(orderId)
                    .build();
            kafkaTemplate.send("stock_released", orderId, event);
        }
    }

    private void saveReservationSnapshot(List<LockProductItem> items, String orderId){
        String key = "stock_reservation:" + orderId;
        StockReservationSnapshot snapshot = StockReservationSnapshot.builder()
                .items(items)
                .orderId(orderId)
                .status("RESERVED")
                .build();

        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(snapshot));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Không thể lưu snapshot Redis cho orderId=" + orderId, e);
        }
    }
}
