# Elasticsearch 학습 정리

작은 쇼핑몰에 상품 검색을 붙이면서 배운 내용. (Elasticsearch 9.2.2, Spring Boot 4.1.4)

## 1. 역인덱스

문서를 단어(term)로 쪼개 `단어 → 문서 ID`로 저장한 것. 검색은 **저장된 term과 검색어의 term이 같은지** 비교하는 일이다.

| term | 문서 ID |
|---|---|
| 나이키 | 24, 25 |
| 무선 | 11, 19, 22 |

- `_mapping`은 필드 설정만 보여준다. 저장된 term은 `_termvectors`로 문서별로 본다.
- 역인덱스를 실제로 만들고 저장하는 것은 **Lucene**(자바 검색 라이브러리)이다. Elasticsearch는 Lucene에 REST API, 샤드 분산, 복제 등을 더한 서버다.

## 2. 분석기: 어떻게 쪼개느냐가 검색 결과를 정한다

| 분석기 | `삼성전자노트북` | `노트북` 검색 결과 |
|---|---|---|
| `standard` | 삼성전자노트북 | 1건 (`삼성 노트북 펜`만) |
| nori `mixed` | 삼성전자, 삼성, 전자, 노트북, 노트, 북 | 5건 |

- `standard`는 한글을 대체로 띄어쓰기 기준으로만 자른다. 붙여 쓴 상품명은 못 찾는다.
- nori의 `decompound_mode`
  - `mixed`: 원래 단어와 쪼갠 단어를 모두 남긴다. **색인용**
  - `discard`: 쪼갠 단어만 남긴다. **검색용**
- 부작용: `노트북`이 `노트` + `북`으로 쪼개져 `노트 북커버`도 나온다. 카테고리(`전자기기`)로 거르면 진짜 노트북 3건만 남는다.

### 필드 타입

| 타입 | 특징 | 사용 |
|---|---|---|
| `Text` | 분석기로 쪼갠다 | 상품명 |
| `Keyword` | 통째로 저장, 정확히 일치해야 한다 | 카테고리 (`전자`로는 `전자기기`를 못 찾음) |

## 3. DB와 Elasticsearch 맞추기

### 앱 시작 시: 전체 동기화

`BaseInitData` → `SearchService.syncAll()`이 인덱스를 지우고, 새로 만들고, 전부 다시 색인한다. 그래서 분석기 설정을 바꾸면 **앱을 재시작**하면 반영된다.

### 상품 등록 시: 이벤트

```
ProductService.create()  (@Transactional)
  ├─ DB 저장
  └─ ProductCreatedEvent 발행
── DB 커밋 ──
SearchEventListener.handle()  → ES에 저장
```

수정과 삭제도 같은 방식이다.

| 동작 | 이벤트 | ES |
|---|---|---|
| 등록 | `ProductCreatedEvent(product)` | `save()` |
| 이름 수정 | `ProductUpdatedEvent(product)` | `save()`: 같은 ID라 덮어쓴다 |
| 삭제 | `ProductDeletedEvent(productId)` | `deleteById()`: ID만 있으면 된다 |

- 리스너 메서드 이름이 모두 `handle`이어도 된다. **파라미터 타입**으로 받을 이벤트가 정해진다.
- 수정은 `save()`를 부르지 않아도 커밋할 때 UPDATE가 나간다(변경 감지). 이것도 `@Transactional`이 있어야 한다.
- `@TransactionalEventListener`는 기본적으로 **커밋된 뒤** 실행된다. 롤백되면 실행되지 않아 ES에만 남는 상품이 생기지 않는다.
- 트랜잭션이 없으면 이벤트가 조용히 무시되므로 `create()`에 `@Transactional`이 필요하다.
- ES 저장이 실패해도 상품 등록은 성공한다. 그 상품은 다음 동기화까지 검색되지 않는다.
- `@Async`가 없으면 비동기가 아니다. ES가 느리면 등록 응답도 느려진다.

## 4. 동의어

검색용 분석기에 `synonym_graph` 필터를 넣었다.

```json
"synonyms": [
  "맥북, macbook, 맥북프로, macbook pro",
  "핸드폰, 스마트폰, 휴대폰"
]
```

`핸드폰`으로 검색해도 `휴대폰 케이스`, `스마트폰 충전기`가 나온다.

## 5. 오타 보정 (fuzzy)

일반 검색 결과가 **0건일 때만** `"fuzziness": "AUTO"`로 다시 찾는다. 처음부터 쓰면 엉뚱한 결과가 섞인다.

`AUTO`의 허용 범위: 1~2글자는 0개, 3~5글자는 1개, 6글자 이상은 2개.

| 검색어 | 쪼개진 모습 | 결과 |
|---|---|---|
| 놑트북 | 놑트북 | 4건 (`노트북`과 한 글자 차이) |
| 키볻드 | 키, 볻드 | 0건 (너무 짧아 오타를 허용하지 않음) → 자모로 풀어서 해결 |
| 노드북 | 노드, 북 | 5건 (오타 보정이 아니라 `북`이 일치) |

지금은 카테고리를 함께 지정하면 오타 보정이 되지 않는다.

### 자모로 풀어서 찾기

짧은 단어도 자음과 모음으로 풀면 길어져서 오타가 허용된다.

```
키보드 → ㅋㅣ ㅂㅗ ㄷㅡ      6개
키볻드 → ㅋㅣ ㅂㅗㄷ ㄷㅡ    7개  (하나만 다르다)
```

- `Normalizer.normalize(text, Normalizer.Form.NFD)`로 푼다.
- 푼 이름을 `jamoName` 필드에 저장한다. **검색어도 똑같이 풀어야** 만난다.
- 검색은 0건일 때만 다음 단계로 넘어간다: `name` 검색 → `name` fuzzy → `jamoName` fuzzy
- 결과: `키볻드` → `키보드 기계식`, `무선 키보드` 2건
- 6글자 이상은 오타를 2개까지 봐주므로 엉뚱한 결과가 섞일 수 있다. 그래서 마지막에만 쓴다.
- 한계: `jamoName`은 `standard`라 띄어쓰기 기준으로 쪼개진다. `노트븍`으로 `삼성 노트북 펜`은 찾지만 `삼성전자노트북`은 못 찾는다. 찾으려면 nori로 먼저 쪼갠 뒤 자모로 풀어야 한다.

## 6. 자동완성 (edge_ngram)

**흐름:** 저장할 때 앞글자부터 쪼개 색인 → 글자를 칠 때마다 `/api/v1/search/auto` 호출 → 같은 조각이 있는 상품을 최대 5개 조회 → 검색창 아래에 표시

```
노트북 → 노, 노트, 노트북
```

- 같은 상품명을 `name`(nori)과 `autoName`(edge_ngram)에 넣는다. 용도마다 쪼개는 방식이 달라야 하기 때문이다.
- 검색용 분석기는 `standard`다. 검색어까지 edge_ngram으로 쪼개면 `노`만 같아도 걸린다.
- 단어의 앞부분만 맞춘다. `노트`를 쳐도 `삼성전자노트북`은 안 나온다.
- 오타 보정이 없어 `노드북`은 자동완성에 안 나온다.

| API | 호출 시점 | 응답 |
|---|---|---|
| `/api/v1/search/auto` | 입력하는 중 | 상품명 최대 5개 |
| `/api/v1/search` | 찾기 버튼, Enter, 추천 클릭 | 상품 목록 + 페이지 정보 |

## 7. Spring Data

`findBy + 필드명`은 JPA만의 기능이 아니라 **Spring Data 공통 규칙**이다. `JpaRepository`면 SQL이, `ElasticsearchRepository`면 ES 쿼리가 만들어진다.

## 8. `SearchProduct` 생성자 순서

`@AllArgsConstructor`는 **필드를 선언한 순서대로** 생성자를 만든다. 필드가 모두 `String`이라 순서가 어긋나도 컴파일 에러가 나지 않으니, 필드 순서를 바꿀 때 `from()`도 함께 확인한다. `@Builder`를 쓰면 이름으로 넣으므로 이 문제가 없다.

## 9. 겪은 에러

| 증상 | 원인 | 해결 |
|---|---|---|
| `expected: 1L but was: 5L` | 같은 검색에 1건과 5건을 모두 기대한 테스트 | 예전 기대값(1건) 삭제 |
| `No property 'fuzzy' found for type 'String'` | JPA용 `@Query`를 import해서 무시됨. 메서드 이름으로 쿼리를 만들려다 실패 | `org.springframework.data.elasticsearch.annotations.Query`로 변경 |
| 설정 JSON이 깨짐 | `"filter"` 안에 `"filter"`를 또 넣고 괄호도 부족 | 하나의 `"filter"`로 합침 |

`Failed to load ApplicationContext`는 앱이 뜨지 못했다는 결과일 뿐이다. **마지막 `Caused by:`** 를 봐야 진짜 원인이 나온다.

## 10. 실행과 확인

```powershell
docker compose up -d      # Elasticsearch 먼저
.\gradlew.bat bootRun     # 그다음 앱
.\gradlew.bat test        # 테스트
```

| 주소 | 볼 수 있는 것 |
|---|---|
| http://localhost:8080 | 쇼핑몰 화면 |
| http://localhost:8080/api/v1/search?keyword=노트북 | 검색 |
| http://localhost:8080/api/v1/search/auto?keyword=노트 | 자동완성 |
| http://localhost:8080/api/v1/search/tokens?text=삼성전자노트북 | 단어가 쪼개지는 모습 |
| http://localhost:9200/products/_mapping?pretty | 필드 설정 |
| http://localhost:9200/products/_termvectors/2?fields=name,autoName&term_statistics=true&pretty | 2번 문서에 저장된 term |
| http://localhost:9200/_cat/segments/products?v | Lucene 세그먼트 |

## 11. 더 해볼 것

- [ ] 자동완성에도 0건일 때 fuzzy 적용
- [ ] 카테고리를 지정했을 때도 오타 보정
- [x] 상품 수정·삭제 이벤트 연동
- [x] `키볻드`로 `키보드` 찾기 (자모 분해)
- [ ] 붙여 쓴 상품도 자모 오타로 찾기 (nori로 쪼갠 뒤 자모로 풀기)
- [ ] 자동완성 요청 디바운스
- [ ] `autoName` 대신 `@MultiField` 사용
- [ ] 테스트용 인덱스 분리 (지금은 테스트가 실제 `products` 인덱스를 지우고 다시 만든다)
