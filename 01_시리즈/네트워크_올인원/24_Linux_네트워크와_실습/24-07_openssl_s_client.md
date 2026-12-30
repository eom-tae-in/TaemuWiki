---
id: "24-07"
title: "openssl s_client"
part: "24 Linux 네트워크와 실습"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Ubuntu 24.04, OpenSSL 3.0.13, nginx 1.24, MySQL 8.4"
tags: [network]
aliases: [openssl s_client, s_client, openssl x509, checkend, 인증서 확인 명령, Verify return code]
---

# 24-07. openssl s_client

**`Verify return code: 0 (ok)`이 나왔어요. 인증서는 정상일까요?**

> **한 문장 답**: 아직 몰라요. 이 명령은 인증서에 **적힌 이름**을 확인하지 않고, 인증서를 못 받았을 때도 같은 글을 찍어요.

![[네트워크_24-07_대표.svg]]

**기억할 세 줄**

1. 이름까지 확인하려면 `-verify_hostname 이름`을 붙여요.
2. 성공했는지는 글이 아니라 종료 코드로 봐요. 그러려면 `-verify_return_error`가 필요해요.
3. IP로 접속할 때는 `-servername`으로 이름을 함께 보내요. 안 보내면 **다른 인증서**를 볼 수 있어요.

## 0. 학습 정보

- **목표**
  - 서버가 보낸 인증서의 이름, 기한, 사슬을 읽어요.
  - 결과 코드로 만료, 중간 인증서 빠짐, 이름 다름을 가려요.
  - 만료를 미리 알리는 검사를 만들어요.
- **선행 지식**: [[13-04_인증서와_신뢰_체인|13-04 인증서와 신뢰 체인]], [[13-08_SNI와_ALPN과_ECH|13-08 SNI와 ALPN과 ECH]], [[24-05_curl과_wget|24-05 curl과 wget]]
- **난이도**: 보통
- **관련 장**: [[13-06_TLS_1.3_핸드셰이크|13-06 TLS 1.3 핸드셰이크]], [[13-09_인증서의_만료와_갱신과_폐기|13-09 인증서의 만료와 갱신과 폐기]], [[13-10_mTLS|13-10 mTLS]], [[13-11_TLS_종료_위치|13-11 TLS 종료 위치]], [[24-06_dig와_이름_해석_도구|24-06 dig와 이름 해석 도구]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 받은 인증서 읽기 | 2 | 4 | 5 | 2 | 5 |
| 결과 코드와 종료 코드 | 1 | 3 | 5 | 1 | 5 |
| `-servername` | 2 | 3 | 5 | 2 | 4 |
| 만료 검사 | 1 | 3 | 5 | 1 | 5 |

## 1. 한 문장 정의

**`openssl s_client`는** 서버와 TLS 연결을 맺고 그 과정에서 주고받은 것을 보여 주는 도구예요. `openssl`은 인증서와 암호를 다루는 명령 묶음이고, `s_client`는 그 가운데 하나예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 신분증을 복사해 주는 사람
> 문 앞에서 신분증을 받아 앞뒤를 복사해 줘요. 위조인지도 봐요. 하지만 **내가 찾던 사람인지는** 묻지 않으면 말해 주지 않아요.

**비유와 다른 점**: 브라우저와 curl은 찾던 이름인지 늘 확인하고, 아니면 연결을 끊어요. `s_client`는 문제를 찾아도 **연결을 계속해요.** 고장 난 서버를 들여다보려고 만든 도구라서예요.

## 3. 등장 배경

HTTPS가 실패하면 앱은 "인증서 오류"라고만 해요. 무엇을 받았기에 그런지는 안 보여요. curl도 이유 한 줄만 줘요.

`s_client`는 실패한 연결에서도 **받은 인증서 자체를** 꺼내 줘요. HTTP가 아닌 곳(MySQL, 메일 서버)의 TLS도 볼 수 있어요.

## 4. 핵심 개념

### 4.1 0 (ok)은 세 가지 뜻일 수 있어요

같은 명령을 세 서버에 보냈고, 세 번 모두 마지막 줄이 같았어요.

```text
Verify return code: 0 (ok)
```

| 서버 | 실제로는 | curl의 종료 코드 |
|---|---|--:|
| 맞는 서버 | 정상 | 0 |
| `shop.example.com`의 인증서를 준 서버 | **이름이 달라요** | 60 |
| TLS를 안 쓰는 80번 포트 | **인증서를 못 받았어요** | 35 |

`0 (ok)`은 "확인한 것 가운데 틀린 것이 없었다"는 뜻이에요. 이름은 확인하지 않았고, 80번 포트에서는 확인할 것이 아예 없었어요.

**정확히 말하면** `s_client`가 기본으로 보는 것은 믿는 기관까지 서명이 이어지는지, 기한 안인지, 서버용 인증서인지예요. 이름을 견주는 것은 `-verify_hostname`을 적어야 해요.

### 4.2 이름과 종료 코드까지 확인하는 모양이 있어요

`s_client`는 문제가 있어도 연결을 계속해서, 만료된 인증서에도 종료 코드가 0이에요. 두 옵션을 함께 붙이면 달라져요.

```bash
openssl s_client -connect api.example.com:443 \
  -verify_hostname api.example.com -verify_return_error \
  < /dev/null > /dev/null 2>&1; echo $?
```

`-verify_hostname`은 이름을 견주고, `-verify_return_error`는 틀리면 **그 자리에서 끊고 1로** 끝내요. 이름이 다른 서버, 만료된 서버, 80번 포트 모두 1이었어요.

`< /dev/null`은 "보낼 것이 없다"는 뜻이에요. 없으면 연결한 뒤 입력을 기다리며 **멈춰 있어요.**

### 4.3 IP로 물으면 다른 인증서가 와요

서버 하나가 인증서를 둘 갖고 있을 때예요.

![[네트워크_24-07_이름_없이.svg]]

서버는 손님이 처음에 적어 보낸 이름(SNI)을 보고 인증서를 골라요. IP만 적으면 보낼 이름이 없어서 서버가 **기본 인증서를** 줘요.

그래서 로드밸런서 뒤의 서버를 하나씩 볼 때는 주소와 이름을 따로 적어요.

```bash
openssl s_client -connect 198.51.100.20:443 -servername api.example.com
```

`-connect`에 이름을 적었으면 그 이름이 저절로 SNI로 가요. SNI의 동작은 [[13-08_SNI와_ALPN과_ECH|13-08 SNI와 ALPN과 ECH]]에 있어요.

### 4.4 결과 코드의 숫자가 고칠 곳을 알려 줘요

서버를 일부러 하나씩 틀리게 켜고 본 값이에요.

| 코드 | 글 | 고칠 곳 |
|--:|---|---|
| 10 | `certificate has expired` | 서버. 갱신했다면 다시 읽게 해요 |
| 18 | `self-signed certificate` | 서버. 스스로 서명한 인증서예요 |
| 19 | `self-signed certificate in certificate chain` | **나.** 그 회사의 루트를 안 믿어요 |
| 20 | `unable to get local issuer certificate` | 사슬의 끝을 서명한 곳을 내가 몰라요 |
| 21 | `unable to verify the first certificate` | 서버. **중간 인증서를 안 보냈어요** |
| 62 | `hostname mismatch` | 부른 이름이나 서버의 설정 |

19는 서버가 루트까지 보냈는데 내 목록에 없다는 뜻이에요. MySQL이 스스로 만든 인증서가 이랬어요.

**언제 헷갈리나**: 중간 인증서를 빠뜨린 서버는 21이지만, `-verify_return_error`를 붙이면 **20에서 멈춰요.** 첫 문제에서 끊기 때문이에요. curl의 글도 20과 같아요. 이때는 받은 인증서의 수를 세요.

### 4.5 만료는 종료 코드로 미리 알아요

`-checkend 초`는 "앞으로 이 시간 안에 끝나나요?"를 물어요.

![[네트워크_24-07_남은_날.svg]]

```bash
openssl s_client -connect api.example.com:443 < /dev/null 2> /dev/null \
  | openssl x509 -noout -checkend $((14 * 86400))
```

86,400은 하루의 초예요. 접속을 못 해 인증서가 없을 때도 1이라, 감시에 쓰면 **서버가 죽은 것도** 함께 걸려요.

파일이 아니라 **서버가 내미는 것**을 보는 것이 중요해요. 파일은 갱신됐는데 서버가 옛 것을 들고 있는 일이 잦아요([[13-09_인증서의_만료와_갱신과_폐기|13-09 인증서의 만료와 갱신과 폐기]]).

> [!note]- 더 깊이: TLS 버전을 골라서 시험하기
> `-tls1_2`나 `-tls1_3`을 붙이면 그 버전만으로 물어요. `New, TLSv1.2, Cipher is …`가 나오면 받은 것이에요. `Cipher is (NONE)`이면 실패예요.
>
> 옛 버전(`-tls1_1`)이 막혔는지 볼 때는 조심해야 해요. Ubuntu 24.04의 OpenSSL은 자기가 먼저 옛 버전을 거절해서 `no protocols available`이 나와요. **서버에게 묻지도 못한 것**이에요. `-cipher 'DEFAULT:@SECLEVEL=0'`을 붙여야 서버의 답을 봐요([[13-13_HTTPS_적용|13-13 HTTPS 적용]]의 확인 스크립트가 이렇게 해요).

## 5. 내부 구조

출력을 위에서부터 덩어리로 나누면 이래요.

| 덩어리 | 볼 것 |
|---|---|
| `depth=2 …`, `verify error:…` | 사슬을 확인하는 중에 나온 말. **오류 통로**로 나와요 |
| `Certificate chain` | 서버가 보낸 인증서의 차례. `s:`는 주인, `i:`는 서명한 곳 |
| `Server certificate` | 서버 인증서의 원본(`BEGIN CERTIFICATE`) |
| `New, TLSv1.3, Cipher is …` | 정해진 버전과 암호 |
| `ALPN protocol: h2` | HTTP/2가 되는지. `-alpn h2`를 붙였을 때만 |
| `Verify return code` | 확인의 마지막 결과 |

`Certificate chain`은 **서버가 보낸 것**이에요. 내 컴퓨터가 확인에 쓴 사슬은 `depth=` 줄이에요. 둘의 수가 다른 것이 보통이에요. 루트는 서버가 안 보내고 내가 이미 갖고 있어요.

## 6. 내부 동작 원리

인증서 문제를 풀 때의 차례예요.

1. `-connect`로 이어요. `Connection refused`면 TLS가 아니라 포트의 문제예요.
2. `no peer certificate available`이 있는지 봐요. 있으면 인증서를 받기 전에 끝난 것이에요.
3. `Certificate chain`의 서버 인증서(`0 s:`)가 내가 부른 서비스인지 봐요. 아니면 `-servername`부터 확인해요.
4. 한 인증서의 `i:`가 다음 인증서의 `s:`와 같은지 봐요. 서버 인증서 하나뿐이면 중간이 빠진 것이에요.
5. `-verify_hostname`을 붙여 결과 코드를 읽어요.
6. 여기까지 모두 맞는데 앱만 실패하면 **앱의 믿는 목록**이에요. 자바는 자기 목록을 따로 써요.

인증서를 받기 전에 끝났을 때의 오류는 두 가지가 흔해요.

- `wrong version number`: 상대가 TLS가 아닌 글로 답했어요. 포트가 틀렸거나 STARTTLS가 필요한 곳이에요.
- `alert handshake failure`: 상대는 TLS인데 버전이나 암호가 안 맞아요.

STARTTLS는 보통의 글로 말을 시작한 뒤 "이제 TLS로 바꿔요"라고 하는 방식이에요. MySQL과 메일 서버가 그래요.

## 7. 시각화

```mermaid
flowchart TB
    A{"인증서를<br>받았나요?"} -->|"아니요"| B["포트, STARTTLS<br>TLS 버전"]
    A -->|"네"| C{"내가 부른<br>이름인가요?"}
    C -->|"아니요"| D["servername을 보냈는지<br>서버의 기본 인증서"]
    C -->|"네"| E{"결과 코드는<br>몇인가요?"}
    E -->|"10, 18, 21"| F["서버를 고쳐요"]
    E -->|"0, 19"| G["앱이 믿는<br>목록을 봐요"]
```

## 8. 실제 데이터 예시

중간 인증서를 빠뜨린 서버와 맞는 서버의 `Certificate chain`이에요.

**빠뜨린 서버: 서버 인증서 하나로 끝나요.**

```text
 0 s:CN = api.example.com
   i:CN = Town Issuing CA
```

**맞는 서버: 서버 인증서의 `i:`와 다음 인증서의 `s:`가 같아요.**

```text
 0 s:CN = api.example.com
   i:CN = Town Issuing CA
 1 s:CN = Town Issuing CA
   i:CN = Town Root CA
```

끝에 있는 `Town Root CA`는 내 컴퓨터가 이미 믿는 루트예요. 여기까지 닿으면 이어진 것이에요.

## 9. 실제 코드 및 설정 예시

**명령: 이름과 기한만 봐요.** 바꿀 값은 주소예요.

```bash
openssl s_client -connect api.example.com:443 < /dev/null 2> /dev/null \
  | openssl x509 -noout -subject -issuer -dates -ext subjectAltName
```

**결과: `Subject Alternative Name`이 진짜로 견주는 이름이에요.**

```text
subject=CN = api.example.com
issuer=CN = Town Issuing CA
notBefore=Dec 24 22:45:25 2026 GMT
notAfter=Mar 24 22:45:25 2027 GMT
X509v3 Subject Alternative Name:
    DNS:api.example.com
```

**명령: 짧은 요약만 봐요.**

```bash
openssl s_client -brief -connect api.example.com:443 < /dev/null
```

**명령: MySQL의 인증서를 봐요.** `-starttls`에는 `smtp`, `postgres`, `ldap`도 적을 수 있어요. 안 붙이면 `wrong version number`예요.

```bash
openssl s_client -connect 10.0.20.40:3306 -starttls mysql < /dev/null
```

**명령: HTTP 요청을 손으로 보내요.** `-quiet`는 인증서의 글을 숨기고, 입력이 끝나도 답을 기다리게 해요.

```bash
printf '%s\r\n' 'GET /bikes/123 HTTP/1.1' 'Host: api.example.com' \
  'Connection: close' '' \
  | openssl s_client -quiet -connect api.example.com:443 2> /dev/null
```

`-quiet` 없이 보냈더니 **답이 오기 전에 끊겨** 응답이 안 나왔어요.

**설정: 만료 14일 전에 알리는 검사예요.** 매일 한 번 돌려요. 도메인의 목록과 알리는 방법을 바꿔요.

```bash
for h in api.example.com shop.example.com; do
  timeout 10 openssl s_client -connect "$h:443" -verify_hostname "$h" \
    -verify_return_error < /dev/null 2> /dev/null \
    | openssl x509 -noout -checkend $((14 * 86400)) > /dev/null 2>&1 \
    || echo "$h: 인증서가 틀렸거나, 14일 안에 끝나거나, 접속할 수 없어요"
done
```

## 10. 장점과 단점

| 좋은 점 | 나쁜 점 |
|---|---|
| 실패한 연결에서도 받은 인증서를 봐요 | 기본값은 이름을 안 보고 실패해도 0이에요 |
| HTTP가 아닌 TLS도 봐요 | 출력이 길고 오류의 글이 어려워요 |
| 거의 모든 서버에 있어요 | 버전마다 기본값과 글이 조금 달라요 |

## 11. 관련 기술과 비교

| 알고 싶은 것 | 도구 |
|---|---|
| 손님이 성공하나 | `curl -v`. 이름까지 확인해요 |
| 무엇을 받았나 | `openssl s_client` |
| 파일 속 인증서 | `openssl x509 -in 파일 -noout -text` |
| 자바가 믿는 목록 | `keytool -list -cacerts` |
| 버전과 암호 전체 | `testssl.sh`, SSL Labs. 내가 운영하는 곳에만 써요 |

둘을 함께 쓰면 빨라요. curl은 실패하는데 `s_client`만 0이면 이름의 문제이고, 둘 다 되는데 앱만 실패하면 앱의 목록이에요.

## 12. 실제 서비스 적용 사례

- **서버 여러 대의 갱신 확인**: 주소만 바꾸고 `-servername`은 그대로 두어 한 대씩 `-enddate`를 견줘요. 한 대만 옛 날짜인 것을 찾아요.
- **배포 전 점검**: 새 로드밸런서로 DNS를 바꾸기 전에 IP로 접속해 이름과 사슬을 확인해요.
- **회사의 검사 장비**: `issuer`에 회사 이름이 나오면 중간에서 TLS를 풀어 보는 장비가 있는 것이에요. 외부 API가 회사에서만 실패하는 까닭이 돼요.

## 13. 장애 상황과 해결 방법

### 13.1 점검은 초록색인데 손님은 인증서 오류예요

**상황**: 새 서버를 붙인 뒤 점검 스크립트는 통과했는데 브라우저가 이름이 다르다고 해요.

**원인**: 스크립트가 `Verify return code: 0`이라는 글만 찾았어요. 서버는 다른 서비스의 인증서를 주고 있었어요.

**확인**: `-verify_hostname 이름`을 붙이면 62가 나와요.

**임시 해결**: 새 서버를 로드밸런서에서 빼요. **근본 해결**: 서버에 맞는 인증서를 넣어요. **재발 방지**: 점검을 두 옵션과 종료 코드로 바꾸고, 일부러 틀린 이름을 넣어 실패하는지 봐요.

### 13.2 브라우저는 되는데 서버의 호출만 실패해요

**상황**: 협력사 API가 브라우저에서는 열리는데 우리 서버에서는 `unable to get local issuer certificate`예요.

**원인**: 협력사가 중간 인증서를 안 보내요. 브라우저는 전에 본 중간 인증서를 기억하거나 스스로 받아 와서 넘어가요.

**확인**: `Certificate chain`에 서버 인증서 하나만 있고 결과 코드가 21이에요.

**임시 해결**: 그 중간 인증서를 우리 서버의 믿는 목록에 잠깐 더해요. 확인을 끄지는 않아요. **근본 해결**: 협력사가 중간까지 이어 붙인 파일로 바꿔요. **재발 방지**: 협력사 주소도 매일 검사해요.

### 13.3 인증서를 갱신했는데 만료 오류가 나요

**상황**: 갱신 작업은 성공했는데 손님의 일부가 만료 오류를 봐요.

**원인**: 서버 세 대 가운데 한 대의 nginx가 새 파일을 다시 읽지 않았어요.

**확인**: 세 대의 IP에 `-servername`을 붙여 하나씩 `-enddate`를 봐요. 한 대만 지난 날짜예요.

**임시 해결**: 그 서버에서 `nginx -s reload`를 해요. **근본 해결**: 갱신 도구의 "끝나면 할 일"에 다시 읽기를 넣어요. **재발 방지**: 도메인이 아니라 **서버마다** 기한을 감시해요.

## 14. 자주 하는 오해

- **"`Verify return code: 0`이면 정상이에요."** 이름을 안 봤고, 인증서를 못 받았어도 0이에요.
- **"`s_client`가 0으로 끝났으니 성공이에요."** 만료된 인증서에도 종료 코드는 0이에요.
- **"`-showcerts`로 나온 것이 확인된 사슬이에요."** 서버가 보낸 것을 그대로 찍은 목록이에요.
- **"`subject`의 CN이 맞으면 돼요."** 브라우저는 `subjectAltName`만 봐요. `-ext subjectAltName`으로 확인해요.
- **"오류가 나니 `curl -k`로 넘겨요."** 확인을 끄면 가짜 서버도 받아요. 코드가 가리키는 곳을 고쳐요.

## 15. 실습

**환경**: [[24-01_Linux_네트워크_구조|24-01 Linux 네트워크 구조]]의 상자예요. `shops`가 포트마다 한 곳씩 틀린 서버를 켜요. 모두 이 상자 안에만 있어요.

| 포트 | 서버 | 포트 | 서버 |
|--:|---|--:|---|
| 443 | 맞는 서버 | 8443 | 다른 이름 |
| 8441 | 끝난 인증서 | 8444 | 스스로 서명 |
| 8442 | 중간 빠짐 | 8445 | 열흘 남음 |

**준비: 상자와 서버를 켜요.** `ask`는 `openssl s_client … < /dev/null`이에요.

```bash
cd _examples/24-01 && . ./lib.sh && . ../24-07/more.sh && up && shops
A=api.example.com
```

**0 (ok)의 함정: 맞는 서버, 다른 이름, TLS가 없는 포트가 모두 0이에요.**

```bash
for p in 443 8443 80; do
  echo "$p $(ask -connect $A:$p | grep 'return code')"
done
```

**이름과 종료 코드까지: 443만 0이고 나머지는 1이에요.**

```bash
for p in 443 8443 80 8441 8442; do
  ask -connect $A:$p -verify_hostname $A -verify_return_error > /dev/null
  echo "$p 종료 코드 $?"
done
```

**결과 코드: 10, 21, 18이 차례로 나와요.**

```bash
for p in 8441 8442 8444; do
  echo "$p $(ask -connect $A:$p | grep 'return code')"
done
```

**IP로 접속: 이름을 안 보내면 `shop`, 보내면 `api`예요.** 9443은 인증서를 둘 가진 서버예요.

```bash
ask -connect 198.51.100.20:9443 | grep ^subject
ask -connect 198.51.100.20:9443 -servername $A | grep ^subject
```

**14일 안에 끝나는지: 443은 0, 8445와 8441은 1이에요.**

```bash
for p in 443 8445 8441; do
  ask -connect $A:$p | days 14; echo "$p 종료 코드 $?"
done
```

**정리**: `down`

## 16. 핵심 요약

- `s_client`는 실패한 연결에서도 받은 인증서를 보여 주는 도구예요.
- 기본값은 이름을 견주지 않고, 인증서에 문제가 있어도 0으로 끝나요.
- 확인할 때는 `-verify_hostname`과 `-verify_return_error`를 함께 붙여요.
- 결과 코드 10은 만료, 21은 중간 인증서 빠짐, 62는 이름 다름이에요.
- 실무에서 특히: `-checkend`로 서버마다 만료를 미리 알려요.
- 면접에서 특히: 브라우저만 되는 까닭을 중간 인증서로 설명해요.
- 장애 분석에서 특히: IP로 볼 때는 `-servername`을 빠뜨리지 않아요.

## 17. 이해도 검증

1. **(객관식)** `openssl s_client -connect 10.0.0.50:443`에서 엉뚱한 서비스의 인증서가 나왔어요. 먼저 할 일은?
   ① 인증서를 새로 발급해요 ② `-servername`을 붙여 다시 봐요 ③ 서버를 다시 켜요 ④ 방화벽을 열어요
2. **(단답형)** 인증서의 이름이 부른 이름과 맞는지 확인하는 `s_client`의 옵션은?
3. **(단답형)** `wrong version number`가 뜻하는 흔한 상황 하나는?
4. **(계산)** 30일 안에 끝나는지 물으려면 `-checkend`에 몇을 적나요?
5. **(계산)** 인증서가 3월 24일에 끝나고 `-checkend`에 14일을 적었어요. 며칠부터 1을 돌려주나요?
6. **(서술형)** `s_client`가 만료된 인증서에도 연결을 계속하는 까닭은요?
7. **(동작 원리)** `Certificate chain`에는 인증서가 둘인데 `depth`는 0에서 2까지 셋이에요. 왜 다른가요?
8. **(장애 분석)** 서버에서 curl은 되고 `s_client`도 0인데, 자바 앱만 `PKIX path building failed`예요. 어디를 보나요?
9. **(설계)** 도메인 20개, 도메인마다 서버 3대의 인증서를 감시하려고 해요. 무엇을 어떻게 검사할지 정해 보세요.

> [!success]- 정답과 해설
> 1. **엉뚱한 인증서**: `-servername`을 붙여 다시 봐요. IP로 접속하면 이름이 안 가서 기본 인증서가 와요.
> 2. **이름 확인**: `-verify_hostname`이에요.
> 3. **`wrong version number`**: TLS가 아닌 포트에 물었거나, STARTTLS가 필요한 서버예요.
> 4. **30일**: 30 × 86,400 = 2,592,000이에요.
> 5. **알리기 시작하는 날**: 14일 전인 3월 10일부터예요(같은 시각 기준).
> 6. **계속하는 까닭**: 진단하는 도구라서예요. 끊어 버리면 무엇이 잘못됐는지, 어떤 인증서를 받았는지 볼 수 없어요.
> 7. **수가 다른 까닭**: 서버는 서버 인증서와 중간 인증서만 보내요. 루트는 내 컴퓨터의 목록에서 찾아 이어 붙인 것이에요.
> 8. **자바만 실패**: 서버와 사슬은 맞아요. 자바가 따로 쓰는 믿는 목록에 루트가 있는지 `keytool -list -cacerts`로 봐요.
> 9. **감시**: 60곳을 IP로 접속하되 `-servername`과 `-verify_hostname`에 도메인을 적어요. `-verify_return_error`와 `-checkend`로 이름, 사슬, 남은 날을 봐요. 종료 코드가 0이 아니면 도메인과 서버를 함께 알려요. 일부러 끝난 인증서로 알림이 오는지 시험해요.

## 18. 예상 기술 면접 질문

**Q1. 브라우저에서는 접속되는데 서버 간 호출에서만 인증서 오류가 나요. 어떻게 분석하나요?**

- 답변: `openssl s_client`에 `-servername`을 지정해 접속하고 서버가 보낸 체인을 봐요. 서버 인증서만 있고 결과가 21이면 중간 인증서 누락이에요. 체인이 완전하면 클라이언트의 신뢰 저장소를 확인해요.
- 꼬리 질문: 브라우저는 왜 되나요? (중간 인증서를 캐시하거나 인증서에 적힌 주소에서 직접 받아 오기 때문이에요.)

**Q2. 인증서 만료로 장애가 나지 않게 하려면요?**

- 답변: 갱신을 자동화하고, 파일이 아니라 서버가 실제로 제공하는 인증서의 만료일을 외부에서 매일 검사해요. 서버 단위로 확인하고 만료 전에 알림을 받아요. 갱신 후 재적용까지 자동화 범위에 넣어요.
- 꼬리 질문: 검사 스크립트가 제대로 동작하는지는 어떻게 아나요? (만료된 인증서와 이름이 다른 인증서로 실패하는지 시험해요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 결과 코드(10, 18, 19, 20, 21, 62), 종료 코드, SNI에 따른 인증서, MySQL의 STARTTLS는 직접 봤어요. `testssl.sh`, SSL Labs, `alert handshake failure`, 브라우저가 중간 인증서를 채우는 것은 이 장에서 돌려 보지 않았어요.

- [OpenSSL 3.0: openssl-s_client](https://docs.openssl.org/3.0/man1/openssl-s_client/): 시험용 도구라 오류 뒤에도 계속한다는 설명, `-servername`의 기본값, `-verify_return_error`, `-quiet`, `-starttls`
- [OpenSSL 3.0: openssl-verification-options](https://docs.openssl.org/3.0/man1/openssl-verification-options/): `-verify_hostname`
- [OpenSSL 3.0: openssl-x509](https://docs.openssl.org/3.0/man1/openssl-x509/): `-checkend`, `-ext`
