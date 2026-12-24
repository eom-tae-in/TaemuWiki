---
id: "12-06"
title: "HttpSecurity DSL로 설정하기"
part: "12 Spring Security ① 아키텍처"
track: "시큐리티"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Security 7.1 · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 12-06. HttpSecurity DSL로 설정하기

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 보안 설정은 어떻게 작성할까?
>
> 이 장을 마치면,
> - `WebSecurityConfigurerAdapter` 상속이 사라지고 **`SecurityFilterChain` 빈 방식**이 된 이유를 **설명할 수 있어요**
> - 7.x의 **Lambda DSL**로 인가·로그인·CSRF·세션·헤더 설정을 **쓸 수 있어요**
> - `securityMatcher`와 `@Order`로 **여러 체인을 나누고**, `requestMatchers` 규칙의 순서를 **올바르게 매길 수 있어요**
> - `WebSecurityCustomizer#ignoring()` 대신 `permitAll()`을 **골라야 하는 이유를 말할 수 있어요**
> - 7.0의 **모듈형 설정**(`Customizer` 빈)으로 공통 설정을 **분리할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[12-03_Spring_Security_전체_구조|12-03 전체 구조]], [[12-04_보안_필터_체인_해부|12-04 필터 체인 해부]] · 📌 기준 Spring Security 7.1 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 보안 설정은 `HttpSecurity`를 받아 **람다로 각 기능을 설정**하고 `http.build()`한 결과를 **`SecurityFilterChain` 빈**으로 등록하는 거예요. 체인이 여럿이면 `securityMatcher` + `@Order`로 나누고, 공통 설정은 `Customizer<HttpSecurity>` 빈으로 빼요. 보안을 아예 끄는 `ignoring()`보다 **`permitAll()`이** 기본이에요.

🗺 **지금 어디쯤?** `시큐리티` › `12 Spring Security ① 아키텍처` › **HttpSecurity DSL** — 앞 장들에서 체인의 구조(12-03), 필터(12-04), 보관함(12-05)을 봤어요. 이 장에서는 그 모든 것을 **코드로 설정하는 문법**을 익히고, 다음 장에서는 설정의 결과로 **401·403이 만들어지는 과정**을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **DSL(Domain-Specific Language)** | 특정 분야 설정을 **문장처럼** 읽히게 만든 API. `http.formLogin(...).csrf(...)` |
| **`HttpSecurity`** | 체인 하나를 **조립하는 빌더**. 설정 메서드를 부르고 마지막에 `build()` |
| **Lambda DSL** | 기능마다 `기능(설정 -> 설정.옵션())`처럼 **람다로 범위를 묶는** 문법. 5.2에 도입, 7.0부터 유일한 문법 |
| **`Customizer<T>`** | "T를 받아 설정하는 함수" 인터페이스. `Customizer.withDefaults()`는 "기본값 그대로" |
| **`securityMatcher`** | 이 **체인이 맡을** 요청 조건 ([[12-03_Spring_Security_전체_구조\|12-03]]) |
| **`requestMatchers`** | 체인 **안에서** 경로별 권한 규칙을 걸 요청 조건 |
| **`WebSecurityCustomizer`** | 체인들 **바깥**(`WebSecurity`)을 설정하는 콜백. `ignoring()`이 여기 있어요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 2019년 코드는 이랬어요.

```java
// ❌ 5.x 이전 방식 — 7.x에서는 컴파일조차 안 돼요
@Configuration
@EnableWebSecurity
public class SecurityConfig extends WebSecurityConfigurerAdapter {        // ① 상속
    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
            .authorizeRequests()                                             // ② 옛 인가 API
                .antMatchers("/menus/**").permitAll()                        // ③ Ant 매처
                .anyRequest().authenticated()
                .and()                                                       // ④ 위로 올라가기
            .formLogin()
                .loginPage("/login")
                .and()
            .csrf().disable();
    }
}
```

시간이 지나며 불편이 쌓였어요.

1. **상속은 하나뿐** — API용·웹용 설정을 나누려면 이 클래스를 **두 개** 만들고 `@Order`를 붙여야 했어요. 공통 설정을 공유하기도 어려웠어요.
2. **`and()`가 문맥을 흐린다** — 들여쓰기가 진짜 구조를 보여 주지 않아요. `.and()`를 하나 빼먹으면 `loginPage()`가 엉뚱한 설정자에 붙어도 컴파일은 돼요.
3. **스프링다운 방식이 아니다** — 스프링은 "빈을 조합"하는 프레임워크인데, 보안만 "추상 클래스 상속"이었어요. 다른 빈을 주입받는 것도 어색했고요.

그래서 스프링 시큐리티는 5.4에 **`SecurityFilterChain`을 빈으로 등록하는 방식**을 열고, 5.7에 어댑터를 deprecated, **6.0에 제거**했어요. 7.0에서는 `and()`와 인자 없는 설정 메서드(`csrf()` 등)까지 걷어 내 **Lambda DSL만** 남겼어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 보안 검색대 라인(`SecurityFilterChain`)을 설치하는 **설치 주문서**를 쓴다고 생각해 보세요.
>
> - 예전엔 본사가 만든 **"표준 매장" 설계도를 상속**받아 일부만 고쳤어요. 라인을 두 개 만들려면 설계도를 두 장 상속해야 했죠.
> - 지금은 **주문서 양식**(`HttpSecurity`)을 받아 항목별 **칸**(람다)에 채워 넣고, 완성된 라인을 매니저에게 **등록**(빈)해요. 라인이 둘이면 주문서를 두 장 쓰고 **번호표**(`@Order`)를 붙여요.
> - 모든 라인에 공통인 "CCTV 안내문 부착" 같은 항목은 **공통 부록**(`Customizer<HttpSecurity>` 빈)으로 한 번만 써 두면, 매니저가 모든 주문서에 붙여 줘요.
> - `ignoring()`은 "이 통로엔 **검색대 자체를 설치하지 마**"예요. `permitAll()`은 "검색대는 지나가되 **누구나 통과**"예요. 첫 번째는 CCTV 안내문(보안 헤더)조차 없어요.
>
> **비유와 실제가 다른 점**: 실제 주문서는 칸을 채우는 순서가 결과에 영향이 없지만, `authorizeHttpRequests` 안의 `requestMatchers` 규칙만은 **위에서부터 처음 맞는 규칙**이 적용돼요. 이 칸만은 순서가 중요해요(4.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 기본 골격

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {   // ① 프로토타입 빈 주입
        http
            .authorizeHttpRequests(auth -> auth                                     // ② 기능(람다)
                .requestMatchers("/menus/**").permitAll()
                .anyRequest().authenticated())
            .formLogin(Customizer.withDefaults());                                  // ③ 기본값 그대로
        return http.build();                                                        // ④ 체인 완성
    }
}
```

1. **`HttpSecurity`를 파라미터로 받아요.** 이 빈은 **프로토타입**이라 체인 메서드마다 새 인스턴스가 와요. 이미 기본 설정자(CSRF·헤더·세션·익명 등 [[12-04_보안_필터_체인_해부|12-04]] 4.3)가 붙어 있어요.
2. **기능마다 람다 하나.** 람다 안의 `auth`는 그 기능의 설정자예요. 범위가 **들여쓰기 그대로** 보여요.
3. **`Customizer.withDefaults()`는** "옵션 없이 기본값으로 켜기"예요.
4. **`build()`가** 설정자들의 `configure()`를 실행해 필터를 만들고 순번표대로 정렬한 `DefaultSecurityFilterChain`을 돌려줘요.

Spring Boot에서 `@EnableWebSecurity`는 생략해도 돼요. 자동 구성이 붙여 줘요([[12-08_부트의_보안_자동_구성|12-08]]). 하지만 "이 클래스가 보안 설정"이라는 표시로 붙여 두는 팀도 많아요.

### 4.2 자주 쓰는 기능 지도

| 기능 | DSL | 끄기 | 더 깊이 |
|---|---|---|---|
| 인가 규칙 | `authorizeHttpRequests(a -> …)` | (끄지 않음) | [[13-06_인가_아키텍처\|13-06]] |
| 폼 로그인 | `formLogin(f -> f.loginPage("/login"))` | 안 부르면 없음 | [[13-03_폼_로그인과_로그아웃\|13-03]] |
| HTTP Basic | `httpBasic(withDefaults())` | 안 부르면 없음 | |
| JWT 리소스 서버 | `oauth2ResourceServer(o -> o.jwt(withDefaults()))` | 안 부르면 없음 | [[14-08_OAuth2_Resource_Server\|14-08]] |
| 소셜 로그인 | `oauth2Login(withDefaults())` | 안 부르면 없음 | [[14-06_OAuth2_Login_소셜_로그인\|14-06]] |
| 로그아웃 | `logout(l -> l.logoutSuccessUrl("/"))` | `logout(l -> l.disable())` | [[13-03_폼_로그인과_로그아웃\|13-03]] |
| CSRF | `csrf(c -> c.spa())` | `csrf(c -> c.disable())` | [[13-09_CSRF_CORS_보안헤더\|13-09]] |
| CORS | `cors(withDefaults())` | `cors(c -> c.disable())` | [[13-09_CSRF_CORS_보안헤더\|13-09]] |
| 보안 헤더 | `headers(h -> h.contentSecurityPolicy(…))` | `headers(h -> h.disable())` (권장 안 함) | [[12-02_웹_공격의_이해\|12-02]] |
| 세션 | `sessionManagement(s -> s.sessionCreationPolicy(STATELESS))` | | [[13-04_세션_관리와_RememberMe\|13-04]] |
| 예외 처리 | `exceptionHandling(e -> e.authenticationEntryPoint(…))` | | [[12-07_보안_예외_처리\|12-07]] |
| HTTPS 강제 | `redirectToHttps(withDefaults())` (6.5+) | | |
| 커스텀 필터 | `addFilterBefore(…)` 등 | | [[12-04_보안_필터_체인_해부\|12-04]] |

규칙이 하나 보여요. **켜야 생기는 것**(로그인 방식들)과 **이미 켜져 있어 꺼야 없어지는 것**(CSRF, 헤더, 로그아웃, 세션, 익명)이 나뉘어 있어요. 후자가 `HttpSecurity` 빈의 기본 설정자예요.

### 4.3 `authorizeHttpRequests` — 규칙은 위에서 아래로

```java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/admin/**").hasRole("ADMIN")                          // ① 좁은 것 먼저
    .requestMatchers(HttpMethod.GET, "/menus/**").permitAll()               // ② 메서드까지
    .requestMatchers("/orders/**").hasAnyRole("MEMBER", "ADMIN")
    .anyRequest().authenticated())                                          // ③ 나머지 전부 (맨 끝)
```

- **처음 맞는 규칙 하나**로 판정해요. `anyRequest()`를 맨 위에 두면 아래 규칙은 영원히 안 쓰여요. 그래서 `anyRequest()`는 **마지막에만** 쓸 수 있게 막혀 있어요(뒤에 규칙을 더 쓰면 시작 시 예외).
- **`anyRequest()`로 끝내세요.** 빠뜨리면 규칙에 없는 경로는 **인가 검사 없이** 통과… 하지 않고, 7.x는 매칭 규칙이 없으면 기본 **거부**해요. 그래도 의도를 분명히 하려면 마지막 줄을 꼭 써요.
- `requestMatchers("/menus/**")`의 문자열은 7.0부터 **`PathPatternRequestMatcher`**(스프링 MVC와 같은 `PathPattern` 문법)로 해석돼요. `**`(여러 경로 조각)는 패턴 **가운데**에 쓸 수 없어요(`/a/**/b`는 시작 시 파싱 오류). 예전 Ant 패턴을 옮길 때 자주 걸려요.

권한 표현(`hasRole`, `hasAuthority`, `access(...)`)의 전체 목록과 원리는 [[13-06_인가_아키텍처|13-06]]에서 다뤄요.

### 4.4 여러 체인 나누기

```mermaid
flowchart TD
    R["요청"] --> O1{"@Order(1)<br>securityMatcher('/api/**')?"}
    O1 -->|예| A["API 체인<br>JWT · STATELESS · CSRF 끔"]
    O1 -->|아니오| O2{"@Order(2)<br>securityMatcher('/admin/**')?"}
    O2 -->|예| B["관리자 체인<br>폼 로그인 · ADMIN만"]
    O2 -->|아니오| C["@Order(3) 웹 체인<br>(모든 요청)<br>폼 로그인 · 세션 · CSRF"]
```

[[12-03_Spring_Security_전체_구조|12-03]]에서 본 규칙을 설정 관점에서 다시 정리하면 이래요.

| 규칙 | 이유 |
|---|---|
| 체인마다 `@Order`를 **반드시** 명시 | 정렬 기준이 `@Order`라서 |
| `securityMatcher`가 **있는** 체인을 앞에, **없는**(모든 요청) 체인을 맨 뒤에 | 앞의 "모든 요청" 체인이 뒤를 가리면 시작 시 `UnreachableFilterChainException` |
| `securityMatcher`는 체인 선택, `requestMatchers`는 체인 안 규칙 | API 체인 안에서 `requestMatchers("/menus")`는 쓸모없어요 |
| 체인은 "**인증 방식**"이 다를 때 나누기 | 권한만 다르면 한 체인 안의 규칙으로 충분 |

`securityMatcher`는 여러 개나 `RequestMatcher` 객체도 받아요: `securityMatcher("/api/**", "/oauth2/**")`, `securityMatcher(PathPatternRequestMatcher.pathPattern(HttpMethod.POST, "/webhooks/**"))`.

### 4.5 `ignoring()`의 위험 — 보안 체인을 "아예" 건너뛴다

`WebSecurityCustomizer`의 `web.ignoring().requestMatchers("/css/**")`는 그 경로에 **필터가 0개인 체인**을 맨 앞에 넣어요. 그 요청은 스프링 시큐리티를 **통째로** 건너뛰어요.

| | `ignoring()` | `permitAll()` |
|---|---|---|
| 보안 필터 | **하나도 안 거침** | 모두 거침 (인가만 "누구나 허용") |
| 보안 헤더 (`X-Frame-Options` 등) | ❌ 없음 | ✅ 있음 |
| `SecurityContext` | 없음 (로그인했어도 컨트롤러에서 못 봄) | 있음 (로그인했으면 보임) |
| CSRF·방화벽 외 보호 | 없음 | 있음 |
| 시작 로그 | `WARN … This is not recommended -- please use permitAll via HttpSecurity#authorizeHttpRequests instead.` | 없음 |

예전엔 "정적 리소스는 `ignoring()`으로 빼서 성능을 아낀다"가 관례였어요. 6.0부터 `SecurityContext`를 **지연 로딩**해서 세션을 읽지 않으니, `permitAll()`의 비용이 거의 없어졌어요. 그래서 레퍼런스는 `ignoring()` 대신 `permitAll()`을 권하고, 시작할 때 경고까지 찍어요. 5.3에서 두 방식의 응답 헤더 차이를 직접 확인해 봐요.

### 4.6 7.0 모듈형 설정 — 공통 설정을 빈으로

체인이 셋인데 모두에 "CSP 헤더 + HTTPS 리다이렉트"를 넣고 싶다면? 체인 메서드마다 복사하면 하나를 빠뜨리기 쉬워요. 7.0은 **`Customizer` 빈을 자동으로 적용**하는 길을 열었어요.

| 빈 타입 | 적용 대상 | 예 |
|---|---|---|
| `Customizer<HttpSecurity>` | **모든** `HttpSecurity`(=모든 체인) | 공통 헤더, HTTPS 리다이렉트 |
| `Customizer<T>` — `T`가 `HttpSecurity`의 공개 메서드 `xxx(Customizer<T>)`의 인자 타입 | 그 기능에만 (**최상위 Customizer**) | `Customizer<HeadersConfigurer<HttpSecurity>>` → 모든 체인의 `headers(...)` |

적용 순서는 ① 모든 `Customizer<HttpSecurity>` 빈(`@Order`로 순서 조절) → ② 최상위 `Customizer` 빈들(같은 타입끼리만 `@Order`, 타입 간 순서는 미정) → ③ 그 **다음에** 내 체인 메서드가 `HttpSecurity`를 받아요. 그래서 체인 메서드에서 **덮어쓸 수 있어요**.

단, `Customizer<ContentTypeOptionsConfig>`처럼 `HttpSecurity`의 메서드 인자가 **아닌** 타입(헤더 설정자 안쪽 타입)은 자동 적용되지 않아요. 기준은 "`public HttpSecurity xxx(Customizer<T>)`가 있느냐"예요.

> [!info]- 💡 잠깐, `Customizer.withDefaults()`는 정체가 뭐예요?
> `Customizer`는 `void customize(T t)` 하나뿐인 함수형 인터페이스예요. `withDefaults()`는 **아무것도 안 하는** 람다(`t -> {}`)를 돌려줘요. `formLogin(Customizer.withDefaults())`는 "폼 로그인 설정자를 켜되, 옵션은 하나도 바꾸지 않는다"는 뜻이에요. 그래서 `formLogin(f -> {})`와 똑같아요. 자세히: [[01-06_제네릭_람다_모던_자바|01-06]]

---

## 5. 🟡 코드로 보기

> 아래 코드는 Boot 4.1 프로젝트를 가정하고 `import`는 생략했어요.

### 5.1 최소 예제 — 옛 코드를 7.x로 옮기기

2장의 코드를 7.x 문법으로 옮기면 이래요.

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {                                                // ① 상속 없음
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth                              // ② authorizeRequests → authorizeHttpRequests
                .requestMatchers("/menus/**").permitAll()                    // ③ antMatchers → requestMatchers
                .anyRequest().authenticated())
            .formLogin(form -> form.loginPage("/login").permitAll())         // ④ and() 없이 람다로
            .csrf(csrf -> csrf.disable());                                   // ⑤ csrf().disable() → csrf(c -> c.disable())
        return http.build();
    }
}
```

| 옛 코드 | 7.x | 비고 |
|---|---|---|
| `extends WebSecurityConfigurerAdapter` | `@Bean SecurityFilterChain` | 6.0에서 어댑터 제거 |
| `authorizeRequests()` | `authorizeHttpRequests(…)` | 7.0에서 옛 API 제거 |
| `antMatchers`, `mvcMatchers`, `regexMatchers` | `requestMatchers` | 6.0에서 통합 |
| `.and()` | 람다 범위 | 7.0에서 제거 |
| `csrf().disable()` | `csrf(c -> c.disable())` | 7.0에서 인자 없는 메서드 제거 |
| `configure(AuthenticationManagerBuilder)` | `UserDetailsService`·`PasswordEncoder` **빈** | [[13-02_UserDetailsService와_PasswordEncoder\|13-02]] |
| `configure(WebSecurity)` | `WebSecurityCustomizer` 빈 | 가능하면 쓰지 않기(4.5) |

(⑤의 CSRF 끄기는 옮기기 예시일 뿐이에요. 폼 로그인 웹 앱이라면 켜 둬야 해요. [[12-02_웹_공격의_이해|12-02]])

### 5.2 ☕ Spring Café 실전 템플릿 — API 체인과 웹 체인

```java
@Configuration
@EnableWebSecurity
public class CafeSecurityConfig {

    // ── ① API 서버용: 모바일 앱·파트너사 ─────────────────────────────
    @Bean
    @Order(1)
    SecurityFilterChain apiChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/**")
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.GET, "/api/menus/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))     // JWT 검증 (14-08)
            .csrf(csrf -> csrf.disable())                                    // 쿠키를 안 쓰니 CSRF 대상 아님
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new BearerTokenAuthenticationEntryPoint())     // 401 + WWW-Authenticate
                .accessDeniedHandler(new BearerTokenAccessDeniedHandler()));             // 403
        return http.build();
    }

    // ── ② 웹 앱용: 손님 화면 (모든 나머지 요청) ───────────────────────
    @Bean
    @Order(2)
    SecurityFilterChain webChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/menus/**", "/login", "/signup").permitAll()
                .requestMatchers("/css/**", "/js/**", "/images/**").permitAll()          // ignoring() 대신
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", false))
            .logout(logout -> logout.logoutSuccessUrl("/"))
            .rememberMe(Customizer.withDefaults())
            .sessionManagement(s -> s.maximumSessions(3));                   // 한 계정 동시 3세션 (13-04)
        // CSRF·보안 헤더·세션 고정 방어는 기본으로 켜져 있음
        return http.build();
    }
}
```

① API 체인은 **무상태**예요. JWT로 매 요청 인증하고, 세션을 만들지 않고, 쿠키를 쓰지 않으니 CSRF를 꺼요. 인증 실패 응답도 리다이렉트가 아니라 **401 + `WWW-Authenticate: Bearer`로** 바꿨어요([[12-07_보안_예외_처리|12-07]]).
② 웹 체인은 `securityMatcher`가 없어 **모든 나머지** 요청을 맡아요. 그래서 `@Order`가 더 커야 해요. 정적 리소스는 `ignoring()`이 아니라 `permitAll()`로 열었어요.

여기에 Boot의 `PathRequest.toStaticResources().atCommonLocations()`를 쓰면 `/css/**`, `/js/**`, `/images/**`, `/webjars/**`, `/favicon.*` 등 **흔한 정적 경로**를 한 번에 지정할 수 있어요(Boot 4: `org.springframework.boot.security.autoconfigure.web.servlet.PathRequest`).

### 5.3 ☕ 공통 설정 분리와 `ignoring()` 효과 확인 — 실행해 보기

```java
@Configuration
class CommonSecurityCustomizers {
    @Bean
    Customizer<HttpSecurity> commonHeaders() {                                   // ① 모든 체인에
        return http -> http.headers(h -> h.contentSecurityPolicy(csp -> csp.policyDirectives("object-src 'none'")));
    }

    @Bean
    Customizer<HeadersConfigurer<HttpSecurity>> referrer() {                     // ② 최상위 Customizer
        return headers -> headers.referrerPolicy(r -> r.policy(ReferrerPolicy.SAME_ORIGIN));
    }

    @Bean
    WebSecurityCustomizer ignoreCss() {                                          // ③ 비교용 (권장 안 함)
        return web -> web.ignoring().requestMatchers("/css/**");
    }
}
// + 5.2와 같은 API(@Order 1)·웹(@Order 2) 두 체인
// 각 경로를 로그인 사용자로 호출한 결과 (Boot 4.1.1 · Security 7.1.1, MockMvc):
// WARN WebSecurity : You are asking Spring Security to ignore PathPattern [/css/**]. This is not recommended -- please use permitAll via HttpSecurity#authorizeHttpRequests instead.
// /api/menus   → 200 CSP=object-src 'none' Referrer=same-origin X-Frame=DENY
// /menus       → 200 CSP=object-src 'none' Referrer=same-origin X-Frame=DENY
// /css/app.css → 200 CSP=null Referrer=null X-Frame=null
```

① `Customizer<HttpSecurity>` 빈 하나로 **두 체인 모두**에 CSP가 붙었어요. 체인 메서드는 손대지 않았어요.
② `Customizer<HeadersConfigurer<HttpSecurity>>`는 `HttpSecurity#headers(Customizer<HeadersConfigurer<HttpSecurity>>)`의 인자 타입이라 **자동 적용**됐어요(4.6).
③ `ignoring()`된 `/css/app.css`는 **보안 헤더가 하나도 없어요**. 공통 CSP는커녕 기본 `X-Frame-Options`조차요. 그리고 시작할 때 경고가 찍혔어요. 정적 파일이라도 클릭재킹·MIME 스니핑 방어 헤더는 있는 편이 좋아요.

> [!example] 🧪 직접 해보기
> 1. 5.2의 웹 체인에서 `.anyRequest().authenticated()`를 **맨 위**로 옮겨 보세요. 시작 시 `Can't configure requestMatchers after anyRequest` 같은 예외가 나요. 규칙 순서 실수를 시작 단계에서 막아 주는 거예요.
> 2. `/api/menus/1`과 `/menus/1`을 각각 호출하고 `TRACE` 로그로 어느 체인이 맡았는지 확인해 보세요([[12-03_Spring_Security_전체_구조|12-03]] 4.5).
> 3. 5.3의 `ignoreCss()`를 지우고 `permitAll()`만 남긴 뒤 `/css/app.css` 응답 헤더를 다시 보세요. 공통 CSP와 `X-Frame-Options`가 붙어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`requestMatchers("/api/**")`를 쓰면 API용 체인이 된다"
> **왜 그렇게 생각하기 쉬울까?** `securityMatcher`와 `requestMatchers` 모두 경로를 받으니 같은 역할처럼 보여요.
> ✅ **사실**: `authorizeHttpRequests` 안의 `requestMatchers`는 **이 체인 안에서** 경로별 권한을 정할 뿐, 체인이 맡는 범위는 바꾸지 않아요. 체인 범위는 `http.securityMatcher(...)`로 정해요. `securityMatcher` 없이 API 설정을 쓰면 그 체인이 **모든 요청**을 맡아, 웹 화면까지 JWT를 요구하게 돼요.

> [!failure] ❌ 오해 2: "정적 리소스는 성능을 위해 `ignoring()`으로 빼야 한다"
> **왜 그렇게 생각하기 쉬울까?** 5.x 시절 가이드와 블로그의 관례였어요. 그때는 모든 요청에서 세션을 읽어 `SecurityContext`를 만들었으니 근거가 있었어요.
> ✅ **사실**: 6.0부터 컨텍스트가 **지연 로딩**이라 `permitAll()` 경로는 세션을 건드리지 않아요. 남는 차이는 **보안 헤더가 빠진다**는 단점뿐이에요(5.3). 레퍼런스도 `permitAll()`을 권하고, `ignoring()`에는 시작 경고를 찍어요.

> [!failure] ❌ 오해 3: "`@EnableWebSecurity`를 붙이면 Boot의 기본 보안 설정이 꺼진다"
> **왜 그렇게 생각하기 쉬울까?** 예전 Boot 1.x에선 그런 동작이 있었고, "직접 설정 = 자동 설정 끄기"처럼 느껴져요.
> ✅ **사실**: Boot의 기본 `SecurityFilterChain`이 물러나는 조건은 **내가 `SecurityFilterChain` 빈을 등록했느냐**예요(`@ConditionalOnDefaultWebSecurity`). `@EnableWebSecurity` 유무와 상관없어요. 사용자 계정 자동 구성(`UserDetailsService`)도 별도 조건으로 물러나요. 자세히: [[12-08_부트의_보안_자동_구성|12-08]]

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 규칙 순서 — 넓은 규칙이 좁은 규칙을 가린다
> **증상**: `/admin/**`을 `hasRole("ADMIN")`으로 막았는데 일반 회원도 들어가요.
> **원인**: `.requestMatchers("/**").authenticated()`(또는 `/admin/**`보다 넓은 패턴)를 **위에** 썼어요. 처음 맞는 규칙이 적용되니 `/admin/users`는 "인증만 되면 OK" 규칙에 걸렸어요.
> **해결**: **좁은 패턴 → 넓은 패턴 → `anyRequest()`** 순서로 써요. 리뷰할 때 "이 경로는 몇 번째 규칙에 걸리나"를 직접 따라가 봐요.

> [!warning] ⚠️ 함정 2: 경로 문자열의 미묘한 차이 — `/admin`과 `/admin/`
> **증상**: `requestMatchers("/admin/**")`로 막았는데, 다른 매처나 오래된 설정에서 `/admin`(슬래시 없음)이나 `/admin.json` 같은 변형 경로가 열려 있었어요.
> **원인**: 경로 매칭 규칙은 매처 종류와 MVC 설정에 따라 달라요. 6.x 이전에는 Ant 매처와 MVC 매처의 해석 차이로 우회 경로가 생기기도 했어요.
> **해결**: 7.0의 기본 `PathPatternRequestMatcher`는 스프링 MVC와 **같은 파서**를 써서 차이를 줄였어요. 그래도 중요한 경로는 **테스트로 고정**해요: `/admin`, `/admin/`, `/ADMIN/x`, `/admin/x;jsessionid=1`에 대해 401·403이 나는지([[13-12_시큐리티_테스트|13-12]]). 그리고 `anyRequest().authenticated()`로 끝내 **기본 거부**를 유지해요.

> [!warning] ⚠️ 함정 3: `Customizer<HttpSecurity>` 빈이 의도치 않은 체인까지 바꾼다
> **증상**: 웹 체인에 쓰려고 만든 `Customizer<HttpSecurity>` 빈(폼 로그인 설정)이 API 체인에도 적용돼, API 요청이 로그인 페이지로 리다이렉트됐어요.
> **원인**: `Customizer<HttpSecurity>` 빈은 **모든** `HttpSecurity`에 적용돼요. 라이브러리(사내 공통 모듈)가 이런 빈을 제공하면 내가 모르는 사이에 적용될 수도 있어요.
> **해결**: 공통 빈에는 **정말 모든 체인에 맞는 것**(헤더, HTTPS)만 넣어요. 특정 체인 전용 설정은 체인 메서드 안에 써요. 체인 메서드는 Customizer 빈 **이후**에 적용되니 덮어쓸 수도 있어요.

**베스트 프랙티스**

- **체인 메서드 하나 = 읽히는 보안 정책 하나.** 위에서 아래로 "누가 이 체인을 타고 → 어떤 규칙 → 어떤 인증 방식 → 무엇을 끄는가" 순서로 써요.
- **끄는 설정에는 주석으로 이유를** — `csrf(c -> c.disable()) // 쿠키 인증 없음: JWT 헤더만 사용`.
- **보안 설정도 테스트한다** — 경로별 기대 상태 코드(200·302·401·403) 표를 테스트로 만들어 두면, 설정 변경이 구멍을 내는 걸 바로 잡아요([[13-12_시큐리티_테스트|13-12]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Security 7.1.1 소스**로 DSL 한 줄이 필터가 되는 과정을 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 람다 DSL 메서드의 정체 (펼치기)
> ```java
> // HttpSecurity
> public HttpSecurity csrf(Customizer<CsrfConfigurer<HttpSecurity>> csrfCustomizer) throws Exception {
>     ApplicationContext context = getContext();
>     csrfCustomizer.customize(getOrApply(new CsrfConfigurer<>(context)));   // 설정자를 찾거나 새로 붙이고, 람다 실행
>     return HttpSecurity.this;                                              // 다시 HttpSecurity → 체이닝
> }
> ```
> - 모든 기능 메서드가 같은 모양이에요: **설정자(`XxxConfigurer`)를 `getOrApply()`로 확보 → 사용자 람다로 설정 → `HttpSecurity` 반환**. 같은 기능을 두 번 불러도 설정자는 하나라 설정이 **누적**돼요(Customizer 빈 + 체인 메서드가 합쳐지는 원리).
> - 7.0에서는 인자 없는 `csrf()`(설정자를 돌려주던 메서드)가 사라져 `csrf(Customizer)`만 남았어요. 그래서 `.and()`로 돌아올 필요가 없어졌고, `SecurityConfigurerAdapter#and()`도 함께 정리됐어요(일부 중첩 설정자에만 남아 있어요).
> - `xxx.disable()`은 설정자를 `HttpSecurity`에서 **제거**(`removeConfigurer`)해서 필터 자체가 안 생기게 해요.
>
> 📁 `spring-security-config/.../annotation/web/builders/HttpSecurity.java`, `.../configurers/AbstractHttpConfigurer.java`

> [!info]- 🔬 소스 코드로 확인 2 — `build()`의 단계: init → configure → performBuild (펼치기)
> `HttpSecurity`는 `AbstractConfiguredSecurityBuilder`를 상속하고, `build()` → `doBuild()`는 상태 기계처럼 진행돼요.
> 1. `beforeInit()` → **`init()`**: 모든 설정자의 `init(http)`. 설정자끼리 공유 객체(`AuthenticationManager`, `SecurityContextRepository`, `RequestCache` …)를 `http.setSharedObject()`로 주고받는 단계예요.
> 2. `beforeConfigure()` → **`configure()`**: 모든 설정자의 `configure(http)`. 여기서 필터를 만들어 `http.addFilter(...)`해요.
> 3. **`performBuild()`**: 필터를 순번표대로 정렬해 `DefaultSecurityFilterChain` 생성([[12-04_보안_필터_체인_해부|12-04]] 🔬 2).
> - `authorizeHttpRequests`의 규칙 순서 검증: `AbstractRequestMatcherRegistry`가 `anyRequest()`가 설정된 뒤 다시 `requestMatchers`를 부르면 `IllegalStateException("Can't configure requestMatchers after anyRequest")`를 던져요.
>
> 📁 `spring-security-config/.../annotation/AbstractConfiguredSecurityBuilder.java`, `.../web/AbstractRequestMatcherRegistry.java`

> [!info]- 🔬 소스 코드로 확인 3 — 모듈형 Customizer 빈과 `ignoring()` (펼치기)
> - `HttpSecurityConfiguration#httpSecurity()`(프로토타입)는 기본 설정자를 적용한 뒤 `applyHttpSecurityCustomizers(context, http)`(모든 `Customizer<HttpSecurity>` 빈을 `ObjectProvider#orderedStream()` 순서로)와 `applyTopLevelCustomizers(context, http)`(`HttpSecurity`의 공개 메서드 중 `Customizer<T>` 하나를 받는 메서드마다 `Customizer<T>` 빈을 찾아 호출)를 실행하고 나서 `http`를 돌려줘요. 그다음에야 내 체인 메서드가 받아요 — 레퍼런스의 "Customizer 빈이 먼저, `HttpSecurity` 빈 주입이 마지막"이에요.
> - `WebSecurity#performBuild()`: `ignoredRequests`마다 `logger.warn("You are asking Spring Security to ignore … This is not recommended -- please use permitAll via HttpSecurity#authorizeHttpRequests instead.")`을 찍고 **필터 없는** `new DefaultSecurityFilterChain(ignoredRequest)`를 체인 목록 **맨 앞**에 넣어요. 그래서 `ignoring()` 경로는 다른 체인보다 먼저 매칭되고, 필터가 0개라 `FilterChainProxy`는 "No security for …"로 바로 통과시켜요.
>
> 📁 `spring-security-config/.../configuration/HttpSecurityConfiguration.java`, `.../builders/WebSecurity.java`

> [!info]- 🔬 설계 의도 — 왜 Lambda DSL만 남겼을까 (펼치기)
> - **들여쓰기가 곧 구조**: 람다 범위가 설정자 범위와 1:1이라, `and()`를 잘못 놓아 엉뚱한 설정자에 옵션이 붙는 실수가 구조적으로 불가능해요.
> - **Kotlin DSL과의 일관성**: Kotlin DSL(`http { formLogin { loginPage = "/login" } }`)과 같은 모양이 돼요.
> - **빈 조합**: 체인이 빈이니 체인 여러 개, 공통 `Customizer` 빈, 테스트용 체인 교체가 모두 스프링의 일반 규칙(조건부 빈, 프로필, `@Order`)으로 돼요. 상속 기반 어댑터는 이 조합을 막고 있었어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 3.2 (2013) | Java 설정, `WebSecurityConfigurerAdapter` | XML → 자바 |
> | 5.2 (2019) | **Lambda DSL** 도입 (`and()` 방식과 공존) | 범위가 보이는 설정 |
> | 5.4 (2020) | `SecurityFilterChain` **빈** 방식, `WebSecurityCustomizer` | 상속 없이 |
> | 5.5 | `authorizeHttpRequests` (`AuthorizationManager` 기반) | 새 인가 모델 |
> | 5.7 (2022) | `WebSecurityConfigurerAdapter` **deprecated** | |
> | **6.0 (2022)** | 어댑터 **제거**, `antMatchers`·`mvcMatchers` → `requestMatchers`, `authorizeRequests` deprecated | 빈 방식만 |
> | 6.1 | `and()`·인자 없는 설정 메서드 **deprecated** | 7.0 예고 |
> | 6.5 | `redirectToHttps()`, `PathPatternRequestMatcher` 도입 | |
> | **7.0 (2025-11)** | `and()`·인자 없는 메서드 **제거**(Lambda DSL만), `authorizeRequests` 제거, `PathPatternRequestMatcher` 기본, **모듈형 `Customizer` 빈** | 하나의 문법 |
>
> 레거시 코드 읽기 팁: `.and()`가 보이면 **6.x 이하**, `extends WebSecurityConfigurerAdapter`가 보이면 **5.x 이하**, `antMatchers`가 보이면 **5.x 이하**예요. 7로 옮기는 전체 절차는 [[13-13_시큐리티_6에서_7_마이그레이션|13-13]]에서 다뤄요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **`@Bean SecurityFilterChain` + `HttpSecurity` 람다 + `build()`** — 상속(어댑터)은 6.0에서, `and()`는 7.0에서 사라졌어요.
> - 인가 규칙은 **좁은 것 → 넓은 것 → `anyRequest()`**, 처음 맞는 규칙 하나.
> - 체인 분리는 **`securityMatcher` + `@Order`**, "모든 요청" 체인은 맨 뒤. 인증 방식이 다를 때만 나누기.
> - **`ignoring()` 대신 `permitAll()`** — 보안 헤더까지 사라지니까.
> - 공통 설정은 **`Customizer<HttpSecurity>` 빈**(7.0) — 모든 체인에 먼저 적용, 체인 메서드가 덮어씀.
> - 🔑 **한 문장 암기**: "**체인은 빈으로, 설정은 람다로, 규칙은 좁은 것부터, 공통은 Customizer로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[12-03_Spring_Security_전체_구조|12-03 다중 체인]], [[12-04_보안_필터_체인_해부|12-04 기본 설정자와 필터]], [[02-04_빈_등록_방법_총정리|02-04 빈 등록]]
- 이 장을 기반으로 하는 개념: [[12-07_보안_예외_처리|12-07 exceptionHandling]] → [[12-08_부트의_보안_자동_구성|12-08 기본 체인이 물러나는 조건]] → [[13-06_인가_아키텍처|13-06 authorizeHttpRequests 내부]] → [[13-13_시큐리티_6에서_7_마이그레이션|13-13 마이그레이션]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 규칙에서 **로그인한 일반 회원**(`ROLE_MEMBER`)의 각 요청 결과는? (컨트롤러는 모두 200)

```java
.authorizeHttpRequests(auth -> auth
    .requestMatchers("/orders/**").authenticated()
    .requestMatchers("/orders/admin/**").hasRole("ADMIN")
    .requestMatchers(HttpMethod.DELETE, "/menus/**").hasRole("ADMIN")
    .requestMatchers("/menus/**").permitAll()
    .anyRequest().denyAll())
```
- (A) `GET /orders/admin/report`  (B) `DELETE /menus/3`  (C) `GET /coupons`

> [!success]- 정답과 해설
> (A) **200** — `/orders/**`가 먼저 맞아요. 아래의 ADMIN 규칙은 가려져 **영원히 안 쓰여요**(함정 1). 두 줄의 순서를 바꿔야 해요.
> (B) **403** — `DELETE /menus/**` 규칙이 `/menus/**` permitAll보다 먼저라 ADMIN이 필요해요.
> (C) **403** — 위 규칙에 다 안 맞아 `anyRequest().denyAll()`이에요.

**문제 2. (버그 찾기)** API 체인과 웹 체인을 나눴는데 앱이 시작되지 않고 `UnreachableFilterChainException`이 나요. 무엇이 문제일까요?

```java
@Bean @Order(1)
SecurityFilterChain api(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a.requestMatchers("/api/**").authenticated().anyRequest().permitAll())
        .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    return http.build();
}

@Bean @Order(2)
SecurityFilterChain web(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).formLogin(Customizer.withDefaults());
    return http.build();
}
```

> [!success]- 정답과 해설
> API 체인에 **`securityMatcher("/api/**")`가 없어요**. `requestMatchers`는 체인 안 규칙일 뿐이라 API 체인이 **모든 요청**을 맡는 체인이 됐어요(오해 1). 모든 요청 체인(`@Order(1)`) 뒤에 웹 체인이 있으니 웹 체인은 절대 선택될 수 없고, 스프링 시큐리티가 시작 단계에서 막은 거예요. 검사가 없었다면 `/mypage`가 API 체인의 `anyRequest().permitAll()`에 걸려 **로그인 없이 열리는** 구멍이 됐을 거예요. `http.securityMatcher("/api/**")`를 추가하고, API 체인의 규칙은 `anyRequest().authenticated()`처럼 체인 범위 안에서 다시 써요.

**문제 3. (설계 선택)** 사내 공통 보안 라이브러리를 만들어 모든 서비스에 배포하려 해요. 다음 중 `Customizer<HttpSecurity>` 빈으로 넣기 **적절한 것**은?
- (A) `Content-Security-Policy: object-src 'none'` 헤더
- (B) `formLogin().loginPage("/sso/login")`
- (C) HTTP → HTTPS 리다이렉트
- (D) `csrf(c -> c.disable())`

> [!success]- 정답과 해설
> **(A)와 (C)예요**. 어떤 체인(API든 웹이든)에도 맞는 **보편적 보호**예요.
> (B)는 웹 체인 전용이라 API 체인까지 로그인 리다이렉트를 하게 돼요(함정 3). (D)는 쿠키 인증 웹 체인의 CSRF 방어까지 꺼 버려요. 체인마다 다른 결정은 각 서비스의 체인 메서드에 둬요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `WebSecurityConfigurerAdapter`는 왜 사라졌고, 지금은 어떻게 설정하나요?
> 상속 기반이라 여러 체인 구성·공통 설정 공유·다른 빈 조합이 어려웠고, 스프링의 "컴포넌트 조합" 방식과 맞지 않았습니다. 5.4에 `SecurityFilterChain` 빈 방식이 도입되고 5.7에 deprecated, 6.0에서 제거됐습니다. 지금은 `HttpSecurity`를 주입받아 Lambda DSL로 설정하고 `http.build()`를 `@Bean SecurityFilterChain`으로 등록합니다. `AuthenticationManagerBuilder` 설정은 `UserDetailsService`·`PasswordEncoder` 빈으로, `configure(WebSecurity)`는 `WebSecurityCustomizer` 빈으로 대체됩니다.
>
> ↳ **꼬리 질문**: 7.0에서 DSL은 무엇이 바뀌었나요? → `and()`와 인자 없는 설정 메서드가 제거되어 Lambda DSL만 남았고, `authorizeRequests`가 제거됐으며, 경로 매칭 기본이 `PathPatternRequestMatcher`가 됐습니다. 또 `Customizer<HttpSecurity>` 빈으로 공통 설정을 모듈화할 수 있습니다.

> [!question]- Q. `ignoring()`과 `permitAll()`의 차이는?
> `ignoring()`은 해당 경로에 필터가 없는 체인을 맨 앞에 넣어 스프링 시큐리티를 완전히 건너뜁니다. 보안 헤더도, `SecurityContext`도 없습니다. `permitAll()`은 보안 필터를 모두 거치되 인가 단계에서 누구나 허용합니다. 6.0부터 `SecurityContext`가 지연 로딩되어 `permitAll()`의 비용이 거의 없으므로 레퍼런스는 `permitAll()`을 권장하고 `ignoring()` 사용 시 경고를 남깁니다.

> [!question]- Q. 하나의 애플리케이션에서 API와 웹 화면의 보안을 다르게 하려면?
> `SecurityFilterChain` 빈을 두 개 만들고, API 체인에 `securityMatcher("/api/**")`와 작은 `@Order`를, 웹 체인에는 `securityMatcher` 없이 큰 `@Order`를 줍니다. API 체인은 JWT 리소스 서버·`STATELESS`·CSRF 비활성·401 JSON 응답으로, 웹 체인은 폼 로그인·세션·CSRF로 구성합니다. `FilterChainProxy`가 처음 매칭되는 체인 하나만 실행하므로 두 정책은 섞이지 않습니다.
>
> ↳ **꼬리 질문**: 순서를 반대로 하면? → 모든 요청을 받는 웹 체인이 API 체인을 가려 시작 시 `UnreachableFilterChainException`이 발생합니다.

> [!question]- Q. `authorizeHttpRequests`의 규칙은 어떤 순서로 평가되나요?
> 선언한 순서대로 평가해 **처음 매칭되는 규칙 하나**로 판정합니다. 그래서 좁은 경로를 먼저, 넓은 경로를 나중에, 마지막에 `anyRequest()`를 둡니다. `anyRequest()` 뒤에 규칙을 추가하면 설정 시점에 예외가 나고, 넓은 규칙이 좁은 규칙을 가리는 실수는 테스트로 잡아야 합니다.

---

## ✅ 셀프 체크

- [ ] 어댑터 상속 방식이 빈 방식으로 바뀐 이유와 7.0의 DSL 변화를 설명할 수 있다
- [ ] Lambda DSL로 인가·폼 로그인·CSRF·세션·헤더를 설정하는 체인을 쓸 수 있다
- [ ] `securityMatcher`·`@Order`로 API·웹 체인을 나누고, 인가 규칙을 좁은 것부터 배치할 수 있다
- [ ] `ignoring()`과 `permitAll()`의 차이를 응답 헤더로 확인하고 `permitAll()`을 고를 수 있다
- [ ] `Customizer<HttpSecurity>` 빈과 최상위 Customizer 빈으로 공통 설정을 분리할 수 있다

## 📚 참고 자료

- [Spring Security Reference — Java Configuration: HttpSecurity · Multiple HttpSecurity Instances · Choosing securityMatcher or requestMatchers · Modular HttpSecurity Configuration](https://docs.spring.io/spring-security/reference/servlet/configuration/java.html) — 7.1.1 태그 문서 원문(`servlet/configuration/java.adoc`)으로 확인 2026-11-05
- [Spring Blog — Spring Security without the WebSecurityConfigurerAdapter (2022-02)](https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)
- 소스 대조: `spring-security-config` 7.1.1 — `HttpSecurity`(기능 메서드·`addFilter*`), `HttpSecurityConfiguration#httpSecurity·applyHttpSecurityCustomizers·applyTopLevelCustomizers`, `WebSecurity#performBuild`(ignoring 경고), `AbstractConfiguredSecurityBuilder`, `AbstractRequestMatcherRegistry` / `spring-boot-security` 4.1.1 — `PathRequest`
- 실행 확인: 모듈형 Customizer·`ignoring()` 헤더 비교 `Ch1206Test` (Boot 4.1.1 · Security 7.1.1, JDK 21)

---

⬅️ 이전: [[12-05_SecurityContext|12-05 SecurityContext와 SecurityContextHolder]] · 🗺 [[12-00_시큐리티_아키텍처_개요|파트 지도]] · ➡️ 다음: [[12-07_보안_예외_처리|12-07 보안 예외 처리]]
