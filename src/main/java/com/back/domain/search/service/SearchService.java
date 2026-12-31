package com.back.domain.search.service;

import com.back.domain.product.entity.Product;
import com.back.domain.product.repository.ProductRepository;
import com.back.domain.search.document.SearchProduct;
import com.back.domain.search.repository.SearchProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class SearchService {
    private final ProductRepository productRepository;
    private final SearchProductRepository searchProductRepository;
    private final ElasticsearchOperations elasticsearchOperations;

    public void syncAll() {
        // 검색용 사본 지우고 다시 올림
        IndexOperations indexOps = elasticsearchOperations.indexOps(SearchProduct.class);
        indexOps.delete();
        indexOps.createWithMapping();

        // 역인덱싱
        // 내부에서 name, category 토큰화 후 역인덱싱
        List<SearchProduct> products = productRepository.findAll()
                .stream()
                .map(SearchProduct::from)
                .toList();
        searchProductRepository.saveAll(products);
        log.debug("검색용 상품 {}건 저장", products.size());
    }

    public Page<SearchProduct> search(String keyword, String category, Pageable pageable) {
        if (category != null) {
            return searchProductRepository.findByNameAndCategory(keyword, category, pageable);
        }


        Page<SearchProduct> result = searchProductRepository.findByName(keyword, pageable);

        if (result.getTotalElements() == 0) {
            // Fuzzy: 흐린
            result = searchProductRepository.findByNameFuzzy(keyword, pageable);
        }

        if (result.getTotalElements() == 0) {
            // 그래도 없으면 자음과 모음으로 풀어서 다시 찾는다
            return searchProductRepository.findByJamoNameFuzzy(SearchProduct.toJamo(keyword), pageable);
        }

        return result;
    }

    public List<String> autoComplete(String keyword) {
        return searchProductRepository.findByAutoName(
                        keyword,
                        PageRequest.of(0, 5)
                )
                .map(SearchProduct::getName)
                .getContent();
    }

    public void save(Product product) {
        searchProductRepository.save(SearchProduct.from(product));
    }

    public void delete(Long productId) {
        searchProductRepository.deleteById(String.valueOf(productId));
    }
}
