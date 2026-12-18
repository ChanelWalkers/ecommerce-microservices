package com.tiendat.productservice.controller;

import com.tiendat.productservice.dto.request.CreateProductReq;
import com.tiendat.productservice.dto.request.LockProductRequest;
import com.tiendat.productservice.dto.request.ProductFilter;
import com.tiendat.productservice.dto.response.BaseResponse;
import com.tiendat.productservice.entity.Product;
import com.tiendat.productservice.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/v1/products")
public class ProductController {
    private final ProductService productService;

    @PostMapping
    public ResponseEntity<BaseResponse<Product>> create(@RequestBody @Valid CreateProductReq req) {
        return ResponseEntity.ok(new BaseResponse<>(productService.create(req), "success"));
    }

    @PostMapping("/search")
    public ResponseEntity<BaseResponse<List<Product>>> search(@RequestBody @Valid ProductFilter filter) {
        return ResponseEntity.ok(new BaseResponse<>(productService.search(filter), "success"));
    }

    @GetMapping("/{id}")
    public ResponseEntity<BaseResponse<Product>> getById(@PathVariable("id") String id) {
        return ResponseEntity.ok(new BaseResponse<>(productService.getById(id), "Ok"));
    }

    @PutMapping("/lock")
    public ResponseEntity<Void> lock(@RequestBody @Valid LockProductRequest lock) {
        productService.lock(lock);
        return ResponseEntity.ok().build();
    }
}
