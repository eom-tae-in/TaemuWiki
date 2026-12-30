---
id: "24-05"
title: "curl과 wget"
part: "24 Linux 네트워크와 실습"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Ubuntu 24.04, curl 8.5.0, GNU Wget 1.21, BusyBox 1.37"
tags: [network]
aliases: [curl, wget, curl -w, time_starttransfer, curl --resolve, curl 종료 코드, curl --fail, API 응답 시간 재기, busybox wget]
---

# 24-05. curl과 wget

**API가 느려요. 이름 찾기, 연결, TLS, 앱 가운데 어디서 느린 걸까요?**

> **한 문장 답**: `curl -w`로 단계마다의 시간을 찍으면, 요청 하나로 어느 단계가 늘었는지 보여요.

![[네트워크_24-05_대표.svg]]

**기억할 세 줄**

1. curl의 시간은 모두 **처음부터 쌓인 값**이에요. 앞 단계의 값을 빼야 그 단계의 시간이에요.
2. curl은 500을 받아도 **성공(0)으로** 끝나요. 스크립트에는 `-f`를 붙여요.
3. 주소를 바꿔 시험할 때는 `Host` 헤더가 아니라 **`--resolve`를** 써요.

## 0. 학습 정보

- **목표**
  - 요청 하나의 시간을 다섯 단계로 나눠요.
  - 종료 코드만 보고 멈춘 단계를 짚어요.
  - 스크립트와 상태 검사에서 조용히 틀리지 않게 써요.
- **선행 지식**: [[12-02_HTTP_메시지_구조|12-02 HTTP 메시지 구조]], [[13-06_TLS_1.3_핸드셰이크|13-06 TLS 1.3 핸드셰이크]], [[24-01_Linux_네트워크_구조|24-01 Linux 네트워크 구조]]
- **난이도**: 보통
- **관련 장**: [[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]], [[13-08_SNI와_ALPN과_ECH|13-08 SNI와 ALPN과 ECH]], [[24-06_dig와_이름_해석_도구|24-06 dig와 이름 해석 도구]], [[24-07_openssl_s_client|24-07 openssl s_client]], [[21-09_대용량_파일과_스트리밍|21-09 대용량 파일과 스트리밍]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 단계마다의 시간 | 3 | 5 | 5 | 4 | 5 |
| 종료 코드와 `-f` | 2 | 5 | 5 | 2 | 5 |
| `--resolve` | 2 | 4 | 5 | 2 | 5 |
| wget | 1 | 2 | 3 | 1 | 2 |

## 1. 한 문장 정의

- **curl은** 주소를 주면 요청을 보내고 받은 것을 화면에 찍는 도구예요. 요청의 거의 모든 것을 바꿔 볼 수 있어요.
- **wget은** 주소를 주면 **파일로** 내려받는 도구예요. 끊기면 다시 받는 일을 잘해요.

## 2. 쉽게 이해하기

> [!tip] 비유: 구간마다 시계를 누르는 배달
> 배달이 60분 걸렸어요. 총시간만 알면 가게가 느린지 길이 막혔는지 몰라요. 주문 접수, 조리 끝, 출발, 도착마다 시각을 적어 두면 **어느 구간이 늘었는지** 보여요.

**비유와 다른 점**: curl이 적는 것은 구간의 길이가 아니라 **시각이에요.** 조리 시간을 알려면 "조리 끝"에서 "접수"를 빼야 해요.

## 3. 등장 배경

브라우저로 확인하면 캐시, 쿠키, 확장 프로그램, 화면 그리기가 섞여요. 서버만 보고 싶을 때는 **요청 하나를 그대로** 보내는 도구가 필요해요.

curl은 서버에도, 컨테이너에도, 내 노트북에도 있어서 **어디서 보내느냐를 바꿔 가며** 견줄 수 있어요. 내 노트북에서는 느린데 서버 안에서는 빠르면 그 사이의 길이 문제예요.

## 4. 핵심 개념

### 4.1 시간은 빼서 읽어요

`-w`는 끝난 뒤에 찍을 글을 정해요. 앱이 300ms를 쉬는 주소를 재 봤어요. 상대까지의 왕복은 50ms예요.

| curl이 적은 값 | 본 값 | 이 단계의 시간 |
|---|--:|---|
| `time_namelookup` | 1ms | 이름 찾기 1ms |
| `time_connect` | 53ms | TCP 연결 52ms |
| `time_appconnect` | 109ms | TLS 56ms |
| `time_starttransfer` | 462ms | **요청이 가고 첫 바이트가 올 때까지 353ms** |
| `time_total` | 462ms | 내려받기 0ms |

`time_starttransfer`를 "앱의 시간"이라고 부르는 일이 많은데, 462ms에는 이름 찾기부터 다 들어 있어요. `time_appconnect`를 뺀 353ms도 **왕복 50ms가 들어 있는** 값이에요. 앱이 쓴 시간은 300ms쯤이에요.

TCP가 왕복 한 번, TLS 1.3이 한 번, 요청이 한 번이라 **아무 일도 안 하는 앱도 왕복 세 번**(150ms)이 걸려요. 세 칸이 고르게 늘었으면 앱이 아니라 거리나 길이 문제예요.

`http://`로 재면 `time_appconnect`가 0이에요. 그때는 `time_connect`를 빼요.

### 4.2 앱의 진짜 요청은 첫 요청과 달라요

curl 한 번에 주소 둘을 주면 연결을 다시 써요.

![[네트워크_24-05_재사용.svg]]

앱은 연결 풀을 쓰니 대개 **둘째 요청과 같은 모양**이에요. curl 한 번으로 잰 163ms를 "API가 163ms 걸려요"라고 적으면 실제보다 세 배로 말한 것이에요.

반대로 앱의 요청이 늘 첫 요청처럼 느리면 연결을 다시 안 쓰고 있는 것이에요([[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]]).

### 4.3 종료 코드로 멈춘 곳을 알아요

![[네트워크_24-05_종료_코드.svg]]

모두 직접 만들어 본 오류예요.

| 코드 | 글 | 흔한 까닭 |
|--:|---|---|
| 6 | `Could not resolve host` | DNS, **카드나 길이 없을 때도**([[24-01_Linux_네트워크_구조\|24-01 Linux 네트워크 구조]]) |
| 7 | `Failed to connect` | 앱이 안 떠 있음, 거절 |
| 28 | `Operation timed out` | 어느 단계든 시간이 다 됨 |
| 35 | `wrong version number` | HTTP 포트에 `https://`로 보냄 |
| 60 | `no alternative certificate subject name` | 인증서의 이름이 다름 |
| 22 | `returned error: 502` | `-f`를 붙였고 상태가 400 이상 |

28은 **어디서** 시간이 다 됐는지 글에 나와요. `Failed to connect … Timeout`이면 연결 중이고, `0 bytes received`면 연결한 뒤 답을 기다리던 중이에요.

### 4.4 404도 500도 curl에게는 성공이에요

앱을 죽여 502가 오게 하고 종료 코드를 봤어요.

| 명령 | 종료 코드 | 본문 |
|---|--:|---|
| `curl 주소` | **0** | 오류 화면을 그대로 찍음 |
| `curl -f 주소` | 22 | 안 찍음 |
| `curl --fail-with-body 주소` | 22 | 찍음 |

curl의 일은 "답을 받아 오는 것"이고, 502도 답이에요. 그래서 `curl 주소 && 배포`는 **502가 와도 배포해요.**

상태 검사에는 네 가지를 늘 함께 써요.

```bash
curl -fsS --connect-timeout 2 --max-time 5 http://localhost:8080/health
```

| 글자 | 까닭 |
|---|---|
| `-f` | 400 이상이면 실패로 끝나게 |
| `-s`, `-S` | 진행 막대는 숨기고 오류의 글은 보이게 |
| `--connect-timeout` | 이름 찾기부터 TLS까지의 한도. 안 적으면 **300초** |
| `--max-time` | 전체의 한도. 안 적으면 **한도가 없어요** |

### 4.5 주소만 바꿔 보내려면 --resolve예요

새 서버로 옮기기 전에, DNS를 안 바꾸고 새 서버의 주소로 시험하고 싶어요.

| 방법 | 결과 |
|---|---|
| `curl -H 'Host: api.example.com' https://198.51.100.20/` | **60, 인증서의 이름이 달라요** |
| `curl --resolve api.example.com:443:198.51.100.20 https://api.example.com/` | 200 |

HTTPS에서는 서버가 `Host` 헤더를 보기 **전에** TLS가 먼저예요. 이때 이름(SNI)을 보내고 인증서의 이름을 견주는데, `Host` 헤더는 그 단계에 영향을 못 줘요([[13-08_SNI와_ALPN과_ECH|13-08 SNI와 ALPN과 ECH]]). `--resolve`는 이름은 그대로 두고 **주소만** 바꿔서 TLS까지 진짜와 같아요.

이때 `-k`를 붙여 60을 넘기지 마세요. 검사를 끄면 **틀린 서버에 붙어도 모르고** 200이라고 믿게 돼요.

### 4.6 -d는 JSON이 아니에요

| 명령 | 보내는 `Content-Type` |
|---|---|
| `curl -d '{"a":1}' 주소` | `application/x-www-form-urlencoded` |
| `curl --json '{"a":1}' 주소` | `application/json` |

`-d`는 메서드를 저절로 POST로 바꾸지만 종류는 **폼**이라고 말해요. 스프링의 `@RequestBody`는 이것을 415로 거절해요. curl 7.82부터 있는 `--json`을 쓰거나 `-H 'Content-Type: application/json'`을 함께 적어요.

### 4.7 --retry는 아무 때나 다시 하지 않아요

| 일어난 일 | `--retry 2` |
|---|---|
| 502 | 1초, 2초 쉬고 두 번 더 |
| 시간 초과 | 두 번 더 |
| 연결 거절(7) | **안 해요.** `--retry-connrefused`를 붙여야 해요 |
| 404 | 안 해요 |

앱이 뜨기를 기다리는 스크립트에서 `--retry`만 적으면 앱이 포트를 열기 전에 **한 번 만에 포기해요.** 21ms 만에 끝나는 것을 봤어요.

> [!note]- 더 깊이: --retry에는 -f를 함께 붙여요
> `curl --retry 5 -o /dev/null 주소`가 502를 받고 다시 하지 않은 채 **종료 코드 23**(쓰기 오류)으로 끝났어요.
>
> 다시 하기 전에 curl은 이미 쓴 오류 화면을 파일에서 지우려고 하는데, `/dev/null`은 지울 수 없어서 포기한 것이에요(8.5.0의 소스에 그렇게 되어 있어요). `-f`를 붙이면 오류 화면을 안 쓰니 문제가 없어요.

## 5. 내부 구조

`curl -v`의 줄은 맨 앞 글자로 갈려요.

| 앞 글자 | 뜻 |
|---|---|
| `*` | curl의 혼잣말. 주소, 연결, TLS |
| `>` | 내가 보낸 헤더 |
| `<` | 받은 헤더 |
| `{`, `}` | 받은 바이트, 보낸 바이트의 수 |

문제를 볼 때는 `*` 줄에서 셋을 먼저 찾아요.

```text
* Connected to api.example.com (198.51.100.20) port 443
* SSL connection using TLSv1.3 / TLS_AES_256_GCM_SHA384 / …
* using HTTP/2
```

**정말 생각한 주소로 갔는지**가 첫 줄에 있어요. 환경 변수 `https_proxy`가 있으면 curl은 말없이 프록시로 가요. 이때는 이 줄에 프록시의 주소가 나와요.

`-v`에는 `Authorization` 헤더와 쿠키가 그대로 나와요. 다른 사람에게 보낼 때는 지워요.

## 6. 내부 동작 원리

`curl https://api.example.com/bikes/123`이 시계를 누르는 차례예요.

1. 이름을 찾아요. 앱과 같은 차례로 `/etc/hosts`부터 봐요. **`time_namelookup`**
2. TCP로 연결해요. SYN을 보내고 SYN-ACK를 받을 때까지예요. **`time_connect`**
3. TLS로 열쇠를 나누고 인증서를 확인해요. **`time_appconnect`**
4. 요청을 보내고 첫 바이트를 기다려요. **`time_starttransfer`**
5. 끝까지 받아요. **`time_total`**

DNS 서버가 첫 질문을 놓치게 했더니 `time_namelookup`만 **5.003초**로 늘고, 그 뒤의 간격은 평소와 같았어요. 이름을 찾는 라이브러리가 5초를 기다렸다 다시 물어서예요. **딱 5초가 늘었으면 DNS부터** 봐요.

`-L`로 옮겨 가기(301)를 따라가면 시간이 한데 섞여요. 앞의 요청들에 쓴 시간은 `time_redirect`에 따로 적혀요.

## 7. 시각화

느린 요청을 단계로 나눈 뒤 볼 곳이에요.

```mermaid
flowchart TB
    A["단계마다의 시간을 재요"] --> B{"이름 찾기가<br>늘었나요?"}
    B -->|"네"| B1["dig, resolv.conf<br>딱 5초면 잃은 DNS 질문"]
    B -->|"아니요"| C{"TCP와 TLS가<br>함께 늘었나요?"}
    C -->|"네"| C1["거리와 손실, mtr<br>연결을 다시 써요"]
    C -->|"TLS만"| C2["서버의 CPU"]
    C -->|"아니요"| D{"첫 바이트까지가<br>늘었나요?"}
    D -->|"네"| D1["서버의 로그, DB"]
    D -->|"아니요"| D2["응답의 크기, 대역폭<br>압축"]
```

## 8. 실제 데이터 예시

`-w '%{json}'`은 모든 값을 JSON으로 줘요. 값을 빼는 일을 `jq`에게 시켜 한 줄로 만들었어요.

```text
이름 1 | TCP 51 | TLS 57 | 앱 52 | 받기 0 | 합계 161ms, 상태 200
이름 1 | TCP 51 | TLS 57 | 앱 353 | 받기 0 | 합계 463ms, 상태 200
이름 1 | TCP 51 | TLS 57 | 앱 54 | 받기 275 | 합계 437ms, 상태 200
이름 1 | TCP 52 | TLS 0 | 앱 51 | 받기 0 | 합계 104ms, 상태 301
```

평소의 요청, 300ms를 쉬는 앱, 500KB 응답, `http://`로 보낸 요청의 차례예요. `http://`는 301이라 **옮겨 가라는 답만** 잰 것이에요. 빠르다고 좋아하면 안 돼요.

## 9. 실제 코드 및 설정 예시

**명령: 단계마다의 시간을 찍어요.** 바꿀 값은 주소예요.

```bash
curl -s -o /dev/null https://api.example.com/bikes/123 -w '
이름 %{time_namelookup}  TCP %{time_connect}  TLS %{time_appconnect}
첫 바이트 %{time_starttransfer}  끝 %{time_total}
상태 %{http_code}  HTTP/%{http_version}  상대 %{remote_ip}
'
```

**명령: 새 서버를 DNS보다 먼저 시험해요.** `198.51.100.20`이 새 서버의 주소예요.

```bash
curl -fsS --resolve api.example.com:443:198.51.100.20 \
  https://api.example.com/bikes/123
```

**설정: 앱이 뜰 때까지 기다려요.** 배포 스크립트에 쓰는 줄이에요. 1초, 2초, 4초로 늘려 쉬면서 60초까지 해요.

```bash
curl -fsS -o /dev/null --max-time 3 \
  --retry 10 --retry-connrefused --retry-max-time 60 \
  http://localhost:8080/actuator/health
```

**설정: Docker의 상태 검사예요.** Alpine 이미지에는 curl이 없고 BusyBox의 wget만 있어요. `-T`는 답을 기다리는 초예요.

```dockerfile
HEALTHCHECK --interval=10s --timeout=3s \
  CMD wget -q -T 2 -O /dev/null http://localhost:8080/health || exit 1
```

BusyBox의 wget은 GNU wget과 **같은 프로그램이 아니에요.** `-T`와 `--timeout`은 되는데 `--connect-timeout`이나 `--waitretry`를 적으면 `unrecognized option`으로 실패해요. 앱은 멀쩡한데 상태 검사만 실패하는 까닭이 이것일 수 있어요.

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| curl | 요청의 모든 것을 바꾸고, 단계마다의 시간을 줘요 | 기본값이 너그러워요. 500도 성공이고 한도가 없어요 |
| wget | 파일로 받고, 끊긴 곳부터 이어받고, 400 이상이면 저절로 실패예요 | HTTP/2를 못 쓰고, 시간을 나눠 재지 못해요 |

## 11. 관련 기술과 비교

| | curl 8.5 | GNU wget 1.21 | BusyBox wget |
|---|---|---|---|
| 받은 것을 두는 곳 | 화면 | 파일 | 파일 |
| 301을 따라가나 | `-L`을 붙여야 | 저절로 | 저절로 |
| 502일 때 종료 코드 | 0(`-f`면 22) | 8 | 1 |
| 다시 하기 | 0번 | **20번** | 없음 |
| 답을 기다리는 한도 | 없음 | 900초 | 900초 |

`wget`은 502를 실패로 치지만 **조용한 상대에게는 20번이나** 다시 해요. 스크립트에는 `-t 1 -T 5`를 붙여요.

종료 코드의 숫자도 달라요. GNU wget은 4가 네트워크, 5가 인증서, 8이 서버의 오류예요.

## 12. 실제 서비스 적용 사례

- **서비스 사이의 시간 재기**: 같은 요청을 노트북, 로드밸런서 뒤의 서버, Pod 안에서 보내 견줘요. 값이 뛰는 곳 사이에 문제가 있어요.
- **DNS를 바꾸기 전의 시험**: `--resolve`로 새 서버의 인증서, 헤더, 응답을 미리 확인해요.
- **외부 감시**: 5분마다 단계별 시간을 남겨 두면 "어제부터 느려요"에 **어느 단계부터인지** 답할 수 있어요.

## 13. 장애 상황과 해결 방법

### 13.1 상태 검사가 초록색인데 서비스는 502예요

**상황**: 배포 스크립트가 "정상"이라고 하고 끝났는데 모든 요청이 502예요.

**원인**: `curl http://localhost/health && echo 정상`이었어요. 502를 받아도 curl은 0으로 끝나요.

**확인**: 같은 명령 뒤에 `echo $?`를 치면 0이에요. `-w '%{http_code}'`로는 502예요.

**임시 해결**: 옛 버전으로 되돌려요. **근본 해결**: `-f`와 `--max-time`을 붙여요. **재발 방지**: 일부러 앱을 끄고 상태 검사가 **실패하는지** 한 번 봐요.

### 13.2 가끔 요청이 딱 5초 늦어요

**상황**: 외부 API 호출의 0.5%가 5초를 넘어요. API 회사는 문제없다고 해요.

**원인**: 우리 쪽에서 보낸 DNS 질문이 가끔 사라져요. 이름 찾기가 5초 뒤에 다시 물어요.

**확인**: 요청을 되풀이해 재면 느린 요청의 `time_namelookup`만 5초예요. 나머지 단계는 평소와 같아요.

**임시 해결**: `resolv.conf`에 `options timeout:1`을 넣어 1초로 줄여요. **근본 해결**: 질문이 사라지는 곳을 찾고, 서버마다 DNS 캐시를 둬요. **재발 방지**: 앱의 HTTP 클라이언트에서 이름 찾기 시간을 따로 재요.

### 13.3 노트북에서는 되는데 서버에서만 "Connection refused"예요

**상황**: 같은 curl이 서버에서만 7로 실패해요.

**원인**: 서버에 예전에 넣은 `https_proxy` 환경 변수가 남아 있어요. curl이 사라진 프록시로 가요.

**확인**: 오류의 글에 **API가 아닌 주소와 포트**(3128 같은)가 있어요. `env | grep -i proxy`로 봐요.

**임시 해결**: `curl --noproxy '*'`로 다시 보내요. **근본 해결**: 환경 변수를 지우거나 `no_proxy`에 넣어요. **재발 방지**: 자바 앱은 이 변수를 **저절로 안 봐요.** curl과 앱의 결과가 다르면 프록시부터 견줘요.

## 14. 자주 하는 오해

- **"`time_starttransfer`가 앱의 시간이에요."** 이름 찾기부터 쌓인 값이에요. `time_appconnect`를 빼고, 왕복 한 번도 빼요.
- **"curl이 성공했으니 API가 정상이에요."** `-f`가 없으면 500도 0이에요.
- **"`Host` 헤더를 바꾸면 새 서버를 시험할 수 있어요."** HTTPS에서는 인증서에서 막혀요. `--resolve`를 써요.
- **"`-k`는 귀찮은 경고를 끄는 글자예요."** 상대가 진짜인지 확인하는 일을 끄는 글자예요.
- **"`-I`로 재면 가벼워서 좋아요."** `HEAD` 요청이라 앱이 다른 길로 답할 수 있어요. 재려는 요청 그대로 보내요.

## 15. 실습

**환경**: [[24-01_Linux_네트워크_구조|24-01 Linux 네트워크 구조]]의 상자예요. `sea 25 0`은 긴 선을 늘려 왕복을 50ms로 만들고, `steps 주소`는 단계마다의 시간을 한 줄로 찍어요.

**준비: 상자를 켜고 멀리 있는 서버로 만들어요.**

```bash
cd _examples/24-01 && . ./lib.sh && . ../24-05/more.sh && up && sea 25 0
```

**네 요청 견주기: 늘어나는 칸이 달라요.**

```bash
steps https://api.example.com/bikes/123
steps 'https://api.example.com/slow?ms=300'
steps 'https://api.example.com/big?kb=500'
steps http://api.example.com/bikes/123
```

**연결을 다시 쓰기: 첫 요청 163ms, 둘째 52ms예요.**

```bash
on laptop curl -s -w '%{time_total} 새 연결 %{num_connects}개\n' \
  -o /dev/null https://api.example.com/bikes/123 \
  -o /dev/null https://api.example.com/bikes/123
```

**주소만 바꾸기: `Host` 헤더는 60, `--resolve`는 200이에요.**

```bash
on laptop curl -s -o /dev/null -w '코드 %{exitcode}\n' \
  -H 'Host: api.example.com' https://198.51.100.20/bikes/123
on laptop curl -s -o /dev/null -w '상태 %{http_code}\n' \
  --resolve api.example.com:443:198.51.100.20 \
  https://api.example.com/bikes/123
```

**잃어버린 DNS 질문: 이름 찾기만 5초예요.** 2초 뒤에 DNS를 되살려요.

```bash
quiet dns udp 53; (sleep 2; loud dns) &
steps https://api.example.com/bikes/123
```

**앱이 죽음: 그냥 보내면 0, `-f`면 22, wget은 8이에요.**

```bash
town pkill -f town/app.py; sleep 0.3; url=https://api.example.com/bikes/123
on laptop curl -s -o /dev/null $url; echo "curl: $?"
on laptop curl -fsS $url; echo "curl -f: $?"
on laptop wget -qO- $url; echo "wget: $?"
```

**다시 하기: 502는 3초 동안 세 번, 거절은 한 번 만에 끝나요.**

```bash
time on laptop curl -fsS --retry 2 $url
time on laptop curl -fsS --retry 2 http://198.51.100.20:81/
time on laptop curl -fsS --retry 2 --retry-connrefused \
  http://198.51.100.20:81/
```

**정리**: `down`

## 16. 핵심 요약

- `-w`의 시간은 쌓인 값이라 앞 단계를 빼서 읽어요.
- 종료 코드 6은 이름, 7은 연결, 28은 시간, 35와 60은 TLS예요.
- `-f`가 없으면 500도 성공이에요.
- `--resolve`는 주소만 바꾸고 TLS는 진짜와 같게 해요.
- 실무에서 특히: 스크립트에는 `-fsS --connect-timeout --max-time`을 늘 붙여요.
- 면접에서 특히: 요청 하나를 DNS, TCP, TLS, 첫 바이트, 내려받기로 나눠 말할 수 있어야 해요.
- 장애 분석에서 특히: 딱 5초가 늘었으면 DNS예요.

## 17. 이해도 검증

1. **(객관식)** `curl http://localhost/health && deploy`에서 상태 검사가 503을 돌려줬어요. 무슨 일이 생기나요?
   ① 배포가 멈춰요 ② 배포가 돼요 ③ curl이 다시 해요 ④ 종료 코드가 22예요
2. **(단답형)** DNS를 안 바꾸고 새 서버의 주소로 HTTPS 요청을 보내는 옵션은?
3. **(단답형)** curl의 종료 코드 7은 어느 단계의 실패인가요?
4. **(계산)** `time_namelookup` 0.004, `time_connect` 0.034, `time_appconnect` 0.095, `time_starttransfer` 0.525, `time_total` 0.530이에요. 단계마다 몇 ms인가요? 앱이 쓴 시간은 어림잡아 얼마인가요?
5. **(계산)** 왕복이 200ms인 서버로 새 연결의 HTTPS(TLS 1.3) 요청을 보내요. 앱이 10ms를 쓰면 첫 바이트까지 얼마인가요? 연결을 다시 쓰면요?
6. **(서술형)** `-k`로 60 오류를 넘기면 안 되는 까닭은요?
7. **(동작 원리)** `Host` 헤더를 바꿔도 HTTPS 요청이 실패하는 까닭은요?
8. **(장애 분석)** TLS 칸만 30ms에서 900ms로 늘고 TCP 칸은 그대로예요. 어디를 보나요?
9. **(설계)** 외부 결제 API가 느려졌는지 바로 알 수 있게 감시를 만들려고 해요. 무엇을 어디서 재고 언제 알리나요?

> [!success]- 정답과 해설
> 1. **503과 `&&`**: 배포가 돼요. `-f`가 없으면 503도 종료 코드 0이에요.
> 2. **주소만 바꾸기**: `--resolve 이름:443:주소`예요.
> 3. **코드 7**: TCP 연결이에요. 이름은 찾았어요.
> 4. **단계 나누기**: 이름 4, TCP 30, TLS 61, 첫 바이트까지 430, 내려받기 5ms예요. 왕복이 30ms쯤이니 앱은 400ms쯤 썼어요.
> 5. **왕복 200ms**: TCP 200 + TLS 200 + 요청 200 + 앱 10 = 610ms예요. 다시 쓰면 210ms예요.
> 6. **`-k`의 위험**: 상대가 진짜인지 확인하지 않아요. 틀린 서버나 가운데의 누군가에게 토큰을 보내도 모르고, 고쳐야 할 인증서 문제도 숨어요.
> 7. **`Host`와 TLS**: 헤더는 TLS가 끝난 뒤에 가요. 인증서의 이름을 견주는 일은 그 전에, 주소창에 적은 이름으로 해요.
> 8. **TLS만 느림**: 왕복이 그대로이니 길은 괜찮아요. 서버의 CPU가 바빠 서명 계산이 밀렸거나, 서버가 인증서를 확인하느라 다른 곳(클라이언트 인증서 확인 등)을 기다리는지 봐요.
> 9. **결제 API 감시**: 우리 서버에서 1분마다 같은 요청(조회처럼 안전한 것)을 보내 다섯 단계의 시간과 종료 코드를 남겨요. 한 번의 튐이 아니라 5분 동안의 가운데 값과 느린 1%로 알려요. 단계가 나뉘어 있으니 이름과 TCP가 늘면 우리 쪽이나 길, 첫 바이트가 늘면 상대라고 바로 말할 수 있어요.

## 18. 예상 기술 면접 질문

**Q1. API 응답이 느릴 때 네트워크 문제인지 애플리케이션 문제인지 어떻게 구분하나요?**

- 답변: curl의 `-w`로 DNS, TCP 연결, TLS, 첫 바이트, 전체 시간을 나눠 봐요. 연결과 TLS가 함께 늘었으면 왕복 지연이고, 연결은 그대로인데 첫 바이트까지가 늘었으면 서버의 처리 시간이에요. 같은 요청을 서버 안에서도 보내 견줘요.
- 꼬리 질문: curl로 잰 시간이 애플리케이션의 지표보다 긴 까닭은요? (curl은 매번 새 연결이라 TCP와 TLS가 들어가요. 애플리케이션은 연결 풀을 써요.)

**Q2. 헬스 체크를 curl로 만들 때 주의할 점은요?**

- 답변: 기본값에서는 HTTP 오류도 종료 코드 0이라 `-f`를 붙여요. 전체 시간 한도가 없으니 `--max-time`을 꼭 줘요. 이미지에 curl이 없어 BusyBox wget을 쓰면 옵션이 다른 것도 확인해요.
- 꼬리 질문: 애플리케이션이 뜨는 중이라 연결이 거절되면요? (`--retry`는 연결 거절을 다시 하지 않으니 `--retry-connrefused`를 붙이거나 시작 유예 시간을 둬요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 시간, 종료 코드, 다시 하기, `Content-Type`은 직접 봤어요. 스프링의 415는 [[12-06_콘텐츠_협상과_본문_형식|12-06 콘텐츠 협상과 본문 형식]]에서 봤어요.

- [everything curl: Available --write-out variables](https://everything.curl.dev/usingcurl/verbose/all-variables.html): 시간 변수의 뜻
- [curl 8.5.0 문서: retry](https://raw.githubusercontent.com/curl/curl/curl-8_5_0/docs/cmdline-opts/retry.d): 다시 하는 상태와 쉬는 시간
- [curl 8.5.0 문서: fail](https://raw.githubusercontent.com/curl/curl/curl-8_5_0/docs/cmdline-opts/fail.d): `-f`가 완전하지 않은 때(401, 407)
- [curl 8.5.0 문서: connect-timeout](https://raw.githubusercontent.com/curl/curl/curl-8_5_0/docs/cmdline-opts/connect-timeout.d): 이름 찾기부터 TLS까지라는 뜻
- [curl 8.5.0 소스: tool_operate.c](https://raw.githubusercontent.com/curl/curl/curl-8_5_0/src/tool_operate.c): 다시 하기 전에 파일을 지우는 곳
- [GNU Wget: Download Options](https://www.gnu.org/software/wget/manual/html_node/Download-Options.html): 20번, 900초
- [GNU Wget: Exit Status](https://www.gnu.org/software/wget/manual/html_node/Exit-Status.html): 종료 코드
