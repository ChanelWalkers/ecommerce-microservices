package com.tiendat.productservice.mapper;

import com.tiendat.productservice.dto.request.CreateProductReq;
import com.tiendat.productservice.entity.Product;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ProductMapper {
    Product fromCreateRequest(CreateProductReq req);
}
