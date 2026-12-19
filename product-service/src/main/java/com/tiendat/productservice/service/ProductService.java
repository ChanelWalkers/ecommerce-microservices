package com.tiendat.productservice.service;

import com.tiendat.productservice.dto.request.CreateProductReq;
import com.tiendat.productservice.dto.request.LockProductRequest;
import com.tiendat.productservice.dto.request.ProductFilter;
import com.tiendat.productservice.entity.Product;

import java.util.List;

public interface ProductService {
    Product create(CreateProductReq req);
    List<Product> search(ProductFilter productFilter);
    void lock(LockProductRequest req);
    Product getById(String id);
    void releaseStock(String orderId);
}
