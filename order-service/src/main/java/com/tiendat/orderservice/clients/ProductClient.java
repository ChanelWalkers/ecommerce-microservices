package com.tiendat.orderservice.clients;

import com.tiendat.orderservice.dto.ProductDTO;
import com.tiendat.orderservice.consumer.dto.LockProductRequest;
import com.tiendat.orderservice.dto.request.ProductFilter;

import java.util.List;

public interface ProductClient {
    List<ProductDTO> getProductByIds(ProductFilter productFilter);
    void lock(LockProductRequest request);
}
