---
id: "10-13"
title: "Spring Data Elasticsearch"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data Elasticsearch 6.2.1 · Elasticsearch 서버 9.5.7 · Lucene nori 10.3.2 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-13. Spring Data Elasticsearch

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 검색 엔진을 스프링과 연동하려면?
>
> 이 장을 마치면,
> - **역색인**이 왜 빠른지, 한국어에는 왜 **형태소 분석기**가 필요한지 설명할 수 있어요
> - `text`와 `keyword`를 구분해 **매핑**을 설계할 수 있어요
> - `NativeQuery`로 점수, 필터, 강조, 집계를 **한 번에** 받을 수 있어요
> - 저장한 문서가 **바로 검색되지 않는** 이유와 `save`의 숨은 비용을 알아요
> - DB와 검색 색인을 **안전하게 맞추는** 방법을 고를 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리]], [[10-12_Spring_Data_MongoDB|10-12 문서 DB]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: Elasticsearch는 책 뒤의 **찾아보기(색인)**를 미리 만들어 두는 검색 엔진이에요. 단어를 어떻게 자르느냐(분석기)가 검색 품질을 정해요. 스프링에서는 간단한 저장은 리포지토리로, 진짜 검색은 `ElasticsearchOperations`로 해요. 그리고 **원본은 DB에** 두고 검색 색인은 언제든 다시 만들 수 있는 사본으로 다뤄요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **Elasticsearch** — MongoDB가 문서를 **보관**하는 곳이라면, 여기는 문서를 **찾아 주는** 곳이에요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **역색인(Inverted Index)** | 단어 → 그 단어가 나오는 문서 번호 목록. 책 뒤의 찾아보기 |
| **분석기(Analyzer)** | 문장을 색인할 단어로 자르는 도구 |
| **토큰** | 잘라 낸 조각 하나 |
| **형태소 분석** | "마시고"에서 "마시"를 뽑듯 뜻이 있는 최소 단위로 나누기 |
| **nori** | 한국어 형태소 분석기. Elasticsearch에는 플러그인으로 넣어요 |
| **매핑(Mapping)** | 필드마다 어떤 타입으로 색인할지 정한 표 |
| **점수(Score)** | 검색어와 얼마나 잘 맞는지 매긴 숫자 |
| **refresh** | 새로 넣은 문서를 검색에 보이게 하는 작업 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 메뉴가 10만 개인 배달 앱이에요. 검색창을 DB로 만들어 봐요.

```sql
select * from menu where description like '%시원한 우유%';
```

- 앞에 `%`가 있어 인덱스를 못 써요. **10만 줄을 다** 읽어요.
- "우유가 시원한"은 못 찾아요. 순서가 달라서요.
- "아아"로 "아이스아메리카노"를 찾을 수 없어요.
- 무엇이 더 잘 맞는지 **순위가 없어요**.

**해결 아이디어**: 검색할 때 뒤지지 말고, 저장할 때 **단어별 목록**을 만들어 둬요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 두꺼운 레시피 책에서 "우유"가 나오는 쪽을 찾아요. 처음부터 넘기는 대신 **책 뒤의 찾아보기**를 펴요. `우유 …… 3, 17, 42쪽`.
>
> - **분석기** = 찾아보기를 만드는 편집자. "우유가", "우유를"을 모두 "우유" 한 줄로 모아요.
> - **`text`** = 단어로 잘라 찾아보기에 올린 글
> - **`keyword`** = 자르지 않고 통째로 올린 이름표. 분류, 상태, 코드
> - **refresh** = 새 레시피를 끼워 넣고 찾아보기를 **다시 인쇄**하는 일. 한 장 넣을 때마다 인쇄하면 하루가 다 가요.
>
> **비유와 실제가 다른 점**: 책의 찾아보기에는 순위가 없지만, 검색 엔진은 단어가 얼마나 드물고 얼마나 자주 나오는지로 **점수를 매겨** 순서대로 보여 줘요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 문장이 색인이 되기까지

```mermaid
flowchart LR
    T["시원한 아메리카노를<br/>마시고 싶어요"] --> S["standard 분석기<br/>(공백으로 자름)"]
    T --> N["nori 분석기<br/>(형태소로 자름)"]
    S --> S2["시원한 / 아메리카노를 /<br/>마시고 / 싶어요"]
    N --> N2["시원 / 아메리카노 /<br/>마시 / 싶"]
```

한국어는 단어에 조사가 붙어요. 공백으로만 자르면 "아메리카노를"이라는 단어가 만들어져서, "아메리카노"로 찾으면 **안 나와요**. 그래서 한국어 검색에는 nori 같은 형태소 분석기가 거의 필수예요.

### 4.2 `text`와 `keyword`

| | `text` | `keyword` |
|---|---|---|
| 저장 | 잘라서 | 통째로 |
| 쓰임 | 본문 검색 | 정확히 같은 값 찾기, 정렬, 집계 |
| 예 | 메뉴 설명 | 분류, 상태, 상품 코드 |

이름처럼 둘 다 필요하면 `@MultiField`로 한 값을 **여러 방식으로** 색인해요.

### 4.3 저장과 검색 사이의 틈

문서를 저장해도 `refresh`가 돌아야 검색에 나와요. 기본은 1초 간격이에요. 이런 성질을 **거의 실시간(near real-time)**이라고 불러요. ID로 바로 가져오는 `findById`는 기다리지 않아도 보여요.

### 4.4 원본은 DB, 색인은 사본

Elasticsearch에는 여러 문서를 묶는 트랜잭션이 없고, 분석기를 바꾸면 색인을 통째로 다시 만들어야 해요. 그러니 **언제든 버리고 다시 만들 수 있게** 두는 것이 원칙이에요.

---

## 5. 🟡 코드로 보기

### 5.1 매핑 (실행 확인)

```java
@Document(indexName = "menus")
@Setting(settingPath = "es/settings.json")
public record MenuDocument(
    @Id Long id,
    @MultiField(mainField = @Field(type = FieldType.Text), otherFields = {
        @InnerField(suffix = "raw",  type = FieldType.Keyword),                                            // 정렬용
        @InnerField(suffix = "auto", type = FieldType.Text, analyzer = "auto_index", searchAnalyzer = "standard"),  // 자동완성
        @InnerField(suffix = "syn",  type = FieldType.Text, analyzer = "standard", searchAnalyzer = "syn")          // 동의어
    }) String name,
    @Field(type = FieldType.Text) String description,
    @Field(type = FieldType.Keyword) String category,
    @Field(type = FieldType.Integer) int price) {}
```

```json
{ "analysis": {
    "filter": {
      "edge": { "type": "edge_ngram", "min_gram": 1, "max_gram": 10 },
      "cafe_synonym": { "type": "synonym", "synonyms": ["아아, 아이스아메리카노", "라떼, 카페라떼"] } },
    "analyzer": {
      "auto_index": { "tokenizer": "standard", "filter": ["lowercase", "edge"] },
      "syn":        { "tokenizer": "standard", "filter": ["lowercase", "cafe_synonym"] } } } }
```

접속은 `spring.elasticsearch.uris` 하나면 돼요. 색인과 매핑은 리포지토리 빈이 만들어질 때 없으면 만들어져요.

### 5.2 조사 하나의 차이 (실행 확인)

`standard` 분석기로 색인한 뒤 찾아봤어요. 문서에는 "시원한 아메리카노**를** 마시고 싶을 때"라고 적혀 있어요.

```text
"아메리카노"로 검색    → 0건 😱
"아메리카노를"로 검색  → 1건
```

같은 문장을 nori로 자르면 이렇게 달라져요.

```text
고소한 우유가 들어간 라떼
standard  [고소한, 우유가, 들어간, 라떼]
nori      [고소, 우유, 들어가, 라떼]
```

서버에 플러그인을 넣고(`bin/elasticsearch-plugin install analysis-nori`) `@Field(analyzer = "nori")`로 지정해요. "콜드브루"처럼 사전에 없는 말은 **사용자 사전**에 더해요.

### 5.3 리포지토리로 간단히 (실행 확인)

```java
interface MenuSearchRepository extends ElasticsearchRepository<MenuDocument, Long> {
    List<MenuDocument> findByCategoryAndPriceLessThan(String category, int price);
    SearchHits<MenuDocument> findByDescription(String description);      // 점수까지 받으려면 SearchHits

    @Query("{\"match\": {\"name.auto\": \"?0\"}}")
    List<MenuDocument> autocomplete(String typed);
}
```

```text
autocomplete("콜드")                    [콜드브루 라떼]
findByDescription("시원한 우유")          1.45 딸기 스무디 (시원한 딸기 우유 음료)
```

두 번째 결과를 보세요. "우유"만 있는 콜드브루 라떼는 안 나왔어요. 이름으로 만든 쿼리는 단어가 **모두** 들어 있어야 해요(AND). 구글처럼 느슨하게 찾고 점수로 줄 세우려면 직접 써야 해요.

### 5.4 진짜 검색: `NativeQuery` (실행 확인)

```java
NativeQuery query = NativeQuery.builder()
    .withQuery(q -> q.bool(b -> b
        .must(m -> m.multiMatch(mm -> mm.query(text).fields("name^3", "description")))   // 이름에 있으면 3배
        .filter(f -> f.term(t -> t.field("category").value("커피")))                      // 점수와 상관없는 조건
        .filter(f -> f.range(r -> r.number(n -> n.field("price").lte(5500.0))))))
    .withAggregation("byCategory", Aggregation.of(a -> a.terms(t -> t.field("category"))))
    .withHighlightQuery(new HighlightQuery(new Highlight(List.of(new HighlightField("description"))), MenuDocument.class))
    .withPageable(PageRequest.of(0, 10))
    .build();
SearchHits<MenuDocument> hits = operations.search(query, MenuDocument.class);
```

"우유 커피"로 검색한 결과예요.

```text
1.26  카페라떼        고소한 우유가 들어간 <em>커피</em>
0.66  콜드브루 라떼    차갑게 내린 콜드브루 커피에 <em>우유</em>
집계  커피 2
```

- `must`는 점수에 들어가고, `filter`는 **점수에 안 들어가는** 대신 캐시돼서 빨라요. 분류, 가격, 판매 여부는 `filter`로 넣어요.
- 여기서도 조사의 흔적이 보여요. "우유**가**", "커피**에**"는 강조되지 않았어요. nori가 필요한 또 하나의 증거예요.

### 5.5 저장했는데 안 나온다, 그리고 `save`의 값 (실행 확인)

```text
operations.save(유자차)  직후 검색   0건     (findById로는 바로 보임)
                          약 160ms 뒤에 보임
repository.save(생강차)  직후 검색   1건     ← 왜 바로 보일까?
```

`repository.save`는 저장할 때마다 **색인 전체에 refresh를 시켜요**. 편하지만 값이 비싸요.

| 500건 저장 | 시간 |
|---|---|
| `repository.save` 하나씩 | 5.8~8.2초 |
| `operations.save` 하나씩 | 1.1~1.7초 |
| **`saveAll`** (한 번에) | **0.04~0.15초** |

그래서 이렇게 나눠요. 운영 코드에서는 `saveAll`이나 `operations.save(목록)`으로 **묶어 보내고**, 저장 직후 검색해야 하는 테스트에서만 `RefreshPolicy.IMMEDIATE`를 써요.

### 5.6 멈추지 않고 색인 다시 만들기 — 별칭 (실행 확인)

분석기나 매핑을 바꾸려면 색인을 새로 만들어야 해요. 코드가 **별칭**만 보게 해 두면 손님은 눈치채지 못해요.

```java
@Document(indexName = "menu-search", createIndex = false)      // 진짜 이름이 아니라 별칭
public record MenuDocument(…) {}
```

```java
IndexOperations v2 = operations.indexOps(IndexCoordinates.of("menu-search-v2"));
v2.create();
v2.putMapping(MenuDocument.class);
copyAllFromDatabase("menu-search-v2");                         // DB에서 전부 다시 넣기

v2.alias(new AliasActions(
    new AliasAction.Add(parameters("menu-search-v2", "menu-search")),
    new AliasAction.Remove(parameters("menu-search-v1", "menu-search"))));     // 한 번에 갈아 끼움
```

```text
별칭으로 검색(v1) 1건  →  바꾼 뒤(v2) 2건
```

옛 색인은 며칠 두었다가 지워요. 문제가 생기면 별칭만 되돌리면 돼요.

> [!example] 🧪 직접 해보기
> 1. `POST /_analyze {"analyzer": "standard", "text": "우유가 들어간 라떼"}`를 보내 보세요. nori를 설치했다면 결과를 비교해 보세요.
> 2. 메뉴 이름에 `edge_ngram`을 걸고 한 글자씩 치며 결과가 바뀌는지 보세요.
> 3. `explain: true`를 켜고 점수가 어떻게 나왔는지 읽어 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Elasticsearch를 DB로 써도 된다"
> ✅ 여러 문서를 묶는 트랜잭션도, 외래 키도, 유니크 제약도 없어요. 매핑이 바뀌면 다시 색인해야 하고요. 원본은 DB에 두고 여기는 **찾기 전용**으로 써요. 로그처럼 한 번 쌓고 안 고치는 데이터는 예외예요.

> [!failure] ❌ 오해 2: "저장이 성공했으니 바로 검색된다"
> ✅ refresh가 돌아야 해요. 등록 직후 목록 화면으로 보낸다면 새 항목은 DB에서 읽어 보여 주는 편이 자연스러워요.

> [!failure] ❌ 오해 3: "매핑은 안 적어도 알아서 된다"
> ✅ 추측은 해 줘요. 그런데 상품 코드 `"A-01"`이 `text`가 돼서 잘려요. 실제로 `{"code": {"type": "text", …}}`가 나왔어요. 게다가 한 번 정해진 타입은 **바꿀 수 없어요**.

> [!failure] ❌ 오해 4: "검색이 필요하면 무조건 Elasticsearch다"
> ✅ 서버를 하나 더 운영하는 일이에요. 관리자 화면의 이름 검색 정도면 PostgreSQL의 `pg_trgm`이나 전문 검색 기능으로 충분해요. 점수, 오타 보정, 자동완성, 대량 집계가 필요할 때 도입해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: DB에는 있는데 검색에 없다
> **증상**: 가끔 상품 하나가 검색에 안 나오거나 옛 가격으로 나와요.
> **원인**: 서비스에서 DB 저장과 색인 저장을 나란히 불렀어요. 둘 중 하나만 성공할 수 있어요.
> **해결**: 확실한 순서로 골라요.
>
> | 방법 | 장점 | 단점 |
> |---|---|---|
> | 커밋 뒤 이벤트로 색인 ([[08-11_트랜잭션_이벤트와_동기화\|08-11]]) | 간단 | 그 순간 실패하면 빠짐 |
> | 아웃박스 표에 적고 따로 보내기 ([[17-09_신뢰성_패턴_아웃박스\|17-09]]) | 안 빠짐 | 표와 전송기를 관리 |
> | DB 변경 기록 읽기 (CDC) | 코드가 안 바뀜 | 운영할 도구가 늘어남 |
>
> 어느 방법이든 **밤마다 DB와 맞춰 보는 배치**를 하나 두면 마음이 편해요.

> [!warning] ⚠️ 함정 2: 대량 색인이 하염없이 느리다
> **증상**: 100만 건을 넣는데 몇 시간이 걸려요.
> **원인**: 하나씩 저장하거나 매번 refresh해요(5.5).
> **해결**: 수천 건씩 묶고, 넣는 동안 `refresh_interval`을 `-1`로 껐다가 끝나면 되돌려요.

> [!warning] ⚠️ 함정 3: 1,001번째 쪽에서 오류
> **증상**: `Result window is too large, from + size must be less than or equal to: [10000]`.
> **원인**: 뒤쪽 페이지를 보려면 앞의 것을 모두 세어야 해서 기본으로 만 건까지만 허용해요.
> **해결**: 화면에서는 100쪽쯤에서 끊고, "더 보기"는 `search_after`로, 전체 내려받기는 `searchForStream`으로 해요.

> [!warning] ⚠️ 함정 4: 버전이 안 맞는다
> **증상**: 서버만 올렸더니 요청이 거부되거나 응답을 못 읽어요.
> **원인**: 클라이언트와 서버의 큰 버전이 달라요.
> **해결**: Boot가 정한 클라이언트 버전(4.2.1은 9.5.7)과 서버의 큰 버전을 맞춰요. 올릴 때는 공식 호환표를 먼저 봐요.

> [!warning] ⚠️ 함정 5: 동의어를 바꿨는데 그대로다
> **증상**: 동의어를 추가했는데 옛 문서가 안 잡혀요.
> **원인**: **색인할 때** 쓰는 분석기에 동의어를 넣었어요. 이미 만든 색인은 안 바뀌어요.
> **해결**: 동의어는 **검색할 때**(`searchAnalyzer`) 적용해요. 5.1이 그 방식이에요.

**베스트 프랙티스 정리**
- `dynamic = Dynamic.STRICT`로 모르는 필드를 막아요.
- 화면에 필요한 값만 색인에 넣어요. 나머지는 ID로 DB에서.
- 색인은 처음부터 **별칭**으로.
- 검색이 죽어도 주문은 되게 해요. 대기 시간을 짧게 두고, 실패하면 "잠시 뒤 다시"나 간단한 DB 검색으로 물러서요.
- 검색어와 클릭을 기록해 품질을 재요. "결과 0건 검색어" 목록이 가장 좋은 개선 목록이에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — `repository.save`가 느린 까닭 (펼치기)
> ```java
> public <S extends T> S save(S entity) {
>     return executeAndRefresh(operations -> operations.save(entity, getIndexCoordinates()));
> }
>
> public <R> R executeAndRefresh(OperationsCallback<R> callback) {
>     R result = callback.doWithOperations(operations);
>     doRefresh();
>     return result;
> }
>
> private void doRefresh() {
>     RefreshPolicy refreshPolicy = null;
>     if (operations instanceof AbstractElasticsearchTemplate template) {
>         refreshPolicy = template.getRefreshPolicy();
>     }
>     if (refreshPolicy == null) {
>         indexOperations.refresh();                 // 정책을 안 정했으면 색인 전체를 refresh
>     }
> }
> ```
> 템플릿에 refresh 정책을 **정해 두면** 이 호출이 사라져요. 저장할 때마다 정책을 고르는 `save(entity, RefreshPolicy.NONE)`도 있어요.
>
> 📁 `org/springframework/data/elasticsearch/repository/support/SimpleElasticsearchRepository.java`

> [!info]- 🔬 소스 코드로 확인 2 — 이름 파생이 AND인 이유 (펼치기)
> ```java
> case EQUALS:
>     queryBuilder.queryString(queryStringQuery(fieldName, searchText, Operator.And, boost));
>     break;
> ```
> `findByDescription`은 `match`가 아니라 **`query_string`에 AND**로 바뀌어요. DB의 `=`에 가깝게 만들려는 선택이에요. 검색창에는 맞지 않으니 직접 쿼리를 쓰라는 신호로 받아들이면 돼요.
>
> 📁 `…/elasticsearch/client/elc/CriteriaQueryProcessor.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Data Elasticsearch 4.0 | `ElasticsearchOperations`가 `SearchHits`를 돌려줌 | 점수와 강조를 함께 받음 |
> | 4.4 ~ 5.0 | 옛 `RestHighLevelClient`에서 새 자바 클라이언트로 | `NativeSearchQuery` 대신 `NativeQuery` |
> | 6.0 (Boot 4.0) | 서버 9.x용, 저수준 클라이언트가 Rest5로 | 직접 만든 클라이언트 설정을 옮겨야 함 |

- 자료를 찾다 보면 `NativeSearchQueryBuilder`와 `QueryBuilders`를 쓰는 옛 글이 아주 많아요. 5.0 이후에는 **없는 클래스**예요. `NativeQuery.builder()`가 나오는 글을 봐요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 역색인 = 단어 → 문서 목록. 자르는 방법(분석기)이 품질을 정해요.
> - 한국어는 nori. 안 쓰면 "아메리카노"로 "아메리카노를"을 못 찾아요.
> - `text`는 검색, `keyword`는 정렬·집계·정확히 같은 값.
> - `must`는 점수, `filter`는 조건.
> - 저장 뒤 refresh가 돌아야 보여요. `repository.save` 하나씩은 아주 느려요.
> - 별칭으로 무중단 재색인.
> - 원본은 DB. 맞추는 방법은 이벤트, 아웃박스, CDC.
> - 🔑 **한 문장 암기**: "**검색 색인은 언제든 버리고 다시 만들 수 있는 찾아보기다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[10-12_Spring_Data_MongoDB|10-12 문서 DB]], [[08-11_트랜잭션_이벤트와_동기화|08-11 트랜잭션 이벤트]]
- 이 장을 기반으로 하는 개념: [[17-09_신뢰성_패턴_아웃박스|17-09 트랜잭셔널 아웃박스]], [[19-05_CQRS|19-05 CQRS와 읽기 모델]]

---

## 11. 🏋️ 연습 문제

**문제 1. (타입 고르기)** 각 필드를 `text`, `keyword`, 둘 다 가운데 골라 보세요. ⓐ 상품명 ⓑ 브랜드 코드 ⓒ 후기 본문 ⓓ 이메일 ⓔ 태그 목록

> [!success]- 정답과 해설
> ⓐ 둘 다. 검색도 하고 가나다순 정렬도 해요. ⓑ `keyword`. 필터와 집계에만 써요. ⓒ `text`. ⓓ `keyword`. 정확히 같은 주소를 찾아요. 앞부분 검색이 필요하면 `edge_ngram`을 덧붙여요. ⓔ `keyword`. Elasticsearch는 배열 타입이 따로 없어서 여러 값을 그냥 담으면 돼요.

**문제 2. (버그 찾기)** 상품 등록 API의 통합 테스트가 열 번에 두 번쯤 실패해요.

```java
productService.register(product);                              // 안에서 operations.save(…)
assertThat(searchService.search("라떼")).hasSize(1);
```

> [!success]- 정답과 해설
> 등록 직후에는 refresh 전이라 안 보일 수 있어요. 가끔 성공하는 건 운 좋게 refresh가 먼저 돈 경우예요. `Thread.sleep(1000)`은 느리고 여전히 불안해요. 테스트에서만 검색 직전에 `operations.indexOps(ProductDocument.class).refresh()`를 부르거나, Awaitility로 "나올 때까지 최대 5초" 기다려요. 운영 코드를 `IMMEDIATE`로 바꾸는 건 테스트 때문에 서비스를 느리게 만드는 일이에요.

**문제 3. (설계 선택)** 상품 30만 개의 가격이 하루에 2만 번 바뀌어요. 검색 결과의 가격은 반드시 정확해야 하고, 가격순 정렬도 있어요. 가격을 색인에 넣을까요?

> [!success]- 정답과 해설
> 넣어야 해요. 색인에 없으면 가격순 정렬과 가격 필터를 못 해요. 다만 색인의 가격은 조금 늦을 수 있으니, 결과로 나온 상품의 ID로 **DB에서 지금 가격을 다시 읽어** 화면에 보여 줘요. 결제할 때는 당연히 DB의 가격으로 확인하고요. 색인은 "찾고 줄 세우기", DB는 "진짜 값"이라는 역할 나눔이에요. 하루 2만 번이면 아웃박스에 모아 몇 초마다 묶어 보내도 충분해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 역색인이 무엇이고 `LIKE` 검색보다 빠른 이유는 무엇인가요?
> 문서를 저장할 때 텍스트를 단어로 분리해 단어마다 해당 단어가 포함된 문서 목록을 만들어 둔 자료구조입니다. `LIKE '%단어%'`는 모든 행을 훑어야 하지만, 역색인은 단어로 문서 목록을 바로 찾습니다. 또한 단어의 빈도와 희소성으로 관련도 점수를 계산해 정렬할 수 있습니다.

> [!question]- Q. 데이터베이스와 Elasticsearch의 데이터를 어떻게 동기화하나요?
> 데이터베이스를 원본으로 두고, 변경을 비동기로 색인에 반영합니다. 같은 트랜잭션에서 아웃박스 테이블에 변경 내역을 기록한 뒤 별도 프로세스가 묶어서 색인하거나, 변경 데이터 캡처를 사용합니다. 서비스 코드에서 두 저장소에 차례로 쓰는 방식은 한쪽만 성공할 수 있어 권장하지 않습니다. 주기적으로 전체를 비교해 보정하는 작업도 함께 둡니다.
> ↳ **꼬리 질문**: 같은 변경이 두 번 전달되면요? → 문서 ID를 고정하면 같은 문서를 덮어쓰므로 결과가 같습니다. 순서가 뒤바뀌는 문제는 버전 번호를 함께 보내 오래된 변경을 무시하게 합니다.

> [!question]- Q. 저장한 문서가 바로 검색되지 않는 이유는 무엇인가요?
> Elasticsearch는 새 문서를 메모리에 모았다가 refresh 시점에 검색 가능한 세그먼트로 만듭니다. 기본 주기는 1초이므로 그 사이에는 검색 결과에 나타나지 않습니다. 저장마다 refresh를 강제할 수 있지만 색인 성능이 크게 떨어지므로 테스트 등 꼭 필요한 경우에만 사용합니다.

---

## ✅ 셀프 체크

- [ ] 역색인을 책의 찾아보기에 빗대어 설명할 수 있다
- [ ] 한국어 검색에 형태소 분석기가 필요한 이유를 예로 들 수 있다
- [ ] `must`와 `filter`의 차이를 안다
- [ ] `repository.save`를 반복하면 안 되는 이유를 설명할 수 있다
- [ ] 별칭으로 색인을 갈아 끼우는 순서를 말할 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-elasticsearch` 6.2.1 — `SimpleElasticsearchRepository`, `CriteriaQueryProcessor`
- 실행 확인: `Ch113`(분석기, 매핑, 검색, 강조, 집계, refresh, 깊은 페이지), `Ch113b`(저장 방식별 시간, 별칭 교체, 자동 매핑) — Elasticsearch 9.5.7 한 대
- nori의 결과는 같은 분석기의 Lucene 라이브러리(10.3.2)를 자바에서 직접 돌려 확인했어요. 서버에 nori 플러그인을 설치하는 단계, `search_after`, `refresh_interval` 변경, 여러 대 구성은 실행하지 않았어요

---

⬅️ 이전: [[10-12_Spring_Data_MongoDB|10-12 Spring Data MongoDB]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-14_Spring_Data_R2DBC|10-14 Spring Data R2DBC (리액티브 관계형)]]
