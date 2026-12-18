package com.tiendat.productservice.service.impl;

import com.tiendat.productservice.dto.request.LockProductItem;
import com.tiendat.productservice.entity.Product;
import com.tiendat.productservice.repository.ProductRepository;
import com.tiendat.productservice.service.ProductStockService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductStockServiceImpl implements ProductStockService {
    private final ProductRepository productRepository;

    @Override
    public void deductStock(List<LockProductItem> items) {
        Map<String, Integer> productMap = items.stream()
                .collect(Collectors.toMap(
                        LockProductItem::getProductId,
                        LockProductItem::getQuantity,
                        Integer::sum
                ));

        List<Product> products = productRepository.findByIdInAndIsDeletedFalse(
                new ArrayList<>(productMap.keySet())
        );

        if (products.size() != productMap.size()) {
            throw new RuntimeException("Một hoặc nhiều sản phẩm không tồn tại");
        }

        products.forEach(product -> {
            int requestQty = productMap.get(product.getId());
            if (product.getStock() < requestQty || product.getStock() < 0) {
                throw new RuntimeException("Sản phẩm ID " + product.getId() + " không đủ số lượng tồn kho");
            }
            product.setStock(product.getStock() - requestQty);
        });

        productRepository.saveAll(products);
    }

}
