package com.back.domain.search.document;

import com.back.domain.product.entity.Product;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;

import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;

// 엘라스틱 서치용
// Elasticsearch의 특정 인덱스(Index)에 저장될 데이터 모델임을 명시하는 어노테이션
@Document(indexName = "products")
@Setting(settingPath = "elasticsearch/products-settings.json")
@Getter
@AllArgsConstructor
public class SearchProduct {
    @Id
    private String id;
    @Field(type = FieldType.Text, analyzer = "korean_index_analyzer", searchAnalyzer = "korean_search_analyzer")
    private String name;

    // 자동완성
    @Field(type = FieldType.Text, analyzer = "autocomplete_analyzer", searchAnalyzer = "standard")
    private String autoName;

    @Field(type = FieldType.Keyword)
    private String category;

    // 같은 getName이 맞나
    public static SearchProduct from(Product product){
        return new SearchProduct(
                String.valueOf(product.getId()),
                product.getName(),
                product.getName(),
                product.getCategory()
        );
    }
}
