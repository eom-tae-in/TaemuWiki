---
id: "13-08"
title: SNI와 ALPN과 ECH
part: "13 HTTPS와 TLS"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, nginx 1.29.8, OpenSSL 3.5, curl 8.18, tshark 4.6, Go 1.27"
tags: [network]
aliases: [SNI, Server Name Indication, ALPN, ECH, Encrypted Client Hello, 421 Misdirected Request, ssl_reject_handshake, GREASE]
---

# 13-08. SNI와 ALPN과 ECH

**서버 한 대에 사이트가 백 개라면, 아직 아무 말도 안 한 손님에게 누구의 인증서를 보여 줘야 할까요?**

> **한 문장 답**: 손님이 첫 메시지에 부를 이름과 쓸 줄 아는 말을 적어 보내요. 서버는 그것을 보고 인증서와 HTTP 버전을 골라요.

![[네트워크_13-08_대표.svg]]

**기억할 세 줄**

1. **SNI**는 부를 이름이에요. 이것이 없거나 틀리면 엉뚱한 인증서가 와요.
2. **ALPN**은 쓸 말의 목록이에요. HTTP/2로 할지 HTTP/1.1로 할지가 왕복 없이 정해져요.
3. 둘 다 **평문**이라 길에서 읽혀요. 이름까지 숨기려면 ECH가 필요해요.

## 0. 학습 정보

- **목표**
  - 이름에 따라 인증서가 바뀌는 것을 직접 봐요.
  - HTTP/2가 안 되는 까닭을 ALPN에서 찾아요.
  - ECH가 숨기는 것과 숨기지 못하는 것을 구분해요.
- **선행 지식**: [[13-04_인증서와_신뢰_체인|13-04 인증서와 신뢰 체인]], [[13-06_TLS_1.3_핸드셰이크|13-06 TLS 1.3 핸드셰이크]]
- **난이도**: 보통
- **관련 장**: [[11-06_DNS_메시지와_암호화_전송|11-06 DNS 메시지와 암호화 전송]], [[12-10_HTTP_버전의_역사|12-10 HTTP 버전의 역사]], [[12-12_HTTP-3와_QPACK|12-12 HTTP/3와 QPACK]], [[13-11_TLS_종료_위치|13-11 TLS 종료 위치]], [[13-12_HTTPS에서_보이는_것과_보이지_않는_것|13-12 HTTPS에서 보이는 것과 보이지 않는 것]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| SNI | 3 | 4 | 5 | 4 | 5 |
| ALPN | 3 | 4 | 4 | 3 | 4 |
| ECH | 3 | 1 | 3 | 2 | 2 |

## 1. 한 문장 정의

- **SNI**(Server Name Indication)는 ClientHello에 "이 이름을 부르고 있어요"라고 적는 칸이에요.
- **ALPN**(Application-Layer Protocol Negotiation)은 TLS 위에서 쓸 프로토콜을 핸드셰이크 안에서 고르는 방법이에요.
- **ECH**(Encrypted Client Hello)는 ClientHello의 진짜 내용을 암호문으로 넣고 겉에는 다른 이름을 적는 방법이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 여러 회사가 쓰는 건물의 안내 데스크
> 건물 주소는 하나인데 회사가 여럿이에요. 손님이 "3층 디자인 회사요, 한국어나 영어로요"라고 먼저 말해야 안내원이 맞는 명함을 꺼내요. ECH는 이 말을 봉투에 넣어 건네고, 겉에는 건물 이름만 쓰는 거예요.

**비유와 다른 점**은 안내원이 손님의 말을 확인하지 않는다는 거예요. 손님이 틀린 이름을 말해도 서버는 그 이름의 인증서를 내줘요. 맞는지 확인하는 쪽은 언제나 손님이에요.

## 3. 등장 배경

`Host` 헤더 덕분에 http에서는 주소 하나에 여러 사이트를 둘 수 있었어요([[12-05_HTTP_주요_헤더|12-05 HTTP 주요 헤더]]). https에서는 순서가 꼬여요. `Host`는 암호화된 뒤에야 오는데, 암호화를 하려면 **먼저 인증서를 골라야** 하거든요.

그래서 한동안 https 사이트마다 IP 주소를 하나씩 썼어요. SNI가 이름을 핸드셰이크 앞으로 옮겨 이 문제를 풀었어요. 대신 이름이 평문으로 나가게 됐고, 그 구멍을 2026년 3월에 표준이 된 ECH가 메워요.

## 4. 핵심 개념

### 4.1 SNI: 이름에 따라 다른 인증서가 와요

![[네트워크_13-08_이름마다_인증서.svg]]

모르는 이름이면 nginx는 **기본 서버**(`default_server`)의 인증서를 내요. 서버가 틀린 것이 아니라 고를 것이 없어서예요. 그래서 "처음 보는 회사의 인증서가 떠요"라는 신고는 대부분 설정에 그 이름이 없다는 뜻이에요.

**언제 이름이 안 가나**: 주소에 IP를 바로 적으면 SNI를 보내지 않아요. SNI에는 도메인 이름만 적을 수 있어요. 로드밸런서의 상태 검사가 IP로 부르면 이 경우가 돼요.

### 4.2 ALPN: 왕복 없이 HTTP 버전을 정해요

![[네트워크_13-08_약속_고르기.svg]]

TLS가 끝난 뒤 "HTTP/2 되나요?"라고 물으면 왕복이 한 번 더 들어요. ALPN은 이 질문을 ClientHello에 실어요. 서버는 답을 TLS 1.3이면 암호문 안에 넣어 보내요.

**실제로 보면** 같은 nginx라도 `http2 on;`이 없는 사이트는 `http/1.1`로 정해졌어요. 오류가 나지 않고 조용히 느린 쪽이 돼요.

HTTP/3는 ALPN만으로 못 골라요. TCP가 아니라 UDP라서 **연결하기 전에** 알아야 하거든요. 그래서 `Alt-Svc` 헤더나 DNS의 HTTPS 레코드로 먼저 알려요([[12-12_HTTP-3와_QPACK|12-12 HTTP/3와 QPACK]]).

### 4.3 ECH: 겉봉투에는 다른 이름을 적어요

![[네트워크_13-08_겉과_속.svg]]

겉 이름은 CDN처럼 **많은 사이트가 함께 쓰는 이름**이에요. 길에서 보는 사람은 "그 CDN의 어떤 사이트"까지만 알아요. 함께 쓰는 사이트가 하나뿐이면 숨긴 보람이 없어요.

![[네트워크_13-08_열쇠_얻기.svg]]

잠글 공개 키는 접속하기 전에 DNS의 HTTPS 레코드에서 받아요. 그래서 **DNS 질문이 평문이면 이름은 거기서 이미 새요.** ECH는 DoH 같은 암호화된 DNS와 함께 써야 뜻이 있어요([[11-06_DNS_메시지와_암호화_전송|11-06 DNS 메시지와 암호화 전송]]).

## 5. 내부 구조

### 5.1 셋 다 ClientHello의 확장이에요

| 확장 | 번호 | 적는 것 |
|---|--:|---|
| `server_name` | 0 | 도메인 이름 하나 |
| `application_layer_protocol_negotiation` | 16 | `h2`, `http/1.1`처럼 좋아하는 순서로 |
| `encrypted_client_hello` | 65037 | 어느 열쇠로 잠갔는지와 암호문 |

확장은 "번호, 길이, 내용"이 이어진 모양이라, 모르는 번호는 건너뛸 수 있어요. ECH를 모르는 옛 서버도 겉 이름만 보고 답할 수 있는 까닭이에요.

### 5.2 옛 열쇠로 잠갔을 때

DNS에 남은 열쇠가 오래됐으면 서버가 풀지 못해요. 서버는 **겉 이름의 인증서**로 핸드셰이크를 마치고, 그 안에 새 열쇠를 담아 줘요. 손님은 겉 이름의 인증서를 확인한 뒤 연결을 버리고 새 열쇠로 다시 해요.

```text
손님: 거절당함. 새 열쇠를 받아 다시 보내요
서버: 이름 cdn.example.com, ECH false
서버: 이름 api.example.com, ECH true
```

겉 이름으로 맺어진 연결에는 요청을 보내지 않아요. 진짜 이름을 확인한 적이 없으니까요. 겉 이름의 인증서가 없으면 이 되살리기도 실패해요.

## 6. 내부 동작 원리

### 6.1 SNI와 Host가 다르면

SNI는 TLS가, `Host`는 HTTP가 보는 이름이에요. 보통은 같지만 따로 적을 수 있어요. `api` 이름으로 연결해 놓고 `Host: shop.example.com`을 보내 봤어요.

| 버전 | nginx 1.29.8의 답 |
|---|---|
| HTTP/1.1 | 200, **shop의 내용** |
| HTTP/2 | **421 Misdirected Request** |

HTTP/2는 연결 하나를 여러 이름이 나눠 쓸 수 있어서 이런 일이 저절로 생겨요. 브라우저는 인증서에 두 이름이 다 있고 주소도 같으면 연결을 함께 써요. 421은 "이 연결로는 그 이름을 안 받아요. 새로 연결하세요"라는 뜻이에요.

SNI로 접근을 막아 두고 `Host`를 확인하지 않으면 다른 사이트의 내용이 나갈 수 있어요. **이름을 두 곳에서 다 확인**해야 해요.

### 6.2 쓰는 사람만 눈에 띄지 않게 해요

ECH를 쓰는 손님만 그 확장을 보내면 "숨기는 사람"이 드러나요. 그래서 크롬과 파이어폭스는 열쇠가 없는 사이트에도 **가짜 ECH**를 붙여 보내요. 이것을 GREASE라고 해요. 길에서는 진짜와 구분하기 어려워요.

## 7. 시각화

![[네트워크_13-08_누가_이름을_아나.svg]]

## 8. 실제 데이터 예시

길 위에서 첫 메시지를 녹화해 읽은 것이에요.

```text
보통   엿본 이름: api.example.com | 약속 목록: h2,http/1.1 | ECH 상자: 없음
ECH    엿본 이름: cdn.example.com | 약속 목록: - | ECH 상자: 144바이트
```

ECH로 보냈을 때 서버는 진짜 이름을 알았어요.

```text
서버: 이름 api.example.com, ECH true
```

## 9. 실제 코드 및 설정 예시

**설정: 모르는 이름은 인증서를 보여 주지 말고 끊어요.** 기본 서버의 인증서로 다른 고객의 이름이 새는 일도 막아요.

```nginx
server {
  listen 443 ssl default_server;
  ssl_reject_handshake on;          # 1.19.4부터. 인증서 없이 끊어요
}
server {
  listen 443 ssl;
  http2 on;                         # ALPN에 h2를 넣어요
  server_name api.example.com;
  # 인증서와 나머지 설정
}
```

**설정: 기록에 이름과 약속을 남겨요.**

```nginx
log_format names '이름 $ssl_server_name | Host $host | 약속 $ssl_alpn_protocol';
```

**명령: 이름을 정해서 인증서와 약속을 봐요.** `-servername`을 빼면 결과가 달라질 수 있어요.

```bash
openssl s_client -connect 198.51.100.20:443 -servername api.example.com \
  -alpn h2,http/1.1 < /dev/null 2>/dev/null | grep -aE 'ALPN|return code'
```

**명령: DNS를 바꾸기 전에 새 서버를 시험해요.** `--resolve`는 이름(SNI와 Host)은 그대로 두고 주소만 바꿔요. 주소로 바로 부르면 이름이 안 가서 다른 결과가 나와요.

```bash
curl --resolve api.example.com:443:203.0.113.20 https://api.example.com/health
```

**설정: ECH는 아직 준비가 필요해요.** nginx에는 1.29.4부터 `ssl_ech_file`이 있지만, 2026년 4월에 나온 OpenSSL 4.0과 함께 만든 nginx여야 해요. 공식 이미지(1.29.8, 1.31.11)는 OpenSSL 3.5라서 쓸 수 없었어요.

## 10. 장점과 단점

| | 장점 | 비용과 한계 |
|---|---|---|
| SNI | 주소 하나로 사이트를 얼마든지 둬요 | 이름이 평문이라 엿보거나 막을 수 있어요 |
| ALPN | 왕복 없이 버전을 정해요 | 겹치는 것이 없으면 연결이 끊겨요 |
| ECH | 어느 사이트인지 숨겨요 | DNS와 서버의 열쇠를 맞춰야 하고, IP는 못 숨겨요 |

## 11. 관련 기술과 비교

| 기준 | SNI | Host 헤더 | ALPN | Alt-Svc |
|---|---|---|---|---|
| 언제 | TLS의 첫 메시지 | TLS가 끝난 뒤 | TLS의 첫 메시지 | 답의 헤더 |
| 누가 보나 | TLS를 끝내는 곳, 엿보는 사람 | HTTP 서버만 | TLS를 끝내는 곳, 엿보는 사람 | 브라우저만 |
| 정하는 것 | 인증서 | 어느 사이트의 내용 | HTTP/1.1, HTTP/2 | HTTP/3로 옮길 곳 |

## 12. 실제 서비스 적용 사례

- **CDN과 로드밸런서**: 고객 수천 명의 인증서를 넣어 두고 SNI로 골라요.
- **TLS를 풀지 않는 분배**: SNI만 읽고 뒤의 서버로 그대로 넘겨요. 인증서가 뒤에만 있어도 돼요([[13-11_TLS_종료_위치|13-11 TLS 종료 위치]]).
- **학교와 회사의 차단**: SNI를 보고 사이트를 막는 장비가 많아요. ECH가 켜지면 겉 이름만 보여요. 그래서 회사가 관리하는 기기는 정책으로 ECH를 끄기도 해요.
- **ECH의 보급**: 크롬은 117부터 기본이고, 파이어폭스도 지원해요. 사파리는 2026년 8월 기준으로 기본이 아니에요. 2024~2025년의 조사에서 ECH를 켠 도메인 약 110만 개의 99.99%가 클라우드플레어였어요.

## 13. 장애 상황과 해결 방법

### 13.1 로드밸런서의 상태 검사만 인증서 오류예요

**상황**: 손님은 잘 쓰는데 상태 검사가 실패해서 서버가 빠져요.

**원인**: 검사가 IP로 불러서 SNI가 없어요. 서버는 기본 서버의 인증서를 내거나 `ssl_reject_handshake`로 끊어요.

**확인**: 기록의 `$ssl_server_name`이 비어 있는지 보고, `curl -v https://주소/`로 같은 결과인지 봐요.

**임시 해결**: 검사를 http나 TCP로 바꿔요. **근본 해결**: 검사 설정에 보낼 이름(SNI와 Host)을 적어요. **재발 방지**: 기본 서버의 기록을 따로 남겨 이름 없이 오는 것을 알아차려요.

### 13.2 앞에 프록시를 두었더니 gRPC만 안 돼요

**상황**: REST는 되는데 gRPC 클라이언트가 연결에 실패해요.

**원인**: gRPC에는 HTTP/2가 꼭 필요한데, 프록시가 ALPN에서 `http/1.1`만 답해요. 브라우저와 REST는 조용히 HTTP/1.1로 내려가서 멀쩡해 보여요.

**확인**: 결과가 `h2`인지 봐요.

```bash
openssl s_client -alpn h2 -connect 주소:443 < /dev/null 2>&1 | grep -a ALPN
```

**임시 해결**: gRPC만 프록시를 거치지 않게 해요. **근본 해결**: 프록시의 https에 HTTP/2를 켜요(nginx는 `http2 on;`과 `grpc_pass`). **재발 방지**: 배포 뒤 점검에 `$ssl_alpn_protocol`을 넣어요.

### 13.3 사이트 하나에서 가끔 421이 나와요

**상황**: 여러 이름이 든 인증서를 쓰는데, `img` 이름의 요청이 드물게 421이에요.

**원인**: 브라우저가 `www`의 HTTP/2 연결로 `img`를 불렀어요. 서버는 두 이름을 다른 설정으로 받아서 거절했어요.

**확인**: 421인 요청의 `$ssl_server_name`과 `$host`가 달라요.

**임시 해결**: 브라우저가 새 연결로 다시 하니 급하지 않아요. **근본 해결**: 이름마다 인증서를 나누거나, 두 이름이 같은 서버 설정을 쓰게 해요. **재발 방지**: 421의 수를 감시해요.

## 14. 자주 하는 오해

- **"인증서는 IP 주소마다 하나다."** SNI 덕분에 이름마다 달라요.
- **"서버가 SNI로 손님을 확인한다."** SNI는 손님이 적은 말일 뿐이에요. 아무 이름이나 적을 수 있어요.
- **"TLS 1.3이면 SNI도 숨겨진다."** 인증서만 숨겨요. SNI는 ECH를 써야 숨겨요.
- **"ECH면 어디에 접속하는지 아무도 모른다."** IP 주소, CDN의 이름, 주고받은 양은 보여요. 서버와 DNS를 답하는 곳도 알아요.
- **"HTTP/2는 서버에 켜면 끝이다."** TLS를 끝내는 곳이 ALPN에서 `h2`를 답해야 해요. 앞에 프록시가 있으면 그곳이 정해요.

## 15. 실습

**환경**: Docker. 서버(`web`)는 주소 하나에 이름이 여럿이에요. ECH는 Go로 만든 작은 프로그램이 상자 안에서 서버와 손님을 모두 맡아요.

**준비: 서버를 켜고 ECH 프로그램을 만들어요.** 도구 상자 이미지가 없으면 첫 줄이 만들어요.

```bash
docker image inspect netlab-tls:1 > /dev/null 2>&1 \
  || docker build -t netlab-tls:1 _examples/13-03
cd _examples/13-01 && . ./lib.sh && . ../13-08/names.sh
certs 'pki; bad' && build && $DC up -d && sleep 2
```

**SNI: 이름이 맞으면 0 (ok), 없거나 모르는 이름이면 기본 서버의 self-signed예요.**

```bash
at 'who -servername api.example.com; who -servername shop.example.com'
at 'who -noservername; who -servername blog.example.com'
```

**ALPN: api는 h2, http2를 켜지 않은 shop은 http/1.1이에요.**

```bash
at 'who -servername api.example.com -alpn h2,http/1.1
who -servername shop.example.com -alpn h2,http/1.1'
```

**겹치는 말이 없으면: 알림 120으로 끊겨요.**

```bash
at 'openssl s_client -connect 172.28.69.20:443 -alpn spdy/3 \
  < /dev/null 2>&1 | grep -ao "alert number.*"'
```

**주소로 부르면: 기본 서버가 답해요.** 기록의 이름이 비어 있어요.

```bash
at 'curl -sk https://172.28.69.20/' && log 1
```

**SNI와 Host를 다르게: HTTP/1.1은 shop의 내용, HTTP/2는 421이에요.**

```bash
at 'for v in --http1.1 --http2; do
  curl -s $v -H "Host: shop.example.com" https://api.example.com/ | head -2
done'
```

**모르는 이름을 거절하는 서버: unrecognized name이에요.**

```bash
at 'curl -sS --connect-to ::172.28.69.20:4443 https://blog.example.com/'
```

**ECH: plain은 진짜 이름이, ech는 겉 이름만 엿보여요.**

```bash
at 'for m in plain ech; do tap lo $m /w8/ech/ech $m; hello $m; done'
```

**옛 열쇠: 한 번 거절당한 뒤 새 열쇠를 받아 성공해요.**

```bash
at '/w8/ech/ech stale'
```

**정리**: `$DC down && rm -r certs`

**실패할 때 확인할 것**

- `/w8/ech/ech: not found`: `build`가 만든 파일이 없어요. `ls ../13-08/ech`로 봐요.
- `hello`에 아무것도 안 나와요: 녹화가 늦게 시작됐어요. 한 번 더 해요.

## 16. 핵심 요약

- SNI는 인증서를 고르는 이름, ALPN은 HTTP 버전을 고르는 목록이에요.
- 모르는 이름이면 기본 서버의 인증서가 오니, 기본 서버는 거절하게 둬요.
- SNI와 `Host`는 따로라서 둘 다 확인해요. HTTP/2에서 어긋나면 421이에요.
- ECH는 이름을 숨기지만 DoH와 함께 써야 하고, IP는 숨기지 못해요.

- 실무에서 특히: 새 서버는 `curl --resolve`로 이름을 지켜서 시험해요.
- 면접에서 특히: "왜 `Host`로는 안 되나"를 핸드셰이크의 순서로 설명해요.
- 장애 분석에서 특히: 엉뚱한 인증서가 오면 SNI를, HTTP/2가 안 되면 ALPN을 봐요.

## 17. 이해도 검증

1. **(객관식)** 서버가 여러 인증서 가운데 하나를 고를 때 보는 것은?
   ① Host 헤더 ② SNI ③ Alt-Svc ④ User-Agent
2. **(단답형)** HTTP/2와 HTTP/1.1 가운데 무엇을 쓸지 핸드셰이크 안에서 정하는 방법은?
3. **(단답형)** 연결의 이름과 요청의 이름이 달라 거절할 때의 상태 코드는?
4. **(계산)** ALPN이 없어서 TLS가 끝난 뒤 버전을 묻는다면, 왕복 70ms인 서버에서 첫 답이 얼마나 늦어지나요?
5. **(계산)** ECH의 이름 채우기가 32바이트예요. `api.example.com`(15바이트)은 몇 바이트를 더 채우나요? 왜 채울까요?
6. **(서술형)** `Host` 헤더로 인증서를 고를 수 없는 까닭은?
7. **(동작 원리)** ECH를 쓰는데 DNS가 평문이면 왜 소용이 적나요?
8. **(장애 분석)** 브라우저는 잘 되는데 모니터링 도구만 `self-signed certificate`예요. 무엇을 의심하나요?
9. **(설계)** 고객 500명의 도메인을 한 로드밸런서로 받아요. 인증서와 기본 서버를 어떻게 두겠어요?

> [!success]- 정답과 해설
> 1. **인증서를 고르는 것**: SNI예요.
> 2. **버전을 정하는 방법**: ALPN이에요.
> 3. **이름이 다를 때**: 421 Misdirected Request예요.
> 4. **따로 물을 때**: 왕복 한 번, 70ms가 늦어져요.
> 5. **채우는 양**: 17바이트예요. 채우지 않으면 암호문의 길이로 이름을 짐작할 수 있어요.
> 6. **Host로 못 고르는 까닭**: `Host`는 암호화가 시작된 뒤에 와요. 암호화를 시작하려면 인증서를 먼저 내야 해서 그때는 `Host`를 볼 수 없어요.
> 7. **DNS가 평문일 때**: 접속하기 전에 그 이름을 DNS에 물어보는 것이 그대로 보여요. TLS에서 숨겨도 이미 알려졌어요.
> 8. **모니터링 도구만 실패**: 도구가 SNI를 안 보내 기본 서버의 인증서를 받았어요. IP로 부르는지, 이름을 적는 설정이 있는지 봐요.
> 9. **고객 500명**: 도메인마다 자동 발급한 인증서를 두고 SNI로 골라요. 기본 서버는 `ssl_reject_handshake`로 끊어 다른 고객의 이름이 새지 않게 하고, 요청의 `Host`가 SNI와 맞는지도 확인해요.

## 18. 예상 기술 면접 질문

**Q1. IP 주소 하나로 여러 HTTPS 사이트를 어떻게 서비스하나요?**

- 답변: 손님이 ClientHello의 SNI에 이름을 적고, 서버가 그 이름의 인증서를 골라요. 그 뒤의 요청은 `Host`로 사이트를 나눠요.
- 꼬리 질문: SNI를 안 보내면요? (기본 서버의 인증서가 와서 이름이 안 맞아 실패해요.)

**Q2. HTTP/2를 쓸지는 언제 정해지나요?**

- 답변: TLS 핸드셰이크에서 ALPN으로 정해요. 손님이 `h2, http/1.1`을 적으면 서버가 하나를 골라요.
- 꼬리 질문: HTTP/3는요? (UDP라서 미리 알아야 해요. `Alt-Svc`나 HTTPS 레코드로 알려요.)

**Q3. HTTPS면 어떤 사이트에 접속하는지 숨겨지나요?**

- 답변: 아니요. DNS 질문과 SNI, IP가 보여요. DoH와 ECH를 함께 쓰면 이름은 숨길 수 있지만 IP는 남아요.
- 꼬리 질문: 그러면 무엇이 숨겨지나요? (경로, 헤더, 쿠키, 본문이에요.)

**Q4. 새 서버를 DNS에 올리기 전에 HTTPS를 어떻게 시험하나요?**

- 답변: `curl --resolve 이름:443:새주소`로 이름은 그대로 두고 주소만 바꿔 불러요.
- 꼬리 질문: IP로 바로 부르면 안 되나요? (SNI와 `Host`가 달라져서 진짜 손님과 다른 결과가 나와요.)

**Q5. 421은 언제 나오나요?**

- 답변: HTTP/2로 연결 하나를 여러 이름이 나눠 쓰다가, 서버가 그 이름은 이 연결로 받지 않을 때예요.
- 꼬리 질문: 손님은 어떻게 하나요? (새 연결을 만들어 다시 보내요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 인증서가 바뀌는 것, 421, 알림 번호, ECH의 바이트는 실습에서 직접 봤어요. 브라우저와 보급률은 문서로만 확인했어요.

- [RFC 6066: TLS Extensions](https://www.rfc-editor.org/rfc/rfc6066.html): SNI와 IP 주소를 적지 못하는 규칙
- [RFC 7301: ALPN](https://www.rfc-editor.org/rfc/rfc7301.html): 고르는 방법과 `no_application_protocol`(120)
- [RFC 9849: TLS Encrypted Client Hello](https://datatracker.ietf.org/doc/rfc9849/): 겉과 속, 거절과 다시 하기, GREASE
- [RFC 9110: HTTP Semantics](https://www.rfc-editor.org/rfc/rfc9110.html): 421
- [nginx: ngx_http_ssl_module](https://nginx.org/en/docs/http/ngx_http_ssl_module.html): `ssl_reject_handshake`, `ssl_ech_file`
- [nginx blog: Encrypted Client Hello Comes to NGINX](https://blog.nginx.org/blog/encrypted-client-hello-comes-to-nginx): 필요한 버전과 설정
- [Feisty Duck Newsletter 136](https://feistyduck.com/newsletter/issue_136_ech_is_done_but_can_we_make_it_work): OpenSSL 4.0과 보급의 걸림돌
- [Chromium: Intent to Ship ECH](https://groups.google.com/a/chromium.org/g/blink-dev/c/CmlXjQeNWDI)와 [Mozilla wiki: Encrypted Client Hello](https://wiki.mozilla.org/Security/Encrypted_Client_Hello): 브라우저의 지원
- [Apple Developer Forums: ECH by default](https://developer.apple.com/forums/thread/842112): 사파리의 상태(2026년 8월)
- [IFIP Networking 2026: ECH 측정 발표 자료](https://vaibhavbajpai.com/documents/talks/2026-ifip-nw-ech-slides.pdf): 켠 도메인의 수와 클라우드플레어의 비율
