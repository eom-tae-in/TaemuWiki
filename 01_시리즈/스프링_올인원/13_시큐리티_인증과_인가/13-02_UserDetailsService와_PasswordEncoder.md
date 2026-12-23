---
id: "13-02"
title: "UserDetailsService와 PasswordEncoder"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 완료
animation: 없음
star: true
verified: 2026-11-05
versions: "Spring Security 7.1 · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 13-02. UserDetailsService와 PasswordEncoder

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 사용자 정보는 어디서 오고, 비밀번호는 어떻게 저장해야 할까?
>
> 이 장을 마치면,
> - `UserDetails`·`UserDetailsService`·`UserDetailsManager`의 역할과 **계정 상태 네 가지**를 **설명할 수 있어요**
> - 회원 DB를 `JdbcUserDetailsManager`나 **JPA 커스텀 구현**으로 **연결할 수 있어요**
> - BCrypt·Argon2·SCrypt·PBKDF2(+ 7.0 Password4j) 중 상황에 맞는 인코더를 **고르고 작업 계수를 정할 수 있어요**
> - `UserDetailsPasswordService`로 로그인할 때 **해시를 자동 업그레이드**할 수 있어요
> - `CompromisedPasswordChecker`로 **유출된 비밀번호를 거부**할 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[12-01_보안_기초_개념|12-01 해싱·솔트·스트레칭]], [[13-01_인증_아키텍처|13-01 DaoAuthenticationProvider]] · 📌 기준 Spring Security 7.1 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `DaoAuthenticationProvider`는 **사용자 정보를 `UserDetailsService`에게 묻고**, **비밀번호 대조를 `PasswordEncoder`에게 맡겨요**. 내가 할 일은 회원 DB를 `UserDetails`로 바꿔 주는 `UserDetailsService` 빈 하나와, 위임형 `PasswordEncoder` 빈 하나를 등록하는 거예요. 여기에 해시 업그레이드와 유출 검사를 얹으면 비밀번호 저장이 시간이 지나도 안전하게 유지돼요.

🗺 **지금 어디쯤?** `시큐리티` › `13 Spring Security ② 인증과 인가` › **UserDetailsService와 PasswordEncoder** — 앞 장에서 인증 엔진(`ProviderManager` → `DaoAuthenticationProvider`)을 봤어요. 이 장에서는 그 엔진이 쓰는 두 재료를 실제 회원 DB와 연결하고, 다음 장에서는 이 엔진을 **폼 로그인 화면**에 연결해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`UserDetails`** | 스프링 시큐리티가 이해하는 **사용자 카드**: 아이디·해시된 비밀번호·권한·계정 상태 |
| **`UserDetailsService`** | 아이디를 받아 `UserDetails`를 돌려주는 **조회 창구**. 메서드는 `loadUserByUsername()` 하나 |
| **`UserDetailsManager`** | 조회에 더해 **생성·수정·삭제·비밀번호 변경**까지 하는 확장판 (`InMemory…`, `Jdbc…`) |
| **계정 상태 플래그** | 만료(expired)·잠김(locked)·자격 증명 만료(credentials expired)·활성(enabled) 네 가지 스위치 |
| **`PasswordEncoder`** | 비밀번호를 **해싱하고(`encode`) 대조하는(`matches`)** 부품 ([[12-01_보안_기초_개념\|12-01]]) |
| **작업 계수(work factor)** | 해싱을 일부러 느리게 만드는 정도. bcrypt의 strength, Argon2의 메모리·반복 횟수 |
| **해시 업그레이드** | 오래된(약한) 해시를 사용자가 **로그인하는 순간** 새 방식으로 다시 저장하는 것 |
| **유출 비밀번호** | 다른 사이트 해킹으로 **이미 공개된** 비밀번호. 해시가 아무리 강해도 맞혀지기 쉬워요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 2015년에 첫 회원 시스템을 만들었어요. 당시 비밀번호는 `SHA-256(비밀번호)`로 저장했고, 로그인 코드는 이랬어요.

```java
// ❌ 2015년 Spring Café — 사용자 조회와 비밀번호 비교를 직접
public boolean login(String email, String password) {
    MemberRow row = jdbc.queryForObject("select * from member where email = ?", rowMapper, email);
    return row.password().equals(sha256Hex(password)) && !row.locked();
}
```

10년이 지나 문제가 쌓였어요.

1. **알고리즘을 바꿀 수 없다** — SHA-256은 빠른 해시라 비밀번호용으로 약해요([[12-01_보안_기초_개념|12-01]]). bcrypt로 바꾸고 싶지만, 해시는 되돌릴 수 없어 **회원 50만 명의 비밀번호를 한 번에 변환할 방법이 없어요**.
2. **계정 상태 규칙이 흩어진다** — 잠김·휴면·탈퇴·비밀번호 만료 확인이 로그인, 비밀번호 찾기, API 인증 코드마다 조금씩 달라요.
3. **유출 비밀번호를 막지 못한다** — 회원 중 상당수가 `123456`, `password` 같은 비밀번호를 써요. 강한 해시도 **사전 첫 줄에 있는 비밀번호**는 지키지 못해요.

스프링 시큐리티의 답은 **역할 분리**예요. 사용자 정보는 **`UserDetailsService`가** 한 가지 모양(`UserDetails`)으로 가져오고, 비밀번호는 **`PasswordEncoder`가** 알고리즘 id(`{bcrypt}`, `{sha256}` …)를 보고 알맞게 대조해요. 그러면 알고리즘을 **점진적으로** 바꾸고(해시 업그레이드), 계정 상태 규칙을 **한곳**(`DaoAuthenticationProvider`)에서 검사하고, 유출 검사를 **끼워 넣을** 수 있어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 출입 사무실의 "신분증 심사관"(`DaoAuthenticationProvider`)은 두 명의 조수를 둬요.
>
> - **명부 담당**(`UserDetailsService`) — "태인 씨 카드 찾아 줘요" 하면 **직원 카드**(`UserDetails`)를 가져와요. 카드에는 이름, **지문 사진**(해시된 비밀번호), 출입 등급(권한), 그리고 **상태 스티커 네 개**(퇴사·정지·지문 갱신 필요·휴직)가 붙어 있어요. 명부가 종이 장부든(메모리), 엑셀이든(JDBC), 인사 시스템이든(JPA) 카드 모양은 같아요.
> - **지문 감식관**(`PasswordEncoder`) — 지문 사진 구석의 **도장**(`{bcrypt}`, `{argon2}`)을 보고 어떤 기계로 찍은 사진인지 알아내, 같은 기계로 손님 지문을 찍어 비교해요.
> - 감식관은 비교가 끝난 뒤 "이 사진은 **옛날 기계**로 찍었네요" 하면, 손님 손가락이 바로 앞에 있는 **지금** 새 기계로 다시 찍어 명부를 갱신해요(해시 업그레이드). 평소엔 손가락이 없으니 갱신할 수 없거든요.
> - 감식관 옆에는 **수배 지문 목록**(유출 비밀번호 목록)도 있어서, 손님 지문이 목록에 있으면 맞더라도 "지문을 새로 등록해 주세요"라고 돌려보내요.
>
> **비유와 실제가 다른 점**: 진짜 지문은 사람마다 달라 "수배 목록"이 드물지만, 비밀번호는 **수억 명이 같은 것**을 써요. 그래서 유출 목록 대조가 실제로 큰 효과가 있어요. 그리고 진짜 명부는 사진을 보여 주지만, `UserDetailsService`는 **해시만** 돌려줘요. 원래 비밀번호는 어디에도 없어요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 `UserDetails` — 사용자 카드의 일곱 칸

| 메서드 | 뜻 | 거짓(false)이면 `DaoAuthenticationProvider`가 던지는 예외 |
|---|---|---|
| `getUsername()` | 로그인 아이디 | — |
| `getPassword()` | **해시된** 비밀번호 (`{id}` 접두사 포함) | — |
| `getAuthorities()` | 권한 목록 (`ROLE_BARISTA`, `menu:write` …) | — |
| `isAccountNonExpired()` | 계정이 **만료되지 않았나** (예: 기간제 계정) | `AccountExpiredException` |
| `isAccountNonLocked()` | **잠기지 않았나** (예: 비밀번호 5회 실패) | `LockedException` |
| `isCredentialsNonExpired()` | 비밀번호가 **만료되지 않았나** (예: 90일 정책) | `CredentialsExpiredException` (비밀번호 검사 **후**) |
| `isEnabled()` | **활성** 상태인가 (예: 이메일 인증 전, 탈퇴) | `DisabledException` |

7.x에서 상태 메서드 네 개는 **기본값 `true`인 `default` 메서드**예요. 상태 개념이 없으면 `getUsername`·`getPassword`·`getAuthorities`만 구현해도 돼요. 대부분은 `User.withUsername(...)` 빌더로 만든 `User` 객체를 그냥 써요.

플래그는 이름이 헷갈리니 **"Non"이 붙은 쪽이 정상**이라고 기억해요. `isAccountNonLocked() == true`가 "안 잠김"이에요.

### 4.2 `UserDetailsService`와 구현체

```java
public interface UserDetailsService {
    UserDetails loadUserByUsername(String username) throws UsernameNotFoundException;
}
```

계약은 두 가지예요. **찾으면 `UserDetails`**, **못 찾으면 `UsernameNotFoundException`**(절대 `null` 금지). 나머지는 `DaoAuthenticationProvider`가 해요(존재 숨기기, 상태 검사, 비밀번호 대조 — [[13-01_인증_아키텍처|13-01]]).

| 구현 | 저장소 | 쓰는 곳 |
|---|---|---|
| `InMemoryUserDetailsManager` | 메모리 `Map` | 테스트, 데모, Boot 기본 사용자([[12-08_부트의_보안_자동_구성\|12-08]]) |
| `JdbcUserDetailsManager` | **정해진 스키마**의 `users`·`authorities` 테이블 | 스키마를 새로 만들 수 있는 작은 서비스 |
| **커스텀 구현** (JPA·JdbcClient·외부 API) | 이미 있는 **회원 테이블** | **실무 대부분** — 기존 `member` 테이블을 그대로 |
| `LdapUserDetailsManager` 등 | LDAP | 회사 계정 ([[13-11_엔터프라이즈_인증\|13-11]]) |

`JdbcUserDetailsManager`의 기본 스키마는 `spring-security-core`의 `users.ddl`에 있어요. `users(username, password, enabled)`와 `authorities(username, authority)` 두 테이블이에요. 이미 회원 테이블이 있다면 쿼리를 `setUsersByUsernameQuery(...)`로 바꿀 수도 있지만, 회원 모델이 조금만 복잡해도 **커스텀 구현**이 더 읽기 쉬워요(5.2).

### 4.3 `PasswordEncoder` 고르기

[[12-01_보안_기초_개념|12-01]]에서 "비밀번호는 적응형 해시"까지 봤어요. 실무 선택표는 이래요.

| 인코더 (id) | 비싸게 만드는 자원 | 7.1 기본 매개변수 (`…_v5_8`) | 추가 의존성 | 언제 |
|---|---|---|---|---|
| **BCrypt** (`bcrypt`, 위임형 기본) | CPU | strength 10 | 없음 | **무난한 기본값**. 오랜 검증, 어디서나 호환 |
| **Argon2** (`argon2`) | CPU + **메모리** | 메모리 16MB, 반복 2, 병렬 1 | BouncyCastle | 새 시스템, GPU·ASIC 공격 대비 (OWASP 1순위 Argon2id) |
| **SCrypt** (`scrypt`) | CPU + 메모리 | N=65536, r=8, p=1 | BouncyCastle | 메모리 비용을 원하지만 Argon2를 못 쓸 때 |
| **PBKDF2** (`pbkdf2`) | CPU (반복 HMAC) | HMAC-SHA256, 310,000회 | 없음 (JDK 내장) | **FIPS 인증**이 필요한 환경(공공·금융) |
| Password4j 계열 (7.0+) | 알고리즘별 | 라이브러리 설정 | `com.password4j:password4j` | 매개변수를 세밀하게 다루거나 Password4j를 이미 쓸 때 |

**메모리 비용**이 왜 중요할까요? 공격자의 GPU는 연산 코어가 수천 개지만 코어당 메모리는 작아요. 해시 한 번에 16MB를 요구하면 GPU가 동시에 돌릴 수 있는 시도 수가 크게 줄어요. BCrypt는 메모리를 거의 안 써서 GPU에 상대적으로 약해요.

작업 계수는 **"내 서버에서 검증 한 번이 약 1초 이하"가** 되게 재서 정해요(레퍼런스 권고는 약 1초). 로그인이 몰리는 서비스라면 0.1~0.5초 선에서 CPU 여유와 타협해요. 측정 예시는 12-01 5.2에 있어요(strength 10 ≈ 74ms, 14 ≈ 1.2초).

### 4.4 해시 업그레이드 — 로그인하는 순간에만 가능한 일

해시는 되돌릴 수 없으니, 예전 해시를 새 방식으로 바꿀 수 있는 순간은 **사용자가 원래 비밀번호를 입력한 순간**뿐이에요. `DaoAuthenticationProvider`는 로그인 성공 직후 이렇게 해요.

1. `passwordEncoder.upgradeEncoding(저장된 해시)`가 `true`인지 확인 — 위임형 인코더라면 **id가 기본 id(`bcrypt`)와 다르거나**, 같은 bcrypt라도 **strength가 현재 설정보다 낮으면** `true`예요.
2. `true`이고 **`UserDetailsPasswordService`** 빈이 있으면, 입력된 원래 비밀번호를 새로 `encode()`해서 `updatePassword(user, newHash)`로 저장소에 저장해요.

`InMemoryUserDetailsManager`와 `JdbcUserDetailsManager`는 이미 `UserDetailsPasswordService`를 구현해요. 커스텀 구현이라면 `UserDetailsPasswordService`를 함께 구현하면 돼요(5.2). 5.3에서 `$2a$04$`(strength 4) 해시가 로그인 한 번에 `$2a$10$`로 바뀌는 걸 확인해요.

**접두사 없는 레거시 해시**는 어떻게 할까요? 위임형 인코더는 `{id}`가 없으면 `IllegalArgumentException`을 던져요([[12-01_보안_기초_개념|12-01]] 함정 2). 두 가지 방법이 있어요.

- **DB에서 접두사 붙이기**: `update member set password = concat('{sha256}', password)` — 알고리즘을 정확히 안다면 가장 깔끔해요. 단, 위임형 인코더의 `sha256`은 스프링 시큐리티의 옛 `StandardPasswordEncoder` **형식**(솔트+반복)이라, 내가 쓰던 SHA-256 방식과 다를 수 있어요. 그럴 땐 내 형식을 그대로 구현한 인코더를 **커스텀 id**(`{legacy-sha256}`)로 등록해요.
- **기본 매칭 인코더 지정**: `delegating.setDefaultPasswordEncoderForMatches(legacyEncoder)` — 접두사 없는 값은 이 인코더로 검증해요. 그리고 업그레이드로 `{bcrypt}`가 붙어 가면서 자연스럽게 정리돼요.

### 4.5 유출 비밀번호 검사 — `CompromisedPasswordChecker`

6.3부터 `CompromisedPasswordChecker` 빈을 등록하면 `DaoAuthenticationProvider`가 **로그인 성공 직후** 입력 비밀번호를 검사해, 유출된 것이면 `CompromisedPasswordException`을 던져요(로그인 실패 처리). 회원 가입·비밀번호 변경 화면에서도 직접 불러 쓸 수 있어요.

기본 구현 `HaveIBeenPwnedRestApiPasswordChecker`(`spring-security-web`)는 유출 비밀번호 데이터베이스 **Have I Been Pwned**의 API를 써요. 비밀번호를 그대로 보내지 않아요. **k-익명성(k-anonymity)** 방식이에요.

1. 비밀번호를 SHA-1로 해싱해요 → `5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8`
2. **앞 5글자**(`5BAA6`)만 `https://api.pwnedpasswords.com/range/5BAA6`로 보내요.
3. API는 그 접두사로 시작하는 해시 **수백 개의 나머지 부분**을 돌려줘요.
4. 내 해시의 나머지(`1E4C9B…`)가 목록에 있는지 **내 서버에서** 확인해요.

API는 내가 어떤 비밀번호를 확인했는지 알 수 없어요. 단, **외부 네트워크 호출**이라 응답 지연·장애에 대비해야 해요(함정 3).

---

## 5. 🟡 코드로 보기

> 아래 코드는 Boot 4.1 프로젝트를 가정하고 `import`는 생략했어요.

### 5.1 최소 예제 — `JdbcUserDetailsManager`

```java
DataSource ds = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2)
        .addScript("classpath:org/springframework/security/core/userdetails/jdbc/users.ddl")   // ① 기본 스키마
        .build();
PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
JdbcUserDetailsManager manager = new JdbcUserDetailsManager(ds);

manager.createUser(User.withUsername("taein")                                          // ②
        .password(encoder.encode("coffee1234"))
        .roles("BARISTA")
        .build());

UserDetails loaded = manager.loadUserByUsername("taein");
System.out.println("JDBC load → " + loaded.getUsername() + " " + loaded.getAuthorities() + " enabled=" + loaded.isEnabled());
System.out.println("users 테이블 password 앞부분 = " + loaded.getPassword().substring(0, 15) + "…");
try { manager.loadUserByUsername("nobody"); }
catch (UsernameNotFoundException e) { System.out.println("없는 사용자 → " + e.getClass().getSimpleName()); }
// 출력 (spring-security 7.1.1 + H2 2.4, JDK 21에서 실행):
// JDBC load → taein [ROLE_BARISTA] enabled=true
// users 테이블 password 앞부분 = {bcrypt}$2a$10$…
// 없는 사용자 → UsernameNotFoundException
```

① 스프링 시큐리티 jar 안의 `users.ddl`로 `users`·`authorities` 테이블을 만들었어요. 운영에서는 Flyway 마이그레이션에 이 DDL을 옮겨 둬요([[08-14_DB_마이그레이션|08-14]]).
② `createUser()`는 `users`에 한 줄, `authorities`에 권한 수만큼 줄을 넣어요. `roles("BARISTA")`는 `ROLE_` 접두사를 붙여 `ROLE_BARISTA`로 저장해요([[13-07_권한_설계|13-07]]). **비밀번호는 반드시 인코딩해서** 넣어요. 매니저는 인코딩을 대신 해 주지 않아요.

### 5.2 ☕ Spring Café — 기존 회원 테이블을 JPA로 연결

Spring Café에는 이미 `member` 테이블과 `Member` 엔티티가 있어요. 스키마를 바꾸지 않고 연결해요.

```java
@Entity
public class Member {
    @Id @GeneratedValue Long id;
    String email;
    String passwordHash;
    @Enumerated(EnumType.STRING) MemberRole role;          // MEMBER, BARISTA, MANAGER, ADMIN
    @Enumerated(EnumType.STRING) MemberStatus status;      // ACTIVE, DORMANT, LOCKED, WITHDRAWN
    LocalDate passwordChangedAt;
    // getter 생략, 비밀번호 변경 메서드:
    public void changePasswordHash(String newHash) { this.passwordHash = newHash; this.passwordChangedAt = LocalDate.now(); }
}

public record CafeUser(Long id, String email, String passwordHash, MemberRole role,       // ① 엔티티 대신 작은 불변 객체
                       MemberStatus status, boolean passwordExpired) implements UserDetails {
    @Override public String getUsername() { return email; }
    @Override public String getPassword() { return passwordHash; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return AuthorityUtils.createAuthorityList("ROLE_" + role.name());
    }
    @Override public boolean isAccountNonLocked() { return status != MemberStatus.LOCKED; }    // ②
    @Override public boolean isEnabled() { return status == MemberStatus.ACTIVE; }
    @Override public boolean isCredentialsNonExpired() { return !passwordExpired; }
}

@Service
public class CafeUserDetailsService implements UserDetailsService, UserDetailsPasswordService {  // ③
    private final MemberRepository members;

    public CafeUserDetailsService(MemberRepository members) { this.members = members; }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        Member m = members.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("없는 회원: " + email));        // ④
        boolean expired = m.getPasswordChangedAt().isBefore(LocalDate.now().minusDays(180));
        return new CafeUser(m.getId(), m.getEmail(), m.getPasswordHash(), m.getRole(), m.getStatus(), expired);
    }

    @Override
    @Transactional
    public UserDetails updatePassword(UserDetails user, String newEncodedPassword) {          // ⑤
        Member m = members.findByEmail(user.getUsername()).orElseThrow();
        m.changePasswordHash(newEncodedPassword);
        return new CafeUser(m.getId(), m.getEmail(), newEncodedPassword, m.getRole(), m.getStatus(), false);
    }
}

@Configuration
class PasswordConfig {
    @Bean
    PasswordEncoder passwordEncoder() {                                                     // ⑥
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
```

① `UserDetails`를 엔티티에 직접 구현하지 않고 **작은 레코드**로 따로 만들었어요. 세션에 저장될 객체라 가볍고 직렬화 가능해야 하고, 엔티티를 세션에 넣으면 지연 로딩·직렬화 문제가 생겨요([[12-05_SecurityContext|12-05]] 함정 2). `id`를 담아 두면 컨트롤러에서 `@AuthenticationPrincipal CafeUser me`로 바로 회원 ID를 쓸 수 있어요.
② 회원 상태를 네 플래그로 **번역**했어요. 휴면·탈퇴는 `isEnabled() == false` → `DisabledException`, 잠김은 `LockedException`이에요. 이 검사는 `DaoAuthenticationProvider`가 해 주니 로그인 코드에 if 문이 없어요.
③ 이 클래스 하나가 `UserDetailsService`(조회)와 `UserDetailsPasswordService`(해시 업그레이드 저장)를 함께 구현해요. **빈이 하나**라 전역 `AuthenticationManager`가 자동으로 `DaoAuthenticationProvider`를 만들어 이 둘과 아래 `PasswordEncoder`를 넣어 줘요([[13-01_인증_아키텍처|13-01]] 4.5).
④ 못 찾으면 예외. 메시지에 이메일을 넣어도 사용자에게는 "Bad credentials"로 감춰져요. 로그에는 남으니 디버깅에 도움돼요.
⑤ 로그인 중 해시 업그레이드가 필요하면 `DaoAuthenticationProvider`가 이 메서드를 불러요. 새 해시를 저장하고 갱신된 `UserDetails`를 돌려줘요.
⑥ 위임형 인코더 — 새 비밀번호는 `{bcrypt}`, 예전 해시는 접두사대로 검증해요. Argon2로 바꾸고 싶다면 `new DelegatingPasswordEncoder("argon2", encoders)`처럼 기본 id만 바꿔요(5.4).

### 5.3 해시 업그레이드와 유출 검사 — 실행해 보기

```java
String legacyHash = "{bcrypt}" + new BCryptPasswordEncoder(4).encode("coffee1234");     // ① 약한 옛 해시
InMemoryUserDetailsManager users = new InMemoryUserDetailsManager(
        User.withUsername("taein").password(legacyHash).roles("BARISTA").build(),
        User.withUsername("minji").password("{noop}password").roles("MEMBER").build());

DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
provider.setPasswordEncoder(PasswordEncoderFactories.createDelegatingPasswordEncoder());
provider.setUserDetailsPasswordService(users);                                          // ② 업그레이드 저장소
Set<String> leaked = Set.of("password", "123456", "qwerty");                            // ③ HIBP 대신 가짜 목록
provider.setCompromisedPasswordChecker(pw -> new CompromisedPasswordDecision(leaked.contains(pw)));
ProviderManager manager = new ProviderManager(provider);

System.out.println("로그인 전 저장값 = " + users.loadUserByUsername("taein").getPassword().substring(0, 15) + "…");
manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("taein", "coffee1234"));
System.out.println("로그인 후 저장값 = " + users.loadUserByUsername("taein").getPassword().substring(0, 15) + "…");
try { manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated("minji", "password")); }
catch (AuthenticationException e) { System.out.println("minji → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
// 출력 (spring-security 7.1.1, JDK 21에서 실행):
// 로그인 전 저장값 = {bcrypt}$2a$04$…
// 로그인 후 저장값 = {bcrypt}$2a$10$…
// minji → CompromisedPasswordException: The provided password is compromised, please change your password
```

① strength 4로 저장된 옛 해시예요(`$2a$04$`).
② 로그인 성공 직후 `upgradeEncoding()`이 "현재 설정(10)보다 약하다"고 판단해 **새 해시로 저장**했어요(`$2a$10$`). 사용자는 아무것도 몰라요.
③ 이 실행 환경은 외부 HIBP API에 접근할 수 없어 람다로 가짜 검사기를 만들었어요. 운영에서는 `new HaveIBeenPwnedRestApiPasswordChecker()`를 빈으로 등록하면 돼요. `minji`는 비밀번호가 **맞았지만** 유출 목록에 있어 로그인이 거부됐어요. 유출 검사는 업그레이드보다 **먼저** 일어나서 `{noop}` 해시도 업그레이드되지 않았어요.

`CompromisedPasswordException`은 `AuthenticationException`이라 실패 처리기로 가요. 폼 로그인이라면 실패 처리기에서 이 예외만 골라 **비밀번호 재설정 화면**으로 보내는 게 좋아요.

```java
.formLogin(form -> form.failureHandler((req, res, ex) -> {
    if (ex instanceof CompromisedPasswordException) {
        res.sendRedirect("/password/reset?reason=compromised");
    } else {
        res.sendRedirect("/login?error");
    }
}))
```

### 5.4 기본 알고리즘을 Argon2로 바꾸기 (+ 7.0 Password4j)

```java
@Bean
PasswordEncoder passwordEncoder() {
    String idForEncode = "argon2";
    Map<String, PasswordEncoder> encoders = new HashMap<>();
    encoders.put("argon2", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());   // 새 저장 (BouncyCastle 필요)
    encoders.put("bcrypt", new BCryptPasswordEncoder());                              // 기존 회원 검증
    encoders.put("legacy-sha256", new LegacySha256PasswordEncoder());                 // 2015년 형식 (직접 구현)
    DelegatingPasswordEncoder delegating = new DelegatingPasswordEncoder(idForEncode, encoders);
    delegating.setDefaultPasswordEncoderForMatches(new LegacySha256PasswordEncoder()); // 접두사 없는 값
    return delegating;
}
```

- 새 가입자와 **로그인한 기존 회원**은 점점 `{argon2}`로 바뀌어요(id가 기본과 다르면 `upgradeEncoding()`이 `true`).
- 오랫동안 로그인하지 않은 회원은 옛 해시가 남아요. 정책상 일정 기간 뒤 **비밀번호 재설정을 강제**하는 게 일반적이에요.
- 7.0의 Password4j 인코더(`Argon2Password4jPasswordEncoder`, `BcryptPassword4jPasswordEncoder` 등)는 `com.password4j:password4j` 의존성을 추가하면 같은 자리에 넣어 쓸 수 있어요. Password4j의 `Argon2Function`처럼 매개변수를 세밀하게 설정할 때 유용해요.

> [!example] 🧪 직접 해보기
> 1. 5.3에서 `provider.setUserDetailsPasswordService(users)` 줄을 지우고 다시 실행해 보세요. 로그인은 성공하지만 저장값은 `$2a$04$` 그대로예요. 업그레이드는 **저장소가 있어야** 일어나요.
> 2. 5.2의 `CafeUser`에서 `isEnabled()`를 `false`로 만들고 로그인해 보세요. 비밀번호가 맞아도 `DisabledException`("User is disabled")이 나요. 실패 처리기에서 이 예외에 "휴면 계정 해제" 안내를 붙일 수 있어요.
> 3. `PasswordEncoderFactories.createDelegatingPasswordEncoder().encode("x")`를 여러 번 실행해 결과가 매번 다른 이유를 [[12-01_보안_기초_개념|12-01]]의 솔트와 연결해 설명해 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`UserDetailsService`가 비밀번호를 검사한다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 "사용자 상세 서비스"라 로그인 전체를 담당할 것 같고, 블로그 예제에서 `loadUserByUsername()` 안에 비밀번호 비교를 넣은 코드도 보여요.
> ✅ **사실**: `UserDetailsService`는 **아이디로 조회만** 해요. 입력 비밀번호를 받지도 않아요(파라미터가 `username` 하나). 대조는 `DaoAuthenticationProvider`가 `PasswordEncoder#matches()`로 해요. 조회 안에서 비교하면 타이밍 공격 완화·해시 업그레이드·유출 검사가 모두 빠져요.

> [!failure] ❌ 오해 2: "비밀번호 알고리즘을 바꾸려면 전체 회원 비밀번호를 재설정해야 한다"
> **왜 그렇게 생각하기 쉬울까?** 해시는 되돌릴 수 없으니 일괄 변환이 불가능하고, 그러면 모두 다시 입력받아야 할 것 같아요.
> ✅ **사실**: 위임형 인코더 + `UserDetailsPasswordService`면 **로그인할 때마다 한 명씩** 자연스럽게 바뀌어요(5.3). 새 방식이 기본 id가 되고, 옛 해시는 접두사대로 검증돼요. 재설정이 필요한 건 장기 미로그인 회원뿐이에요.

> [!failure] ❌ 오해 3: "Argon2가 최신이니 무조건 BCrypt보다 낫다"
> **왜 그렇게 생각하기 쉬울까?** 비밀번호 해싱 대회(PHC) 우승 알고리즘이고 OWASP도 1순위로 권해요.
> ✅ **사실**: Argon2는 **메모리 비용** 덕분에 GPU 공격에 더 강하지만, 메모리 설정이 너무 낮으면 장점이 사라지고, 너무 높으면 로그인 폭주 때 **서버 메모리**가 먼저 바닥나요(로그인 100건 동시 × 16MB = 1.6GB). BouncyCastle 의존성도 필요해요. BCrypt(strength 10~12)는 여전히 "안전한 선택"이고, 중요한 건 알고리즘 이름보다 **내 서버에서 측정한 작업 계수**와 **업그레이드 경로**예요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `UserDetails`로 JPA 엔티티를 그대로 쓴다
> **증상**: 로그인 후 두 번째 요청에서 `LazyInitializationException`이 나거나, Redis 세션으로 바꾸자 `SerializationException`이 나요. 세션 크기도 수백 KB예요.
> **원인**: `Member` 엔티티가 `UserDetails`를 구현해 세션(`SecurityContext`)에 통째로 들어갔어요. 연관된 주문·쿠폰 컬렉션이 지연 로딩 프록시로 딸려 갔어요.
> **해결**: 5.2의 `CafeUser`처럼 **작은 불변 객체**로 변환해요. 최신 회원 정보가 필요하면 `id`로 다시 조회해요.

> [!warning] ⚠️ 함정 2: 해시 업그레이드가 트랜잭션 밖에서 일어나 저장이 안 된다
> **증상**: 업그레이드 로그는 찍히는데 DB의 해시가 그대로예요.
> **원인**: `updatePassword()`에서 엔티티를 바꾸기만 하고, 메서드가 트랜잭션 밖이라 변경 감지(dirty checking)가 플러시되지 않았어요.
> **해결**: `updatePassword()`에 `@Transactional`을 붙이거나 명시적으로 `save()`해요(5.2 ⑤). 업그레이드 실패가 로그인 실패로 이어지지 않게 예외 처리도 신경 써요.

> [!warning] ⚠️ 함정 3: HIBP 장애가 로그인 장애가 된다
> **증상**: 외부 API가 느려지자 로그인 응답이 수 초씩 걸리고, 타임아웃이 나면 로그인 자체가 실패해요.
> **원인**: `HaveIBeenPwnedRestApiPasswordChecker`가 로그인마다 **외부 호출**을 해요. 기본 `RestClient`에는 짧은 타임아웃이 없을 수 있어요.
> **해결**: `setRestClient()`로 **짧은 타임아웃**(예: 1초)을 준 `RestClient`를 넣고, 실패 시 정책(통과 vs 차단)을 정해요. 로그인보다는 **가입·비밀번호 변경** 시점에만 검사하는 것도 방법이에요. 외부 호출 설정은 [[07-04_클라이언트_실전_설정|07-04]]를 참고해요.

**베스트 프랙티스**

- **`UserDetailsService` 빈은 하나** — 둘 이상이면 자동 구성이 꺼져요([[13-01_인증_아키텍처|13-01]] 함정 3).
- **`PasswordEncoder`는 위임형으로 시작** — 기본 id만 바꿔 알고리즘을 옮길 수 있게.
- **업그레이드 저장소(`UserDetailsPasswordService`)를 처음부터** — 나중에 알고리즘을 바꿀 때 공짜로 이전돼요.
- **비밀번호 정책은 길이 우선** — NIST SP 800-63B는 주기적 강제 변경보다 **충분한 길이(8자 이상, 64자 이상 허용)와** **유출 목록 대조**를 권해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Security 7.1.1 소스**로 확인해 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — `UserDetails`의 기본 메서드와 `User` 빌더 (펼치기)
> ```java
> public interface UserDetails extends Serializable {
>     Collection<? extends GrantedAuthority> getAuthorities();
>     @Nullable String getPassword();
>     String getUsername();
>     default boolean isAccountNonExpired() { return true; }
>     default boolean isAccountNonLocked() { return true; }
>     default boolean isCredentialsNonExpired() { return true; }
>     default boolean isEnabled() { return true; }
> }
> ```
> - `User.withUsername(..).roles("BARISTA")`는 각 역할에 `ROLE_`을 붙이고, 이미 `ROLE_`로 시작하면 예외를 던져 중복 접두사를 막아요. `authorities(...)`는 그대로 넣어요([[13-07_권한_설계|13-07]]).
> - `User`는 `CredentialsContainer`를 구현해 `eraseCredentials()`로 비밀번호를 `null`로 만들어요 — `ProviderManager`가 인증 후 부르는 그 메서드예요.
>
> 📁 `spring-security-core/.../core/userdetails/UserDetails.java`, `User.java`

> [!info]- 🔬 소스 코드로 확인 2 — 업그레이드·유출 검사 지점 (펼치기)
> ```java
> // DaoAuthenticationProvider
> protected Authentication createSuccessAuthentication(Object principal, Authentication authentication, UserDetails user) {
>     String presentedPassword = authentication.getCredentials().toString();
>     boolean isPasswordCompromised = this.compromisedPasswordChecker != null
>             && this.compromisedPasswordChecker.check(presentedPassword).isCompromised();
>     if (isPasswordCompromised) {
>         throw new CompromisedPasswordException("The provided password is compromised, please change your password");
>     }
>     boolean upgradeEncoding = existingEncodedPassword != null
>             && !Objects.equals(this.userDetailsPasswordService, UserDetailsPasswordService.NOOP)
>             && this.passwordEncoder.get().upgradeEncoding(existingEncodedPassword);
>     if (upgradeEncoding) {
>         String newPassword = this.passwordEncoder.get().encode(presentedPassword);
>         user = this.userDetailsPasswordService.updatePassword(user, newPassword);
>     }
>     return super.createSuccessAuthentication(principal, authentication, user);   // + FACTOR_PASSWORD
> }
> ```
> - 순서: **유출 검사 → 업그레이드 → 결과 생성**. 유출이면 업그레이드도 하지 않아요(5.3의 `minji`).
> - 기본 `userDetailsPasswordService`는 `NOOP`이라 저장소를 주지 않으면 업그레이드하지 않아요.
> - 전역 매니저 자동 구성(`InitializeUserDetailsBeanManagerConfigurer`)은 `PasswordEncoder`·`UserDetailsPasswordService`·`CompromisedPasswordChecker` **빈이 있으면** 자동으로 꽂아 줘요.
>
> 📁 `spring-security-core/.../authentication/dao/DaoAuthenticationProvider.java`

> [!info]- 🔬 소스 코드로 확인 3 — `JdbcUserDetailsManager`와 HIBP 검사기 (펼치기)
> - `JdbcUserDetailsManager`는 `JdbcDaoImpl`(조회 전용)을 상속하고 `UserDetailsManager`·`GroupManager`·`UserDetailsPasswordService`를 구현해요. SQL은 상수로 정의돼 있어요: `DEF_CREATE_USER_SQL = "insert into users (username, password, enabled) values (?,?,?)"`, `DEF_INSERT_AUTHORITY_SQL = "insert into authorities (username, authority) values (?,?)"`, `DEF_CHANGE_PASSWORD_SQL = "update users set password = ? where username = ?"` 등. 각 SQL은 setter로 바꿀 수 있어요.
> - 기본 DDL은 `org/springframework/security/core/userdetails/jdbc/users.ddl` — `users(username varchar_ignorecase(50) primary key, password varchar_ignorecase(500), enabled boolean)`, `authorities(username, authority)` + 유니크 인덱스. `varchar_ignorecase`는 HSQLDB·H2 문법이라 MySQL·PostgreSQL에서는 `varchar`로 바꿔야 해요.
> - `HaveIBeenPwnedRestApiPasswordChecker`(`@since 6.3`): `API_URL = "https://api.pwnedpasswords.com/range/"`, `PREFIX_LENGTH = 5`. SHA-1 16진수 해시의 앞 5자를 경로에 붙여 `RestClient`로 GET하고, 응답 줄의 접미사와 비교해요.
>
> 📁 `spring-security-core/.../provisioning/JdbcUserDetailsManager.java`, `.../core/userdetails/jdbc/users.ddl` / `spring-security-web/.../authentication/password/HaveIBeenPwnedRestApiPasswordChecker.java`

> [!info]- 🔬 설계 의도 — 왜 조회와 대조를 나눴을까 (펼치기)
> - **저장소 독립**: 사용자 정보는 DB·LDAP·외부 API 어디에나 있을 수 있어요. 조회 인터페이스를 메서드 하나로 좁혀 어떤 저장소든 쉽게 붙게 했어요.
> - **보안 로직의 중앙화**: 비밀번호 비교·상태 검사·타이밍 완화·업그레이드·유출 검사는 **한 번만, 올바르게** 구현돼야 해요. 그래서 이걸 `DaoAuthenticationProvider`에 모으고, 저장소 구현자는 "찾아서 돌려주기"만 하게 했어요.
> - **알고리즘 민첩성(crypto agility)**: `{id}` 접두사와 `upgradeEncoding()`은 "언젠가 알고리즘을 바꾸게 된다"는 전제에서 나온 설계예요. 실제로 스프링 시큐리티 자체도 기본값을 여러 번 바꿨어요(`…_v5_2` → `…_v5_8`).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Acegi · 2.x | `UserDetails`, `UserDetailsService`, `JdbcDaoImpl` | 조회 추상화 |
> | 3.1 | `spring-security-crypto`의 `PasswordEncoder`, BCrypt | 솔트 내장 해시 |
> | 5.0 | `DelegatingPasswordEncoder`, `{id}` 접두사 | 알고리즘 공존 |
> | 5.1 | `UserDetailsPasswordService`, `upgradeEncoding()` | 로그인 시 재해싱 |
> | 5.3 · 5.8 | `Argon2PasswordEncoder`, 강화된 기본값 `…_v5_8` | |
> | 6.3 | `CompromisedPasswordChecker`, `HaveIBeenPwnedRestApiPasswordChecker` | 유출 비밀번호 차단 |
> | **7.0 (2025-11)** | `UserDetails` 상태 메서드가 `default`(기본 `true`), JSpecify 널 표기, `AbstractValidatingPasswordEncoder`, **Password4j 기반 인코더** | 구현 부담 감소, 알고리즘 선택지 확대 |
>
> 6.x 이하 코드에서 `UserDetails`를 구현하며 상태 메서드 네 개를 모두 `return true;`로 채운 모습이 흔해요. 7.x에서는 지워도 돼요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **`UserDetailsService`는 찾기만**(없으면 `UsernameNotFoundException`), **대조는 `DaoAuthenticationProvider` + `PasswordEncoder`**.
> - `UserDetails` = 아이디·해시·권한 + **상태 네 개**("Non"이 붙은 쪽이 정상). 엔티티 말고 **작은 불변 객체**로.
> - 인코더는 **위임형**으로 — BCrypt 기본, 새 시스템은 Argon2 고려, FIPS면 PBKDF2. 작업 계수는 **내 서버에서 측정**.
> - **`UserDetailsPasswordService`** → 로그인할 때 해시 자동 업그레이드. **`CompromisedPasswordChecker`** → 유출 비밀번호 거부.
> - 🔑 **한 문장 암기**: "**명부는 찾아 주고, 감식관은 대조하고, 로그인하는 순간 낡은 지문을 새로 찍는다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[12-01_보안_기초_개념|12-01 해싱·솔트·스트레칭]], [[13-01_인증_아키텍처|13-01 DaoAuthenticationProvider]], [[09-10_프록시와_지연_로딩|09-10 지연 로딩]]
- 이 장을 기반으로 하는 개념: [[13-03_폼_로그인과_로그아웃|13-03 폼 로그인]] → [[13-07_권한_설계|13-07 권한 설계]] → [[13-11_엔터프라이즈_인증|13-11 LDAP 사용자]] → [[23-05_5단계_보안|23-05 실전 프로젝트 보안]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 상태의 `CafeUser`로 **올바른 비밀번호**를 넣어 로그인하면 어떤 예외가 날까요?
- (A) `status = LOCKED`
- (B) `status = DORMANT`
- (C) `status = ACTIVE`, 비밀번호 변경 200일 전
- (D) `status = LOCKED`인데 **틀린** 비밀번호

> [!success]- 정답과 해설
> (A) **`LockedException`** — 사전 검사에서 걸려요.
> (B) **`DisabledException`** — `isEnabled()`가 `ACTIVE`일 때만 참이에요.
> (C) **`CredentialsExpiredException`** — 비밀번호 검사 **후** 사후 검사에서 걸려요. 비밀번호는 맞았으니 "비밀번호 변경 화면"으로 안내하는 게 자연스러워요.
> (D) **`LockedException`** — 사전 검사가 비밀번호 검사보다 **먼저**라, 틀린 비밀번호여도 잠김이 먼저 드러나요(13-01 4.3). 잠김 여부를 숨기고 싶다면 사전 검사 순서를 바꾸는 커스텀 `UserDetailsChecker`를 쓸 수 있어요.

**문제 2. (버그 찾기)** 아래 `UserDetailsService`로 바꾼 뒤, 보안 점검에서 "타이밍 공격과 해시 업그레이드가 동작하지 않는다"는 지적을 받았어요. 무엇이 문제일까요?

```java
@Service
public class LoginUserDetailsService implements UserDetailsService {
    private final MemberRepository members;
    private final PasswordEncoder encoder;
    private final HttpServletRequest request;

    public UserDetails loadUserByUsername(String email) {
        Member m = members.findByEmail(email).orElse(null);
        if (m == null) return null;
        if (!encoder.matches(request.getParameter("password"), m.getPasswordHash()))
            throw new BadCredentialsException("비밀번호 틀림");
        return User.withUsername(email).password(m.getPasswordHash()).roles("MEMBER").build();
    }
}
```

> [!success]- 정답과 해설
> 1. **없는 사용자에 `null`** — 계약 위반이에요. `DaoAuthenticationProvider#retrieveUser()`가 `InternalAuthenticationServiceException("UserDetailsService returned null, which is an interface contract violation")`을 던지고, 이 예외는 `ProviderManager`에서 **즉시** 실패로 처리돼요. `UsernameNotFoundException`을 던져야 "Bad credentials"로 감춰지고 타이밍 완화도 동작해요.
> 2. **조회 안에서 비밀번호 비교** — 요청 파라미터를 직접 읽어 비교하니 `DaoAuthenticationProvider`의 타이밍 완화·업그레이드·유출 검사·`FACTOR_PASSWORD` 부여 흐름과 어긋나고, JSON 로그인이나 Basic처럼 파라미터 이름이 다른 방식에선 깨져요(오해 1). 조회만 하고 비교는 Provider에 맡겨요.
> 3. 덤으로 상태 플래그가 없어 잠김·휴면을 막지 못해요.

**문제 3. (설계 선택)** 공공기관 납품 시스템이라 "FIPS 140 인증 암호 모듈만 사용" 요구가 있어요. 회원 30만 명의 기존 해시는 `{bcrypt}`예요. 어떤 `PasswordEncoder` 구성을 고를까요?

> [!success]- 정답과 해설
> 새 저장은 **PBKDF2**(`Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8()` — JDK의 `PBKDF2WithHmacSHA256` 사용)를 기본 id로 하고, `bcrypt` 인코더는 **검증용으로만** 남긴 위임형 인코더를 써요. `UserDetailsPasswordService`를 구현해 두면 기존 회원이 로그인할 때마다 `{pbkdf2…}`로 바뀌어요. FIPS 환경에서는 JDK 보안 공급자 자체도 FIPS 모드여야 하니 인프라 팀과 함께 확인해요. Argon2·SCrypt는 BouncyCastle 일반 버전을 쓰므로 이 요구에는 맞지 않을 수 있어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `UserDetailsService`의 역할과 구현 시 주의점은?
> 아이디로 사용자 정보를 조회해 `UserDetails`(아이디, 해시된 비밀번호, 권한, 계정 상태)로 돌려주는 인터페이스입니다. 비밀번호 비교는 하지 않고 `DaoAuthenticationProvider`가 `PasswordEncoder`로 합니다. 주의점은 사용자가 없으면 `null`이 아니라 `UsernameNotFoundException`을 던질 것, `UserDetails`로 JPA 엔티티를 그대로 쓰지 말고 세션에 안전한 작은 불변 객체를 쓸 것, 빈을 하나만 등록할 것입니다.
>
> ↳ **꼬리 질문**: 계정 잠김·휴면은 어디서 처리하나요? → `UserDetails`의 `isAccountNonLocked()`·`isEnabled()` 등 상태 플래그로 표현하면 `DaoAuthenticationProvider`가 `LockedException`·`DisabledException`을 던집니다.

> [!question]- Q. 비밀번호 해시 알고리즘을 운영 중에 바꾸려면?
> `DelegatingPasswordEncoder`의 기본 id를 새 알고리즘으로 바꾸고, 기존 알고리즘 인코더는 검증용으로 남깁니다. 저장값의 `{id}` 접두사로 알맞은 인코더가 선택되므로 공존이 가능합니다. `UserDetailsPasswordService`를 구현해 두면 로그인 성공 시 `upgradeEncoding()`이 참인 해시를 입력 비밀번호로 재해싱해 저장하므로 점진적으로 이전됩니다. 장기 미로그인 회원은 재설정을 유도합니다.

> [!question]- Q. BCrypt, Argon2, PBKDF2는 어떻게 고르나요?
> 모두 작업 계수를 조절할 수 있는 적응형 단방향 함수입니다. BCrypt는 CPU 비용 기반으로 오랜 검증과 호환성이 장점이라 무난한 기본값이고, Argon2는 메모리 비용까지 요구해 GPU·ASIC 공격에 강해 새 시스템에 권장되지만 BouncyCastle과 메모리 계획이 필요합니다. PBKDF2는 JDK 내장이라 FIPS 인증이 필요한 환경에 적합합니다. 어느 쪽이든 서버에서 검증 시간을 측정해 작업 계수를 정합니다.

> [!question]- Q. 유출된 비밀번호는 어떻게 막나요?
> 6.3부터 `CompromisedPasswordChecker`를 빈으로 등록하면 `DaoAuthenticationProvider`가 로그인 성공 직후 검사해 `CompromisedPasswordException`을 던집니다. 기본 구현인 `HaveIBeenPwnedRestApiPasswordChecker`는 비밀번호 SHA-1 해시의 앞 5자만 보내고 돌아온 후보 목록을 로컬에서 비교하는 k-익명성 방식이라 비밀번호가 외부에 노출되지 않습니다. 외부 호출이므로 타임아웃과 장애 정책을 정해야 합니다.

---

## ✅ 셀프 체크

- [ ] `UserDetails`의 일곱 칸과 상태 플래그가 각각 어떤 예외로 이어지는지 설명할 수 있다
- [ ] 기존 회원 테이블을 커스텀 `UserDetailsService`(+ `UserDetailsPasswordService`)로 연결하는 코드를 쓸 수 있다
- [ ] 서비스 요구에 맞춰 BCrypt·Argon2·SCrypt·PBKDF2 중 하나를 고르고 작업 계수를 정할 수 있다
- [ ] 위임형 인코더와 해시 업그레이드로 알고리즘을 점진적으로 이전하는 계획을 세울 수 있다
- [ ] `CompromisedPasswordChecker`의 동작(k-익명성)과 운영상 주의점을 말할 수 있다

## 📚 참고 자료

- [Spring Security Reference — Password Storage](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html) · [UserDetailsService · UserDetails · JDBC Authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/index.html) — 7.1.1 태그 문서 원문으로 확인 2026-11-05
- [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html) · [NIST SP 800-63B](https://pages.nist.gov/800-63-4/sp800-63b.html) · [Have I Been Pwned — Pwned Passwords API(k-익명성)](https://haveibeenpwned.com/API/v3#PwnedPasswords)
- 소스 대조: `spring-security-core` 7.1.1 — `UserDetails`, `User`, `UserDetailsService`, `UserDetailsPasswordService`, `JdbcUserDetailsManager`, `users.ddl`, `DaoAuthenticationProvider#createSuccessAuthentication`, `CompromisedPasswordChecker` / `spring-security-crypto` 7.1.1 — `Argon2PasswordEncoder`, `SCryptPasswordEncoder`, `Pbkdf2PasswordEncoder`(기본 310,000회), `password4j.*`(`@since 7.0`) / `spring-security-web` 7.1.1 — `HaveIBeenPwnedRestApiPasswordChecker`
- 실행 확인: JDBC 사용자 저장소·해시 업그레이드·유출 검사 `Ch1302Test` (Security 7.1.1 + H2 2.4, JDK 21). HIBP API는 이 환경에서 접근할 수 없어 가짜 검사기로 대체했어요.

---

⬅️ 이전: [[13-01_인증_아키텍처|13-01 인증 아키텍처]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-03_폼_로그인과_로그아웃|13-03 폼 로그인 · HTTP Basic · 로그아웃 동작 원리]]
