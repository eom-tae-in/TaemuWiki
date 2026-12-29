---
title: 12. 정보보안
part: "12"
tags: [cs]
aliases: [정보보안, 인증, 인가, 최소 권한, 신뢰 경계, 해시, HMAC, 암호화, 전자서명, 비밀번호 저장, 세션, JWT, OAuth, OIDC, SQL 인젝션, XSS, CSRF, 비밀 관리, 개인정보]
checked: 2026-12-23
env: JDK 25, PostgreSQL 18, Nimbus JOSE + JWT 10.11.1, OpenSSL 3.0, Chrome
---

# 12 · 정보보안: 로그인에 성공한 사용자가 다른 지역의 자전거에도 접근할 수 있을까요?

**막지 않으면 접근할 수 있어요. 로그인은 누구인지만 알려 줄 뿐, 해도 되는지는 서버가 요청마다 따로 확인해야 해요.**

![A 지역 회원 U1이 주소의 A를 B로 바꿔 보냈을 때, 로그인만 확인하는 서버는 201로 승인하고 지역까지 비교하는 서버는 403으로 거절하는 비교](assets/cs12_주소의_A를_B로.svg)

- 인증은 누구인지, 인가는 이 일을 해도 되는지예요.
- 주소에 적힌 지역은 희망이고, 서버가 세션에서 꺼낸 지역이 소속이에요.
- 지역은 쿼리, 캐시, 이벤트, 로그까지 따라다녀야 해요.

**읽고 나면 할 수 있는 것**

- 인증과 인가를 구분하고, 역할과 지역의 허용·거절 표를 만들어 자동으로 시험할 수 있어요.
- 해시, HMAC, 암호화, 전자서명 중 무엇이 필요한지 막으려는 일을 보고 고를 수 있어요.
- 세션과 JWT, OAuth와 OIDC의 차이를 말하고, JWT 한 장을 빠짐없이 검증할 수 있어요.
- SQL 인젝션, XSS, CSRF가 각각 어떤 "섞임"에서 생기는지 설명하고 알맞은 자리에서 막을 수 있어요.
- 요청이 지나가는 모든 곳에서 지역 경계를 다시 확인할 수 있어요.

**이동** [← 11 동시성 및 병렬성](11-concurrency.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [13 분산 시스템 →](13-distributed-systems.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 공격자는 화면을 쓰지 않아요](#^p12-s01)
> - [02 선수 지식](#^p12-s02)
> - [03 기초 개념: 로그인했으면 무엇이든 해도 될까요?](#^p12-s03)
>   - [3.1 믿는 정도가 바뀌는 선을 넘을 때마다 확인해요](#^p12-s03-1) · 기밀성·무결성·가용성과 신뢰 경계
>   - [3.2 규칙을 빠뜨렸을 때는 닫혀야 해요](#^p12-s03-2) · 인증·인가·최소 권한
>   - [3.3 도구는 열쇠가 누구에게 있는지로 골라요](#^p12-s03-3) · 해시·암호화·전자서명
>   - [3.4 비밀번호는 느린 해시와 소금으로 저장해요](#^p12-s03-4)
> - [04 핵심 개념: 토큰의 A를 B로 고치면 서버가 알아챌까요?](#^p12-s04)
>   - [4.1 세션은 번호만 건네고 내용은 서버가 가져요](#^p12-s04-1) · 세션과 쿠키
>   - [4.2 JWT는 내용까지 건네서 바로 쫓아낼 수 없어요](#^p12-s04-2)
>   - [4.3 OAuth는 허락을, OIDC는 신원을 전해요](#^p12-s04-3) · OAuth와 OIDC
>   - [4.4 인증서는 상대가 진짜 그 이름인지 알려 줘요](#^p12-s04-4) · 인증서와 TLS
>   - [4.5 주소의 지역과 서버가 아는 소속을 비교해요](#^p12-s04-5) · 지역 경계
> - [05 내부 동작 원리: 로그인한 U1의 요청을 서버는 어디서 멈출까요?](#^p12-s05)
>   - [5.1 거절 시험은 로그인한 다른 사람으로 해요 (완료 과제)](#^p12-s05-1) · 남의 지역 요청이 거절되는 과정
>   - [5.2 서명이 맞아도 확인할 것이 더 있어요](#^p12-s05-2) · JWT 한 장을 검증하는 순서
>   - [5.3 값은 이어 붙이지 말고 파라미터로 넘겨요](#^p12-s05-3) · 파라미터 바인딩
> - [06 심화 개념: 문 앞에서 확인했는데 왜 남의 지역이 보일까요?](#^p12-s06)
>   - [6.1 XSS는 내보내는 자리에서 막아요](#^p12-s06-1) · 출력 인코딩과 XSS
>   - [6.2 CSRF는 쿠키가 자동으로 붙어서 생겨요](#^p12-s06-2)
>   - [6.3 열쇠는 새것과 옛것을 겹쳐 두고 바꿔요](#^p12-s06-3) · 비밀 관리와 키 교체
>   - [6.4 로그는 가장 자주 잊는 유출 경로예요](#^p12-s06-4) · 개인정보 최소화와 로그 마스킹
>   - [6.5 지역은 쿼리, 캐시, 이벤트, 로그까지 따라다녀야 해요 (완료 과제)](#^p12-s06-5) · 쿼리·캐시·이벤트·로그의 지역 경계
> - [07 대안과 트레이드오프](#^p12-s07)
> - [08 코드와 실습](#^p12-s08)
> - [09 실무 적용](#^p12-s09)
> - [10 장애와 해결: B 지역 담당자 화면에 A 지역의 승인이 섞여 나와요](#^p12-s10)
> - [11 다른 CS 분야와의 연결](#^p12-s11)
> - [12 흔한 오해](#^p12-s12)
> - [13 면접과 꼬리 질문](#^p12-s13)
> - [14 복습 문제와 해설](#^p12-s14)
> - [15 핵심 요약과 근거](#^p12-s15)

<a id="^p12-s01"></a>

## 01 정의와 등장 배경: 공격자는 화면을 쓰지 않아요 ^p12-s01

### 화면에서 숨긴 것은 막은 것이 아니에요

![앱 화면에는 A 지역 지도만 보이지만, 앱을 거치지 않고 B 지역 주소로 직접 요청을 보내면 서버에 그대로 도착하는 그림](assets/cs12_화면에_없어도.svg)

브라우저와 앱은 사용자의 손안에 있고, 그 안의 검사는 사용자가 지울 수 있어요. 그래서 보안의 첫 문장은 이거예요. **서버로 들어오는 것은 모두 남이 쓴 글이다.**

### 보안은 허락한 일만 일어나게 하는 일이에요

정보보안은 허락한 일만 일어나게 하고, **어긋났을 때 알아차리는 것**이에요. 실수로 옆 지역의 자료가 보이는 것도 같은 문제예요.

[OWASP의 2025년 목록](https://top10.owasp.org/2025/A01_2025-Broken_Access_Control/index.html)에서 첫 자리는 화려한 해킹이 아니라 **접근 제어의 실패**예요.

<a id="^p12-s02"></a>

## 02 선수 지식 ^p12-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| HTTP 요청의 모양 | 주소, 헤더, 본문은 모두 보내는 쪽이 적어요 | [06번 4.6 HTTP 의미론](06-networking.md#^p06-s04-6) |
| 쿠키와 CORS | 쿠키는 자동으로 붙고, CORS는 응답 읽기를 막아요 | [06번 6.4 쿠키와 CORS](06-networking.md#^p06-s06-4) |
| TLS | 통로를 지켜요. 통로의 끝은 못 지켜요 | [06번 4.5 TLS](06-networking.md#^p06-s04-5) |
| 글자와 바이트 | 해시와 암호화는 바이트를 다뤄요 | [01번 4.3 Unicode와 UTF-8](01-foundations.md#^p01-s04-3) |
| 기본 키 (지역, 자전거) | A/B17과 B/B17은 다른 자전거예요 | [07번 3.2 키와 무결성 제약](07-databases.md#^p07-s03-2) |

**진단 질문**

- HTTPS를 쓰면 U1이 B 지역의 자전거를 빌리는 것을 막을 수 있나요? 아니에요. 통로만 안전해요. [12번 4.4 인증서와 TLS](12-security.md#^p12-s04-4)에서 확인해요.
- JWT의 내용은 암호화되어 있나요? 대개 아니에요. 누구나 읽어요. [12번 4.2 JWT](12-security.md#^p12-s04-2)에서 직접 읽어 봐요.

<a id="^p12-s03"></a>

## 03 기초 개념: 로그인했으면 무엇이든 해도 될까요? ^p12-s03

**아니요. 누구인지 확인한 다음, 이 일을 해도 되는지 따로 물어야 해요.**

![요청이 오면 먼저 누구인지 묻고 모르면 401, 다음으로 이 일을 해도 되는지 묻고 안 되면 403으로 거절하는 순서](assets/cs12_누구인지와_해도_되는지.svg)

- 믿는 정도가 바뀌는 선을 넘을 때마다 확인해요.
- 해시는 열쇠가 없고, 서명은 개인 열쇠의 주인만 만들어요.
- 비밀번호 해시는 느려야 하고, 사람마다 소금이 달라야 해요.

<a id="^p12-s03-1"></a>

### 3.1 믿는 정도가 바뀌는 선을 넘을 때마다 확인해요 ^p12-s03-1

![사용자의 손안에 있는 앱에서 승인 서버로, 서버에서 DB와 다른 서비스로 넘어갈 때마다 신뢰 경계가 있고 저마다 확인할 것이 다른 그림](assets/cs12_믿음이_바뀌는_선.svg)

무엇을 지키려는지 세 낱말로 나눠요. 셋은 서로 다른 피해예요.

| 이름 | 지키는 것 | 깨지면 | 대여 예 |
|---|---|---|---|
| 기밀성(confidentiality) | 볼 사람만 봄 | 새어 나감 | 다른 사람의 이동 기록이 보임 |
| 무결성(integrity) | 허락된 방법으로만 바뀜 | 틀린 값이 진짜로 쓰임 | 남의 대여를 반납 처리 |
| 가용성(availability) | 필요할 때 쓸 수 있음 | 멈춤 | 요청 폭주로 아무도 못 빌림 |

셋은 부딪히기도 해요. 로그인 시도가 틀릴 때마다 계정을 잠그면 기밀성에는 좋지만, 남이 내 계정을 일부러 잠글 수 있어서 가용성이 나빠져요.

**신뢰 경계(trust boundary)는** 믿는 정도가 바뀌는 선이에요. 자료가 이 선을 **넘을 때마다** 확인해요.

"우리 회사 안의 서버끼리는 믿어도 된다"도 선을 어디에 긋느냐의 선택이에요. 안쪽 서버 하나가 뚫렸을 때 모두가 뚫리는 구조라면 선을 더 그어야 해요.

<a id="^p12-s03-2"></a>

### 3.2 규칙을 빠뜨렸을 때는 닫혀야 해요 ^p12-s03-2

![새 기능에 권한 규칙을 빠뜨렸을 때 기본이 거절이면 사용자가 안 된다고 알려 주고, 기본이 허용이면 아무도 모른 채 열려 있는 비교](assets/cs12_기본이_거절이면.svg)

- **인증(authentication)**: 당신은 **누구**인가요? 비밀번호, 지문, 토큰으로 확인해요.
- **인가(authorization)**: 당신이 **이 일을 해도** 되나요? 역할, 지역, 자료의 주인으로 판단해요.

공항으로 비유하면 여권 확인이 인증이고 탑승권 확인이 인가예요. 여권이 진짜여도 남의 비행기는 못 타요. **공항과 다른 점**은, 공항은 문 앞에서 한 번 보지만 서버는 **요청마다, 자료마다** 봐야 한다는 거예요. 한 번 들어온 사람이 안에서 다른 문을 열 수 있으니까요.

| 코드 | 이름 | 진짜 뜻 |
|---|---|---|
| `401` | Unauthorized | 이름과 달리 **인증**이 안 됐다는 뜻. 누구인지 모르겠어요 |
| `403` | Forbidden | 누구인지는 알지만 허락되지 않아요 |
| `404` | Not Found | 없어요. **있다는 사실조차 숨기고 싶을 때**도 써요 |

**최소 권한(least privilege)은** 일에 필요한 만큼만 주는 거예요. 사람만이 아니라 프로그램에도 적용해요. 승인 서버의 DB 계정이 표를 지울 수 있을 이유는 없어요. 뚫렸을 때의 피해가 **권한의 크기만큼**이니까요.

<a id="^p12-s03-3"></a>

### 3.3 도구는 열쇠가 누구에게 있는지로 골라요 ^p12-s03-3

![해시는 열쇠가 없어 누구나 만들고, HMAC은 열쇠를 나눠 가진 둘이 만들고 확인하며, 전자서명은 개인 열쇠의 주인만 만들고 누구나 확인하고, 암호화는 열쇠가 있어야 읽는 비교표](assets/cs12_열쇠가_누구에게.svg)

| 도구 | 열쇠 | 할 수 있는 일 | 못 하는 일 |
|---|---|---|---|
| **해시(hash)** | 없음 | 내용이 바뀌었는지 비교 | 누가 만들었는지. 공격자도 새로 계산해요 |
| **HMAC** | 둘이 나눠 가진 하나 | 열쇠를 가진 쪽이 만들었는지 | 둘 중 **누가** 만들었는지 |
| **전자서명(signature)** | 개인 열쇠로 만들고 공개 열쇠로 확인 | 그 사람만 만들 수 있었는지. 확인은 누구나 | 내용 숨기기 |
| **암호화(encryption)** | 하나를 나눠 갖거나, 공개·개인 한 쌍 | 내용 숨기기 | 방식에 따라 **고친 것을 못 알아챔** |

> [!quote]- 코드와 실제 출력 전체: 해시, HMAC, 전자서명, 암호화
> ```java title="labs/12/Primitives.java"
> import java.nio.charset.StandardCharsets;
> import java.security.*;
> import java.util.*;
> import javax.crypto.*;
> import javax.crypto.spec.*;
>
> /** 해시, HMAC, 암호화, 전자서명이 각각 무엇을 막는지 봐요. 모두 JDK에 든 구현이에요. */
> public class Primitives {
>     static final HexFormat HEX = HexFormat.of();
>     static byte[] b(String s) { return s.getBytes(StandardCharsets.UTF_8); }
>     static String head(byte[] x) { return HEX.formatHex(x).substring(0, 16) + "… (" + x.length + "바이트)"; }
>
>     public static void main(String[] args) throws Exception {
>         String m = "{\"bike_id\":\"B17\"}", changed = "{\"bike_id\":\"B18\"}";
>
>         System.out.println("[해시] 열쇠가 없어요. 누구나 계산해요");
>         MessageDigest sha = MessageDigest.getInstance("SHA-256");
>         System.out.println("  B17: " + head(sha.digest(b(m))));
>         System.out.println("  B18: " + head(sha.digest(b(changed))));
>
>         System.out.println("[HMAC] 같은 열쇠를 가진 쪽만 만들고, 같은 열쇠로 확인해요");
>         SecretKey shared = KeyGenerator.getInstance("HmacSHA256").generateKey();
>         Mac mac = Mac.getInstance("HmacSHA256");
>         mac.init(shared);
>         byte[] tag = mac.doFinal(b(m));
>         System.out.println("  원래 본문: " + MessageDigest.isEqual(tag, mac.doFinal(b(m)))
>             + ", 고친 본문: " + MessageDigest.isEqual(tag, mac.doFinal(b(changed))));
>
>         System.out.println("[전자서명] 개인 열쇠로 만들고, 공개 열쇠로 확인해요");
>         KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
>         Signature signer = Signature.getInstance("Ed25519");
>         signer.initSign(pair.getPrivate());
>         signer.update(b(m));
>         byte[] signature = signer.sign();
>         for (String text : List.of(m, changed)) {
>             Signature check = Signature.getInstance("Ed25519");
>             check.initVerify(pair.getPublic());
>             check.update(b(text));
>             System.out.println("  " + text + " → " + check.verify(signature));
>         }
>
>         System.out.println("[암호화] AES-256-GCM. 열쇠가 있어야 읽고, 고치면 알아차려요");
>         KeyGenerator gen = KeyGenerator.getInstance("AES");
>         gen.init(256);
>         SecretKey key = gen.generateKey();
>         byte[] first = encrypt(key, m), second = encrypt(key, m);
>         System.out.println("  같은 본문을 두 번: " + head(first) + " / " + head(second));
>         System.out.println("  풀기: " + decrypt(key, first));
>         first[first.length - 1] ^= 1;                              // 한 비트만 고쳐요
>         try { System.out.println("  고친 뒤 풀기: " + decrypt(key, first)); }
>         catch (AEADBadTagException e) { System.out.println("  한 비트 고친 뒤 풀기: 거절 (" + e.getClass().getSimpleName() + ")"); }
>     }
>
>     static byte[] encrypt(SecretKey key, String text) throws Exception {
>         byte[] nonce = new byte[12];
>         new SecureRandom().nextBytes(nonce);                       // 같은 열쇠로 같은 값을 다시 쓰면 안 돼요
>         Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
>         c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
>         byte[] body = c.doFinal(b(text)), out = Arrays.copyOf(nonce, 12 + body.length);
>         System.arraycopy(body, 0, out, 12, body.length);
>         return out;
>     }
>
>     static String decrypt(SecretKey key, byte[] data) throws Exception {
>         Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
>         c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, data, 0, 12));
>         return new String(c.doFinal(data, 12, data.length - 12), StandardCharsets.UTF_8);
>     }
> }
> ```
>
> ```text title="labs/12/Primitives.out"
> [해시] 열쇠가 없어요. 누구나 계산해요
>   B17: 26720e003447eb8d… (32바이트)
>   B18: 3537fefe649a0083… (32바이트)
> [HMAC] 같은 열쇠를 가진 쪽만 만들고, 같은 열쇠로 확인해요
>   원래 본문: true, 고친 본문: false
> [전자서명] 개인 열쇠로 만들고, 공개 열쇠로 확인해요
>   {"bike_id":"B17"} → true
>   {"bike_id":"B18"} → false
> [암호화] AES-256-GCM. 열쇠가 있어야 읽고, 고치면 알아차려요
>   같은 본문을 두 번: 881444ce970e7840… (45바이트) / 245bb147851ecb32… (45바이트)
>   풀기: {"bike_id":"B17"}
>   한 비트 고친 뒤 풀기: 거절 (AEADBadTagException)
> ```

- **해시는 누구나 계산해요.** 본문을 고치고 해시도 새로 붙이면 모를 수밖에 없어요.
- **암호화는 두 번 하면 결과가 달라야 정상이에요.** 매번 새 값(nonce)을 섞기 때문이에요. 같게 나오면 "같은 내용이 또 왔다"는 정보가 새요.
- **암호문을 고친 것도 알아채려면 GCM 같은 방식을 골라요.** 숨기기와 고침 감지를 함께 하는 방식을 인증된 암호화(authenticated encryption)라고 해요.
- GCM에서 같은 열쇠와 같은 nonce를 두 번 쓰면 보호가 무너져요. 편하게 쓰도록 만든 검증된 라이브러리가 이런 실수를 막아 줘요.

**암호화는 되돌리려고 하는 것이고 해시는 되돌리지 않으려고 하는 것이에요.** 그래서 "비밀번호를 암호화해서 저장한다"는 말은 대개 틀린 설계예요. **직접 만든 암호 방식은 쓰지 마세요.** 틀려도 겉으로는 잘 돌아가기 때문에 틀린 줄을 몰라요.

<a id="^p12-s03-4"></a>

### 3.4 비밀번호는 느린 해시와 소금으로 저장해요 ^p12-s03-4

![CPU 하나로 1초에 SHA-256은 1,278만 번, PBKDF2 60만 회는 7.8번 계산한 결과](assets/cs12_빠른_해시는_약해요.svg)

서버는 비밀번호를 **알 필요가 없어요.** 맞는지만 확인하면 되니 해시를 저장해요.

> [!quote]- 코드와 실제 출력 전체: 비밀번호를 저장하고 확인하기
> ```java title="labs/12/Passwords.java"
> import java.nio.charset.StandardCharsets;
> import java.security.*;
> import java.util.*;
> import javax.crypto.SecretKeyFactory;
> import javax.crypto.spec.PBEKeySpec;
>
> /** 비밀번호를 빠른 해시로 저장하면 안 되는 이유와, 느린 해시로 저장하고 확인하는 방법이에요. */
> public class Passwords {
>     static final int ROUNDS = 600_000;                             // OWASP가 PBKDF2-HMAC-SHA256에 권하는 값
>     static final HexFormat HEX = HexFormat.of();
>
>     static String store(char[] password) throws Exception {
>         byte[] salt = new byte[16];
>         new SecureRandom().nextBytes(salt);
>         return "pbkdf2-sha256$" + ROUNDS + "$" + HEX.formatHex(salt) + "$" + HEX.formatHex(slow(password, salt, ROUNDS));
>     }
>
>     static boolean matches(char[] password, String stored) throws Exception {
>         String[] p = stored.split("\\$");                          // 방법, 횟수, 소금, 결과
>         byte[] again = slow(password, HEX.parseHex(p[2]), Integer.parseInt(p[1]));
>         return MessageDigest.isEqual(again, HEX.parseHex(p[3]));   // 걸리는 시간이 같은 비교
>     }
>
>     static byte[] slow(char[] password, byte[] salt, int rounds) throws Exception {
>         return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
>             .generateSecret(new PBEKeySpec(password, salt, rounds, 256)).getEncoded();
>     }
>
>     public static void main(String[] args) throws Exception {
>         char[] pw = "correct horse battery".toCharArray();
>         MessageDigest sha = MessageDigest.getInstance("SHA-256");
>         String a = HEX.formatHex(sha.digest(new String(pw).getBytes(StandardCharsets.UTF_8)));
>         String b = HEX.formatHex(sha.digest(new String(pw).getBytes(StandardCharsets.UTF_8)));
>         System.out.println("SHA-256, 같은 비밀번호 두 사람: 저장된 값이 같나? " + a.equals(b));
>         String u1 = store(pw), u2 = store(pw);
>         System.out.println("PBKDF2,  같은 비밀번호 두 사람: 저장된 값이 같나? " + u1.equals(u2));
>         System.out.println("저장된 모습: " + u1.substring(0, 60) + "…");
>         System.out.println("맞는 비밀번호: " + matches(pw, u1) + ", 틀린 비밀번호: " + matches("wrong".toCharArray(), u1));
>
>         byte[] in = new byte[16];
>         long n = 0, start = System.nanoTime();
>         while (System.nanoTime() - start < 1_000_000_000L) for (int i = 0; i < 1000; i++, n++) { in[0]++; sha.digest(in); }
>         long t = System.nanoTime(); int k = 0;
>         while (System.nanoTime() - t < 2_000_000_000L) { slow(pw, in, ROUNDS); k++; }
>         double perSecond = k / ((System.nanoTime() - t) / 1e9);
>         System.out.printf("CPU 하나로 1초에: SHA-256 %,d번, PBKDF2 60만 회 %.1f번%n", n, perSecond);
>     }
> }
> ```
>
> ```text title="labs/12/Passwords.out"
> SHA-256, 같은 비밀번호 두 사람: 저장된 값이 같나? true
> PBKDF2,  같은 비밀번호 두 사람: 저장된 값이 같나? false
> 저장된 모습: pbkdf2-sha256$600000$bdf997a2f50c8cbf09c38d3c7399f2ec$f6703e…
> 맞는 비밀번호: true, 틀린 비밀번호: false
> CPU 하나로 1초에: SHA-256 12,784,000번, PBKDF2 60만 회 7.8번
> ```

저장된 값이 새면, 흔한 비밀번호 목록을 전부 해시해서 비교해요. 그래픽 카드라면 훨씬 빨라요. PBKDF2 60만 회는 로그인하는 사람에게는 0.13초이고, 수억 번 해 봐야 하는 쪽에게는 벽이에요.

![두 사람의 비밀번호가 같을 때 SHA-256은 저장된 값이 같아 하나를 맞히면 둘 다 뚫리고, 사람마다 다른 소금을 섞으면 저장된 값이 달라지는 비교](assets/cs12_소금을_섞으면.svg)

**소금(salt)이 없으면 한 명을 맞혔을 때 같은 비밀번호를 쓴 모두를 맞혀요.** 소금은 비밀이 아니라서 옆에 함께 저장해요.

[OWASP의 안내](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)는 위에서부터 고르라고 해요.

| 방법 | 언제 | 조건 |
|---|---|---|
| **Argon2id** | 먼저 | 메모리 19MiB, 반복 2, 병렬 1 이상 |
| scrypt | Argon2id가 안 될 때 | |
| bcrypt | 옛 시스템 | 강도 10 이상. 72바이트까지만 읽어요 |
| PBKDF2 | 규정 때문에 필요할 때 | HMAC-SHA256으로 60만 회 |

실습은 JDK만으로 되는 PBKDF2를 썼어요. 실제로는 Spring Security의 `PasswordEncoder` 같은 검증된 구현을 쓰세요.

**저장할 때 방법과 횟수를 함께 적어요.** 컴퓨터가 빨라져 횟수를 올릴 때, 옛 값은 다음 로그인 때 새 방식으로 바꿀 수 있어요.

**"대문자와 특수문자를 섞어라"는 이제 권하지 않아요.** [NIST의 지침(SP 800-63B-4)](https://pages.nist.gov/800-63-4/sp800-63b/authenticators)은 비밀번호만 쓰는 로그인이라면 15자 이상을 받고, 그런 조합 규칙과 **정기적인 변경을 요구하지 말라**고 해요. 대신 이미 새어 나간 비밀번호인지 확인하고, 새어 나간 증거가 있으면 바꾸게 해요. 미국 정부 기관용 지침이지만 이유는 어디서나 통해요. 규칙이 까다로우면 사람들은 `Password1!`로 답하거든요.

<a id="^p12-s04"></a>

## 04 핵심 개념: 토큰의 A를 B로 고치면 서버가 알아챌까요? ^p12-s04

**네. 서명은 열쇠를 가진 쪽만 만들 수 있어서, 한 글자만 고쳐도 안 맞아요.**

![내용의 region이 A인 토큰은 서명과 맞아 통과하고, region을 B로 고치고 옛 서명을 그대로 붙이면 서명이 맞지 않아 거절되는 비교](assets/cs12_고치면_안_맞는_서명.svg)

- 세션은 번호만, JWT는 내용까지 건네요.
- JWT의 서명은 고치기를 막지 읽기를 막지 않아요.
- 토큰은 만료될 때까지 통하니 수명을 짧게 둬요.

<a id="^p12-s04-1"></a>

### 4.1 세션은 번호만 건네고 내용은 서버가 가져요 ^p12-s04-1

![브라우저는 b7f3으로 시작하는 난수 번호만 쿠키로 들고, 서버의 기록에는 그 번호가 U1이고 A 지역이라고 적혀 있는 그림](assets/cs12_번호만_건네요.svg)

HTTP는 앞의 요청을 기억하지 못해서, 로그인한 사람임을 알려면 무언가를 들고 다녀야 해요.

**세션(session)은** 서버가 "이 번호는 U1"이라고 적어 두고 **번호만** 건네는 방식이에요. 번호는 추측할 수 없는 긴 난수예요. 브라우저에는 쿠키로 맡겨요.

**헤더: 서버가 번호를 맡길 때**

```http
Set-Cookie: __Host-session=b7f3…; Path=/; Secure; HttpOnly; SameSite=Lax
```

| 부분 | 막는 것 |
|---|---|
| 긴 난수 | 번호를 찍어 맞히기 |
| `HttpOnly` | 끼어든 스크립트가 번호를 읽어 가기 |
| `Secure` | 암호화 안 된 통로로 새기 |
| `SameSite` | 남의 사이트가 내 쿠키를 붙여 보내기 (일부) |
| `__Host-` | 하위 도메인이 같은 이름의 쿠키를 심기 |

**로그인에 성공하면 번호를 새로 만드세요.** 로그인 전의 번호를 계속 쓰면, 공격자가 미리 심어 둔 번호가 로그인된 번호로 승격돼요(세션 고정). **로그아웃은 서버에서** 번호를 지우는 거예요. 브라우저의 쿠키만 지우면 복사해 간 쪽은 계속 써요.

<a id="^p12-s04-2"></a>

### 4.2 JWT는 내용까지 건네서 바로 쫓아낼 수 없어요 ^p12-s04-2

![퇴사한 순간 세션은 번호를 지워 바로 막히지만, 15분짜리 JWT는 15분까지, 7일짜리 JWT는 7일 동안 계속 통하는 시간표](assets/cs12_만료까지_통하는_토큰.svg)

**JWT(JSON Web Token)는** 사용자의 정보를 토큰에 **적어 넣고 서명한** 거예요. 서버는 저장소를 보지 않고 서명만 확인해요.

> [!quote]- 코드와 실제 출력 전체: JWT 열 장을 검증한 결과
> ```java title="labs/12/Token.java"
> import com.nimbusds.jose.*;
> import com.nimbusds.jose.crypto.*;
> import com.nimbusds.jose.jwk.*;
> import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
> import com.nimbusds.jose.jwk.source.*;
> import com.nimbusds.jose.proc.*;
> import com.nimbusds.jwt.*;
> import com.nimbusds.jwt.proc.*;
> import java.nio.charset.StandardCharsets;
> import java.time.*;
> import java.util.*;
>
> /** 널리 쓰는 라이브러리(Nimbus JOSE + JWT)로 JWT를 검증하고, 거절해야 할 것을 정말 거절하는지 봐요. */
> public class Token {
>     static final String ISSUER = "https://login.pebble.test", AUDIENCE = "rental-api";
>
>     static ConfigurableJWTProcessor<SecurityContext> verifier(JWKSet trustedKeys) {
>         var processor = new DefaultJWTProcessor<SecurityContext>();
>         processor.setJWSTypeVerifier(new DefaultJOSEObjectTypeVerifier<>(new JOSEObjectType("at+jwt")));
>         processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
>             JWSAlgorithm.ES256, new ImmutableJWKSet<>(trustedKeys)));          // 방식은 서버가 정해요
>         processor.setJWTClaimsSetVerifier(new DefaultJWTClaimsVerifier<>(
>             AUDIENCE, new JWTClaimsSet.Builder().issuer(ISSUER).build(),       // 받는 이와 발급자
>             Set.of("sub", "exp", "region")));                                  // 꼭 있어야 하는 것
>         return processor;
>     }
>
>     static JWTClaimsSet.Builder claims() {
>         Instant now = Instant.now();
>         return new JWTClaimsSet.Builder().issuer(ISSUER).audience(AUDIENCE).subject("U1").claim("region", "A")
>             .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)));
>     }
>
>     static String sign(ECKey key, String type, JWTClaimsSet c) throws Exception {
>         SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.ES256)
>             .type(new JOSEObjectType(type)).keyID(key.getKeyID()).build(), c);
>         jwt.sign(new ECDSASigner(key));
>         return jwt.serialize();
>     }
>
>     static String b64(String s) { return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }
>     static String text(String s) { return new String(Base64.getUrlDecoder().decode(s), StandardCharsets.UTF_8); }
>
>     static void check(String name, String token, JWKSet trusted) {
>         String result;
>         try { JWTClaimsSet c = verifier(trusted).process(token, null); result = "통과. sub=" + c.getSubject() + ", region=" + c.getClaim("region"); }
>         catch (Exception e) { result = "거절. " + e.getMessage(); }
>         System.out.println(name + "\n    → " + result);
>     }
>
>     public static void main(String[] args) throws Exception {
>         ECKey k1 = new ECKeyGenerator(Curve.P_256).keyID("2026-11").generate();
>         ECKey k2 = new ECKeyGenerator(Curve.P_256).keyID("2026-12").generate();
>         ECKey stranger = new ECKeyGenerator(Curve.P_256).keyID("2026-12").generate();
>         JWKSet both = new JWKSet(List.of(k1.toPublicJWK(), k2.toPublicJWK())), onlyNew = new JWKSet(k2.toPublicJWK());
>
>         String good = sign(k2, "at+jwt", claims().build());
>         String[] p = good.split("\\.");
>         System.out.println("머리말: " + text(p[0]));
>         System.out.println("내용  : " + text(p[1]).replaceAll("\\d{10}", "…"));
>         System.out.println("열쇠가 없어도 내용은 읽혀요. 서명 " + Base64.getUrlDecoder().decode(p[2]).length + "바이트가 막는 것은 고치기예요\n");
>
>         check("1. 정상", good, both);
>         check("2. region을 B로 고침", p[0] + "." + b64(text(p[1]).replace("\"region\":\"A\"", "\"region\":\"B\"")) + "." + p[2], both);
>         check("3. 서명을 없애고 alg를 none으로", b64("{\"alg\":\"none\",\"typ\":\"at+jwt\"}") + "." + p[1] + ".", both);
>         check("4. 모르는 사람이 같은 kid로 서명", sign(stranger, "at+jwt", claims().build()), both);
>         check("5. 만료됨 (10분 전)", sign(k2, "at+jwt", claims().expirationTime(Date.from(Instant.now().minusSeconds(600))).build()), both);
>         check("6. 다른 API에 쓰라고 준 것", sign(k2, "at+jwt", claims().audience("stats-api").build()), both);
>         check("7. 다른 발급자", sign(k2, "at+jwt", claims().issuer("https://other.test").build()), both);
>         check("8. 로그인 확인용(ID 토큰)을 API에 보냄", sign(k2, "JWT", claims().build()), both);
>         check("9. 옛 열쇠로 서명, 교체 중", sign(k1, "at+jwt", claims().build()), both);
>         check("10. 옛 열쇠로 서명, 옛 열쇠를 뺀 뒤", sign(k1, "at+jwt", claims().build()), onlyNew);
>     }
> }
> ```
>
> ```text title="labs/12/Token.out"
> 머리말: {"kid":"2026-12","typ":"at+jwt","alg":"ES256"}
> 내용  : {"iss":"https://login.pebble.test","aud":"rental-api","sub":"U1","region":"A","exp":…,"iat":…}
> 열쇠가 없어도 내용은 읽혀요. 서명 64바이트가 막는 것은 고치기예요
>
> 1. 정상
>     → 통과. sub=U1, region=A
> 2. region을 B로 고침
>     → 거절. Signed JWT rejected: Invalid signature
> 3. 서명을 없애고 alg를 none으로
>     → 거절. Unsecured (plain) JWTs are rejected, extend class to handle
> 4. 모르는 사람이 같은 kid로 서명
>     → 거절. Signed JWT rejected: Invalid signature
> 5. 만료됨 (10분 전)
>     → 거절. Expired JWT
> 6. 다른 API에 쓰라고 준 것
>     → 거절. JWT aud claim rejected
> 7. 다른 발급자
>     → 거절. JWT iss claim value rejected
> 8. 로그인 확인용(ID 토큰)을 API에 보냄
>     → 거절. JOSE header typ (type) JWT not allowed
> 9. 옛 열쇠로 서명, 교체 중
>     → 통과. sub=U1, region=A
> 10. 옛 열쇠로 서명, 옛 열쇠를 뺀 뒤
>     → 거절. Signed JWT rejected: Another algorithm expected, or no matching key(s) found
> ```

**내용은 누구나 읽어요.** 점으로 나뉜 앞의 두 조각은 암호문이 아니라 글자를 다른 모양으로 바꾼 것(Base64URL)이에요. 서명이 막는 것은 **읽기가 아니라 고치기**예요. 비밀번호나 주민등록번호를 넣으면 안 되는 이유예요.

| | 세션 | JWT |
|---|---|---|
| 정보가 있는 곳 | 서버 | 토큰 안 |
| 요청마다 | 저장소를 봄 | 서명을 계산 |
| 바로 쫓아내기 | 번호를 지우면 끝 | **안 돼요.** 만료까지 유효 |
| 권한이 바뀌면 | 다음 요청부터 반영 | 만료까지 옛 권한 |
| 어울리는 곳 | 브라우저로 쓰는 서비스 | 여러 서비스가 저장소를 공유하지 않고 확인할 때 |

**그래서 수명을 몇 분으로 짧게 둬요.** 긴 수명의 갱신 토큰(refresh token)은 서버에 기록해 취소할 수 있게 해요. 매 요청마다 "취소된 토큰 목록"을 본다면 세션과 같아진 거예요. 나쁜 것은 아니지만, 그렇다면 왜 JWT였는지 다시 물어볼 때예요.

**브라우저 어디에 둬도 공짜가 아니에요.** `localStorage`에 두면 끼어든 스크립트가 그대로 훔쳐요. `HttpOnly` 쿠키에 두면 못 읽는 대신 자동으로 붙어서 CSRF를 막아야 해요.

<a id="^p12-s04-3"></a>

### 4.3 OAuth는 허락을, OIDC는 신원을 전해요 ^p12-s04-3

![앱이 비밀값의 해시를 보내 한 번 쓰는 코드를 받고, 코드와 비밀값 원본을 보내야 토큰을 받는 순서. 코드만 훔친 사람은 거절됨](assets/cs12_코드만_훔쳐서는.svg)

"카카오로 로그인"을 만들 때 만나는 두 이름이에요.

- **OAuth 2.0은** 인가를 맡기는 약속이에요. "이 앱이 내 달력을 **읽어도 좋다**"를 비밀번호를 주지 않고 허락해요. 결과물은 **액세스 토큰**이에요.
- **OIDC(OpenID Connect)는** 그 위에 얹은 신원 확인이에요. [규격](https://openid.net/specs/openid-connect-core-1_0.html)은 스스로를 "OAuth 2.0 위의 단순한 신원 계층"이라고 불러요. 결과물은 **ID 토큰**이에요. 누가 언제 로그인했는지가 적혀 있어요.

| | 액세스 토큰 | ID 토큰 |
|---|---|---|
| 받는 이 | API 서버 | 로그인을 요청한 앱 |
| 뜻 | 이 일을 해도 좋다 | 이 사람이 로그인했다 |
| 흔한 잘못 | 이것으로 "로그인됐다"고 판단하기 | 이것을 API에 보내기 |

호텔로 비유하면 액세스 토큰은 객실 카드이고 ID 토큰은 신분증 사본이에요. 카드를 가졌다고 그 방의 손님이라는 증명은 아니에요. **객실 카드와 다른 점**은, 객실 카드는 원본이 하나지만 토큰은 **복사해도 똑같이 작동**한다는 거예요. 그래서 짧은 수명과 안전한 보관이 중요해요.

**지금 권하는 흐름은 인가 코드 방식 + PKCE예요.** 처음에는 비밀값의 해시만 보내고, 코드를 토큰으로 바꿀 때 비밀값 원본을 내요. 그래서 코드를 가로채도 토큰으로 못 바꿔요.

[RFC 9700](https://www.rfc-editor.org/rfc/rfc9700.html)은 공개된 앱에는 PKCE를 **반드시** 쓰고, 비밀번호를 앱에 직접 받는 방식은 쓰지 말고, 되돌아올 주소는 **글자까지 똑같이** 비교하라고 해요.

**OAuth 로그인을 붙여도 인가는 우리 일이에요.** 로그인 서버는 "이 사람은 U1"까지만 알려 줘요. U1이 A 지역 회원이라는 것은 돌멩이 서비스만 알아요.

<a id="^p12-s04-4"></a>

### 4.4 인증서는 상대가 진짜 그 이름인지 알려 줘요 ^p12-s04-4

![인증서 확인 다섯 경우의 결과. 정상만 통과하고, 이름이 다르거나 기간이 지났거나 중간 인증서를 안 보냈거나 믿지 않는 기관이면 거절된 표](assets/cs12_인증서_다섯_경우.svg)

**인증서(certificate)는** "이 공개 열쇠는 `rental.pebble.test`의 것이다"라는 문장에 인증 기관이 서명한 거예요. 컴퓨터는 몇몇 뿌리 기관을 미리 믿고, 서명을 따라 올라가요. 통로를 지키는 방법은 [06번 TLS](06-networking.md#^p06-s04-5)에 있어요.

> [!quote]- 명령과 실제 출력 전체: 실습용 기관으로 확인한 다섯 경우
> ```bash title="labs/12/cert.sh"
> #!/usr/bin/env bash
> # 실습용 인증 기관을 만들고, 인증서 확인이 실패하는 네 경우를 봐요. 파일은 임시 폴더에만 생겨요.
> set -euo pipefail
> dir=$(mktemp -d); trap 'rm -rf "$dir"' EXIT; cd "$dir"
> key() { openssl genpkey -algorithm EC -pkeyopt ec_paramgen_curve:P-256 -out "$1.key" 2>/dev/null; }
> issue() {  # 이름, 서명할 기관, 확장. 기간은 90일
>   key "$1"; openssl req -new -key "$1.key" -subj "/CN=$1" -out "$1.csr"
>   printf '%s\n' "$3" > "$1.ext"
>   openssl x509 -req -in "$1.csr" -CA "$2.crt" -CAkey "$2.key" -days 90 -extfile "$1.ext" -out "$1.crt" 2>/dev/null
> }
> check() { echo "$1"; shift; { openssl verify "$@" 2>&1 || true; } | grep -E "OK|^error" | sed 's/^/    /'; }
>
> key root; openssl req -x509 -new -key root.key -subj "/CN=Lab Root" -days 3650 -addext "keyUsage=critical,keyCertSign" -out root.crt
> issue middle root $'basicConstraints=critical,CA:TRUE,pathlen:0\nkeyUsage=critical,keyCertSign'
> issue rental middle $'subjectAltName=DNS:rental.pebble.test\nextendedKeyUsage=serverAuth'
>
> echo "인증서의 내용:"; openssl x509 -in rental.crt -noout -issuer -ext subjectAltName | sed 's/^/    /'
> V=(-CAfile root.crt -purpose sslserver -verify_hostname)
> check "1. 정상: 뿌리를 믿고, 중간 인증서도 받음" "${V[@]}" rental.pebble.test -untrusted middle.crt rental.crt
> check "2. 이름이 다름: bank.pebble.test에 접속했는데 이 인증서를 받음" "${V[@]}" bank.pebble.test -untrusted middle.crt rental.crt
> check "3. 갱신을 잊은 채 100일 뒤" "${V[@]}" rental.pebble.test -attime $(($(date +%s) + 100 * 86400)) -untrusted middle.crt rental.crt
> check "4. 서버가 중간 인증서를 안 보냄" "${V[@]}" rental.pebble.test rental.crt
> check "5. 이 기관을 믿지 않는 컴퓨터" -no-CAfile -no-CApath -no-CAstore -verify_hostname rental.pebble.test -untrusted middle.crt rental.crt
> ```
>
> ```text title="labs/12/cert.out"
> 인증서의 내용:
>     issuer=CN = middle
>     X509v3 Subject Alternative Name:
>         DNS:rental.pebble.test
> 1. 정상: 뿌리를 믿고, 중간 인증서도 받음
>     rental.crt: OK
> 2. 이름이 다름: bank.pebble.test에 접속했는데 이 인증서를 받음
>     error 62 at 0 depth lookup: hostname mismatch
>     error rental.crt: verification failed
> 3. 갱신을 잊은 채 100일 뒤
>     error 10 at 1 depth lookup: certificate has expired
>     error 10 at 0 depth lookup: certificate has expired
>     error rental.crt: verification failed
> 4. 서버가 중간 인증서를 안 보냄
>     error 20 at 0 depth lookup: unable to get local issuer certificate
>     error rental.crt: verification failed
> 5. 이 기관을 믿지 않는 컴퓨터
>     error 20 at 1 depth lookup: unable to get local issuer certificate
>     error rental.crt: verification failed
> ```

- **이름이 다르면** 인증서가 진짜여도 거절해요. 이름 확인을 빼면, 아무 사이트의 진짜 인증서로 우리 은행을 사칭할 수 있어요.
- **갱신을 잊는 것이** 가장 흔한 사고예요. 어느 날 갑자기 모두가 접속하지 못해요. 공개 인증서의 최대 기간은 2026년 3월 15일부터 200일, 2027년 3월 15일부터 100일, 2029년 3월 15일부터 47일로 줄어요([일정 정리](https://www.digicert.com/faq/tls-ssl-certificate-validity), [투표 결과](https://cabforum.org/2025/04/11/ballot-sc081v3-introduce-schedule-of-reducing-validity-and-data-reuse-periods/)). **사람이 달력을 보고 갱신하는 방식은 더는 안 통해요.** 자동 갱신과 만료 알림을 함께 둬요.
- **중간 인증서를 안 보낸 것이** "내 브라우저에서는 되는데 서버끼리는 안 돼요"의 흔한 정체예요. 브라우저가 중간 인증서를 알아서 구하기도 해서 가려져요.

**서버끼리도 양쪽이 인증서를 내밀 수 있어요(mTLS).** "어느 서비스가 불렀나"는 알려 주지만, **어느 사용자를 대신해서 불렀나**는 여전히 따로 전해야 해요.

<a id="^p12-s04-5"></a>

### 4.5 주소의 지역과 서버가 아는 소속을 비교해요 ^p12-s04-5

![보낸 쪽이 적은 주소의 지역 B와 서버가 세션에서 꺼낸 소속 A를 비교해 다르면 거절하고, 같으면 그 지역을 쿼리와 캐시와 이벤트에 붙여 가는 그림](assets/cs12_희망과_소속.svg)

돌멩이 서비스의 지역은 서로 남남인 고객이에요. 한 시스템을 여러 고객이 나눠 쓰는 구조를 멀티테넌시(multi-tenancy)라고 하고, 여기서 한 고객의 자료가 다른 고객에게 보이면 **서비스 전체의 신뢰**가 무너져요.

**소속은 세션이나 검증한 토큰에서만 꺼내요.** 헤더와 본문에 적힌 지역도 주소와 마찬가지로 희망일 뿐이에요.

**확인한 뒤에는 자료마다 지역을 붙여 들고 다녀요.** 쿼리, 캐시, 이벤트, 파일 이름, 로그까지요. 이 파트의 완료 과제이고, [12번 6.5 쿼리·캐시·이벤트·로그의 지역 경계](12-security.md#^p12-s06-5)에서 하나씩 확인해요.

<a id="^p12-s05"></a>

## 05 내부 동작 원리: 로그인한 U1의 요청을 서버는 어디서 멈출까요? ^p12-s05

**소속은 A인데 주소는 B라서, 둘을 비교하는 곳에서 멈춰요.**

![U1의 요청이 누구인지 확인은 통과하고 소속 A와 주소 B를 비교하는 단계에서 403으로 멈춰, 역할과 자료 확인까지 가지 않는 그림](assets/cs12_멈추는_곳.svg)

- 거절 시험은 익명이 아니라 로그인한 다른 사람으로 해요.
- 서명이 맞아도 받는 이가 나인지까지 확인해요.
- 값은 이어 붙이지 말고 파라미터로 넘겨요.

<a id="^p12-s05-1"></a>

### 5.1 거절 시험은 로그인한 다른 사람으로 해요 (완료 과제) ^p12-s05-1

![A 회원 U1과 B 담당자가 A 지역과 B 지역에서 네 가지 일을 할 때의 허용표. 로그인만 보는 서버에서 뚫린 11칸이 빨간색으로 표시됨](assets/cs12_뚫리는_칸.svg)

그림은 남의 지역(T5) 시험을 넓혀, 역할과 지역의 모든 조합을 실제 HTTP 요청으로 보낸 결과예요. 공개된 대여소 보기까지 합친 30칸 중 11칸이 "로그인했는지만 보는" 서버에서 뚫렸어요.

| 서버가 묻는 것 | 어디서 읽나 | U1이 B를 요청하면 |
|---|---|---|
| 누구인가요? | 세션 `s-u1`과 서버의 기록 | U1, A 지역, 회원 |
| 어느 지역을 원하나요? | 주소 | B |
| 소속과 같나요? | 둘을 비교 | **달라서 `403`** |
| 이 일을 해도 되나요? | 역할의 허용 목록 | 여기까지 안 와요 |
| 이 자료를 다뤄도 되나요? | DB의 조건 `tenant_id = 'A'` | 여기까지 안 와요 |

**코드: 누구인지, 어느 지역인지, 무슨 일인지 차례로 묻기**

```java title="labs/12/Access.java#policy"
enum Action { VIEW_STATIONS, VIEW_BIKE, RENT, VIEW_APPROVALS, EDIT_POLICY }
record User(String id, String region, Set<Action> allowed) {}

static final Set<Action> PUBLIC = Set.of(Action.VIEW_STATIONS);
static final Set<Action> MEMBER = Set.of(Action.VIEW_BIKE, Action.RENT);
static final Set<Action> MANAGER = Set.of(Action.VIEW_BIKE, Action.VIEW_APPROVALS, Action.EDIT_POLICY);

/** user는 서버의 세션에서 꺼낸 값이고, region은 주소에 적힌 값이에요. */
static int decide(User user, Action action, String region) {
    if (PUBLIC.contains(action)) return 200;
    if (user == null) return 401;                          // 누구인지 몰라요
    if (!user.region().equals(region)) return 403;         // 누구인지는 알지만 이 지역은 안 돼요
    if (!user.allowed().contains(action)) return 403;      // 이 지역이지만 이 일은 안 돼요
    return action == Action.RENT ? 201 : 200;
}
```

> [!quote]- 실제 출력 전체: 익명, A 회원, B 담당자의 모든 조합
> ```text title="labs/12/Access.out"
> 지역 | 하려는 일            | 익명 | A 회원 U1 | B 담당자 MB
> A | 대여소 보기 (공개) | 200 | 200 | 200 |
> A | 자전거 상태 보기 | 401 | 200 | 403 (로그인만 보면 200) |
> A | 대여 승인 | 401 | 201 | 403 (로그인만 보면 201) |
> A | 승인 기록 보기 | 401 | 403 (로그인만 보면 200) | 403 (로그인만 보면 200) |
> A | 정책 고치기 | 401 | 403 (로그인만 보면 200) | 403 (로그인만 보면 200) |
> B | 대여소 보기 (공개) | 200 | 200 | 200 |
> B | 자전거 상태 보기 | 401 | 403 (로그인만 보면 200) | 200 |
> B | 대여 승인 | 401 | 403 (로그인만 보면 201) | 403 (로그인만 보면 201) |
> B | 승인 기록 보기 | 401 | 403 (로그인만 보면 200) | 200 |
> B | 정책 고치기 | 401 | 403 (로그인만 보면 200) | 200 |
>
> 로그인만 보는 서버에서 뚫린 칸: 11개
> T5  U1이 B 지역 B17을 승인 요청: 403
> T5' 헤더에 X-Region: A 를 붙여도:  403
> ```

- **B 담당자도 B에서 대여를 승인받지 못해요(403).** 담당자가 회원보다 "높은" 사람이라고 모든 것을 할 수 있지는 않아요. 역할은 계단이 아니라 **서로 다른 열쇠 꾸러미**예요.
- **`X-Region: A` 헤더를 붙여도 거절돼요.** 서버가 그 헤더를 근거로 쓰지 않으니까요. 반대로 이런 헤더를 믿는 서버라면 한 줄로 뚫려요.
- **로그인만 보는 서버도 익명은 모두 막아요.** "로그인 안 하면 401"만 시험했다면 완벽해 보였을 거예요.

이 표를 시험으로 만들어 두면, 새 API를 추가하고 규칙을 빠뜨렸을 때 바로 드러나요.

<a id="^p12-s05-2"></a>

### 5.2 서명이 맞아도 확인할 것이 더 있어요 ^p12-s05-2

![통계 API용 토큰이 서명 방식, 서명, 종류, 발급자 확인을 통과하고 받는 이가 stats-api라 거절되며, 기간과 권한 확인까지 가지 않는 순서](assets/cs12_토큰_확인_순서.svg)

| 확인 | 빠뜨리면 |
|---|---|
| 서명 방식: **서버가 정한 목록**에 있나 | 토큰이 스스로 "서명 없음"이라고 적으면 통과 |
| 서명: 내가 믿는 열쇠로 맞나 | 아무나 만든 토큰을 믿음 |
| 종류(`typ`)가 맞나 | 로그인 확인용 토큰이 API에서 통함 |
| 발급자(`iss`)가 맞나 | 다른 로그인 서버의 토큰을 믿음 |
| 받는 이(`aud`)가 나인가 | 통계용 토큰으로 대여를 승인 |
| 기간(`exp`, `nbf`) 안인가 | 옛날에 훔친 토큰이 영원히 통함 |
| 권한: 그래서 **이 일을 해도 되나** | 토큰은 진짜인데 남의 지역을 만짐([남의 지역 요청이 거절되는 과정](12-security.md#^p12-s05-1)) |

**코드: 서명 방식, 종류, 발급자, 받는 이를 서버가 정하기**

```java title="labs/12/Token.java#verifier"
static ConfigurableJWTProcessor<SecurityContext> verifier(JWKSet trustedKeys) {
    var processor = new DefaultJWTProcessor<SecurityContext>();
    processor.setJWSTypeVerifier(new DefaultJOSEObjectTypeVerifier<>(new JOSEObjectType("at+jwt")));
    processor.setJWSKeySelector(new JWSVerificationKeySelector<>(
        JWSAlgorithm.ES256, new ImmutableJWKSet<>(trustedKeys)));          // 방식은 서버가 정해요
    processor.setJWTClaimsSetVerifier(new DefaultJWTClaimsVerifier<>(
        AUDIENCE, new JWTClaimsSet.Builder().issuer(ISSUER).build(),       // 받는 이와 발급자
        Set.of("sub", "exp", "region")));                                  // 꼭 있어야 하는 것
    return processor;
}
```

**서명 방식을 토큰이 말하는 대로 따르면 안 돼요.** 토큰의 머리말에는 `alg`(어떤 방식으로 서명했는지)가 적혀 있는데, 이것도 **보낸 사람이 쓴 글**이에요. [RFC 8725](https://datatracker.ietf.org/doc/html/rfc8725)는 라이브러리가 허용할 방식을 부르는 쪽이 정할 수 있어야 한다고 해요. 위 코드에서는 `ES256`으로 못 박았어요.

**`kid`도 어느 열쇠인지 알려 주는 쪽지일 뿐이에요.** 모르는 사람이 같은 `kid`를 적고 서명한 토큰은 열쇠가 달라서 거절됐어요([JWT](#^p12-s04-2)의 기록).

<a id="^p12-s05-3"></a>

### 5.3 값은 이어 붙이지 말고 파라미터로 넘겨요 ^p12-s05-3

![x 따옴표 or 1=1이라는 입력을 SQL에 이어 붙이면 B 지역까지 3행이 나오고, 파라미터로 넘기면 0행인 결과](assets/cs12_글자가_문장이_되면.svg)

> [!quote]- 코드와 실제 출력 전체: 이어 붙이기와 파라미터
> ```java title="labs/12/Binding.java"
> import java.sql.*;
> import java.util.*;
>
> /** 값을 글자로 이어 붙일 때와 파라미터로 넘길 때, DB가 받는 문장이 어떻게 다른지 봐요. 내 컴퓨터의 실습 DB에만 쓰세요. */
> public class Binding {
>     static final Set<String> SORTABLE = Set.of("bike_id", "status");
>
>     static int count(ResultSet rs) throws SQLException { int n = 0; while (rs.next()) n++; return n; }
>
>     public static void main(String[] args) throws Exception {
>         String url = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab");
>         try (Connection c = DriverManager.getConnection(url, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab"));
>              Statement s = c.createStatement()) {
>             s.execute("create temp table bike (tenant_id text, bike_id text, status text)");
>             s.execute("insert into bike values ('A','B17','AVAILABLE'), ('A','B18','AVAILABLE'), ('B','B17','AVAILABLE')");
>
>             for (String input : List.of("B17", "x' or '1'='1")) {
>                 String sql = "select * from bike where tenant_id = 'A' and bike_id = '" + input + "'";
>                 System.out.println("입력: " + input);
>                 System.out.println("  이어 붙인 문장: " + sql);
>                 System.out.println("  이어 붙이면   : " + count(s.executeQuery(sql)) + "행");
>                 try (PreparedStatement p = c.prepareStatement("select * from bike where tenant_id = ? and bike_id = ?")) {
>                     p.setString(1, "A");
>                     p.setString(2, input);
>                     System.out.println("  파라미터로    : " + count(p.executeQuery()) + "행");
>                 }
>             }
>
>             String sort = "status; drop table bike";
>             System.out.println("정렬 기준은 파라미터로 못 넘겨요. 허용 목록에 있나? " + SORTABLE.contains(sort));
>         }
>     }
> }
> ```
>
> ```text title="labs/12/Binding.out"
> 입력: B17
>   이어 붙인 문장: select * from bike where tenant_id = 'A' and bike_id = 'B17'
>   이어 붙이면   : 1행
>   파라미터로    : 1행
> 입력: x' or '1'='1
>   이어 붙인 문장: select * from bike where tenant_id = 'A' and bike_id = 'x' or '1'='1'
>   이어 붙이면   : 3행
>   파라미터로    : 0행
> 정렬 기준은 파라미터로 못 넘겨요. 허용 목록에 있나? false
> ```

`'1'='1'`은 언제나 참이라 `tenant_id = 'A'`까지 함께 무너져요. 지역 경계를 아무리 잘 지켜도 이 한 줄이면 끝이에요.

**파라미터로 넘기면 DB는 문장의 뼈대를 먼저 정하고,** 값은 나중에 빈칸에 넣어요. 값이 무엇이든 뼈대를 바꿀 수 없어요.

**코드: 값을 빈칸에 넣기**

```java title="labs/12/Binding.java#bind"
try (PreparedStatement p = c.prepareStatement("select * from bike where tenant_id = ? and bike_id = ?")) {
    p.setString(1, "A");
    p.setString(2, input);
    System.out.println("  파라미터로    : " + count(p.executeQuery()) + "행");
}
```

**특수문자를 지우는 방법으로는 못 막아요.** 어떤 글자가 위험한지는 DB와 인코딩과 자리에 따라 달라요. 하나만 빠뜨려도 뚫리고, 이름이 `O'Brien`인 사람은 가입을 못 해요. **섞은 뒤에 고르는 것이 아니라, 처음부터 섞지 않는 것**이 답이에요.

**표 이름, 열 이름, 정렬 방향은 파라미터로 못 넘겨요.** 허용 목록에서 골라요. JPA의 JPQL도 글자를 이어 붙이면 똑같이 뚫려요.

<a id="^p12-s06"></a>

## 06 심화 개념: 문 앞에서 확인했는데 왜 남의 지역이 보일까요? ^p12-s06

**안에서 쿼리, 캐시, 이벤트, 로그로 넘어갈 때 지역을 잃어버렸기 때문이에요.**

![지역을 확인하고 들어온 요청이 쿼리, 캐시, 이벤트, 로그로 넘어갈 때 지역을 빠뜨리면 다른 지역의 자료가 섞이는 네 곳의 그림](assets/cs12_안에서_잃는_네_곳.svg)

- XSS는 저장할 때가 아니라 내보낼 때 막아요.
- CSRF는 쿠키가 자동으로 붙어서 생겨요.
- 두 지역에 같은 번호를 두고 시험해야 지역이 빠진 것이 보여요.

웹 화면을 만든다면 [XSS](#^p12-s06-1)와 [CSRF](#^p12-s06-2), 서버를 운영한다면 [열쇠 교체](#^p12-s06-3)와 [로그](#^p12-s06-4), 여러 고객이 쓰는 서비스라면 [지역 경계](#^p12-s06-5)가 중요해요.

<a id="^p12-s06-1"></a>

### 6.1 XSS는 내보내는 자리에서 막아요 ^p12-s06-1

![스크립트가 든 메모를 그대로 넣으면 실행되고, HTML 인코딩을 하거나 CSP를 켜면 실행되지 않은 결과](assets/cs12_메모가_스크립트로.svg)

**XSS(cross-site scripting)는** 누군가 적은 글이 다른 사람의 브라우저에서 **스크립트로 실행되는** 거예요. SQL 대신 HTML일 뿐, 자료가 코드의 자리에 섞인 것([파라미터 바인딩](#^p12-s05-3))과 뿌리가 같아요. 회원이 메모에 `<img src=x onerror="…">`라고 적었어요.

> [!quote]- 서버 코드와 실제 출력 전체: Chrome으로 확인한 XSS와 CSRF
> ```java title="labs/12/Web.java"
> import com.sun.net.httpserver.*;
> import java.net.InetSocketAddress;
> import java.nio.charset.StandardCharsets;
> import java.util.*;
>
> /** 사이트 두 개를 내 컴퓨터에 띄워요. localhost:8081은 대여 사이트, 127.0.0.1:8082는 남의 사이트예요. */
> public class Web {
>     static String html(String s) {                       // HTML 글자 자리에 넣을 때의 인코딩
>         return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
>     }
>
>     static boolean sameSite(Headers h) {
>         String site = h.getFirst("Sec-Fetch-Site");      // 브라우저가 붙이고, 페이지의 스크립트는 못 바꿔요
>         if (site != null) return site.equals("same-origin");
>         return "http://localhost:8081".equals(h.getFirst("Origin"));   // 이 헤더가 없는 옛 브라우저
>     }
>
>     static void send(HttpExchange ex, int status, String body, String... headers) throws java.io.IOException {
>         byte[] b = ("<!doctype html><meta charset=utf-8>" + body).getBytes(StandardCharsets.UTF_8);
>         ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
>         for (int i = 0; i < headers.length; i += 2) ex.getResponseHeaders().add(headers[i], headers[i + 1]);
>         ex.sendResponseHeaders(status, b.length);
>         ex.getResponseBody().write(b);
>         ex.close();
>     }
>
>     public static void main(String[] args) throws Exception {
>         HttpServer rental = HttpServer.create(new InetSocketAddress("127.0.0.1", 8081), 0);
>         rental.createContext("/login", ex -> send(ex, 200, "로그인함",
>             "Set-Cookie", "strict=1; Path=/; HttpOnly; Max-Age=3600; SameSite=Strict",
>             "Set-Cookie", "lax=1; Path=/; HttpOnly; Max-Age=3600; SameSite=Lax",
>             "Set-Cookie", "none=1; Path=/; HttpOnly; Max-Age=3600; SameSite=None; Secure"));
>         rental.createContext("/return", ex -> {
>             Headers h = ex.getRequestHeaders();
>             ex.getRequestBody().readAllBytes();
>             System.out.println(ex.getRequestMethod() + " /return  쿠키: " + h.getFirst("Cookie") + "  Sec-Fetch-Site: " + h.getFirst("Sec-Fetch-Site")
>                 + "  Origin: " + Objects.requireNonNullElse(h.getFirst("Origin"), "없음") + "  → " + (sameSite(h) ? "처리" : "403 거절"));
>             send(ex, sameSite(h) ? 200 : 403, "끝");
>         });
>         rental.createContext("/mypage", ex -> send(ex, 200, "<form id=f method=post action=/return></form><script>document.forms[0].submit()</script>"));
>         String memo = "<img src=x onerror=\"document.title='스크립트가 실행됨'\">";     // 회원이 메모에 적은 글
>         rental.createContext("/memo", ex -> {
>             String q = Objects.requireNonNullElse(ex.getRequestURI().getQuery(), "");
>             String shown = q.contains("safe") ? html(memo) : memo;
>             String[] csp = q.contains("csp") ? new String[] {"Content-Security-Policy", "default-src 'self'"} : new String[0];
>             send(ex, 200, "<title>메모</title><p>" + shown + "</p>", csp);
>         });
>         HttpServer other = HttpServer.create(new InetSocketAddress("127.0.0.1", 8082), 0);
>         other.createContext("/post", ex -> send(ex, 200,
>             "<form method=post action=http://localhost:8081/return></form><script>document.forms[0].submit()</script>"));
>         other.createContext("/link", ex -> send(ex, 200, "<script>location='http://localhost:8081/return'</script>"));
>         rental.start(); other.start();
>         System.out.println("준비됨");
>     }
> }
> ```
>
> ```bash title="labs/12/web.sh"
> #!/usr/bin/env bash
> # 진짜 Chrome을 화면 없이 띄워 XSS와 CSRF를 확인해요. 다른 이름이면 CHROME 변수로 바꿔요.
> set -euo pipefail
> CHROME=${CHROME:-google-chrome}; dir=$(mktemp -d); log=$dir/server.log
> java Web.java > "$log" & server=$!
> trap 'kill $server; rm -rf "$dir"' EXIT
> until grep -q 준비됨 "$log"; do sleep 0.2; done
> open() { timeout 40 "$CHROME" --headless=new --no-sandbox --disable-gpu --user-data-dir="$dir/profile" --virtual-time-budget=2000 --dump-dom "$1" 2>/dev/null; }
> title() { open "$1" | grep -o '<title>[^<]*' | sed 's/<title>//'; }
>
> echo "[XSS] 회원 메모를 보여 주는 화면의 제목"
> echo "  그대로 넣으면       : $(title http://localhost:8081/memo)"
> echo "  HTML 인코딩하면     : $(title 'http://localhost:8081/memo?safe')"
> echo "  그대로 + CSP만 켜면 : $(title 'http://localhost:8081/memo?csp')"
>
> echo "[CSRF] 로그인한 뒤, 서버가 받은 요청"
> open http://localhost:8081/login > /dev/null
> for u in http://localhost:8081/mypage http://127.0.0.1:8082/post http://127.0.0.1:8082/link; do
>   open "$u" > /dev/null; echo "  $u 를 열면"; echo "    $(tail -1 "$log")"
> done
> ```
>
> ```text title="labs/12/web.out"
> [XSS] 회원 메모를 보여 주는 화면의 제목
>   그대로 넣으면       : 스크립트가 실행됨
>   HTML 인코딩하면     : 메모
>   그대로 + CSP만 켜면 : 메모
> [CSRF] 로그인한 뒤, 서버가 받은 요청
>   http://localhost:8081/mypage 를 열면
>     POST /return  쿠키: strict=1; lax=1; none=1  Sec-Fetch-Site: same-origin  Origin: http://localhost:8081  → 처리
>   http://127.0.0.1:8082/post 를 열면
>     POST /return  쿠키: none=1  Sec-Fetch-Site: cross-site  Origin: http://127.0.0.1:8082  → 403 거절
>   http://127.0.0.1:8082/link 를 열면
>     GET /return  쿠키: lax=1; none=1  Sec-Fetch-Site: cross-site  Origin: 없음  → 403 거절
> ```

**실험에서는 제목만 바꿨지만, 담당자의 권한으로 정책을 고치는 요청을 보낼 수도 있어요.** `HttpOnly`라서 쿠키를 못 읽어도, **그 화면 안에서 요청을 보내는 것**은 막지 못해요.

**막는 자리는 저장할 때가 아니라 내보낼 때예요.** 어떤 글자가 위험한지는 **넣을 자리**가 정하니까요.

| 넣을 자리 | 위험한 글자 | 방법 |
|---|---|---|
| HTML 글자 | `<`, `&` | HTML 인코딩 |
| 속성 값 | `"`, `'` | 따옴표로 감싸고 HTML 인코딩 |
| 주소(`href`) | `javascript:`로 시작 | `https:`만 허용 |
| 스크립트 안 | 거의 전부 | 넣지 않아요. 데이터 속성에 두고 읽어요 |

직접 만든 인코딩 함수 대신 **화면 도구의 기본 동작**을 쓰세요. React의 `{memo}`나 Thymeleaf의 `th:text`는 알아서 인코딩해요. `dangerouslySetInnerHTML`, `th:utext`, `innerHTML`은 이 보호를 **끄는** 버튼이에요. 서식 있는 글을 꼭 보여 줘야 하면 검증된 정화 라이브러리를 거쳐요.

**CSP(Content-Security-Policy)는** 두 번째 안전망이에요. 허락하지 않은 스크립트는 실행하지 말라고 브라우저에 알려요. 인코딩을 빠뜨린 것도 막아 줬지만, 인코딩을 대신하지는 못해요. 허용 범위가 넓으면 그대로 뚫려요.

<a id="^p12-s06-2"></a>

### 6.2 CSRF는 쿠키가 자동으로 붙어서 생겨요 ^p12-s06-2

![SameSite가 Strict, Lax, None인 쿠키가 우리 사이트의 폼, 남의 사이트의 자동 폼, 남의 사이트의 링크 이동에서 붙는지 Chrome으로 확인한 표](assets/cs12_쿠키가_붙는_때.svg)

**CSRF(cross-site request forgery)는** 남의 사이트가 **내 브라우저를 시켜** 요청을 보내게 하는 거예요. 쿠키는 자동으로 붙으니, 서버에는 내가 보낸 것처럼 보여요. 공격자는 쿠키를 읽지 못해요. **읽을 필요가 없어요.**

**상태를 바꾸는 `GET`을 만들면 링크 하나로 뚫려요.** `Lax`는 링크로 온 `GET`에 쿠키를 붙이니까요. [06번 4.6 HTTP 의미론](06-networking.md#^p06-s04-6)에서 "GET은 안전해야 한다"고 한 약속이 보안의 전제이기도 해요.

**이 순서로 막아요.**

1. 쓰는 프레임워크의 CSRF 보호를 **켜 둬요.** Spring Security는 기본으로 켜져 있어요. 오류가 난다고 끄는 설정(`csrf.disable()`)부터 적지 마세요.
2. 상태를 바꾸는 일은 `GET`으로 만들지 않아요.
3. 서버가 **어디서 시작된 요청인지** 확인해요. 추측 못 할 토큰을 폼에 넣거나, 브라우저가 붙이는 `Sec-Fetch-Site`와 `Origin`을 봐요.
4. `SameSite`를 명시해요. [OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html)는 이것을 **보조 수단**으로 봐요.

**코드: 어디서 시작된 요청인지 확인하기**

```java title="labs/12/Web.java#csrf"
static boolean sameSite(Headers h) {
    String site = h.getFirst("Sec-Fetch-Site");      // 브라우저가 붙이고, 페이지의 스크립트는 못 바꿔요
    if (site != null) return site.equals("same-origin");
    return "http://localhost:8081".equals(h.getFirst("Origin"));   // 이 헤더가 없는 옛 브라우저
}
```

**`Authorization: Bearer …` 헤더로만 인증하는 API라면** 브라우저가 자동으로 붙이지 않으니 CSRF의 전제가 없어요. 이 판단의 근거는 "JWT라서"가 아니라 "**자동으로 안 붙어서**"예요. JWT를 쿠키에 담으면 다시 필요해요. 그리고 **XSS가 있으면 CSRF 방어는 모두 소용없어요.** 우리 사이트 안에서 보내는 요청이 되니까요.

<a id="^p12-s06-3"></a>

### 6.3 열쇠는 새것과 옛것을 겹쳐 두고 바꿔요 ^p12-s06-3

![새 열쇠를 먼저 알리고, 새 열쇠로 서명을 시작하고, 옛 토큰이 모두 만료되면 옛 열쇠를 빼서 두 열쇠를 함께 믿는 기간을 두는 시간표](assets/cs12_열쇠를_겹쳐_두는_동안.svg)

DB 비밀번호, 서명 열쇠, 외부 API 열쇠를 **비밀(secret)이라고** 불러요.

- **코드와 Git에 넣지 않아요.** 지워도 기록에 남아요. 올렸다면 지우는 것이 아니라 **바꾸는 것**이 먼저예요.
- **이미지와 로그에도 넣지 않아요.** 빌드할 때 넣은 값은 이미지의 층에 남아요.
- **나눠요.** 개발과 운영의 비밀을 다르게, 서비스마다 다르게 둬요.
- **바꿀 수 있게 만들어요.** 바꿔 본 적 없는 열쇠는 사고가 난 날 바꿀 수 없어요.

**순서가 바뀌면 사고예요.** 새 열쇠를 알리기 전에 서명부터 하면 새 토큰을 모르는 서버가 거절해요. 옛 토큰이 만료되기 전에 옛 열쇠를 빼면 로그인한 사람들이 쫓겨나요. [10번 5.4 호환성을 지키는 변경](10-software-engineering.md#^p10-s05-4)의 넓히고, 옮기고, 좁히기와 같은 생각이에요.

**단, 열쇠가 새어 나갔을 때는 기다리지 않고 바로 빼요.** 모두가 다시 로그인하는 편이 나아요.

<a id="^p12-s06-4"></a>

### 6.4 로그는 가장 자주 잊는 유출 경로예요 ^p12-s06-4

![자전거 번호에 줄바꿈과 가짜 승인 기록을 넣었을 때 그대로 적으면 승인 줄이 따로 생기고, 제어 문자를 바꾸면 한 줄로 남는 비교](assets/cs12_가짜_로그_줄.svg)

**가장 안전한 개인정보는 갖고 있지 않은 개인정보예요.** 개인정보 보호법 제3조도 목적에 필요한 범위에서 **최소한의 개인정보만** 수집하라고 해요. 대여 승인에 생년월일이 필요한가요? 14세 이상인지만 필요하다면 그 결과만 두면 돼요. 보관 기간을 정하고, 지나면 실제로 지워요. 백업과 통계용 복사본에도요. 이동 기록은 이름이 없어도 집과 직장이 드러나서 특히 조심해요.

**DB는 꽁꽁 잠그고 로그는 모두가 봐요.**

| 적지 않는 것 | 대신 적는 것 |
|---|---|
| 비밀번호, 액세스 토큰, 세션 번호 | 아무것도, 또는 이어 볼 수 있는 짧은 지문 |
| 요청 본문 전체 | 필요한 항목만 골라서 |
| 이름, 전화번호 | 내부 사용자 번호 |
| DB 접속 문자열 | 어느 DB인지 이름만 |

> [!quote]- 코드와 실제 출력 전체: 캐시, 이벤트, 로그의 지역 경계
> ```java title="labs/12/Boundary.java"
> import java.nio.charset.StandardCharsets;
> import java.security.*;
> import java.util.*;
> import java.util.function.*;
>
> /** 요청 하나가 끝난 뒤에도 지역 경계가 남는지, 캐시 키·이벤트·로그에서 다시 확인해요. */
> public class Boundary {
>     record Bike(String region, String id, String state) {}
>     static final List<Bike> DB = List.of(new Bike("A", "B17", "HELD"), new Bike("B", "B17", "AVAILABLE"));
>     static Bike load(String region, String id) {
>         return DB.stream().filter(b -> b.region().equals(region) && b.id().equals(id)).findFirst().orElseThrow();
>     }
>
>     static Bike read(Map<String, Bike> cache, BiFunction<String, String, String> key, String region, String id) {
>         return cache.computeIfAbsent(key.apply(region, id), k -> load(region, id));
>     }
>
>     record BikeHeld(String eventId, String region, String bikeId, String approvalId) {}     // 지역이 이벤트에 들어 있어요
>
>     static String consume(String myRegion, BikeHeld e) {
>         if (e.region() == null) return "격리: 지역이 없는 이벤트";                              // 추측하지 않아요
>         if (!e.region().equals(myRegion)) return "무시: " + e.region() + " 지역의 일";
>         return "처리: " + e.region() + "/" + e.bikeId() + " 지도에서 빼기";
>     }
>
>     static String safe(String value) {                                 // 줄바꿈을 지워 가짜 로그 줄을 막아요
>         String one = value.replaceAll("\\p{Cntrl}", "_");
>         return one.length() > 40 ? one.substring(0, 40) + "…" : one;
>     }
>     static String fingerprint(String session) throws Exception {       // 같은 세션인지만 알 수 있어요
>         byte[] h = MessageDigest.getInstance("SHA-256").digest(session.getBytes(StandardCharsets.UTF_8));
>         return HexFormat.of().formatHex(h, 0, 4);
>     }
>     static String logLine(String region, String userId, String session, String bikeId, int status) throws Exception {
>         return "event=rental_denied region=" + region + " user=" + userId + " session=" + fingerprint(session)
>             + " bike=" + safe(bikeId) + " status=" + status;
>     }
>
>     public static void main(String[] args) throws Exception {
>         System.out.println("[캐시] A의 B17은 HELD, B의 B17은 AVAILABLE. A가 먼저 읽고 B가 읽어요");
>         Map<String, Bike> c1 = new HashMap<>(), c2 = new HashMap<>();
>         for (String r : List.of("A", "B")) System.out.println("  키가 자전거 번호뿐: " + r + " 지역이 본 것 " + read(c1, (x, id) -> id, r, "B17"));
>         for (String r : List.of("A", "B")) System.out.println("  키에 지역 포함    : " + r + " 지역이 본 것 " + read(c2, (x, id) -> x + ":" + id, r, "B17"));
>
>         System.out.println("[이벤트] A 지역의 지도를 만드는 소비자");
>         for (BikeHeld e : List.of(new BikeHeld("e1", "A", "B17", "R1"), new BikeHeld("e2", "B", "B17", "R9"), new BikeHeld("e3", null, "B17", "R7")))
>             System.out.println("  " + e.eventId() + " " + consume("A", e));
>
>         System.out.println("[로그]");
>         String attack = "B17\nevent=rental_approved region=B user=ADMIN status=201";
>         System.out.println("  그대로 적으면:");
>         System.out.println("event=rental_denied region=B user=U1 session=s-9f2c81d0a7 bike=" + attack + " status=403");
>         System.out.println("  고친 뒤:");
>         System.out.println(logLine("B", "U1", "s-9f2c81d0a7", attack, 403));
>     }
> }
> ```
>
> ```text title="labs/12/Boundary.out"
> [캐시] A의 B17은 HELD, B의 B17은 AVAILABLE. A가 먼저 읽고 B가 읽어요
>   키가 자전거 번호뿐: A 지역이 본 것 Bike[region=A, id=B17, state=HELD]
>   키가 자전거 번호뿐: B 지역이 본 것 Bike[region=A, id=B17, state=HELD]
>   키에 지역 포함    : A 지역이 본 것 Bike[region=A, id=B17, state=HELD]
>   키에 지역 포함    : B 지역이 본 것 Bike[region=B, id=B17, state=AVAILABLE]
> [이벤트] A 지역의 지도를 만드는 소비자
>   e1 처리: A/B17 지도에서 빼기
>   e2 무시: B 지역의 일
>   e3 격리: 지역이 없는 이벤트
> [로그]
>   그대로 적으면:
> event=rental_denied region=B user=U1 session=s-9f2c81d0a7 bike=B17
> event=rental_approved region=B user=ADMIN status=201 status=403
>   고친 뒤:
> event=rental_denied region=B user=U1 session=1d444f83 bike=B17_event=rental_approved region=B user=… status=403
> ```

**남이 적은 값의 줄바꿈을 그대로 두면 로그를 위조할 수 있어요.** 사고를 조사하는 사람이 속아요. 줄바꿈 같은 제어 문자를 바꾸고 길이를 제한하거나, 한 사건을 JSON 하나로 적어요. [OWASP의 로그 안내](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html)에 적지 말아야 할 것의 목록이 있어요.

**적어야 하는 것도 있어요.** 로그인 실패, **거절된 접근**, 권한 변경이에요. 남의 지역을 요청한 403이 한 사용자에게서 갑자기 수백 건 나온다면 누군가 문을 하나씩 두드리는 중이에요.

<a id="^p12-s06-5"></a>

### 6.5 지역은 쿼리, 캐시, 이벤트, 로그까지 따라다녀야 해요 (완료 과제) ^p12-s06-5

![지역 조건을 빠뜨린 갱신은 두 지역의 B17을 바꾸고, 지역을 넣으면 한 행만, 행 수준 보안을 켜면 빠뜨린 문장도 한 행만 바꾸는 결과](assets/cs12_지역을_빠뜨린_문장.svg)

> [!quote]- SQL과 실제 출력 전체: 지역 조건과 행 수준 보안
> ```sql title="labs/12/rls.sql"
> -- 지역 경계를 DB에서 한 번 더 지켜요. 실습용 스키마 guard12를 만들고 끝나면 지워요.
> drop schema if exists guard12 cascade; create schema guard12; set search_path = guard12;
> create table bike (tenant_id text, bike_id text, status text, primary key (tenant_id, bike_id));
> insert into bike values ('A','B17','AVAILABLE'), ('A','B18','AVAILABLE'), ('B','B17','AVAILABLE');
>
> \echo [1] 조건에서 지역을 빠뜨린 갱신
> begin; update bike set status = 'HELD' where bike_id = 'B17'; select * from bike order by 1, 2; rollback;
>
> \echo [2] 지역을 넣은 갱신
> begin; update bike set status = 'HELD' where tenant_id = 'A' and bike_id = 'B17'; rollback;
>
> \echo [3] 행 수준 보안을 켜고, 앱 전용 역할로 지역을 빠뜨린 똑같은 문장을 실행
> create role rental_app nologin; grant usage on schema guard12 to rental_app; grant select, update on bike to rental_app;
> alter table bike enable row level security;
> create policy same_region on bike
>   using (tenant_id = current_setting('app.region', true));
> begin; set local role rental_app; set local app.region = 'A';
> update bike set status = 'HELD' where bike_id = 'B17'; select * from bike order by 1, 2; rollback;
>
> \echo [4] 지역을 정하는 것을 잊으면
> begin; set local role rental_app; select count(*) as 보이는_행 from bike; rollback;
>
> \echo [5] 표의 주인이나 관리자로 접속하면 정책을 건너뛰어요
> begin; set local app.region = 'A'; select count(*) as 보이는_행 from bike; rollback;
>
> drop schema guard12 cascade; drop role rental_app;
> ```
>
> ```text title="labs/12/rls.out"
> [1] 조건에서 지역을 빠뜨린 갱신
> UPDATE 2
>  tenant_id | bike_id |  status
> -----------+---------+-----------
>  A         | B17     | HELD
>  A         | B18     | AVAILABLE
>  B         | B17     | HELD
> (3 rows)
>
> [2] 지역을 넣은 갱신
> UPDATE 1
> [3] 행 수준 보안을 켜고, 앱 전용 역할로 지역을 빠뜨린 똑같은 문장을 실행
> UPDATE 1
>  tenant_id | bike_id |  status
> -----------+---------+-----------
>  A         | B17     | HELD
>  A         | B18     | AVAILABLE
> (2 rows)
>
> [4] 지역을 정하는 것을 잊으면
>  보이는_행
> -----------
>          0
> (1 row)
>
> [5] 표의 주인이나 관리자로 접속하면 정책을 건너뛰어요
>  보이는_행
> -----------
>          3
> (1 row)
> ```

**쿼리에서 지역을 빠뜨려도 오류가 안 나요.** `UPDATE 2`라는 숫자만 이상해요. 그래서 조건부 갱신 뒤에 **바뀐 행이 정확히 1인지** 보는 것이 여기서도 도움이 돼요.

**사람은 언젠가 조건을 빠뜨리니 DB에 두 번째 문을 둬요.** PostgreSQL의 **행 수준 보안(row-level security)은** 모든 문장에 지역 조건을 자동으로 붙여요.

**SQL: 모든 문장에 지역 조건을 자동으로 붙이기**

```sql title="labs/12/rls.sql#rls"
alter table bike enable row level security;
create policy same_region on bike
  using (tenant_id = current_setting('app.region', true));
```

지역 설정을 잊으면 아무 행도 안 보였어요. 잊었을 때 닫히는 쪽이에요.

**표의 주인이나 관리자로 접속하면 정책을 건너뛰어요.** 앱을 관리자 계정으로 돌리면 켜 놓고도 아무 효과가 없어요. 커넥션 풀을 쓰면 앞사람의 설정이 남지 않도록 트랜잭션마다 `set local`로 정해요.

![B 지역의 B17은 AVAILABLE인데, 캐시 키가 자전거 번호뿐이면 A 지역이 먼저 읽은 HELD를 받고 지역을 넣으면 제 값을 받은 결과](assets/cs12_캐시_키의_지역.svg)

**캐시 키는 답을 바꾸는 모든 것을 담아야 해요.** 지역, 그리고 개인별 답이라면 사용자까지요.

**이벤트에는 지역을 꼭 적어요.** 요청이 끝나면 세션도 사라져요. 나중에 이벤트를 받는 쪽은 "누구의 일인가"를 **이벤트 안에서만** 알 수 있어요. 지역이 비어 있으면 기본값으로 A를 넣지 말고 **격리해요.** 추측은 조용한 유출이 돼요.

**로그의 모든 줄에도 지역을 적어요.** 담당자에게 로그 화면을 열어 준다면 로그도 지역으로 걸러야 하니까요.

| 곳 | 경계를 잃는 모습 | 확인하는 시험 |
|---|---|---|
| 쿼리 | 번호만으로 찾거나 바꿈 | 두 지역에 **같은 번호 B17**을 두고 한쪽만 바뀌는지 |
| 캐시 | 키에 지역이 없음 | A가 읽은 직후 B가 읽기 |
| 이벤트 | 지역이 없거나 추측함 | 지역을 뺀 이벤트가 격리되는지 |
| 로그·파일·백업 | 모든 지역이 한곳에 | B 담당자로 A의 로그 찾기 |

**시험 자료의 A/B17과 B/B17은 일부러 같은 번호예요.** 번호가 겹치지 않는 시험 자료로는 이 실수들이 전부 통과해요.

<a id="^p12-s07"></a>

## 07 대안과 트레이드오프 ^p12-s07

**로그인을 유지하는 방법**

| 방법 | 좋은 점 | 대가 | 대여에서 |
|---|---|---|---|
| 서버 세션 + 쿠키 | 바로 쫓아내기, 단순 | 저장소를 매번 봄 | 담당자용 웹 화면 |
| 짧은 JWT + 갱신 토큰 | 서비스마다 스스로 확인 | 즉시 취소가 안 됨, 검증할 것이 많음 | 앱과 여러 서비스 |
| JWT를 며칠짜리로 | 구현이 쉬움 | 훔치면 며칠 동안 통함 | 쓰지 않아요 |

**인가 규칙을 두는 곳**

| 방법 | 좋은 점 | 대가 |
|---|---|---|
| 게이트웨이에서만 | 한곳에 모임 | 자료의 주인을 몰라요. 안쪽에서 부르면 통과해요 |
| 서비스 코드에서 | 자료를 알고 판단 | API마다 빠뜨릴 수 있어요 |
| DB에서도(행 수준 보안) | 코드가 틀려도 막음 | 계정과 설정을 잘못 두면 무력, 디버깅이 어려움 |

![게이트웨이의 규칙과 서비스 코드의 규칙을 빠뜨려 통과한 남의 지역 요청을 DB의 행 수준 보안이 마지막에 막는 그림](assets/cs12_다음_문이_막아요.svg)

**인가 규칙은 한 곳을 고르지 않고 겹쳐요.** 하나가 틀렸을 때 다음이 막도록요. 이것을 여러 겹의 방어(defense in depth)라고 해요. 다만 겹마다 "무엇을 막는지" 말할 수 있어야 해요. 이유를 모르는 겹은 복잡함만 더해요.

**남의 지역에는 `403`, 남의 승인 번호에는 `404`가 나을 수 있어요.** 지역은 주소에 드러나 있고 비밀이 아니니까요. 승인 번호에 `403`을 주면 "그런 승인이 **있기는 하다**"를 알려 주게 돼요.

<a id="^p12-s08"></a>

## 08 코드와 실습 ^p12-s08

**준비.** `labs/12` 폴더에서 실행해요. JDK 25, 데이터베이스(07번)에서 띄운 `cs-pg` 컨테이너, OpenSSL이 필요하고, XSS와 CSRF 실습은 Chrome이 필요해요.

### 실습 1. 허용·거절 표를 만들어 남의 지역 요청을 보내요 (완료 과제)

```bash
java Access.java
```

**바꿔 보기.** `decide`에서 지역을 비교하는 줄을 지우고 다시 실행해 보세요. 남의 지역 요청(T5)이 `201`이 돼요. 그 줄을 역할 확인 **아래로** 옮기면 결과가 달라질까요? 표의 숫자는 같지만, 로그에 남는 거절 이유가 달라져요.

### 실습 2. 지역 경계 네 곳을 확인해요 (완료 과제)

```bash
docker exec -i cs-pg psql -U postgres -d lab -v ON_ERROR_STOP=1 < rls.sql
java Boundary.java
```

실습용 스키마 `guard12`와 역할 `rental_app`을 만들고 끝나면 지워요. [지역 경계](#^p12-s06-5)의 출력은 표를 만드는 메시지를 빼고 옮긴 거예요.

### 실습 3. 암호 도구, 비밀번호, JWT, 파라미터를 돌려요

```bash
java Primitives.java; java Passwords.java
curl -sSLO https://repo1.maven.org/maven2/com/nimbusds/nimbus-jose-jwt/10.11.1/nimbus-jose-jwt-10.11.1.jar
java -cp nimbus-jose-jwt-10.11.1.jar Token.java
java -cp postgresql-42.7.15.jar Binding.java      # 11번에서 받은 드라이버
./cert.sh
```

**바꿔 보기.** `Token.java`의 `verifier`에서 `AUDIENCE`를 `null`로 바꿔 보세요. 다른 API에 쓰라고 준 토큰이 통과해요. **빠뜨린 검증은 오류를 내지 않고 문을 열어요.** 그래서 정상 토큰이 아니라 거절해야 할 토큰으로 시험해야 해요.

### 실습 4. 진짜 브라우저로 XSS와 CSRF를 확인해요 (정상 방어 확인)

```bash
./web.sh        # Mac은 CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" ./web.sh
```

사이트 두 개를 내 컴퓨터의 8081과 8082 포트에 띄우고, 화면 없는 Chrome으로 방문해요. `localhost`와 `127.0.0.1`은 같은 컴퓨터지만 브라우저에게는 **다른 사이트**예요. 끝나면 서버와 임시 프로필을 지워요.

**직접 열어 보기.** `java Web.java`만 실행하고 평소 브라우저로 `http://localhost:8081/login`과 `http://127.0.0.1:8082/post`를 차례로 열어 보세요. 개발자 도구의 네트워크 탭에서 쿠키가 붙는지 볼 수 있어요.

**이 실습의 한계.** Chrome 하나로만 확인했어요. `SameSite`를 적지 않았을 때의 기본값은 브라우저마다 달라요. 실제 HTTPS와 도메인에서의 동작은 배포 환경에서 다시 확인하세요.

<a id="^p12-s09"></a>

## 09 실무 적용 ^p12-s09

- **허용·거절 표를 API 목록과 함께 관리해요.** 새 API는 표에 줄을 더해야 합쳐지게 해요. 줄이 없는 API를 찾아내는 시험을 두면 빠뜨림이 드러나요.
- **기본값을 거절로.** Spring Security라면 마지막에 `anyRequest().denyAll()`이나 `authenticated()`를 두고, 공개할 것만 위에 적어요.
- **비밀을 찾는 도구**를 커밋과 CI에 둬요. 사람의 눈보다 나아요.
- **의존성을 확인해요.** 내 코드가 완벽해도 라이브러리가 뚫리면 뚫려요. 받은 파일의 체크섬을 확인하고, 알려진 취약점을 자동으로 살펴요.
- **관리자 기능을 더 엄격하게.** 두 번째 인증 수단, 접근 기록, 접근하는 이유 적기를 둬요.
- **뚫렸다고 치고 연습해요.** 토큰을 모두 무효로 만드는 데 몇 분 걸리나요? DB 비밀번호를 바꾸는 순서는 적혀 있나요?

**멈추고 다시 볼 신호.** 보안 검사를 끄는 옵션(`-k`, `verify=false`, `csrf.disable()`, `permitAll()`)이 "일단"이라는 말과 함께 코드에 들어올 때예요.

<a id="^p12-s10"></a>

## 10 장애와 해결: B 지역 담당자 화면에 A 지역의 승인이 섞여 나와요 ^p12-s10

**증상.** B 지역 담당자가 전화했어요. "오늘 승인 목록에 우리 동네가 아닌 대여소가 보여요." 새로고침하면 사라졌다가 또 나와요. 오류 로그는 없어요.

**이것은 버그이기 전에 유출이에요.** 고치기 전에 **누가 무엇을 봤는지** 남아 있어야 해요. 로그를 지키는 것부터 해요.

| 원인 후보 | 그렇다면 보여야 할 것 | 구분하는 관측값 |
|---|---|---|
| **지역 조건이 없는 쿼리** | 새로고침해도 **언제나** 섞여요 | 실행된 SQL |
| **지역이 없는 캐시 키** | A가 먼저 본 직후에만 섞이고, 캐시 수명이 지나면 바뀌어요 | 캐시 키 목록, 캐시를 비운 뒤의 결과 |
| **커넥션에 남은 앞사람의 지역 설정** | 캐시와 상관없이 무작위로 섞이고 **행 수준 보안**을 쓰고 있어요 | 요청마다 `current_setting('app.region')` |
| **필드에 담아 스레드끼리 섞인 사용자 정보** | 요청이 겹칠 때만 섞여요 | 부하를 1로 줄였을 때 사라지는지 |

**확인.** 새로고침하면 사라지니 쿼리의 조건은 아니에요. 요청을 하나씩만 보내도 재현되니 스레드끼리 섞인 것도 아니에요. 캐시 키를 보니 `approvals:2026-12-23:page1`이에요. **지역이 없어요.**

![A 담당자가 승인 목록을 보면 지역 없는 키로 1분 동안 저장되고, 그 사이 B 담당자가 열면 A의 목록을 받고 1분 뒤에는 제 목록을 받는 시간표](assets/cs12_1분_동안_섞이는_목록.svg)

**긴급 완화.** 이 캐시를 끄고 비워요. 느려져도 돼요. 캐시를 끄기 전에 **키와 접근 기록을 보존해서** 노출된 범위를 알 수 있게 해요.

**근본 해결.** 키를 `region:B:approvals:…`로 바꿔요. 그리고 키를 손으로 이어 붙이지 못하게, 지역을 **반드시 받는 함수** 하나로만 만들게 해요. 다른 캐시 키도 전부 찾아봐요. 같은 실수는 대개 한 곳에만 있지 않아요.

**재검증.** 두 지역에 같은 번호를 둔 자료로, A가 읽은 직후 B가 읽는 시험을 넣어요. 고치기 전 코드에서 실패하는지 먼저 확인해요.

**그다음.** 노출된 사람과 항목을 정리해서 개인정보 담당자에게 알려요. 신고와 통지가 필요한지는 법과 회사 절차에 따라 판단할 일이라, **개발자가 혼자 "별일 아니다"라고 정하지 않아요.**

<a id="^p12-s11"></a>

## 11 다른 CS 분야와의 연결 ^p12-s11

- **[06번 네트워크](06-networking.md#^p06-s06-4)**: CORS는 브라우저의 약속이지 서버의 문이 아니에요.
- **[07번 데이터베이스](07-databases.md#^p07-s03-2)**: 기본 키에 지역을 넣은 설계가 경계를 지키는 첫 줄이에요.
- **[08번 프로그래밍 언어](08-programming-languages.md#^p08-s06-3)**: 자료와 코드를 섞지 않는 것은 문법을 다루는 도구에 맡기는 일이에요.
- **[11번 동시성](11-concurrency.md#^p11-s09)**: 공유 필드에 사용자 정보를 담으면 동시성 버그가 보안 사고가 돼요.
- **[14번 아키텍처](14-architecture.md#^p14-s04-2)**: 이벤트에 무엇을 담을지는 계약이자 경계예요.

"B17이 확보됐다"를 두 층에서 보면, 업무의 눈으로는 **빌릴 수 있는 자전거를 빌렸다**이고, 보안의 눈으로는 **빌려도 되는 사람이 자기 지역에서 빌렸다**예요.

<a id="^p12-s12"></a>

## 12 흔한 오해 ^p12-s12

**"HTTPS를 쓰니 안전해요."**

- 그럴듯한 이유: 자물쇠 그림이 보여서요.
- 반례: 남의 지역을 요청하는 글도 완벽한 HTTPS로 올 수 있어요. 통로는 안전하고 **내용이 문제**예요.
- 정확한 표현: "가는 길에 엿보거나 고치지 못해요. 무엇을 허락할지는 서버가 정해요."

**"JWT는 암호화된 토큰이에요."**

- 그럴듯한 이유: 알아볼 수 없는 글자라서요.
- 반례: 실습에서 열쇠 없이 `"region":"A"`를 읽었어요.
- 정확한 표현: "서명된 토큰이에요. 고치면 들키지만 읽는 것은 누구나 해요." (암호화하는 JWE라는 형식이 따로 있어요)

**"비밀번호는 SHA-256으로 해시하면 돼요."**

- 그럴듯한 이유: SHA-256은 튼튼한 해시라서요.
- 반례: CPU 하나로 1초에 1,278만 번 시도할 수 있어요.
- 정확한 표현: "빠른 것이 약점이에요. Argon2id처럼 일부러 느리고 메모리를 쓰는 전용 방법을 써요."

**"입력을 검증하면 XSS와 인젝션이 막혀요."**

- 그럴듯한 이유: 위험한 글자가 안 들어오니까요.
- 반례: `O'Brien`은 올바른 이름이고, 메모에는 `<`가 들어갈 수 있어요.
- 정확한 표현: "입력 검증은 **업무에 맞는 값인지** 보는 거예요. 인젝션은 바인딩으로, XSS는 출력 인코딩으로 막아요."

**"CORS를 설정했으니 다른 사이트는 우리 API를 못 불러요."**

- 그럴듯한 이유: 브라우저가 오류를 내서요.
- 반례: 남의 사이트의 폼이 보낸 `POST`는 서버에 **도착했어요.** `curl`은 CORS를 몰라요.
- 정확한 표현: "브라우저가 응답을 못 읽게 할 뿐이에요. 인증, 인가, CSRF 방어는 따로 해요."

<a id="^p12-s13"></a>

## 13 면접과 꼬리 질문 ^p12-s13

### Q12-01 로그인과 권한의 차이 (개념형)

동료가 "로그인한 사용자만 쓸 수 있게 막았으니 안전하다"고 해요. U1은 A 지역 회원이에요. 이 말에 어떻게 답하겠어요? 401과 403은 언제 쓰나요?

> [!success]- 30초 답변
> 로그인은 누구인지 확인하는 인증이고, 이 일을 이 자료에 해도 되는지는 인가로 따로 봐야 합니다. 로그인한 U1이 주소의 A를 B로 바꿔 보내면 인증은 통과합니다. 서버가 세션에서 꺼낸 소속과 주소의 지역을 비교해 다르면 403으로 거절해야 합니다. 401은 누구인지 모를 때, 403은 누구인지는 알지만 허락되지 않을 때 씁니다. 시험도 익명이 아니라 로그인한 다른 사용자로 해야 이 구멍이 보입니다.

이어서 물을 만한 질문이에요.

- 게이트웨이에서 한 번 확인하면 되지 않나요?
- 403 대신 404를 주기도 하던데요?

심화 설명과 채점 기준은 [문제집의 Q12-01](../INTERVIEW.md#^q12-01)에 있어요.

### Q12-02 이 토큰을 받아도 될까요 (추적형)

승인 API(`rental-api`)에 아래 내용의 JWT가 왔어요. 서명은 우리가 믿는 열쇠로 올바르게 되어 있어요. 요청은 `POST /v1/tenants/A/rental-approvals`이고 지금은 10:00이에요. 어떤 순서로 확인하고, 어디서 멈추나요?

```json
{"iss": "https://login.pebble.test", "aud": "stats-api", "sub": "U1", "region": "A", "exp": "10:05"}
```

> [!success]- 30초 답변
> 받으면 안 됩니다. 서명과 발급자와 기간은 맞지만 받는 이가 stats-api입니다. 통계 API에 쓰라고 준 토큰이라 aud 확인에서 멈추고 401로 거절합니다. 순서는 서버가 정한 서명 방식인지, 믿는 열쇠로 서명이 맞는지, 토큰의 종류, 발급자, 받는 이, 기간을 보고, 그다음에 지역과 역할로 인가를 판단합니다. 서명이 맞다는 것은 진짜라는 뜻이지 나에게 온 것이라는 뜻은 아닙니다.

이어서 물을 만한 질문이에요.

- 머리말의 `alg`가 `none`이면요?
- U1이 방금 탈퇴했다면요?
- 내용을 암호화하지 않아도 되나요?

심화 설명과 채점 기준은 [문제집의 Q12-02](../INTERVIEW.md#^q12-02)에 있어요.

### Q12-03 다른 지역의 자료가 가끔 보여요 (장애·설계형)

B 지역 담당자의 승인 목록에 A 지역의 승인이 섞여 나왔어요. 새로고침하면 사라져요. API의 권한 검사는 정상이에요. 어떻게 조사하고, 다시 생기지 않게 무엇을 바꾸겠어요?

> [!success]- 30초 답변
> 유출이므로 먼저 접근 기록과 캐시 키를 보존하고 노출 범위를 파악할 수 있게 합니다. 새로고침하면 사라지니 쿼리에서 조건이 늘 빠진 것보다는 캐시 키에 지역이 없을 가능성이 큽니다. 키 목록을 보고, A가 읽은 직후 B로 읽어 재현합니다. 급하게는 그 캐시를 끄고 비웁니다. 근본적으로는 지역을 반드시 받는 키 생성 함수만 쓰게 하고, 두 지역에 같은 번호를 둔 자료로 쿼리, 캐시, 이벤트, 로그를 모두 시험합니다.

이어서 물을 만한 질문이에요.

- 커넥션 풀도 의심할 수 있나요?
- 고객에게 알려야 하나요?

심화 설명과 채점 기준은 [문제집의 Q12-03](../INTERVIEW.md#^q12-03)에 있어요.

<a id="^p12-s14"></a>

## 14 복습 문제와 해설 ^p12-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 고르기.** 각각에 해시, HMAC, 전자서명, 암호화 중 무엇이 필요한지 이유와 함께 고르세요.
- 결제 회사가 우리에게 보낸 알림이 진짜인지(열쇠를 미리 나눠 가짐)
- 앱 설치 파일을 누구나 확인하게 하기
- DB에 보관하는 전화번호
- 큰 파일이 전송 중에 깨졌는지

> [!success]- 풀이
> - **결제 알림은 HMAC.** 열쇠를 가진 둘만 만들 수 있어요.
> - **설치 파일은 전자서명.** 누구나 확인해야 하는데 확인용 열쇠로 새로 만들 수는 없어야 해요. HMAC이라면 확인하는 모두가 위조할 수 있어요.
> - **전화번호는 암호화.** 다시 읽어야 하니 해시는 안 돼요. 검색이 필요하면 HMAC 값을 따로 둬요. 전화번호는 가짓수가 적어서 그냥 해시하면 전부 계산해서 되찾을 수 있어요.
> - **깨진 파일은 해시.** 실수로 깨진 것만 찾는다면 충분해요. 일부러 바꾼 것까지 막으려면 해시를 **믿을 수 있는 다른 길로** 받아야 해요.

**2. 거절 표.** "대여 이력 보기" API를 만들어요. 회원은 자기 것만, 담당자는 자기 지역 회원의 것만 봐요. U1(A 회원), U2(A 회원), MA(A 담당자), MB(B 담당자)가 U1의 이력을 요청할 때의 응답을 적고, 가장 빠뜨리기 쉬운 칸을 고르세요.

> [!success]- 풀이
> U1 `200`, U2 거절, MA `200`, MB 거절이에요. 가장 빠뜨리기 쉬운 것은 **U2**예요. 지역은 같고 역할도 같아서, 지역과 역할만 확인하는 코드를 모두 통과해요. **자료의 주인**까지 봐야 막혀요. U2에게는 `404`를 줘서 이력이 있다는 사실도 숨기는 편이 나을 수 있어요.

**3. 코드 읽기.** 문제를 모두 찾으세요.

```java
@GetMapping("/v1/tenants/{region}/approvals/{id}/cancel")
String cancel(@PathVariable String region, @PathVariable String id, @RequestHeader("X-User") String user) {
    jdbc.update("update rental_approval set released_at = now() where approval_id = " + id);
    log.info("취소 user={} token={}", user, request.getHeader("Authorization"));
    return "<p>" + id + " 취소됨</p>";
}
```

> [!success]- 풀이
> 적어도 일곱 가지예요.
>
> - 상태를 바꾸는데 `GET`이라 `SameSite=Lax`로도 CSRF를 못 막아요.
> - 사용자를 `X-User` 헤더에서 믿어요. 누구나 적을 수 있어요.
> - 지역과 소속을 비교하지 않아요.
> - 그 승인이 이 사용자의 것인지 안 봐요.
> - SQL을 이어 붙였어요. `1 or true`면 모든 승인이 반납돼요.
> - 토큰을 로그에 남겨요.
> - `id`를 인코딩하지 않고 HTML에 넣어요(XSS).
>
> 덤으로 바뀐 행의 수를 확인하지 않아서, 없는 승인을 취소해도 성공이라고 말해요.

**4. 설계.** 직원이 퇴사했는데 그 사람의 JWT는 7일짜리예요. 지금 당장, 그리고 앞으로 어떻게 해야 할까요?

> [!success]- 풀이
> **지금**: 그 사용자의 토큰을 거절하는 목록을 검증 단계에 넣거나, 급하면 서명 열쇠를 바꿔 모두 다시 로그인하게 해요. 토큰의 역할을 믿지 말고 **중요한 일은 DB의 현재 권한**을 봐요.
>
> **앞으로**: 액세스 토큰을 5\~15분으로 줄이고, 갱신 토큰을 서버에 기록해 퇴사 처리와 함께 지워요. 그러면 최대 노출이 7일에서 15분이 돼요. 0분이 필요하면 세션처럼 매번 확인해야 하고, 그 비용을 내는 것이 맞는 화면(담당자용)도 있어요.

<a id="^p12-s15"></a>

## 15 핵심 요약과 근거 ^p12-s15

**내 말로 설명할 수 있어야 할 문장**

- 인증은 누구인지, 인가는 해도 되는지예요. 인가는 요청마다, 자료마다 물어요.
- 주소와 헤더의 지역은 희망이고, 세션과 검증한 토큰의 지역이 소속이에요.
- 거절 시험은 익명이 아니라 로그인한 다른 사람으로 해요.
- 해시는 열쇠가 없고, HMAC은 나눠 갖고, 서명은 만드는 열쇠와 확인하는 열쇠가 달라요.
- 비밀번호 해시는 느려야 하고 사람마다 소금이 달라야 해요.
- JWT의 서명은 고치기를 막지 읽기를 막지 않아요. 만료 전에는 취소가 어려워요.
- 인젝션과 XSS는 자료가 코드의 자리에 섞인 거예요. 바인딩과 출력 인코딩으로 안 섞이게 해요.
- 지역은 쿼리, 캐시 키, 이벤트, 로그까지 따라다녀야 해요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [OWASP Top 10:2025 A01](https://top10.owasp.org/2025/A01_2025-Broken_Access_Control/index.html) | 접근 제어 실패가 첫 자리, 기본값은 거절, 자료의 주인 확인 |
| [OWASP 비밀번호 저장](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html) | Argon2id 등의 권장 값, 소금, 빠른 해시가 안 되는 이유 |
| [NIST SP 800-63B-4](https://pages.nist.gov/800-63-4/sp800-63b/authenticators) | 15자 이상, 조합 규칙과 정기 변경을 요구하지 않기 |
| [RFC 8725](https://datatracker.ietf.org/doc/html/rfc8725) | JWT의 서명 방식, 발급자, 받는 이, 종류 검증 |
| [RFC 9700](https://www.rfc-editor.org/rfc/rfc9700.html) | PKCE, 비밀번호 직접 받기 금지, 되돌아올 주소의 정확한 비교 |
| [OpenID Connect Core 1.0](https://openid.net/specs/openid-connect-core-1_0.html) | OAuth 위의 신원 계층, ID 토큰의 뜻과 검증 |
| [OWASP CSRF 방지](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html) | 토큰, Fetch Metadata, `SameSite`는 보조라는 것 |
| [MDN Set-Cookie](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Set-Cookie) | 쿠키 속성과 `__Host-`의 뜻 |
| [OWASP 로그](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html) | 로그에 적지 않을 것, 로그 위조 막기 |
| [PostgreSQL 18, 행 수준 보안](https://www.postgresql.org/docs/18/ddl-rowsecurity.html) | 정책이 없으면 거절, 주인과 관리자는 건너뜀 |
| [개인정보 보호법 제3조](https://elaw.klri.re.kr/kor_service/lawViewMultiContent.do?hseq=62389) | 최소한의 개인정보 수집. 법률의 현재 시행본은 국가법령정보센터에서 다시 확인하세요 |

**직접 확인한 것.** 허용·거절 표, JWT 10가지, 바인딩, 행 수준 보안, 인증서 5가지, Chrome에서의 XSS와 쿠키 전송은 모두 실행한 결과예요. **확인하지 않은 것.** Argon2id의 실행 시간, 실제 OAuth 로그인 서버와의 연동, Chrome이 아닌 브라우저, 인증서의 해지(폐기) 확인이에요. 비밀번호 해시의 속도는 CPU 4개짜리 가상 머신에서 하나만 쓴 값이에요.

**다음 파트로 이어지는 질문.** 승인은 안전하게 저장됐어요. 이제 자전거의 잠금장치를 열어야 하는데, 명령을 보낸 뒤 **답이 오지 않아요.** 열린 걸까요, 안 열린 걸까요? [13번 분산 시스템](13-distributed-systems.md#^p13-s01)으로 이어져요.

**이동** [← 11 동시성 및 병렬성](11-concurrency.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [13 분산 시스템 →](13-distributed-systems.md)
