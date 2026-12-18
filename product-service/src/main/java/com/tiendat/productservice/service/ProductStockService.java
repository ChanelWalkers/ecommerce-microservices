package com.tiendat.productservice.service;

import com.tiendat.productservice.dto.request.LockProductItem;

import java.util.List;

public interface ProductStockService {
    void deductStock(List<LockProductItem> items);
}
