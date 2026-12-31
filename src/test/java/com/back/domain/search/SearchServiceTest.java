package com.back.domain.search;

import com.back.domain.product.service.ProductService;
import com.back.domain.search.document.SearchProduct;
import com.back.domain.search.service.SearchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SearchServiceTest {
    @Autowired
    private SearchService searchService;
    @Autowired
    private ProductService productService;

    @Test
    @DisplayName("카테고리로 거르면 진짜 노트북만 남는다")
    void t2() {
        assertThat(searchService.search("노트북", "전자기기", PageRequest.of(0, 10)).getTotalElements()).isEqualTo(3);
        assertThat(searchService.search("노트북", "전자", PageRequest.of(0, 10)).getTotalElements()).isEqualTo(0);
    }

    @Test
    @DisplayName("nori로 쪼개면 붙여 쓴 상품도 찾는다")
    void t1() {
        assertThat(count("노트북")).isEqualTo(5);
        assertThat(count("삼성 노트북")).isEqualTo(2);
    }

    @Test
    @DisplayName("새로 등록한 상품도 검색된다")
    void t3() {
        productService.create("갤럭시워치", "전자기기", "새 상품", 300000);

        assertThat(count("갤럭시")).isEqualTo(1);
    }

    @Test
    @DisplayName("동의어로 등록한 말로도 찾는다")
    void t4() {
        assertThat(count("맥북")).isEqualTo(2);
        assertThat(count("핸드폰")).isEqualTo(3);
    }

    @Test
    @DisplayName("하나도 없으면 오타를 봐준다")
    void t5() {
        assertThat(count("놑트북")).isEqualTo(4);
    }

    @Test
    @DisplayName("앞글자만 쳐도 후보가 나온다")
    void t6() {
        assertThat(searchService.autoComplete("노트")).containsExactlyInAnyOrder("노트북파우치", "노트 북커버", "삼성 노트북 펜");
    }

    @Test
    @DisplayName("이름을 고치거나 지우면 검색에도 반영된다")
    void t7() {
        Long id = productService.create("kindle", "전자기기", "새 상품", 100000).getId();
        assertThat(count("kindle")).isEqualTo(1);

        productService.rename(id, "projector");
        assertThat(count("kindle")).isEqualTo(0);
        assertThat(count("projector")).isEqualTo(1);

        productService.delete(id);
        assertThat(count("projector")).isEqualTo(0);
    }

    @Test
    @DisplayName("짧게 쪼개지는 오타는 자음과 모음으로 풀어서 찾는다")
    void t8() {
        assertThat(searchService.search("키볻드", null, PageRequest.of(0, 10)).getContent())
                .extracting(SearchProduct::getName)
                .containsExactlyInAnyOrder("키보드 기계식", "무선 키보드");
        assertThat(count("노트북")).isEqualTo(5);
        assertThat(count("놑트북")).isEqualTo(4);
        assertThat(count("맥북")).isEqualTo(2);
    }

    private long count(String keyword) {
        return searchService.search(keyword, null, PageRequest.of(0, 10)).getTotalElements();
    }
}