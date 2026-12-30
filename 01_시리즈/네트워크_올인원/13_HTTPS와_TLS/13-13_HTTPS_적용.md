---
id: "13-13"
title: HTTPS 적용
part: "13 HTTPS와 TLS"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, nginx 1.29.8, Spring Boot 4.2.1, JDK 25.0.5, curl 8.18, OpenSSL 3.5"
tags: [network]
aliases: [HTTPS 적용, HTTPS 설정, AWS ACM, ACM, SSL 번들, SSL Bundle, reload-on-update, ELBSecurityPolicy, ssl_protocols, HTTPS 점검]
---

# 13-13. HTTPS 적용

**내 브라우저에서는 https로 잘 열리는데, 협력사 서버에서는 우리 API가 안 된대요. 무엇을 빠뜨렸을까요?**

> **한 문장 답**: "열린다"와 "제대로 붙였다"는 달라요. 붙인 뒤에 사슬, 버전, 리다이렉트, 갱신을 하나씩 확인해야 해요.

![[네트워크_13-13_대표.svg]]

**기억할 세 줄**

1. 인증서는 **저절로 갱신되고 다시 읽히는 곳**에 붙여요.
2. 사슬은 **중간 인증서까지** 보내고, 80번은 https로 보내기만 해요.
3. 붙인 뒤에는 브라우저가 아니라 **점검 스크립트**로 확인해요.

## 0. 학습 정보

- **목표**
  - nginx와 Spring Boot에 https를 붙이고 점검표를 모두 통과시켜요.
  - AWS에서 ACM 인증서를 ALB에 붙이는 순서를 알아요.
  - 인증서를 바꿨을 때 누가 새것을 내미는지 확인해요.
- **선행 지식**: [[13-04_인증서와_신뢰_체인|13-04 인증서와 신뢰 체인]], [[13-09_인증서의_만료와_갱신과_폐기|13-09 인증서의 만료와 갱신과 폐기]], [[13-11_TLS_종료_위치|13-11 TLS 종료 위치]]
- **난이도**: 보통
- **관련 장**: [[12-08_리다이렉트와_포워드|12-08 리다이렉트와 포워드]], [[13-10_mTLS|13-10 mTLS]], [[14-09_HSTS와_Mixed_Content|14-09 HSTS와 Mixed Content]], [[20-11_AWS_ALB와_NLB|20-11 AWS ALB와 NLB]], [[27-12_WAF와_Shield와_ACM|27-12 WAF와 Shield와 ACM]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| nginx 설정 | 1 | 4 | 5 | 3 | 5 |
| Spring Boot 설정 | 1 | 5 | 3 | 3 | 4 |
| ACM과 ALB | 1 | 4 | 5 | 3 | 4 |
| 붙인 뒤 점검 | 1 | 4 | 5 | 2 | 5 |

## 1. 한 문장 정의

**HTTPS 적용**은 서버에 인증서와 개인 키를 넣고, 받아 줄 TLS 버전을 정하고, http로 온 손님을 https로 보내고, 인증서가 계속 바뀌게 만드는 일이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 가게 문에 자물쇠 달기
> 자물쇠를 다는 것은 금방이에요. 뒷문(80번)을 그대로 열어 두지 않았는지, 낡은 열쇠(TLS 1.0)로도 열리지 않는지, 열쇠를 바꾸는 날을 누가 챙기는지까지 봐야 끝나요.

**비유와 다른 점**은 자물쇠를 잘못 달아도 주인은 모를 수 있다는 거예요. 내 브라우저는 빠진 것을 스스로 메워서 열어 주고, 다른 손님만 못 들어와요.

## 3. 등장 배경

예전에는 인증서를 사고, 파일을 받아 서버마다 넣고, 1년 뒤에 되풀이했어요. 지금은 인증서가 무료이고 기간이 짧아져서, 붙이는 일보다 **계속 바뀌게 해 두는 일**이 더 중요해졌어요.

설정의 정답도 바뀌어요. 그래서 외우지 않고 모질라의 권고처럼 계속 고쳐지는 기준을 따라요. 2026년의 권고는 TLS 1.2와 1.3만 받고, 양자 컴퓨터에 견디는 X25519MLKEM768을 앞에 두는 거예요.

## 4. 핵심 개념

### 4.1 어디에 붙일지부터 정해요

앞에 로드밸런서가 있으면 거기에 붙이는 것이 가장 편해요. 서버가 한 대면 nginx에, 앞에 아무것도 없는 안쪽 서비스면 Spring Boot에 직접 붙여요. 둘 이상에 붙이는 것이 **다시 잠그기**예요([[13-11_TLS_종료_위치|13-11 TLS 종료 위치]]).

Spring Boot만 바깥에 바로 두는 것은 권하지 않아요. 80번에서 https로 보내기, 느린 손님 막기, 정적 파일을 앞에서 처리하는 편이 쉬워요.

### 4.2 브라우저에서 열리는 것은 확인이 아니에요

![[네트워크_13-13_점검_결과.svg]]

첫 설정도 크롬에서는 열려요. 중간 인증서가 빠져도 크롬은 스스로 받아 오기 때문이에요. curl, Java, Node는 그러지 않아서 **서버끼리의 호출만** 실패해요([[13-04_인증서와_신뢰_체인|13-04 인증서와 신뢰 체인]]).

**TLS 1.0을 받으면** 오래된 손님은 편하지만 약한 암호로 끌려 내려갈 길이 남아요. 요즘 브라우저는 쓰지 않으니 끄는 것이 맞아요.

### 4.3 파일을 바꾼다고 모두 새것을 내미는 것은 아니에요

![[네트워크_13-13_바꾼_뒤.svg]]

Spring Boot는 SSL 번들에 `reload-on-update: true`를 켜면 파일을 지켜보다가 다시 읽어요. 톰캣과 네티가 이 기능을 받아요. 기본은 꺼짐이라, 켜지 않으면 nginx처럼 옛것을 계속 내밀어요.

### 4.4 AWS에서는 이름표 하나로 끝나요

![[네트워크_13-13_ACM.svg]]

ACM은 CNAME을 확인해 도메인의 주인인지 봐요. 이 CNAME은 갱신할 때도 다시 봐요. "발급됐으니 지워도 되겠지" 하고 지우면 **다음 갱신이 조용히 실패**해요.

**걸리는 곳**이 셋 있어요.

- CloudFront에 붙일 인증서는 **버지니아 북부(us-east-1)에서** 신청해야 해요. ALB는 ALB가 있는 리전이에요.
- 보통의 ACM 인증서는 파일로 꺼낼 수 없어서 EC2의 nginx에 못 넣어요. 꺼낼 수 있는 것을 따로 신청하거나(돈이 들어요) certbot을 써요.
- 어디에도 붙이지 않은 인증서는 저절로 갱신되지 않아요.

## 5. 내부 구조

### 5.1 필요한 파일은 둘이에요

| 무엇 | certbot의 파일 | 넣는 곳 |
|---|---|---|
| 서버 인증서 + 중간 인증서 | `fullchain.pem` | nginx `ssl_certificate`, Spring `keystore.certificate` |
| 개인 키 | `privkey.pem` | nginx `ssl_certificate_key`, Spring `keystore.private-key` |

`cert.pem`에는 서버 인증서만 있어요. 이름이 그럴듯해서 이것을 넣는 실수가 중간 인증서가 빠지는 가장 흔한 까닭이에요.

예전의 Spring Boot는 이 둘을 `.p12`로 묶어야 했어요. 지금은 PEM 파일을 그대로 읽어요.

### 5.2 ALB의 보안 정책

ALB에서는 TLS 버전과 암호를 하나씩 고르지 않고 **보안 정책**이라는 묶음을 골라요.

| 만든 방법 | 아무 말도 안 하면 |
|---|---|
| 콘솔 | `ELBSecurityPolicy-TLS13-1-2-Res-PQ-2025-09`: 1.2와 1.3, 양자 내성 |
| CLI, CloudFormation, CDK | `ELBSecurityPolicy-2016-08`: **1.0과 1.1도 받고 1.3은 못 해요** |

코드로 만들 때는 정책 이름을 꼭 적어요.

## 6. 내부 동작 원리

### 6.1 http로 온 손님을 보내는 순서

주소창에 이름만 적으면 처음에는 http로 갈 수 있어요. 80번이 301로 https 주소를 알려 주고, 브라우저가 다시 와요. 이 첫 요청은 평문이라 가운데서 가로챌 수 있어요.

그래서 https 답에 **HSTS**(`Strict-Transport-Security`)를 붙여 "다음부터는 바로 https로 오세요"라고 알려요. 한번 받은 브라우저는 정한 기간 동안 http로 가지 않아요. 잘못 켜면 **되돌리기 어려우니** 5분에서 시작해 괜찮으면 늘려요([[14-09_HSTS와_Mixed_Content|14-09 HSTS와 Mixed Content]]).

### 6.2 80번을 아예 닫으면 안 되나

닫으면 주소만 적은 손님이 못 들어올 수 있고, certbot의 HTTP-01도 80번으로 와요. 열어 두되 **보내기와 숙제 확인만** 하게 해요.

API는 달라요. 프로그램이 실수로 http를 불렀을 때 301로 보내 주면, 토큰이 이미 평문으로 지나간 뒤인데 아무도 모르고 넘어가요. API 전용 주소는 80번에서 거절하는 편이 나아요.

## 7. 시각화

![[네트워크_13-13_합친_그림.svg]]

## 8. 실제 데이터 예시

점검 스크립트를 고친 설정에 돌린 결과예요.

```text
사슬과 이름            0 (ok)
보낸 인증서 수         2
tls1                   거절
tls1_2                 받음
tls1_3                 받음
HTTP 버전              2
http로 부르면          301 https://api.example.com/
HSTS                   max-age=300
```

첫 설정에서는 사슬이 이렇게 나와요. 인증서를 하나만 보냈어요.

```text
사슬과 이름            21 (unable to verify the first certificate)
보낸 인증서 수         1
```

## 9. 실제 코드 및 설정 예시

**설정: nginx의 뼈대예요.** 이름, 인증서 파일, 뒤쪽 주소를 내 것으로 바꿔요.

```nginx
ssl_protocols       TLSv1.2 TLSv1.3;
ssl_session_cache   shared:tls:10m;
server { listen 443 ssl default_server; ssl_reject_handshake on; }  # 모르는 이름
server {
  listen 80;
  server_name api.example.com;
  location /.well-known/acme-challenge/ { root /var/www/html; }
  location / { return 301 https://$host$request_uri; }
}
server {
  listen 443 ssl;
  http2 on;
  server_name api.example.com;
  ssl_certificate     /etc/letsencrypt/live/api.example.com/fullchain.pem;
  ssl_certificate_key /etc/letsencrypt/live/api.example.com/privkey.pem;
  add_header Strict-Transport-Security "max-age=300" always;  # 괜찮으면 늘려요
  location / { proxy_pass http://10.0.10.87:8080; }
}
```

뒤쪽에 넘길 `X-Forwarded-*` 머리말은 [[13-11_TLS_종료_위치|13-11 TLS 종료 위치]]의 설정을 그대로 더해요.

**설정: Spring Boot가 직접 https를 받아요.** 파일 위치만 바꿔요.

```yaml
server:
  port: 8443
  http2.enabled: true            # 켜지 않으면 HTTP/1.1만 해요
  ssl.bundle: web
spring.ssl.bundle.pem.web:
  reload-on-update: true         # 파일이 바뀌면 다시 읽어요. 기본은 꺼짐
  keystore.certificate: file:/certs/fullchain.pem
  keystore.private-key: file:/certs/privkey.pem
```

`file:`로 적어야 지켜볼 수 있어요. `classpath:`에 넣으면 개인 키가 이미지에 들어가고 바꾸려면 다시 배포해야 해요.

**명령: AWS에서 신청하고 붙여요.** 실제 AWS에서 돌려 보지는 않았어요. ARN과 도메인을 내 것으로 바꿔요.

```bash
aws acm request-certificate --domain-name api.example.com \
  --validation-method DNS                       # 답으로 온 CNAME을 DNS에 넣어요
aws elbv2 create-listener --load-balancer-arn "$ALB" \
  --protocol HTTPS --port 443 \
  --ssl-policy ELBSecurityPolicy-TLS13-1-2-Res-PQ-2025-09 \
  --certificates CertificateArn="$CERT" \
  --default-actions Type=forward,TargetGroupArn="$TG"
aws elbv2 create-listener --load-balancer-arn "$ALB" \
  --protocol HTTP --port 80 --default-actions \
  'Type=redirect,RedirectConfig={Protocol=HTTPS,Port=443,StatusCode=HTTP_301}'
```

**명령: 붙인 뒤 확인해요.** 내가 운영하는 도메인을 적어요.

```bash
bash _examples/13-13/check.sh api.example.com
```

## 10. 장점과 단점

| 붙이는 곳 | 장점 | 단점 |
|---|---|---|
| ALB와 ACM | 갱신과 교체를 잊어도 돼요 | AWS 안에서만, 세밀한 설정은 못 해요 |
| nginx와 certbot | 어디서나 되고 자세히 정해요 | 갱신과 다시 읽기를 우리가 돌봐요 |
| Spring Boot | 앱까지 암호문으로 와요 | 앱마다 인증서를 나눠 줘야 해요 |

## 11. 관련 기술과 비교

| 기준 | ACM | Let's Encrypt와 certbot | 쿠버네티스 cert-manager |
|---|---|---|---|
| 인증서가 있는 곳 | AWS가 보관, 꺼내지 못함(기본) | 내 서버의 파일 | 쿠버네티스 Secret |
| 바꿔 끼우기 | AWS가 | `--deploy-hook` | Ingress가 Secret을 다시 읽음 |
| 맞는 곳 | ALB, CloudFront, API Gateway | EC2, 집, 다른 회사의 서버 | 쿠버네티스 |

## 12. 실제 서비스 적용 사례

- **흔한 AWS 구성**: ALB에 ACM 인증서를 붙이고 뒤는 http나 자체 서명 https로 둬요. ALB는 뒤쪽 인증서를 확인하지 않아요.
- **개발 환경**: `mkcert`처럼 내 컴퓨터에만 믿게 하는 인증 기관을 만들어 써요. 그 루트의 개인 키는 남에게 주면 안 돼요.
- **ACM의 ACME**: 2026년 7월부터 ACM도 ACME로 45일짜리 인증서를 줘요. certbot이나 cert-manager에서 ACM을 부를 수 있어요.

## 13. 장애 상황과 해결 방법

### 13.1 브라우저는 되는데 협력사 서버만 실패해요

**상황**: 협력사의 Java 서버가 `PKIX path building failed`라고 해요.

**원인**: `cert.pem`을 넣어서 중간 인증서를 안 보내요. 크롬은 스스로 받아서 열려요.

**확인**: 점검 스크립트의 "보낸 인증서 수"가 1인지 봐요.

**임시 해결과 근본 해결**: `fullchain.pem`으로 바꾸고 다시 읽게 해요. 협력사에 중간 인증서를 넣어 달라고 하지 않아요. **재발 방지**: 배포 뒤에 브라우저가 아니라 `curl`로 확인해요.

### 13.2 ACM 인증서가 "검증 대기 중"에 멈췄어요

**상황**: 신청한 지 한 시간이 지나도 발급되지 않아요.

**원인**: CNAME이 없거나 이름이 두 번 붙었어요. DNS 화면이 뒤에 도메인을 저절로 붙이는데 전체 이름을 적으면 `_abc.api.example.com.example.com`이 돼요.

**확인**: `dig +short CNAME _abc….api.example.com`이 ACM이 준 값을 답하는지 봐요. CAA 레코드가 있으면 `amazon.com`을 허락하는지도 봐요([[11-05_DNS_레코드|11-05 DNS 레코드]]).

**임시 해결과 근본 해결**: 레코드를 고쳐요. **재발 방지**: 인증서와 CNAME을 테라폼 같은 코드로 함께 만들어요.

### 13.3 https를 켠 뒤 쿠키와 리다이렉트가 이상해요

**상황**: 로그인하면 `http://`로 돌아가거나 쿠키에 `Secure`가 없어요.

**원인**: 앞에서 풀고 넘겼는데 Spring Boot가 http로 왔다고 알고 있어요.

**확인**: `request.isSecure()`나 답의 `Location`이 `http://`인지 봐요.

**임시 해결**: 앞쪽에서 `Location`을 고쳐요(nginx `proxy_redirect`). **근본 해결**: 앞쪽이 `X-Forwarded-Proto`를 적고 Spring Boot가 읽게 해요([[13-11_TLS_종료_위치|13-11 TLS 종료 위치]]). **재발 방지**: 로그인 흐름을 https 주소로 도는 자동 테스트를 둬요.

## 14. 자주 하는 오해

- **"브라우저에서 자물쇠가 보이면 끝이다."** 사슬이 빠져도 보일 수 있어요.
- **"ACM 인증서를 내려받아 서버에 넣는다."** 기본으로는 꺼낼 수 없어요.
- **"Spring Boot는 `.jks`나 `.p12`여야 한다."** PEM 파일을 그대로 읽어요.
- **"301을 걸면 http는 안전하다."** 첫 요청은 이미 평문으로 지나갔어요.
- **"암호 목록은 길수록 호환이 좋다."** 낡은 것까지 받을 뿐이에요. 1.2와 1.3의 기본 목록이면 요즘 손님은 모두 돼요.

## 15. 실습

**환경**: Docker. `web`이 앞쪽 nginx, `app`이 Spring Boot예요. 처음에는 nginx를 흔한 첫 설정(`first.conf`)으로 켜고, 뒤에서 고친 설정(`good.conf`)으로 바꿔요.

**준비: Spring Boot를 만들고 켜요.** 이미 만들었으면 건너뛰어요. 처음에는 내려받느라 몇 분 걸려요.

```bash
docker image inspect netlab-tls:1 > /dev/null 2>&1 \
  || docker build -t netlab-tls:1 _examples/13-03
[ -f _examples/13-13/secure/target/app.jar ] || docker run --rm \
  -v "$PWD/_examples/13-13/secure:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd _examples/13-01 && . ./lib.sh && . ../13-13/real.sh
certs 'pki; peers' && $DC up -d && sleep 5
check() { at 'bash /w13/check.sh api.example.com /certs/root.crt'; }
```

**흔한 첫 설정: 사슬이 21, TLS 1.0을 받고, http가 200이에요.**

```bash
check
```

**고친 설정: 사슬이 0 (ok), 1.2와 1.3만, http는 301이에요.**

```bash
front good; check
```

**http로 와도: 한 번 옮겨 가서 https로 답을 받아요.**

```bash
at 'curl -sL http://api.example.com/ -w "옮겨 간 횟수 %{num_redirects}\n"'
```

**Spring Boot에 바로: HTTP/2로 말하고, http로 부르면 TLS가 필요하다고 해요.**

```bash
at 'curl -s --connect-to ::172.28.69.50:8443 https://api.example.com/ \
  -o /dev/null -w "HTTP/%{http_version}\n"; curl -s http://172.28.69.50:8443/'
```

**인증서 바꾸기: Spring Boot는 잠시 뒤 새 일련번호, nginx는 옛 일련번호예요.**

```bash
serial 172.28.69.50:8443; certs 'leaf api api.example.com inter 45'; sleep 14
serial 172.28.69.50:8443; serial 172.28.69.20:443
```

**nginx도 다시 읽으면: 두 일련번호가 같아져요.**

```bash
$DC exec -T web nginx -s reload 2> /dev/null; sleep 1; serial 172.28.69.20:443
```

**정리**: `CONF=good $DC down && rm -r certs`

**실패할 때 확인할 것**

- Spring Boot가 바로 꺼져요: `$DC logs app`에 `peers.crt`가 없다고 하면 `certs 'pki; peers'`를 안 한 거예요.
- 일련번호가 안 바뀌어요: 조금 더 기다려요. Mac이나 Windows의 Docker Desktop에서는 파일이 바뀐 신호가 컨테이너에 늦게 갈 수 있어요. 이 부분은 직접 확인하지 못했어요.

## 16. 핵심 요약

- 저절로 갱신되고 다시 읽히는 곳에 붙이고, `fullchain.pem`을 넣어요.
- TLS 1.2와 1.3만 받고, 80번은 보내기와 숙제 확인만 해요.
- ACM은 CNAME을 남겨 두고 어딘가에 붙여 둬야 갱신돼요.
- AWS를 코드로 만들 때는 보안 정책의 이름을 적어요.

- 실무에서 특히: 붙인 직후와 인증서를 바꾼 직후에 점검 스크립트를 돌려요.
- 면접에서 특히: 어디서 풀고, 누가 갱신하고, http를 어떻게 하는지를 차례로 말해요.
- 장애 분석에서 특히: "브라우저만 된다"면 사슬, "https인데 http로 돌아간다"면 `X-Forwarded-Proto`예요.

## 17. 이해도 검증

1. **(객관식)** nginx의 `ssl_certificate`에 넣을 certbot의 파일은?
   ① cert.pem ② chain.pem ③ fullchain.pem ④ privkey.pem
2. **(단답형)** Spring Boot가 바뀐 인증서를 다시 읽게 하는 설정은?
3. **(단답형)** CloudFront에 붙일 ACM 인증서를 신청할 리전은?
4. **(계산)** HSTS를 `max-age=31536000`으로 켰다가 하루 만에 https에 문제가 생겨 껐어요. 이미 받은 브라우저는 며칠 동안 http로 못 오나요?
5. **(계산)** 198일짜리 인증서를 끝나기 45일 전에 갱신해요. 받은 지 며칠째이고, 1년에 몇 번쯤인가요?
6. **(서술형)** API 전용 주소에서 http를 301로 보내지 않고 거절하는 편이 나은 까닭은?
7. **(동작 원리)** 중간 인증서가 빠졌는데 크롬에서는 열리는 까닭은?
8. **(장애 분석)** 코드로 만든 ALB만 보안 점검에서 "TLS 1.0 허용"이 나왔어요. 콘솔로 만든 것은 괜찮아요. 왜 그럴까요?
9. **(설계)** EC2 두 대의 nginx를 ALB 없이 운영해요. 인증서를 어떻게 받고 두 대에 넣겠어요?

> [!success]- 정답과 해설
> 1. **넣을 파일**: `fullchain.pem`이에요. 서버 인증서와 중간 인증서가 이어져 있어요.
> 2. **다시 읽는 설정**: SSL 번들의 `reload-on-update: true`예요.
> 3. **CloudFront의 리전**: 버지니아 북부(us-east-1)예요.
> 4. **HSTS가 남는 기간**: 31,536,000초 = 365일이에요. 하루가 지났으니 많게는 364일이 남아요. https를 고치는 수밖에 없어서 짧게 시작해요.
> 5. **ACM의 갱신**: 198 − 45 = 153일째이고, 365 ÷ 153 ≒ 2.4번이에요.
> 6. **API가 http를 거절하는 까닭**: 301로 보내면 부르는 쪽은 잘 되는 줄 알고 계속 http로 먼저 와요. 그때마다 토큰이 평문으로 지나가요. 거절하면 바로 고치게 돼요.
> 7. **크롬에서 열리는 까닭**: 서버 인증서에 적힌 주소에서 중간 인증서를 스스로 받아 오거나, 전에 받아 둔 것을 써요.
> 8. **코드로 만든 ALB**: 정책 이름을 안 적으면 CLI, CloudFormation, CDK는 `ELBSecurityPolicy-2016-08`을 써요. 콘솔의 기본값과 달라요.
> 9. **EC2 두 대**: 한 곳에서 DNS-01로 받아 비밀 저장소에 두고, 두 대가 가져와 다시 읽게 해요. 두 대에서 HTTP-01을 하면 숙제를 읽으러 온 요청이 다른 서버로 갈 수 있어요. 바깥에서 두 대의 남은 날을 따로 재요.

## 18. 예상 기술 면접 질문

**Q1. 서비스에 HTTPS를 붙이는 순서를 설명해 주세요.**

- 답변: 어디서 풀지 정하고, 그곳에 자동 갱신되는 인증서를 넣고, 80번을 https로 보내고, TLS 1.2와 1.3만 받게 해요. 그다음 사슬과 버전, 만료 감시를 확인해요.
- 꼬리 질문: HSTS는 언제 켜나요? (모든 페이지가 https로 되는 것을 본 뒤 짧은 기간부터예요.)

**Q2. ACM 인증서를 EC2의 nginx에 쓸 수 있나요?**

- 답변: 기본 인증서는 개인 키를 꺼낼 수 없어서 못 써요. ALB를 앞에 두거나, 꺼낼 수 있는 것을 따로 신청하거나, certbot을 써요.
- 꼬리 질문: 왜 못 꺼내게 하나요? (개인 키가 밖으로 나가지 않으면 샐 일도 없고 교체도 AWS가 할 수 있어요.)

**Q3. Spring Boot에서 인증서를 바꾸려면 다시 켜야 하나요?**

- 답변: SSL 번들에 `reload-on-update`를 켜고 파일로 두면 다시 켜지 않아도 돼요.
- 꼬리 질문: 이미 맺은 연결은요? (그대로 이어져요. 새 연결부터 새 인증서예요.)

**Q4. HTTPS로 바꾼 뒤 무한 리다이렉트가 나요. 왜죠?**

- 답변: 로드밸런서가 풀어서 http로 넘기는데 애플리케이션이 그것을 보고 https로 다시 보내서예요.
- 꼬리 질문: 고치는 방법은요? (`X-Forwarded-Proto`를 읽게 하고 https로 보내는 일은 앞쪽 한 곳에서만 해요.)

**Q5. TLS 설정이 좋은지 어떻게 확인하나요?**

- 답변: 사슬과 이름, 받는 버전, HTTP 버전, 80번의 동작, 남은 날을 스크립트로 확인해요. 바깥 점검 사이트도 도움이 돼요.
- 꼬리 질문: 왜 브라우저로는 부족한가요? (빠진 중간 인증서를 메워 주고, 낡은 버전을 받는지는 보여 주지 않아요.)

## 19. 참고 자료

2026-12-24에 확인했어요. nginx와 Spring Boot의 설정, 점검표, 다시 읽기는 직접 돌려 봤어요. AWS의 명령은 문서를 보고 썼고 돌려 보지 못했어요.

- [Server Side TLS(tlsref)](https://docs.tlsref.org/server-side-tls.html): 모질라 권고를 이어받은 문서. 버전과 곡선, HSTS 2년
- [nginx: ngx_http_ssl_module](https://nginx.org/en/docs/http/ngx_http_ssl_module.html): 지시어와 기본값
- [Spring Boot 4.2: SSL](https://docs.spring.io/spring-boot/4.2/reference/features/ssl.html): 번들과 `reload-on-update`
- [AWS: ALB security policies](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/describe-ssl-policies.html): 만든 방법에 따른 기본값
- [AWS: ACM FAQ](https://aws.amazon.com/certificate-manager/faqs/): 붙일 수 있는 서비스, us-east-1, CNAME을 남겨야 하는 것
- [AWS: ACM의 ACME](https://aws.amazon.com/about-aws/whats-new/2026/07/aws-certificate-manager-acme): 45일짜리 인증서
