---
id: "10-16"
title: "Spring Data REST"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 입문
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data REST 5.2.1 · Spring HATEOAS 3.2 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-16. Spring Data REST

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 리포지토리를 그대로 REST API로 노출하면?
>
> 이 장을 마치면,
> - 컨트롤러 없이 생긴 엔드포인트를 **읽고 호출**할 수 있어요
> - 무엇이 노출되는지 **내가 정하도록** 바꿀 수 있어요
> - 프로젝션, 이벤트, 검증, 권한을 끼워 넣을 수 있어요
> - 언제 쓰고 언제 **쓰지 말아야** 하는지 판단할 수 있어요
>
> ⏱ 20분 · 난이도 🟢 입문 · 선수 지식: [[10-01_Spring_Data_철학과_리포지토리|10-01 Spring Data 공통 개념]], [[06-19_REST_API_설계_실전|06-19 REST API 설계와 HATEOAS]] · 📌 기준 Spring Boot 4.2 · Spring Data REST 5.2 (확인 2026-12-23)

> **한 줄 요약**: 스타터 하나로 **모든 public 리포지토리가 곧바로 API**가 돼요. 조회, 저장, 삭제, 검색까지요. 편한 만큼 위험해서 **노출할 것만 고르는 설정**부터 해야 해요. 사내 관리 도구나 시제품에 어울리고, 업무 규칙이 있는 공개 API에는 맞지 않아요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **Spring Data REST** — 10 파트의 마지막 장이에요. 웹 계층([[06-01_웹_애플리케이션의_진화|06 파트]])과 데이터 계층이 만나는 지점이에요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **HAL** | 응답 안에 **다음에 갈 수 있는 링크**(`_links`)를 함께 넣는 JSON 형식 |
| **HATEOAS** | 클라이언트가 주소를 외우지 않고 링크를 따라가게 하자는 생각 |
| **노출(export)** | 리포지토리를 밖에서 부를 수 있는 주소로 만드는 것 |
| **프로젝션** | 응답에 보일 필드를 골라 둔 인터페이스 |
| **ETag** | 자료의 버전 표시. 그사이 남이 바꿨는지 알아내는 데 써요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 카페 본사 직원이 메뉴, 분류, 매장을 관리할 화면이 필요해요. 업무 규칙은 거의 없고 넣고 빼는 게 전부예요. 그래도 표마다 이런 코드를 써야 해요.

```java
@GetMapping("/menus")        Page<MenuResponse> list(Pageable pageable) { … }
@GetMapping("/menus/{id}")   MenuResponse get(@PathVariable Long id) { … }
@PostMapping("/menus")       ResponseEntity<Void> create(@RequestBody @Valid MenuRequest request) { … }
@PutMapping("/menus/{id}")   …
// 표 10개 × 메서드 5개, 서비스와 DTO까지
```

**해결 아이디어**: 리포지토리가 이미 할 수 있는 일이라면, 그대로 HTTP에 연결하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **창고 문을 길가로 바로 내는** 것이에요. 점원(컨트롤러, 서비스) 없이 손님이 직접 창고에서 꺼내고 넣어요.
>
> - **직원 전용 창고**라면 아주 편해요
> - 손님에게 열면 **원가표**까지 보여요
> - 문마다 **자물쇠**를 따로 달아야 해요
> - 안내판(`_links`)이 친절하게 "옆 칸은 여기"라고 알려 줘요
>
> **비유와 실제가 다른 점**: 실제 창고는 문을 내야 열리지만, 여기서는 **스타터를 넣는 순간 모든 창고 문이 열려요**. 닫는 쪽이 손을 써야 해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 어떤 주소가 생기나

`MenuRepository extends JpaRepository<Menu, Long>` 하나로 생기는 주소예요(`base-path=/api`).

| 요청 | 하는 일 | 부르는 메서드 |
|---|---|---|
| `GET /api/menus?page&size&sort` | 목록 | `findAll(Pageable)` |
| `POST /api/menus` | 새로 넣기 → 201 | `save` |
| `GET /api/menus/1` | 하나 | `findById` |
| `PUT` / `PATCH /api/menus/1` | 바꾸기 → 204 | `save` |
| `DELETE /api/menus/1` | 지우기 → 204 | `deleteById` |
| `GET /api/menus/1/category` | 연결된 자료 | 연관관계 |
| `GET /api/menus/search/…` | 직접 만든 쿼리 메서드 | `findBy…` |
| `GET /api` | 전체 목록 | — |

이름은 도메인 클래스를 **소문자 복수형**으로 바꿔 지어요. `Category`는 `categories`가 됐어요.

### 4.2 무엇이 노출되나

`spring.data.rest.detection-strategy`로 정해요.

| 값 | 노출하는 것 |
|---|---|
| `default` | **public 리포지토리 전부** + `@RepositoryRestResource`가 붙은 것 |
| `annotated` | `@RepositoryRestResource`나 `@RestResource`가 붙은 것**만** ← 권장 |
| `visibility` | public인 것 전부 |
| `all` | 전부 |

### 4.3 요청이 지나가는 길

```mermaid
flowchart LR
    A["PATCH /api/menus/1"] --> B["엔티티를 읽고<br/>JSON을 덮어씀"]
    B --> C["BeforeSave 이벤트<br/>(검증, 내 코드)"]
    C --> D["repository.save"]
    D --> E["AfterSave 이벤트"]
    E --> F["204 + ETag"]
```

서비스 계층이 없어요. 업무 규칙을 넣을 자리는 **이벤트와 엔티티, 리포지토리** 셋뿐이에요.

---

## 5. 🟡 코드로 보기

### 5.1 넣기만 하면 생기는 API (실행 확인)

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-data-rest</artifactId></dependency>
```

```yaml
spring.data.rest:
  base-path: /api                    # 다른 컨트롤러와 섞이지 않게
  detection-strategy: annotated      # 표시한 것만 노출
```

```http
POST /api/menus
{"name":"라떼","price":4500,"cost":900,"category":"/api/categories/1"}

→ 201, Location: /api/menus/1
```

연관관계는 번호가 아니라 **주소**로 적어요. 조회하면 이렇게 나와요.

```http
GET /api/menus/1  →  200 application/vnd.hal+json, ETag: "0"
{
  "_links" : {
    "self" : { "href" : "/api/menus/1" },
    "category" : { "href" : "/api/menus/1/category" }
  },
  "cost" : 900, "name" : "라떼", "price" : 4500
}
```

번호(`id`)는 본문에 없어요. 주소가 곧 신분증이라는 생각이에요. 필요하면 `config.exposeIdsFor(Menu.class)`로 꺼내요. 그런데 **원가 `cost`가 그대로 보여요**. 다음 절에서 고쳐요.

### 5.2 노출할 것 고르기 (실행 확인)

```java
@RepositoryRestResource(path = "menus", collectionResourceRel = "menus")
public interface MenuRepository extends JpaRepository<Menu, Long> {

    Page<Menu> findByPriceLessThan(@Param("price") int price, Pageable pageable);   // /search 아래에 생김

    @RestResource(exported = false) List<Menu> findByCostGreaterThan(int cost);     // 숨김

    @Override @RestResource(exported = false) void deleteById(Long id);             // DELETE 막기
    @Override @RestResource(exported = false) void delete(Menu menu);
}

@RepositoryRestResource(exported = false)
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {}        // 통째로 숨김
```

```text
DELETE /api/menus/1   → 405, Allow: HEAD,GET,OPTIONS,PUT,PATCH
GET    /api/auditLogs → 404
```

메서드별로 막는 일은 설정으로도 돼요. 리포지토리를 깨끗하게 둘 수 있어요.

```java
@Component
class RestConfig implements RepositoryRestConfigurer {
    @Override
    public void configureRepositoryRestConfiguration(RepositoryRestConfiguration config, CorsRegistry cors) {
        config.getExposureConfiguration().forDomainType(Category.class)
            .withItemExposure((metadata, methods) -> methods.disable(HttpMethod.DELETE, HttpMethod.PATCH));
    }
}
```

### 5.3 프로젝션으로 응답 모양 바꾸기 (실행 확인)

```java
@Projection(name = "card", types = Menu.class)
public interface MenuCard {
    String getName();
    int getPrice();
    @Value("#{target.category?.name}") String getCategoryName();
}
```

`GET /api/menus/search/findByPriceLessThan?price=4600&projection=card`

```text
"categoryName" : "커피", "name" : "라떼", "price" : 4500
```

프로젝션은 **고르는 사람이 클라이언트**예요. `?projection=`을 빼면 `cost`가 다시 보여요. 숨겨야 하는 값은 프로젝션이 아니라 엔티티에 `@JsonIgnore`를 붙여 막아요.

### 5.4 검증과 이벤트 (실행 확인)

이름을 비운 채 `POST`했더니 **500**이 나왔어요. `@NotBlank`가 웹 계층이 아니라 JPA가 저장할 때 걸렸기 때문이에요. 검증기를 이벤트에 연결하면 **400**이 돼요.

```java
@Override
public void configureValidatingRepositoryEventListener(ValidatingRepositoryEventListener listener) {
    listener.addValidator("beforeCreate", validator);
    listener.addValidator("beforeSave", validator);
}
```

```text
400  {"errors":[{"entity":"Menu","invalidValue":"","message":"must not be blank","property":"name"}]}
```

내 코드를 끼우는 자리는 이벤트 핸들러예요.

```java
@Component @RepositoryEventHandler
public class MenuHandler {
    @HandleBeforeCreate @HandleBeforeSave
    public void check(Menu menu) { … }
    @HandleAfterCreate
    public void after(Menu menu) { … }
}
```

이 이벤트는 **HTTP로 들어온 요청에만** 나와요. 자바 코드에서 `menuRepository.save(menu)`를 직접 불렀을 때는 핸들러가 불리지 않았어요.

> [!example] 🧪 직접 해보기
> 1. `spring-data-rest-hal-explorer`를 넣고 브라우저로 `/api`를 열어 링크를 눌러 다녀 보세요.
> 2. `detection-strategy`를 `default`와 `annotated`로 바꿔 가며 `GET /api`의 목록을 비교해 보세요.
> 3. `If-Match: "0"`을 넣은 `PATCH`를 두 번 보내 보세요. 두 번째는 왜 412일까요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "내가 만든 API가 없으니 노출된 것도 없다"
> ✅ 실험에서 `Member` 리포지토리는 아무 표시도 안 했는데 `GET /api/members/1`이 **이메일과 비밀번호 필드**를 그대로 돌려줬어요. 기본값은 "전부 노출"이에요.

> [!failure] ❌ 오해 2: "`PUT`은 보낸 필드만 바꾼다"
> ✅ `PUT`은 통째로 바꾸기예요. `cost`를 빼고 보냈더니 900이 **0**이 됐어요. 일부만 바꾸려면 `PATCH`예요. 연관관계(`category`)는 예외로, `PUT`에서 빠져도 그대로 남았어요.

> [!failure] ❌ 오해 3: "REST라면 이렇게 만드는 게 정석이다"
> ✅ Spring Data REST는 **DB 표 모양을 그대로** 내보내요. 표를 바꾸면 API가 바뀌어요. 외부와 약속한 API라면 DTO로 분리하는 것이 정석이에요([[06-19_REST_API_설계_실전|06-19]]).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 회원 정보가 인터넷에 열려 있다
> **증상**: 보안 점검에서 `/members`가 발견돼요.
> **원인**: 스타터를 넣으면 기본값으로 모든 public 리포지토리가 노출돼요. 의존성 하나가 문을 연 셈이에요.
> **해결**: `detection-strategy: annotated`를 **첫날** 넣어요. 이 설정으로 다시 실행하니 `menus` 하나만 남았어요. `GET /api`의 결과를 테스트로 고정해 두면 새로 열린 문을 바로 알아채요.

> [!warning] ⚠️ 함정 2: 주소로만 권한을 막기
> **증상**: `/api/categories/1`은 401로 막았는데 `/api/menus/1/category`로는 **200과 함께 같은 내용**이 나와요.
> **원인**: 연관관계를 따라가는 주소가 따로 있어요. `/api/menus/**`를 열어 준 규칙에 함께 걸렸어요.
> **해결**: 주소는 `/api/**` 전체를 기본 차단하고, 세부 권한은 리포지토리 메서드에 `@PreAuthorize`를 붙여요. `save`에 `hasRole('ADMIN')`을 붙이니 일반 직원은 403, 관리자는 201이었어요. 다만 403인 요청에서도 **BeforeCreate 핸들러는 이미 실행됐어요**. 핸들러에서 메일을 보내는 일 같은 건 하지 않아요.

> [!warning] ⚠️ 함정 3: 응답에 `hibernateLazyInitializer`가 섞여 나온다
> **증상**: `GET /api/menus/1/category`의 본문에 `"hibernateLazyInitializer" : { }`가 보여요.
> **원인**: 지연 로딩용 대역 객체를 그대로 JSON으로 바꿨어요.
> **해결**: 엔티티에 `@JsonIgnoreProperties("hibernateLazyInitializer")`를 붙이거나 프로젝션으로 읽어요.

> [!warning] ⚠️ 함정 4: 예외가 전부 500
> **증상**: 핸들러에서 `IllegalArgumentException`을 던졌는데 `Unexpected failure during request processing!`과 500만 나와요.
> **원인**: Spring Data REST는 자기만의 예외 처리기를 써요. 모르는 예외는 500이에요.
> **해결**: 입력 검사는 검증기로(400), 그 밖의 예외는 `@ResponseStatus`를 붙인 예외나 `@ControllerAdvice`로 상태 코드를 정해요.

**베스트 프랙티스 정리**

| 어울리는 곳 | 어울리지 않는 곳 |
|---|---|
| 사내 관리 도구의 기준 정보(분류, 코드) | 업무 규칙이 있는 저장(주문, 결제) |
| 시제품, 해커톤 | 외부에 공개하고 오래 유지할 API |
| 클라이언트가 HAL 링크를 활용할 때 | 화면마다 필요한 모양이 다를 때 |

- `base-path`와 `annotated`는 **항상** 같이 넣어요.
- 저장은 `@Version`과 `If-Match`로 보호해요. 버전 필드가 있으면 ETag가 저절로 붙어요.
- 한두 개만 특별하다면 `@RepositoryRestController`로 그 주소만 직접 만들어요. 그런 주소가 늘어나면 일반 컨트롤러로 옮길 때예요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — "public이면 노출"의 정체 (펼치기)
> ```java
> DEFAULT {
>     public boolean isExported(RepositoryMetadata metadata) {
>         return isExplicitlyExported(metadata.getRepositoryInterface(),
>                 isExplicitlyExported(metadata.getDomainType(), VISIBILITY.isExported(metadata)));
>     }
> },
> VISIBILITY {
>     public boolean isExported(RepositoryMetadata metadata) {
>         return Modifier.isPublic(metadata.getRepositoryInterface().getModifiers());
>     }
> }
> ```
> 애노테이션을 먼저 보고, 없으면 **`public`인지**로 정해요. 그래서 인터페이스에서 `public`을 떼는 것만으로도 숨길 수 있어요. 자바 접근 제한자가 HTTP 노출을 정하는 셈이라 `annotated`로 뜻을 분명히 하는 편이 안전해요.
>
> 📁 `org/springframework/data/rest/core/mapping/RepositoryDetectionStrategy.java`

> [!info]- 🔬 실행으로 확인 2 — ETag로 덮어쓰기 막기 (펼치기)
> ```text
> PATCH /api/menus/1  If-Match: "0"  {"price":4700}  → 204, ETag: "1"
> PATCH /api/menus/1  If-Match: "0"  {"price":1}     → 412 Precondition Failed
> ```
> `Menu`에 `@Version`이 있으면 그 값이 ETag가 돼요. 두 번째 요청은 옛 버전을 들고 와서 거절됐어요. 낙관적 락([[09-15_락과_동시성|09-15]])이 HTTP 약속으로 이어진 모습이에요. `If-Match`를 안 보내면 검사하지 않아요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Data REST 2.5 | 노출 전략(`RepositoryDetectionStrategy`) | `annotated`를 고를 수 있게 됨 |
> | Spring Data REST 5.0 (Boot 4.0) | Jackson 3로 이전 | 직접 만든 직렬화 모듈도 Jackson 3용으로 |

- "리포지토리를 하이퍼미디어로" 라는 생각은 HATEOAS를 쉽게 만들려는 시도였어요. 실무 API는 대부분 링크 없는 JSON으로 굳었고, 지금은 **관리 도구용 지름길**로 더 많이 쓰여요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 스타터만 넣으면 public 리포지토리가 전부 API.
> - 첫 설정 두 줄: `base-path`, `detection-strategy: annotated`.
> - 프로젝션은 보안 장치가 아니에요. 숨길 값은 `@JsonIgnore`.
> - 검증기를 연결해야 400. 안 하면 500.
> - 업무 규칙이 생기면 컨트롤러와 서비스로.
> - 🔑 **한 문장 암기**: "**기본값은 전부 열림, 고르는 건 내 몫.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[10-01_Spring_Data_철학과_리포지토리|10-01 Spring Data 공통 개념]], [[10-04_프로젝션|10-04 프로젝션]]
- 이 장과 이어지는 개념: [[13-08_메서드_보안|13-08 메서드 보안]], [[06-19_REST_API_설계_실전|06-19 REST API 설계와 HATEOAS]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `interface CouponRepository extends JpaRepository<Coupon, Long>`을 `public` 없이 만들었어요. 기본 설정에서 `/coupons`가 생길까요? `@RepositoryRestResource`를 붙이면요?

> [!success]- 정답과 해설
> 생기지 않아요. 기본 전략은 public인지 봐요. 애노테이션을 붙이면 public이 아니어도 노출돼요. 애노테이션을 먼저 확인하기 때문이에요.

**문제 2. (보안)** `Member`에 `@Projection`을 만들어 비밀번호를 뺐어요. 안전할까요?

> [!success]- 정답과 해설
> 아니요. `?projection=`을 빼면 전체가 나와요. `password`에 `@JsonIgnore`를 붙이거나, 애초에 `exported = false`로 숨겨요. 회원처럼 민감한 자료는 뒤쪽이 맞아요.

**문제 3. (설계 선택)** 주문을 넣으면 재고를 줄이고 알림을 보내야 해요. `@HandleBeforeCreate`에서 재고를 줄이면 어떨까요?

> [!success]- 정답과 해설
> 하지 않아요. 핸들러와 저장을 **묶어 주는 트랜잭션이 없고**(재고를 줄인 뒤 저장이 실패하면 재고만 줄어요), 권한 검사에 실패한 요청에서도 실행됐어요. 자바 코드로 저장하면 불리지도 않아요. 주문은 `OrderService`와 일반 컨트롤러로 만들고, Spring Data REST는 메뉴 분류 같은 단순 자료에만 남겨요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Data REST는 무엇이고 장단점은 무엇인가요?
> 리포지토리를 분석해 HAL 형식의 REST 엔드포인트를 자동으로 만들어 주는 모듈입니다. 단순 CRUD를 빠르게 제공할 수 있다는 장점이 있지만, 엔티티 구조가 API에 그대로 드러나 결합도가 높아지고 업무 로직을 넣을 서비스 계층이 없습니다. 내부 관리 도구나 시제품에 적합합니다.

> [!question]- Q. Spring Data REST를 도입할 때 보안상 가장 먼저 할 일은 무엇인가요?
> 노출 전략을 annotated로 바꿔 명시한 리포지토리만 공개되게 하는 것입니다. 기본 전략은 public 리포지토리를 모두 노출하기 때문입니다. 그다음 기본 경로 전체에 인증을 요구하고, 세부 권한은 리포지토리 메서드에 메서드 보안을 적용합니다.
> ↳ **꼬리 질문**: URL 기반 권한만으로 부족한 이유는 무엇인가요? → 연관관계를 따라 같은 자료에 도달하는 다른 경로가 있기 때문입니다.

> [!question]- Q. PUT과 PATCH는 어떻게 다르게 동작하나요?
> PUT은 전체 교체여서 본문에 없는 단순 필드는 기본값으로 바뀌고, PATCH는 보낸 필드만 변경합니다. 엔티티에 버전 속성이 있으면 ETag가 제공되므로 If-Match 헤더로 동시 수정 충돌을 412로 감지할 수 있습니다.

---

## ✅ 셀프 체크

- [ ] 리포지토리 하나로 생기는 주소를 적을 수 있다
- [ ] `annotated` 전략이 필요한 이유를 말할 수 있다
- [ ] 검증 실패가 500이 아니라 400이 되게 할 수 있다
- [ ] 쓰지 말아야 할 상황 세 가지를 들 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-rest-core` 5.2.1 — `RepositoryDetectionStrategy` · `spring-boot-data-rest` 4.2.1의 설정 속성 · Spring Data 2025.1 릴리스 노트(Jackson 3)
- 실행 확인: `r1`(엔드포인트, 검색, 프로젝션, ETag, 숨기기, 노출 전략), `r2`(검증기, `PUT`, 연관관계 바꾸기, 메서드 막기, 이벤트), `s1`(`@PreAuthorize`), `s2`(연관 주소로 우회되는 권한, 프록시 필드 숨기기, 예외 상태 코드)
- `@RepositoryRestController`와 HAL Explorer 화면은 이 장에서 실행하지 않았어요

---

⬅️ 이전: [[10-15_기타_저장소_지도|10-15 그 밖의 저장소]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[11-01_테스트_전략|11-01 테스트 전략]]
