---
id: 30-21
title: 장애 TLS Handshake 실패
part: "30 네트워크 장애 분석과 트러블슈팅"
status: 초안
verified: 2026-12-25
lab: true
tags: [network]
aliases: [SSLHandshakeException, handshake_failure, protocol_version, PKIX path building failed, unrecognized_name, TLS_RSA]
---

# 30-21. 장애 TLS Handshake 실패

**JDK를 21.0.9에서 21.0.10으로 올렸을 뿐인데, 왜 협력사 한 곳만 안 될까요?**

> **한 문장 답**: 새 JDK가 옛 암호 방식을 꺼서, 그 방식만 아는 협력사와 **겹치는 것이 없어졌기** 때문이에요.

![[네트워크_30-21_대표.svg]]

**기억할 세 줄**

1. `Received fatal alert`면 **상대가** 끊은 거예요. 버전과 방식을 봐요.
2. `PKIX`나 이름, 기간의 글이면 **우리가** 못 믿은 거예요. 인증서를 봐요.
3. 인증서 확인을 끄는 코드는 고치는 것이 아니라 **암호화를 버리는** 거예요.

## 0. 학습 정보

- **목표**: 예외의 글로 끊은 쪽을 찾고, 버전, 방식, 인증서, 이름으로 좁혀요.
- **선행 지식**: [[13-04_인증서와_신뢰_체인|13-04 인증서와 신뢰 체인]], [[13-06_TLS_1.3_핸드셰이크|13-06 TLS 1.3 핸드셰이크]]
- **난이도**: 보통
- **관련 장**: [[30-22_장애_인증서_만료|30-22 장애 인증서 만료]], [[24-07_openssl_s_client|24-07 openssl s_client]], [[13-08_SNI와_ALPN과_ECH|13-08 SNI와 ALPN과 ECH]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:---:|:---:|:---:|:---:|:---:|
| 버전, 암호 방식, SNI | 3 | 5 | 5 | 4 | 5 |

## 1. 한 문장 정의

**TLS Handshake 실패**는 TCP 연결은 됐지만, 암호화를 시작하는 인사에서 두 쪽이 합의하지 못한 장애예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 처음 만난 두 사람의 인사
> 한쪽은 한국어와 영어를, 다른 쪽은 독일어만 해요. 쓸 말이 없으니 대화가 안 돼요. 말이 통해도 상대의 신분증이 가짜 같으면 그만둬요.

**비유와 다른 점**: 사람은 눈치껏 넘어가지만 TLS는 하나라도 어긋나면 **바로 끊어요.** 반쯤 암호화된 연결은 없어요.

## 4. 핵심 개념

### 4.1 발생 상황

보안 패치로 JDK를 21.0.10으로 올렸어요. 다른 곳은 모두 되는데 배송 협력사 하나만 100% 실패해요. 담당자가 서버에서 `curl`을 해 보니 잘 돼요.

### 4.2 누가 무엇을 보나요

| 누가 | 보는 것 |
|---|---|
| 손님 | 배송 조회만 안 돼요 |
| 앱 | `SSLHandshakeException`. 요청은 나가지도 않았어요 |
| 협력사 | HTTP 로그에는 없어요. 오류 로그에 `no shared cipher`만 있어요 |

### 4.3 예상 로그

JDK 25에서 본 글이에요. 괄호 안의 이름은 옛 JDK에는 안 나올 수 있어요.

```text
SSLHandshakeException
  (handshake_failure) Received fatal alert: handshake_failure
  (protocol_version) Received fatal alert: protocol_version
  (certificate_unknown) PKIX path building failed: …
  (certificate_unknown) No subject alternative DNS name matching … found.
SSLException
  Unrecognized SSL message, plaintext connection?
```

### 4.4 원인은 하나가 아니에요

| 글 | 원인 | 고칠 곳 |
|---|---|---|
| `handshake_failure` | 겹치는 암호 방식이 없어요 | 대개 옛 쪽 |
| `protocol_version` | 한쪽이 TLS 1.1까지만 알아요 | 옛 쪽 |
| `PKIX path building failed` | 상대가 중간 인증서를 빠뜨렸거나, 우리가 그 기관을 몰라요 | 상대 또는 우리의 신뢰 목록 |
| `No subject alternative …` | 부른 이름이 인증서에 없어요 | 주소, 또는 인증서 |
| `CertificateExpiredException` | 기간이 지났어요 | [[30-22_장애_인증서_만료\|30-22 장애 인증서 만료]] |
| `unrecognized_name` | 그 이름의 사이트가 없어요. IP로 불러도 나요 | 부르는 주소 |
| `plaintext connection?` | 상대 포트가 HTTPS가 아니에요 | 포트, 앞의 프록시 |

서버가 손님의 인증서를 볼 때는 모양이 달라요. nginx는 인사를 마친 뒤 **HTTP 400**과 `No required SSL certificate was sent`로 답해요([[13-10_mTLS|13-10 mTLS]]).

### 4.5 겹치는 것이 없으면 실패해요

![[네트워크_30-21_겹침.svg]]

`TLS_RSA_`로 시작하는 방식은 서버의 키가 새면 지난 통신까지 풀려요. 그래서 JDK 24부터 껐고, 같은 변경이 **옛 판의 패치에도** 들어갔어요. 21.0.10, 17.0.18, 11.0.30부터예요. `curl`은 아직 이 방식을 알아서 됐던 거예요.

## 6. 내부 동작 원리

### 6.1 먼저 볼 것

1. 글에 `Received`가 있는지 봐요.
2. 모든 상대인지, 한 상대인지 봐요.
3. 최근에 바뀐 것을 봐요. JDK, 운영체제, 상대의 인증서, 앞의 장비예요.

### 6.2 명령과 지표

| 확인 | 명령 |
|---|---|
| 상대가 고른 것 | `openssl s_client -connect 주소:443 -servername 이름` |
| 어느 버전까지 되나 | 위에 `-tls1_2`, `-tls1_3`을 붙여요 |
| 인증서의 줄 | 위에 `-showcerts`를 붙여 몇 장이 오는지 세요 |
| 앱이 내민 것 | 자바를 `-Djavax.net.debug=ssl:handshake`로 켜요 |

`주소`와 `이름`은 상대의 것으로 바꿔요. 자바의 기록은 아주 길어서 **시험 서버에서만** 켜요.

**지표**: 인사 실패의 수예요. ALB라면 `ClientTLSNegotiationErrorCount`와 `TargetTLSNegotiationErrorCount`로 앞뒤를 나눠 봐요.

### 6.3 좁혀 가기

1. `Received fatal alert: handshake_failure`예요. **상대가** 끊었어요.
2. 버전은 TLS 1.2로 겹쳐요. 그러면 암호 방식이에요.
3. `openssl s_client`로 보니 상대가 고른 것은 `AES128-GCM-SHA256`, 자바의 이름으로 `TLS_RSA_WITH_AES_128_GCM_SHA256`이에요.
4. JDK 21.0.10의 꺼진 목록에 `TLS_RSA_*`가 있어요. 배포한 시각과 맞아요.

## 7. 시각화

**예외의 글에서 고칠 곳까지**

```mermaid
flowchart TB
    A{"Received가<br/>있나요?"}
    A -- 있음 --> B{"어떤 알림인가요?"}
    A -- 없음 --> C{"무엇을<br/>못 믿었나요?"}
    B -- "version, handshake" --> D["버전과 방식이<br/>겹치는지"]
    B -- "name" --> E["부른 이름"]
    C -- "PKIX" --> F["중간 인증서<br/>신뢰 목록"]
    C -- "이름, 기간" --> G["상대의 인증서"]
```

## 13. 장애 상황과 해결 방법

### 13.1 지금 할 일

- 방금 올린 JDK나 설정을 되돌려요. 원인을 몰라도 되돌리면 서비스는 돌아와요.
- 되돌릴 수 없으면 **그 앱에서만, 기한을 정해** 꺼진 방식을 다시 켜요. 협력사 전용 프로세스로 떼면 더 안전해요.

### 13.2 근본 해결

- 협력사에 `ECDHE` 방식을 켜 달라고 해요. 옛 서버도 대개 설정 한 줄이에요.
- `PKIX`면 상대가 중간 인증서까지 보내게 해요. 사설 기관이면 그 뿌리를 우리의 신뢰 목록에 넣어요.
- 이름이 다르면 인증서에 든 이름으로 불러요.

### 13.3 다시 안 나게

- JDK와 기본 이미지를 올리기 전에 **바깥 상대 모두에게** 연결만 맺어 보는 시험을 돌려요.
- 상대마다 고른 버전과 방식을 적어 두고, 곧 꺼질 것을 쓰는 상대를 찾아요.

### 13.4 하면 안 되는 것

| 하기 쉬운 것 | 왜 안 되나 |
|---|---|
| 모든 인증서를 믿는 `TrustManager` | 가운데서 엿보는 가짜 서버도 믿어요 |
| 이름 확인을 꺼요 | 남의 진짜 인증서로도 속일 수 있어요 |
| `http://`로 바꿔요 | 결제와 개인정보가 그대로 보여요 |
| 다시 시도해요 | 합의가 안 되는 것은 몇 번을 해도 같아요 |

## 14. 자주 하는 오해

- **"curl이 되니 상대는 정상이에요."** `curl`과 자바는 아는 방식과 믿는 기관의 목록이 서로 달라요.
- **"브라우저에서 열리니 인증서는 맞아요."** 브라우저는 빠진 중간 인증서를 스스로 찾아 오기도 해요. 앱은 안 그래요([[13-04_인증서와_신뢰_체인|13-04 인증서와 신뢰 체인]]).

## 15. 실습

**환경**: [[30-01_네트워크_장애_분석_절차|30-01 네트워크 장애 분석 절차]]의 상자예요. 결제사 서버가 포트마다 고장을 하나씩 갖고 있어요. 인증서는 상자 안에서 만든 연습용이에요.

**준비**

```bash
cd _examples/30-01 && . ./lib.sh && . ../30-21/more.sh
up30; pays; H=https://pay.example.com
```

**옛 방식만 아는 서버: 자바는 실패하고 `curl`은 돼요.** 꺼진 목록에서 빼면 자바도 돼요.

```bash
tls $H:4431/; see_tls $H:4431/; tls_old $H:4431/
```

**네 가지 고장: 버전, 빠진 중간 인증서, 다른 이름, HTTPS가 아닌 포트예요.**

```bash
tls $H:4432/ $H:4433/ $H:4434/ $H:4437/ | grep -A1 ^https
```

**상대가 고른 방식 보기: `AES128-GCM-SHA256`이에요.** 앞에 `ECDHE`가 없으면 옛 방식이에요.

```bash
on app openssl s_client -connect pay.example.com:4431 < /dev/null 2> /dev/null \
  | grep 'Cipher is'
```

**서버의 기록: 오류 로그에 `no shared cipher`와 `unsupported protocol`이 남아요.**

```bash
docker exec net30 grep -ao 'SSL_do_handshake.*)' /run/tls/nginx.err
```

**정리**: `down30`

## 16. 핵심 요약

- `Received`면 상대가, 아니면 우리가 끊었어요.
- 패치 하나가 겹치는 방식을 없앨 수 있어요.
- 확인을 끄지 말고 인증서와 방식을 맞춰요.

**장애 분석에서 특히**: `curl` 말고 **앱과 같은 JDK로** 재현해요.

## 17. 이해도 검증

1. **(객관식)** `Received fatal alert: protocol_version`이에요. 뜻은? ① 우리가 인증서를 못 믿음 ② 상대가 버전이 안 맞아 끊음 ③ 포트가 틀림 ④ 이름이 다름
2. **(단답형)** `PKIX path building failed`일 때 상대가 흔히 빠뜨린 것은 무엇인가요?
3. **(동작 원리)** 같은 서버에 `curl`은 되고 자바는 안 되는 까닭 두 가지를 쓰세요.
4. **(서술형)** 모든 인증서를 믿는 코드가 왜 위험한지 쓰세요.
5. **(장애 분석)** 새 로드밸런서를 놓은 뒤 `Unrecognized SSL message, plaintext connection?`이 나요. 무엇을 보겠어요?
6. **(응용)** JDK를 올리기 전에 협력사 스무 곳을 확인하려고 해요. 어떤 시험을 만들겠어요?

> [!success]- 정답과 해설
> 1. **`protocol_version`**: 상대가 버전이 안 맞아 끊은 거예요.
> 2. **빠뜨린 것**: 중간 인증서예요. `-showcerts`에 한 장만 와요.
> 3. **`curl`은 되고 자바는 안 됨**: 켜 둔 암호 방식이 다르고, 믿는 기관의 목록이 달라요. JDK는 자기만의 목록을 써요.
> 4. **모든 인증서를 믿으면**: 상대가 진짜인지 확인하지 않아요. 가운데 선 사람이 가짜 인증서를 내밀어도 비밀번호를 보내요.
> 5. **`plaintext connection?`**: 새 장비의 그 포트가 암호화 없이 답해요. HTTPS로 받게 했는지, 앱이 `https://`로 부르는 포트가 맞는지 봐요.
> 6. **협력사 시험**: 새 JDK로 스무 곳에 연결만 맺고, 고른 버전과 방식, 인증서의 끝나는 날을 표로 남겨요. 실패한 곳만 먼저 연락해요.

## 18. 예상 기술 면접 질문

**Q1. SSLHandshakeException이 났어요. 어떻게 좁히나요?**

- 답변: 글에 `Received fatal alert`가 있으면 상대가 끊은 것이라 버전과 암호 방식이 겹치는지 봐요. `PKIX`나 이름, 기간의 글이면 우리가 상대의 인증서를 못 믿은 것이라 인증서의 줄과 신뢰 목록을 봐요. `openssl s_client`로 상대가 내미는 것을 직접 확인하고, 최근의 JDK 변경도 봐요.
- 꼬리 질문: 급하니 인증서 확인을 끄면 안 되나요? (상대가 진짜인지 모르게 돼요. 그 상대의 인증서만 신뢰 목록에 넣어요)

## 19. 참고 자료

2026-12-25에 확인했어요. 예외의 글은 JDK 25와 nginx 1.24로 실습 상자에서 본 것이에요. 옛 JDK의 모양은 JDK 25의 꺼진 목록을 바꿔 흉내 냈고, 어느 판부터 껐는지는 각 판의 `java.security` 파일로 확인했어요. 협력사의 이야기는 설명을 위해 만든 것이에요.

- [JDK 21.0.10의 java.security](https://raw.githubusercontent.com/openjdk/jdk21u/jdk-21.0.10-ga/src/java.base/share/conf/security/java.security): 꺼진 목록에 `TLS_RSA_*`가 있음(21.0.9에는 없음)
- [JDK-8344257: Disable TLS_RSA cipher suites](https://bugs.openjdk.org/browse/JDK-8344257): 끈 까닭과 다시 켜는 방법
- [nginx: ngx_http_ssl_module](https://nginx.org/en/docs/http/ngx_http_ssl_module.html): 버전, 방식, 손님 인증서, `ssl_reject_handshake`
