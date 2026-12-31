package com.back.domain.product.controller;

import com.back.domain.product.entity.Product;
import com.back.domain.product.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;

    record CreateProductRequest(
            @NotBlank String name,
            @NotBlank String category,
            String description,
            @Positive int price
    ) {
    }

    @GetMapping
    public List<Product> findAll() {
        return productService.findAll();
    }

    @PostMapping
    public Product create(@RequestBody @Valid CreateProductRequest request) {
        return productService.create(
                request.name(), request.category(), request.description(), request.price()
        );
    }

    @GetMapping(params = "keyword")
    public List<Product> search(@RequestParam @NotBlank String keyword) {
        return productService.search(keyword);
    }

    record RenameProductRequest(@NotBlank String name) {
    }

    @PatchMapping("/{id}")
    public Product rename(@PathVariable Long id, @RequestBody @Valid RenameProductRequest request) {
        return productService.rename(id, request.name());
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        productService.delete(id);
    }
}
