package com.back.domain.search.controller;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.indices.analyze.AnalyzeToken;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class TokenController {
    private final ElasticsearchClient elasticsearchClient;

    // 토크나이징
    @GetMapping("/api/v1/search/tokens")
    public List<String> tokens(@RequestParam String text) throws IOException {

        /*
        이 코드는 Elasticsearch Java API Client를 사용해 입력된 텍스트(text)가 "products" 인덱스의 "name" 필드에
        설정된 애널라이저(Analyzer)를 거쳤을 때 어떤 토큰들로 분리되는지
        실시간으로 추출하는 코드
        * */
        return elasticsearchClient.indices()
                .analyze(a -> a.index("products").field("name").text(text))
                .tokens()
                .stream()
                .map(AnalyzeToken::token)
                .toList();
    }
}
