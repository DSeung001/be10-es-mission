package com.back.domain.search.document;

import com.back.domain.product.entity.Product;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;

import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;

import java.text.Normalizer;

// 엘라스틱 서치용
// Elasticsearch의 특정 인덱스(Index)에 저장될 데이터 모델임을 명시하는 어노테이션
@Document(indexName = "products")
@Setting(settingPath = "elasticsearch/products-settings.json")
@Getter
@AllArgsConstructor
public class SearchProduct {
    // AllArgsConstructor롯 순서대로 생성자
    @Id
    private String id;
    @Field(type = FieldType.Text, analyzer = "korean_index_analyzer", searchAnalyzer = "korean_search_analyzer")
    private String name;

    // 자동완성
    @Field(type = FieldType.Text, analyzer = "autocomplete_analyzer", searchAnalyzer = "standard")
    private String autoName;

    // 자음과 모음으로 푼 이름 (오타 찾기용)
    @Field(type = FieldType.Text, analyzer = "standard")
    private String jamoName;

    @Field(type = FieldType.Keyword)
    private String category;

    // 같은 getName이 맞나
    public static SearchProduct from(Product product){
        return new SearchProduct(
                String.valueOf(product.getId()),
                product.getName(),
                product.getName(),
                toJamo(product.getName()),
                product.getCategory()
        );
    }

    // 키보드 → ㅋㅣㅂㅗㄷㅡ. 저장할 때와 검색할 때 똑같이 풀어야 만난다
    public static String toJamo(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD);
    }
}
