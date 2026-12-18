package com.tiendat.productservice.service.impl;

import com.tiendat.productservice.dto.request.CreateProductReq;
import com.tiendat.productservice.dto.request.LockProductItem;
import com.tiendat.productservice.dto.request.LockProductRequest;
import com.tiendat.productservice.dto.request.ProductFilter;
import com.tiendat.productservice.entity.Product;
import com.tiendat.productservice.exception.ApplicationException;
import com.tiendat.productservice.mapper.ProductMapper;
import com.tiendat.productservice.repository.CategoryRepository;
import com.tiendat.productservice.repository.ProductRepository;
import com.tiendat.productservice.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
        // default: 10.000 connections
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


}
