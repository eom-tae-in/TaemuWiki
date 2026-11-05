---
id: "01-13"
title: "Lombok · MapStruct · Record — 보일러플레이트 줄이기"
part: "01 스프링을 위한 Java·웹 기초"
track: "기초"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Java 25 (예제는 21에서 실행 확인) · Lombok 1.18.46 · MapStruct 1.6.3 · Spring Boot 4.1"
tags: [spring, spring/foundation]
---

# 01-13. Lombok · MapStruct · Record — 보일러플레이트 줄이기

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 실무 코드에 늘 보이는 `@Getter`·`@RequiredArgsConstructor`는 무엇이고, 무엇을 조심해야 할까?
>
> 이 장을 마치면,
> - Lombok과 MapStruct가 **컴파일할 때 코드를 만들어 넣는 원리**를 애노테이션 프로세서로 **설명할 수 있어요**
> - 자주 쓰는 Lombok 애노테이션이 **어떤 코드를 생성하는지 떠올리고**, `@RequiredArgsConstructor`로 생성자 주입을 **안전하게 쓸 수 있어요**
> - JPA 엔티티의 `@Data`·`@EqualsAndHashCode`·`@ToString`이 일으키는 버그를 **재현하고 고칠 수 있어요**
> - Record로 **대체할 곳과 못 하는 곳**을 고를 수 있어요
> - MapStruct로 엔티티 → DTO 변환기를 **만들 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[01-03_애노테이션과_리플렉션|01-03 애노테이션]], [[01-11_빌드_도구_Gradle_Maven|01-11 annotationProcessor 구성]], [[01-06_제네릭_람다_모던_자바|01-06 Record 문법]] · 📌 기준 Java 25 · Lombok 1.18.46(Boot 4.1.1 관리) · MapStruct 1.6.3 (확인 2026-10-22)

> **한 줄 요약**: Lombok과 MapStruct는 **컴파일할 때 반복 코드를 대신 써 주는 애노테이션 프로세서**이고, Record는 **언어가 직접 주는 불변 데이터 클래스**예요. 편한 만큼 **무엇이 생성되는지 알고** 써야 해요 — 특히 JPA 엔티티의 `@Data`.

🗺 **지금 어디쯤?** `기초` › `01 Java·웹 기초` › **Lombok · MapStruct · Record** — 앞 장에서 `jakarta.*` 표준을 봤어요. 이 장은 01 파트의 마지막으로, 스프링 코드에서 매일 보는 '코드 줄이기 도구'를 정리해요. 다음 파트부터는 스프링 자체 — [[02-01_스프링의_탄생과_철학|스프링의 탄생과 철학]]으로 들어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **보일러플레이트** | 의미는 적은데 매번 똑같이 써야 하는 반복 코드. getter, 생성자, `equals`… |
| **애노테이션 프로세서** | `javac`가 컴파일 도중 실행해 주는 플러그인 코드. 애노테이션을 보고 코드를 만들어요 |
| **AST** | 추상 구문 트리(Abstract Syntax Tree). 컴파일러가 소스를 읽고 만든 '코드의 나무 구조' |
| **Lombok** | 애노테이션 하나로 getter·생성자·`toString` 등을 **기존 클래스 안에** 만들어 넣는 라이브러리 |
| **MapStruct** | 객체 A → 객체 B 변환 코드를 **새 클래스로** 생성하는 라이브러리 |
| **Record** | Java 16에서 정식이 된 불변 데이터 클래스 문법. `record Menu(String name, int price) {}` |
| **DTO** | 계층 사이에 데이터를 실어 나르는 객체(Data Transfer Object). 요청·응답 객체 |
| **엔티티** | DB 테이블과 연결된 JPA 객체(`@Entity`). 식별자가 있고 상태가 바뀌어요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 주문 서비스가 할인 정책, 재고, 결제 세 가지에 의존한다고 해 볼게요. 생성자 주입([[02-02_IoC와_DI|02-02]])을 하려면 이렇게 써야 해요.

```java
public class OrderService {
    private final DiscountPolicy discountPolicy;
    private final StockService stockService;
    private final PaymentClient paymentClient;

    public OrderService(DiscountPolicy discountPolicy, StockService stockService,
                        PaymentClient paymentClient) {
        this.discountPolicy = discountPolicy;
        this.stockService = stockService;
        this.paymentClient = paymentClient;
    }
    // … 진짜 로직은 여기부터
}
```

응답 DTO에는 필드마다 getter, 그리고 `equals`·`hashCode`·`toString`이 필요하고, 엔티티를 DTO로 바꾸는 코드는 필드를 하나씩 옮겨 적어요. 고통은 세 가지예요.

1. **진짜 로직이 소음에 묻혀요** — 클래스의 절반이 기계적인 코드예요.
2. **고칠 때 빠뜨려요** — 필드를 하나 추가하면 생성자·`equals`·변환 코드까지 다 고쳐야 하는데, 한 곳을 잊어도 컴파일은 돼요.
3. **리뷰가 피곤해요** — 사람이 기계적인 코드를 한 줄씩 읽어야 해요.

**해결 아이디어**는 두 갈래예요. **"반복 코드는 도구가 컴파일 때 써 준다"**(Lombok, MapStruct)와 **"언어가 아예 문법으로 준다"**(Record).

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 매일 쓰는 주문 전표에는 날짜·매장명·담당자처럼 **늘 같은 칸**이 있어요.
> - **Lombok**은 전표에 찍는 **자동 기입 스탬프**예요. 직원은 "`@Getter`" 스탬프만 찍고, 인쇄소(컴파일러)가 인쇄할 때 빈칸을 채워 넣어요.
> - **MapStruct**는 "손님용 영수증 → 주방용 주문서" **옮겨 적기 매뉴얼**을 미리 인쇄해 두는 거예요. 매번 사람이 판단하며 옮기지 않고, 정해진 칸끼리 그대로 옮겨요.
> - **Record**는 본사가 처음부터 **칸이 다 인쇄돼 나오는 규격 영수증 용지**예요. 스탬프가 필요 없고, 한번 적으면 고칠 수 없어요(불변).
>
> **비유와 실제가 다른 점**: 진짜 스탬프는 종이에 흔적이 보이지만, Lombok이 만든 코드는 **소스 파일에 보이지 않고** `.class` 파일에만 있어요. 그래서 IDE 지원이 필요하고, 디버거에서 "없는 코드"로 들어가는 경험을 해요. 또 Lombok은 표준 방식(새 파일 만들기)이 아니라 **컴파일러 내부를 직접 고치는** 방식이라 JDK가 바뀔 때마다 새 버전이 필요해요(8장).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 컴파일 중에 코드가 생기는 흐름

```mermaid
flowchart LR
    src["OrderService.java<br>@RequiredArgsConstructor<br>MenuMapper.java<br>@Mapper"] --> parse["javac 파싱<br>(AST 생성)"]
    parse --> lom["Lombok 프로세서<br>기존 클래스의 AST에<br>생성자·getter 추가"]
    parse --> ms["MapStruct 프로세서<br>새 소스 생성<br>MenuMapperImpl.java"]
    lom --> comp["컴파일"]
    ms --> comp
    comp --> cls[".class 파일<br>(생성된 코드 포함)"]
```

1. **파싱** — `javac`가 소스를 읽어 AST를 만들어요.
2. **애노테이션 프로세서 실행** — 빌드 파일의 `annotationProcessor` 구성([[01-11_빌드_도구_Gradle_Maven|01-11]])에 있는 프로세서들이 차례로 돌아요.
3. **Lombok은 고친다** — `OrderService`의 AST에 생성자 노드를 **직접 끼워 넣어요**. 소스 파일은 그대로예요.
4. **MapStruct는 새로 쓴다** — `MenuMapper` 인터페이스를 구현한 `MenuMapperImpl.java`를 **새 파일로** 만들어요(빌드 폴더에 생겨서 열어 볼 수 있어요).
5. **컴파일** — 결과 `.class`에는 생성된 코드가 들어 있어요. **실행할 때 Lombok jar는 필요 없어요**(`compileOnly`).

### 4.2 자주 쓰는 Lombok 애노테이션

| 애노테이션 | 생성하는 것 (Lombok 문서 기준) | Spring Café에서 |
|---|---|---|
| `@Getter` / `@Setter` | 필드의 getter / setter | DTO, 엔티티(getter만) |
| `@RequiredArgsConstructor` | **초기화되지 않은 `final` 필드**와 `@NonNull` 필드를 받는 생성자 | `OrderService` 생성자 주입 |
| `@NoArgsConstructor` | 인자 없는 생성자. `access = AccessLevel.PROTECTED`로 접근 제한 | JPA 엔티티 |
| `@AllArgsConstructor` | 모든 필드를 받는 생성자 | 테스트용 객체 |
| `@ToString` | 모든 non-static 필드를 출력하는 `toString` | `@ToString.Exclude`로 제외 |
| `@EqualsAndHashCode` | 모든 non-static, non-transient 필드로 `equals`/`hashCode` | 값 객체 |
| `@Data` | `@ToString` + `@EqualsAndHashCode` + `@Getter`/`@Setter` + `@RequiredArgsConstructor` | **엔티티에 쓰지 말 것**(7장) |
| `@Value` | `final` 클래스 + private final 필드 + getter + 전체 생성자 + `equals`/`hashCode`/`toString` | Record로 대체 가능 |
| `@Builder` | 빌더 패턴 클래스 | 인자가 많은 객체 생성 |
| `@Slf4j` | `private static final org.slf4j.Logger log = LoggerFactory.getLogger(…)` | 로깅 |

### 4.3 Record — 언어가 주는 데이터 클래스

`record MenuResponse(String name, int price) {}` 한 줄이면 **private final 필드, 정식 생성자, 접근자 `name()`·`price()`, `equals`·`hashCode`·`toString`**이 생겨요. Lombok과 달리 **자바 언어 문법**이라 도구 설정이 필요 없어요.

대신 규칙이 엄격해요. JDK 21에서 직접 컴파일해 확인한 제약이에요.
- 클래스는 **`final`**, 필드도 **`final`** — 상속도 변경도 안 돼요.
- 컴포넌트 외의 **인스턴스 필드 선언 불가** ("field declaration must be static")
- `extends` 불가 (암묵적으로 `java.lang.Record`를 상속)
- **인자 없는 생성자가 없어요**

### 4.4 MapStruct — 변환 코드를 컴파일 때 생성

인터페이스에 "무엇을 무엇으로"만 선언하면, MapStruct가 **평범한 getter/생성자 호출 코드**로 구현 클래스를 만들어요. 공식 문서는 "uses plain Java method invocations"라고 강조해요 — **리플렉션을 쓰지 않아** 빠르고, 생성된 코드를 열어 볼 수 있어요. 대상 객체에 채우지 못한 속성이 있으면 기본값(`WARN`)으로 **빌드 경고**를 내서, 필드 추가 후 매핑을 잊는 실수를 잡아 줘요.

---

## 5. 🟡 코드로 보기

> Lombok·MapStruct 예제는 이 환경에서 원격 저장소 접근이 막혀 실행하지 못했어요. 각 프로젝트 공식 문서의 생성 규칙과 대조했고, 함정 재현(5.3)과 Record(5.4)는 **순수 Java로 JDK 21에서 실제 실행**한 출력이에요.

### 5.1 `@RequiredArgsConstructor`로 생성자 주입

```java
@Service
@RequiredArgsConstructor                                   // ①
public class OrderService {
    private final DiscountPolicy discountPolicy;           // ② final → 생성자 파라미터
    private final StockService stockService;
    private final PaymentClient paymentClient;
    private int todayOrderCount = 0;                       // ③ final 아님 → 제외

    public Order createOrder(Member member, Menu menu) {
        int discount = discountPolicy.discount(member, menu.price());
        return new Order(member.name(), menu.name(), menu.price(), discount);
    }
}
```

① Lombok이 2장의 생성자와 **똑같은 생성자**를 만들어요. 생성자가 하나뿐이라 스프링은 `@Autowired` 없이 주입해요([[02-02_IoC와_DI|02-02]] 8장).
② **초기화되지 않은 `final` 필드**만 파라미터가 돼요. 의존성을 추가할 땐 `final` 필드 한 줄만 쓰면 돼요.
③ `final`이 아닌 필드는 빠져요. 반대로 실수로 `final`을 빼먹은 의존성도 **조용히 빠져서** `null`로 남아요 — 의존성 필드에는 항상 `final`을 붙여요.

### 5.2 엔티티에 안전한 Lombok 조합

```java
@Entity
@Getter                                                    // ① getter만
@NoArgsConstructor(access = AccessLevel.PROTECTED)         // ② JPA용 기본 생성자, 외부 사용 차단
public class Coupon {
    @Id @GeneratedValue
    private Long id;

    @NaturalId                                             // ③ 비즈니스 키 (Hibernate 애노테이션)
    private String code;                                   // "WELCOME-1000"

    @ManyToOne(fetch = FetchType.LAZY)
    @ToString.Exclude                                      // ④ @ToString을 쓸 때 연관 필드 제외
    private Member owner;                                  //    (JPA 파트에서는 Member도 엔티티 클래스예요)

    public Coupon(String code) { this.code = code; }

    public void issueTo(Member member) { this.owner = member; }   // ⑤ setter 대신 의도가 드러나는 메서드

    @Override public boolean equals(Object o) {           // ⑥ 바뀌지 않는 키로만 비교
        return o instanceof Coupon c && code != null && code.equals(c.code);
    }
    @Override public int hashCode() { return Objects.hashCode(code); }
}
```

① 엔티티의 상태는 메서드로 바꾸고, 밖에는 읽기만 열어 둬요.
② JPA·Hibernate는 엔티티에 **인자 없는 non-private 생성자**를 요구해요. `PROTECTED`면 그 요구를 지키면서 `new Coupon()`의 무분별한 사용을 막아요.
③ `@NaturalId`는 Hibernate 고유 애노테이션(`org.hibernate.annotations`)이에요. Hibernate 문서는 "natural id 속성으로 `equals()`·`hashCode()`를 구현하라"고 권해요.
④ `@ToString`을 쓴다면 연관 필드는 반드시 제외해요(5.3).
⑤ `@Setter`를 열면 어디서든 상태를 바꿀 수 있어요. 의도가 이름에 드러나는 메서드를 둬요.
⑥ `id`처럼 **저장 후에 바뀌는 값**을 쓰지 않아요. 이유는 바로 아래에서 재현해요.

### 5.3 🧪 직접 해보기 — `@Data` 엔티티의 두 가지 사고 재현

> [!example] 🧪 직접 해보기
> Lombok이 만드는 것과 **같은 모양**의 `equals`/`hashCode`/`toString`을 손으로 써서, 순수 Java로 사고를 재현해요 (JDK 21 실제 출력).
> ```java
> import java.util.*;
>
> public class EqualsTrap {
>     static class Coupon {                       // @EqualsAndHashCode가 만드는 모양: 모든 필드 사용
>         Long id;                                // 저장할 때 DB가 채우는 값
>         String code;
>         Coupon(String code) { this.code = code; }
>         @Override public boolean equals(Object o) {
>             return o instanceof Coupon c && Objects.equals(id, c.id) && Objects.equals(code, c.code);
>         }
>         @Override public int hashCode() { return Objects.hash(id, code); }
>     }
>
>     public static void main(String[] args) {
>         Set<Coupon> issued = new HashSet<>();
>         Coupon welcome = new Coupon("WELCOME-1000");
>         issued.add(welcome);                    // 저장 전: id == null
>         System.out.println("저장 전 contains = " + issued.contains(welcome));
>         welcome.id = 1L;                        // persist 후 id가 채워짐 → hashCode가 바뀜
>         System.out.println("저장 후 contains = " + issued.contains(welcome));
>         System.out.println("remove 성공?    = " + issued.remove(welcome));
>         System.out.println("size           = " + issued.size());
>     }
> }
> // 출력:
> // 저장 전 contains = true
> // 저장 후 contains = false
> // remove 성공?    = false
> // size           = 1
> ```
> 같은 객체인데 `HashSet`이 **못 찾고, 지우지도 못해요**. 해시값이 바뀌어 다른 칸을 찾기 때문이에요.
>
> 두 번째는 양방향 연관관계(`Order` ↔ `OrderLine`)에 `@ToString`을 붙인 모양이에요.
> ```java
> static class Order {
>     String memberName = "태인";
>     List<OrderLine> lines = new ArrayList<>();
>     public String toString() { return "Order(memberName=" + memberName + ", lines=" + lines + ")"; }
> }
> static class OrderLine {
>     String menuName = "아메리카노";
>     Order order;                                // 주인 쪽으로 되돌아가는 참조
>     public String toString() { return "OrderLine(menuName=" + menuName + ", order=" + order + ")"; }
> }
> // order.lines.add(line); line.order = order; System.out.println(order);
> // 출력: StackOverflowError — toString이 Order ↔ OrderLine을 끝없이 오가요
> ```

### 5.4 Record로 DTO와 설정 프로퍼티 만들기

```java
public record MenuResponse(String name, int price) {
    public MenuResponse {                                   // ① 컴팩트 생성자: 검증만
        if (price < 0) throw new IllegalArgumentException("가격은 0 이상: " + price);
    }
}

MenuResponse a = new MenuResponse("아메리카노", 4_500);
MenuResponse b = new MenuResponse("아메리카노", 4_500);
System.out.println(a);                                      // ② MenuResponse[name=아메리카노, price=4500]
System.out.println(a.name() + " / " + a.price());           //    아메리카노 / 4500
System.out.println(a.equals(b) + " " + (a == b));           // ③ true false
new MenuResponse("라떼", -1);                                // IllegalArgumentException: 가격은 0 이상: -1
```

① 컴팩트 생성자는 파라미터 목록 없이 **검증만** 적어요. 필드 대입은 자동이에요.
② `toString`이 자동으로 생겨요(출력은 JDK 21 실행 결과).
③ `equals`는 **값 비교**예요. 다른 객체라도 값이 같으면 같아요.

스프링 부트 설정 바인딩도 Record로 할 수 있어요. Boot 레퍼런스: "Constructor binding can be used with records."

```java
@ConfigurationProperties(prefix = "cafe.discount")
public record DiscountProperties(
        @DefaultValue("1000") int fixedAmount,              // cafe.discount.fixed-amount
        @DefaultValue("10") int ratePercent) {}             // cafe.discount.rate-percent
```

`@ConfigurationPropertiesScan`이나 `@EnableConfigurationProperties`로 등록하면, 생성자가 하나뿐이라 `@ConstructorBinding` 없이 값이 들어가요. 자세히: [[05-08_ConfigurationProperties|05-08]].

### 5.5 MapStruct로 엔티티 → DTO

```java
@Mapper(componentModel = "spring")                          // ① 생성된 구현체를 스프링 빈으로
public interface MenuMapper {
    MenuResponse toResponse(MenuItem menu);                 // ② 이름이 같은 속성끼리 매핑
}
```

MapStruct가 빌드 폴더에 만드는 구현은 **대략 이런 모양**이에요.

```java
@Component
public class MenuMapperImpl implements MenuMapper {
    @Override
    public MenuResponse toResponse(MenuItem menu) {
        if (menu == null) {
            return null;
        }
        String name = menu.getName();                       // ③ 평범한 getter 호출
        int price = menu.getPrice();
        return new MenuResponse(name, price);               //    Record면 생성자로
    }
}
```

① 문서: "the generated mapper is a singleton-scoped Spring bean and can be retrieved via `@Autowired`". 서비스에서 생성자로 주입받아 써요.
② 소스 `MenuItem`([[01-12_Jakarta_EE와_자바_표준|01-12]]의 엔티티)의 `getName()`·`getPrice()`가 대상 `MenuResponse`의 `name`·`price`로 가요. 이름이 다르면 `@Mapping(target = "...", source = "...")`, 일부러 비우면 `@Mapping(target = "...", ignore = true)`.
③ 리플렉션이 없는 **보통 자바 코드**라 디버거로 따라갈 수 있어요.

Lombok과 함께 쓰는 빌드 설정이에요. MapStruct는 Boot BOM이 관리하지 **않아서** 버전을 적어요.

```groovy
dependencies {
    compileOnly 'org.projectlombok:lombok'                                   // Boot BOM: 1.18.46
    implementation 'org.mapstruct:mapstruct:1.6.3'

    annotationProcessor 'org.projectlombok:lombok'                           // ④ 프로세서 셋
    annotationProcessor 'org.projectlombok:lombok-mapstruct-binding:0.2.0'
    annotationProcessor 'org.mapstruct:mapstruct-processor:1.6.3'
}
```

④ MapStruct FAQ: Lombok **1.18.16 이상**과 함께 쓰려면 `lombok-mapstruct-binding`도 추가해야 하고, 그러면 "MapStruct will wait until Lombok has done all its amendments before generating mapper classes". Lombok이 getter를 만들기 전에 MapStruct가 돌면 "속성이 없다"고 판단하기 때문이에요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Lombok은 실행 중에 리플렉션으로 getter를 만들어 준다"
> **왜 그렇게 생각하기 쉬울까?** 스프링의 다른 애노테이션(`@Autowired`, `@Transactional`)이 실행 중에 동작하니까요.
> ✅ **사실**: Lombok은 **컴파일 시점**에 일하고 끝나요. 생성된 메서드는 `.class`에 평범한 바이트코드로 들어가고, 그래서 Lombok 공식 Gradle 설정도 `compileOnly`(+ `annotationProcessor`)만 써요 — 실행·테스트·패키징에는 Lombok jar가 필요 없어요. 실행 중 비용은 손으로 쓴 코드와 같아요.

> [!failure] ❌ 오해 2: "`@Data`는 어디에나 붙여도 되는 만능 애노테이션이다"
> **왜 그렇게 생각하기 쉬울까?** 한 줄로 getter·setter·`equals`·`toString`이 다 생기니 편해요.
> ✅ **사실**: `@Data`는 **setter와 '모든 필드 기반' `equals`·`hashCode`·`toString`**까지 묶어서 만들어요. 상태가 바뀌고 식별자가 나중에 정해지며 양방향 연관이 있는 **JPA 엔티티**와는 정면으로 부딪혀요(5.3에서 재현). DTO에는 Record가, 엔티티에는 `@Getter` + 필요한 것만이 맞아요.

> [!failure] ❌ 오해 3: "Record가 생겼으니 Lombok은 필요 없다"
> **왜 그렇게 생각하기 쉬울까?** Record가 `@Value`의 역할을 언어 차원에서 해 주니까요.
> ✅ **사실**: Record는 **불변 데이터**에만 맞아요. `final` 클래스·`final` 필드·인자 없는 생성자 없음이라 **JPA 엔티티가 될 수 없어요**(Hibernate는 non-final 클래스와 인자 없는 생성자를 요구). 빌더도 없어요. 반대로 Hibernate 7 문서는 Record를 **임베디드 값 타입**이나 **복합 키 클래스**로 쓰는 것은 허용해요. 서로 맡는 자리가 달라요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `@RequiredArgsConstructor` + 필드의 `@Qualifier`가 무시된다
> **증상**: 할인 정책 빈이 둘(`fixedDiscountPolicy`, `rateDiscountPolicy`)인데, 필드에 `@Qualifier("rateDiscountPolicy")`를 붙여도 시작할 때 `NoUniqueBeanDefinitionException`이 나요.
> **원인**: 스프링은 **생성자 파라미터**의 애노테이션을 봐요. Lombok은 `lombok.copyableAnnotations`에 등록된 애노테이션만 필드에서 파라미터로 복사하고, 기본 목록에는 nullable/nonnull 계열만 있어요. 파라미터 이름이 우연히 빈 이름과 같으면 이름 매칭으로 통과해서([[02-08_주입_대상_결정_규칙|02-08]]) 더 헷갈려요.
> **해결**: 프로젝트 루트 `lombok.config`에 `lombok.copyableAnnotations += org.springframework.beans.factory.annotation.Qualifier`를 추가해요. `@Value("${…}")` 필드도 같은 문제라 함께 등록하거나, 그런 클래스는 생성자를 직접 써요.

> [!warning] ⚠️ 함정 2: 엔티티의 `@ToString`·`@EqualsAndHashCode`가 지연 로딩을 건드린다
> **증상**: 로그에 엔티티를 찍었을 뿐인데 쿼리가 추가로 나가거나, 트랜잭션 밖에서 `LazyInitializationException`이 나요.
> **원인**: 생성된 `toString`·`equals`가 **모든 필드**에 접근하면서 지연 로딩 연관 필드까지 건드려요. 양방향이면 5.3처럼 `StackOverflowError`까지 가요.
> **해결**: 엔티티에는 `@Data`·`@EqualsAndHashCode`·`@ToString`을 기본으로 쓰지 않아요. 필요하면 `@ToString.Exclude`·`onlyExplicitlyIncluded = true`로 **식별 정보만** 포함하고, `equals`는 변하지 않는 키로 직접 써요(5.2). 프록시 문제는 [[09-10_프록시와_지연_로딩|09-10]]에서 다뤄요.

> [!warning] ⚠️ 함정 3: JDK를 올렸더니 Lombok 쪽에서 컴파일이 깨진다
> **증상**: JDK만 새 버전으로 바꿨는데 Lombok 관련 컴파일 오류가 나요.
> **원인**: Lombok은 javac 내부 구조에 기대서(8장) **JDK마다 지원 버전**이 따로 있어요. 변경 기록: JDK 21 → 1.18.30, JDK 25 → **1.18.40**, JDK 26 → 1.18.46부터 지원.
> **해결**: Lombok 버전을 BOM(Boot 4.1.1은 1.18.46)에 맡기고, JDK를 올릴 땐 Lombok 변경 기록부터 확인해요.

**베스트 프랙티스**

- **프로젝트 루트에 `lombok.config`** — `config.stopBubbling = true`(상위 폴더 탐색 중단), `lombok.addLombokGeneratedAnnotation = true`(JaCoCo 등 커버리지 도구가 생성 코드를 제외), 위의 `copyableAnnotations`.
- **역할별 도구 선택** — 요청·응답 DTO와 설정 값은 **Record**, 스프링 빈 생성자는 `@RequiredArgsConstructor`(또는 직접), 엔티티는 `@Getter` + `@NoArgsConstructor(access = PROTECTED)`, 변환은 **MapStruct**.
- **쓰기 전에 '무엇이 생성되나'를 말할 수 있을 때만** — 설명하지 못하는 애노테이션은 붙이지 않아요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — Lombok은 표준 밖에서 일한다 (펼치기)
> 애노테이션 프로세서의 표준 API(JSR 269)는 **새 파일을 만드는** 도구만 줘요. `javax.annotation.processing.Filer` 자바독의 첫 문장은 "This interface supports the creation of new files by an annotation processor."이고, "processors must not knowingly attempt to overwrite existing files"라고 해요. 기존 클래스에 메서드를 **추가**하는 표준 방법은 없어요.
>
> Lombok의 `LombokProcessor`는 표준 `AbstractProcessor`를 상속하지만, 실제 작업은 javac **내부** AST에 해요.
> ```java
> public class LombokProcessor extends AbstractProcessor {
>     …
>     @Override public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
>         …
>         for (Element element : roundEnv.getRootElements()) {
>             JCCompilationUnit unit = toUnit(element);      // com.sun.tools.javac.tree.JCTree
>             …
>         }
>         …
>         transformer.transform(prio, javacProcessingEnv.getContext(), cusForThisRound, cleanup);
> ```
> `JavacTransformer`가 AST를 돌며 `HandleGetter`, `HandleConstructor`, `HandleEqualsAndHashCode`, `HandleToString`, `HandleLog` 같은 **핸들러**에게 애노테이션별 작업을 맡겨요. `com.sun.tools.javac.*`는 공개 API가 아니라서, JDK가 바뀌면 Lombok도 따라 바뀌어야 해요(7장 함정 3의 근본 원인).
>
> 📁 `lombok/src/core/lombok/javac/apt/LombokProcessor.java`, `src/core/lombok/javac/JavacTransformer.java`, `src/core/lombok/javac/handlers/` (GitHub master, 2026-10-21 커밋으로 확인)

> [!info]- 🔬 소스 코드로 확인 2 — 스프링은 Lombok을 모른다 (펼치기)
> 스프링 소스 어디에도 Lombok 의존성은 없어요. 스프링이 보는 건 **컴파일이 끝난 `.class`의 생성자**뿐이에요.
> 1. `@RequiredArgsConstructor`가 만든 생성자는 그냥 public 생성자 하나예요.
> 2. `AutowiredAnnotationBeanPostProcessor#determineCandidateConstructors`의 "생성자가 하나이고 파라미터가 있으면 후보" 규칙으로 선택돼요([[02-02_IoC와_DI|02-02]] 8장).
> 3. 같은 타입 후보가 여럿이면 `DefaultListableBeanFactory#determineAutowireCandidate`가 primary → **파라미터 이름과 빈 이름 매칭**(Step 2a) → qualifier가 제안한 이름(Step 2b) → priority 순으로 골라요. 파라미터 이름은 `-parameters` 컴파일이 있어야 보여요([[01-11_빌드_도구_Gradle_Maven|01-11]]).
>
> 그래서 7장 함정 1에서 `@Qualifier`가 복사되지 않아도 **파라미터 이름이 빈 이름과 같으면** 통과하는 거예요. 우연에 기대지 말고 명시하세요.
>
> 📁 `spring-beans/.../annotation/AutowiredAnnotationBeanPostProcessor.java`, `.../support/DefaultListableBeanFactory.java` (v7.0.9)

> [!info]- 🔬 설계 비교 — Lombok · MapStruct · Record (펼치기)
> | | Lombok | MapStruct | Record |
> |---|---|---|---|
> | 어디서 | 컴파일(javac 내부 AST 수정) | 컴파일(표준 `Filer`로 새 소스) | 언어(컴파일러가 직접) |
> | 생성 코드 보기 | 소스에 없음 (delombok·디컴파일) | 빌드 폴더의 `*Impl.java` | 문법 자체가 명세 |
> | JDK 업그레이드 영향 | 큼 (버전별 지원 필요) | 작음 | 없음 |
> | 실행 시 의존 | 없음 | `mapstruct` 애노테이션 jar | 없음 |
>
> 표준에 가까울수록 업그레이드 위험이 작아요. 그래서 **Record로 되는 곳은 Record**, 나머지에서만 Lombok을 쓰는 방향이 Java 16 이후의 흐름이에요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | JDK 14·15 → **JDK 16** | Record 프리뷰 → **정식** (JEP 395) | 불변 DTO를 언어가 지원 |
> | Lombok 1.18.16+ | MapStruct와 함께 쓸 때 `lombok-mapstruct-binding` 필요 (MapStruct FAQ) | 프로세서 순서 문제의 공식 해법 |
> | Lombok 1.18.30 (2023-09) · 1.18.40 (2025-09) · 1.18.46 (2026-04) | JDK 21 · **25** · 26 지원 추가 | JDK마다 Lombok 업그레이드 필요 |
> | MapStruct 1.6.3 (2024-11) | 현재 공식 설치 문서·레퍼런스 버전 | Boot BOM 비관리 → 직접 버전 관리 |
> | Spring Boot 4.1.1 | Lombok 1.18.46 관리, Record 기반 `@ConfigurationProperties` 생성자 바인딩 | Record 설정 클래스가 기본 선택지 |
> | Hibernate ORM 7 | Record를 `@Embeddable` 값 타입·id 클래스로 사용 가능 | 엔티티는 여전히 일반 클래스 |
>
> 흐름은 분명해요. **도구가 메우던 빈틈을 언어가 하나씩 흡수**하고 있어요(Record). 남은 영역 — 가변 엔티티, 스프링 빈 생성자, 객체 변환 — 에서 Lombok과 MapStruct가 계속 쓰여요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Lombok = **기존 클래스에 코드를 끼워 넣는** 프로세서(javac 내부 수정), MapStruct = **새 클래스를 생성**하는 프로세서(표준), Record = **언어 문법**.
> - `@RequiredArgsConstructor` = 초기화 안 된 `final` 필드 생성자 → 단일 생성자라 스프링이 바로 주입. 필드의 `@Qualifier`는 `copyableAnnotations` 없이는 복사 안 됨.
> - 엔티티에 `@Data` 금지: 바뀌는 `id` 기반 `hashCode`는 `HashSet`을 깨고, 양방향 `toString`은 `StackOverflowError`.
> - Record는 DTO·설정·값 객체에, 엔티티는 일반 클래스로.
> - 🔑 **한 문장 암기**: "**무엇이 생성되는지 말할 수 있을 때만 애노테이션을 붙인다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-03_애노테이션과_리플렉션|01-03 애노테이션]], [[01-06_제네릭_람다_모던_자바|01-06 Record]], [[01-11_빌드_도구_Gradle_Maven|01-11 annotationProcessor]]
- 이 장을 기반으로 하는 개념: [[02-07_의존성_주입_방식|02-07 생성자 주입]] → [[02-08_주입_대상_결정_규칙|02-08 @Qualifier]] → [[09-05_엔티티_매핑_기본|09-05 엔티티 매핑]] → [[05-08_ConfigurationProperties|05-08 설정 바인딩]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 클래스에 Lombok이 만드는 생성자의 **파라미터 목록**은?

```java
@RequiredArgsConstructor
public class SettlementService {
    private final OrderRepository orderRepository;
    private final Clock clock = Clock.systemDefaultZone();
    private PaymentClient paymentClient;
    @NonNull private StockService stockService;
}
```

> [!success]- 정답과 해설
> **`(OrderRepository orderRepository, StockService stockService)`**예요. `orderRepository`는 초기화되지 않은 `final`이라 포함, `clock`은 `final`이지만 **이미 초기화**돼서 제외, `paymentClient`는 `final`도 `@NonNull`도 아니라 제외, `stockService`는 초기화되지 않은 `@NonNull` 필드라 포함돼요. 스프링 관점에서 `paymentClient`는 **주입되지 않고 `null`**로 남아요 — 의존성은 `final`로 선언하세요.

**문제 2. (버그 찾기)** 아래 엔티티를 `Set<OrderLine>`에 담아 쓰는데, 저장 후 `remove`가 동작하지 않고, 로그를 찍으면 `StackOverflowError`가 나요. 원인 두 가지와 고친 방법은?

```java
@Entity @Data
public class OrderLine {
    @Id @GeneratedValue private Long id;
    private String menuName;
    @ManyToOne(fetch = FetchType.LAZY) private Order order;   // Order도 @Data, List<OrderLine> lines 보유
}
```

> [!success]- 정답과 해설
> ① `@Data`의 `hashCode`가 **저장 후 바뀌는 `id`**를 포함해서, 저장 전에 넣은 원소를 `HashSet`이 못 찾아요(5.3 재현). ② `@Data`의 `toString`이 `order` → `lines` → `order` …로 **양방향을 무한히** 돌아요. 고치는 법: `@Data`를 빼고 `@Getter` + `@NoArgsConstructor(access = PROTECTED)`로 바꾸고, `toString`이 필요하면 연관 필드를 `@ToString.Exclude`, `equals`/`hashCode`는 변하지 않는 키로 직접 작성해요(5.2).

**문제 3. (설계 선택)** 다음 각각에 Record · Lombok · MapStruct 중 무엇이 가장 맞을까요? (가) 주문 생성 API의 요청 본문 (나) `Order` JPA 엔티티 (다) `Order` 엔티티 → `OrderResponse` 변환 (라) `cafe.discount.*` 설정 값 묶음

> [!success]- 정답과 해설
> (가) **Record** — 불변 요청 데이터, 컴팩트 생성자로 간단한 검증. (나) **일반 클래스 + Lombok `@Getter`·`@NoArgsConstructor(access = PROTECTED)`** — Record는 엔티티가 될 수 없어요. (다) **MapStruct** — 컴파일 시 생성, 누락 속성 경고. (라) **Record + `@ConfigurationProperties`** — 생성자 바인딩.

---

## 12. 🎤 면접 질문

> [!question]- Q. Lombok은 어떻게 동작하나요?
> Lombok은 `javac`가 컴파일 중에 실행하는 **애노테이션 프로세서**입니다. 표준 애노테이션 프로세서 API는 새 파일 생성만 지원하지만, Lombok은 javac 내부 AST(`com.sun.tools.javac.tree`)를 직접 수정해 기존 클래스에 getter·생성자 등을 추가합니다. 그래서 결과는 평범한 바이트코드이고 런타임 의존이 없지만, javac 내부에 기대기 때문에 새 JDK마다 지원 버전이 필요합니다(JDK 25는 1.18.40부터).
>
> ↳ **꼬리 질문**: MapStruct와는 어떻게 다른가요? → MapStruct는 표준 `Filer`로 `*Impl` 구현 클래스를 **새로 생성**합니다. 기존 코드를 고치지 않고, 생성된 소스를 열어 볼 수 있습니다.

> [!question]- Q. `@RequiredArgsConstructor`로 생성자 주입을 할 때 주의할 점은?
> 초기화되지 않은 `final` 필드와 `@NonNull` 필드만 파라미터가 되므로, `final`을 빠뜨린 의존성은 주입되지 않고 `null`로 남습니다. 또 필드의 `@Qualifier`·`@Value`는 기본적으로 생성자 파라미터로 복사되지 않아, `lombok.config`의 `lombok.copyableAnnotations`에 등록하거나 생성자를 직접 작성해야 합니다.
>
> ↳ **꼬리 질문**: 그런데 왜 `@Autowired` 없이도 주입되나요? → 생성된 생성자가 클래스의 유일한 생성자라, 스프링 4.3+ 규칙으로 자동 선택되기 때문입니다.

> [!question]- Q. JPA 엔티티에 `@Data`를 쓰면 안 되는 이유는?
> `@Data`는 setter와 모든 필드 기반 `equals`·`hashCode`·`toString`을 만듭니다. 저장 시점에 바뀌는 `id`가 `hashCode`에 들어가면 해시 컬렉션에서 객체를 잃어버리고, 양방향 연관을 `toString`이 따라가면 `StackOverflowError`가 나며, 지연 로딩 필드에 접근해 추가 쿼리나 `LazyInitializationException`을 일으킵니다. 엔티티에는 `@Getter`와 protected 기본 생성자 정도만 쓰고, `equals`는 변하지 않는 키로 직접 구현합니다.

> [!question]- Q. Record는 어디에 쓰고 어디에 못 쓰나요?
> 불변 데이터인 요청·응답 DTO, `@ConfigurationProperties` 설정, 값 객체에 적합합니다. 클래스와 필드가 `final`이고 인자 없는 생성자가 없어서, 프록시와 기본 생성자가 필요한 JPA 엔티티로는 쓸 수 없습니다. 다만 Hibernate 7에서는 임베디드 값 타입이나 복합 키 클래스로는 쓸 수 있습니다.

---

## ✅ 셀프 체크

- [ ] Lombok(기존 AST 수정)과 MapStruct(새 소스 생성)가 컴파일 중 어떻게 코드를 만드는지 설명할 수 있다
- [ ] `@RequiredArgsConstructor`의 파라미터 규칙을 말하고, `@Qualifier` 복사 문제를 `lombok.config`로 해결할 수 있다
- [ ] 엔티티 `@Data`의 `hashCode`·`toString` 사고를 재현하고, 안전한 엔티티 조합으로 고칠 수 있다
- [ ] DTO·설정·엔티티 각각에 Record를 쓸지 판단할 수 있다
- [ ] MapStruct 매퍼와 Lombok 연동 빌드 설정을 작성할 수 있다

## 📚 참고 자료

- Project Lombok: [@Data](https://projectlombok.org/features/Data) · [Constructors](https://projectlombok.org/features/constructor) · [@EqualsAndHashCode](https://projectlombok.org/features/EqualsAndHashCode) · [@ToString](https://projectlombok.org/features/ToString) · [@Value](https://projectlombok.org/features/Value) · [@Log](https://projectlombok.org/features/log) · [Configuration](https://projectlombok.org/features/configuration) · [Gradle 설정](https://projectlombok.org/setup/gradle) · [Changelog](https://projectlombok.org/changelog) — 확인 2026-10-22
- [MapStruct 1.6.3 Reference Guide](https://mapstruct.org/documentation/stable/reference/html/) · [Installation](https://mapstruct.org/documentation/installation/) · [FAQ (Lombok)](https://mapstruct.org/faq/) — 확인 2026-10-22
- [JEP 395: Records](https://openjdk.org/jeps/395) · [Java SE 21 API — Filer](https://docs.oracle.com/en/java/javase/21/docs/api/java.compiler/javax/annotation/processing/Filer.html) — 확인 2026-10-22
- [Hibernate ORM 7.0 — Introduction (엔티티 요건, natural id, Record 임베디드)](https://docs.hibernate.org/orm/7.0/introduction/html_single/Hibernate_Introduction.html) — 확인 2026-10-22
- 소스 대조: Lombok GitHub master(2026-10-21) — `LombokProcessor`, `JavacTransformer`, `javac/handlers/` · `spring-boot` v4.1.1 — `spring-boot-dependencies`(Lombok 1.18.46, MapStruct 없음), `external-config.adoc`(Record 생성자 바인딩), 설정 메타데이터 프로세서 문서(Lombok 순서) · `spring-framework` v7.0.9 — `AutowiredAnnotationBeanPostProcessor`, `DefaultListableBeanFactory#determineAutowireCandidate`
- `EqualsTrap` · `ToStringLoop` · `RecordDemo` 및 Record 제약(컴파일 오류 메시지): JDK 21에서 실제 실행

---

⬅️ 이전: [[01-12_Jakarta_EE와_자바_표준|01-12 Jakarta EE와 javax → jakarta]] · 🗺 [[01-00_Java와_웹_기초_개요|파트 지도]] · ➡️ 다음: [[02-01_스프링의_탄생과_철학|02-01 스프링의 탄생과 철학]]
