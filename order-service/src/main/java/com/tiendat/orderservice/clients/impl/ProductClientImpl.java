package com.tiendat.orderservice.clients.impl;

import com.tiendat.orderservice.clients.ProductClient;
import com.tiendat.orderservice.dto.ProductDTO;
import com.tiendat.orderservice.consumer.dto.LockProductRequest;
import com.tiendat.orderservice.dto.request.ProductFilter;
import com.tiendat.orderservice.dto.response.BaseResponse;
import com.tiendat.orderservice.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ProductClientImpl implements ProductClient {
    private final WebClient.Builder webClientBuilder;

    @Override
    public List<ProductDTO> getProductByIds(ProductFilter productFilter) {
        BaseResponse<List<ProductDTO>> response = webClientBuilder.build()
                .post()
                .uri("http://product-service/v1/products/search")
                .bodyValue(productFilter)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<BaseResponse<List<ProductDTO>>>() {})
                .block();
        if( response == null ||response.getData() == null) {
            throw new BusinessException("Khong the lay thong tin tu product service");
        }

        return response.getData();
    }

    @Override
    public void lock(LockProductRequest request) {
        webClientBuilder.build().put()
                .uri("http://product-service/api/v1/products/lock")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Void.class)
                .block();
    }
}
