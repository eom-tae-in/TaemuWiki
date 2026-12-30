---
id: "27-12"
title: "WAF와 Shield와 ACM"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [AWS WAF, web ACL, 웹 ACL, AWS Shield, Shield Advanced, AWS ACM, rate-based rule, 속도 기반 규칙, AWS 관리형 규칙]
---

# 27-12. WAF와 Shield와 ACM

**한 손님이 로그인 API를 쉬지 않고 두드려요. 앱을 고치지 않고 막을 수 있을까요?**

> **한 문장 답**: 앱 앞의 문에 **규칙을 적어 두면**, 어긋나는 요청을 앱에 닿기 전에 돌려보내요.

![[네트워크_27-12_대표.svg]]

**기억할 세 줄**

1. WAF는 **HTTP의 내용을 읽고** 규칙대로 막아요. 새 규칙은 세기만 하면서 먼저 지켜봐요.
2. Shield는 **패킷의 홍수**를 막아요. 기본 등급은 저절로 켜져 있고 무료예요.
3. ACM은 문에 달 **인증서**를 주고 갈아 줘요. 암호를 풀어야 WAF가 읽을 수 있어요.

## 0. 학습 정보

- **목표**
  - 세 서비스가 막거나 맡는 일을 층으로 구분해요.
  - web ACL의 규칙이 보는 순서와 멈추는 때를 설명해요.
  - 규칙이 정상 요청을 막을 때 기록에서 원인을 찾아요.
- **선행 지식**: [[12-02_HTTP_메시지_구조|12-02 HTTP 메시지 구조]], [[13-13_HTTPS_적용|13-13 HTTPS 적용]], [[22-09_Rate_Limiting|22-09 Rate Limiting]], [[27-10_Route_53과_CloudFront와_Global_Accelerator|27-10 Route 53과 CloudFront와 Global Accelerator]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]
- **난이도**: 보통
- **관련 장**: [[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]], [[28-03_방화벽과_WAF|28-03 방화벽과 WAF]], [[28-06_DDoS_방어|28-06 DDoS 방어]], [[28-09_API_보안과_세션_보호|28-09 API 보안과 세션 보호]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| WAF의 규칙과 순서 | 2 | 4 | 5 | 4 | 4 |
| 속도 기반 규칙 | 2 | 4 | 4 | 4 | 4 |
| Shield의 두 등급 | 2 | 2 | 4 | 3 | 3 |
| ACM 인증서의 자리 | 1 | 3 | 4 | 3 | 4 |

공격의 종류와 막는 원리는 [[28-03_방화벽과_WAF|28-03 방화벽과 WAF]]과 [[28-06_DDoS_방어|28-06 DDoS 방어]]에서 다뤄요. 여기서는 **AWS의 입구에 무엇을 어디에 두는지**를 봐요.

## 1. 한 문장 정의

- **AWS WAF는** CloudFront나 ALB 같은 입구에서 HTTP 요청을 읽고 규칙에 따라 허락하거나 막는 방화벽이에요.
- **AWS Shield는** 한꺼번에 몰려와 서비스를 못 쓰게 만드는 공격(DDoS)을 막는 서비스예요.
- **ACM**(AWS Certificate Manager)은 TLS 인증서를 발급하고 갱신해서 AWS의 입구에 달아 주는 서비스예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 공연장의 입구
> **Shield**는 공연장으로 오는 길에 몰려든 군중을 정리하는 사람이에요. **ACM**은 "여기가 진짜 공연장이에요"라는 간판을 달아 줘요. **WAF**는 문 앞에서 가방을 열어 보고, 금지 물품 목록에 있으면 돌려보내요.

**비유와 다른 점**: WAF는 가방을 **끝까지** 열어 보지 않아요. 본문은 앞의 8KB만 보는 것이 ALB의 기본이에요.

## 3. 등장 배경

보안 그룹은 **주소와 포트**만 봐요([[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]). 웹 서비스는 443번을 모두에게 열어야 하니, 나쁜 요청도 정상 손님과 같은 문으로 들어와요. 둘을 가르려면 경로, 머리, 본문 같은 **HTTP의 내용**을 봐야 해요.

앱마다 그 검사를 넣으면 빠뜨리는 곳이 생겨요. 그래서 모든 요청이 지나는 입구에 한 번만 둬요. 다만 **앱의 검사를 대신하지는 못해요.** WAF는 알려진 모양만 알고, "남의 주문을 보려는 요청"은 멀쩡하게 생겼기 때문이에요.

## 4. 핵심 개념

### 4.1 규칙은 번호가 작은 것부터, 정해지면 끝나요

![[네트워크_27-12_순서.svg]]

규칙의 묶음이 **web ACL**이에요(새 콘솔에서는 protection pack이라고도 불러요). 규칙마다 **무엇을 볼지**와 **맞으면 할 일**이 있어요.

| 할 일 | 그다음 |
|---|---|
| `Allow`, `Block` | 바로 끝나요 |
| `Count` | 세기만 하고 다음 규칙을 봐요 |
| `CAPTCHA`, `Challenge` | 사람이나 브라우저인지 확인하고, 확인된 손님이면 다음 규칙을 봐요 |

어느 규칙도 정하지 않으면 **기본 동작**(보통 `Allow`)을 해요.

**`Allow`를 앞에 두면 뒤의 규칙을 건너뛰어요.** "우리 회사 주소는 허락"을 맨 앞에 넣으면, 회사에서 온 나쁜 요청도 그대로 지나가요.

### 4.2 새 규칙은 `Count`로 먼저 지켜봐요

AWS가 만들어 둔 **관리형 규칙**은 편하지만, 우리 서비스를 모르고 만든 것이에요. 기본 묶음(Core rule set)을 켜고 시험했더니 멀쩡한 요청 두 가지가 막혔어요.

| 멀쩡한 요청 | 막은 규칙 | 결과 |
|---|---|---|
| 10,000바이트짜리 후기 올리기 | `SizeRestrictions_BODY` | 403 |
| `User-Agent`가 없는 사내 스크립트 | `NoUserAgent_HEADER` | 403 |

그래서 **`Count`로 켜기, 며칠 기록 보기, 잘못 걸리는 규칙만 빼기, `Block`으로 바꾸기** 순서로 가요. 묶음 전체를 끌 필요는 없어요. 규칙 하나만 `Count`로 바꿀 수 있어요.

### 4.3 속도 기반 규칙은 정확한 자가 아니에요

![[네트워크_27-12_한도.svg]]

**속도 기반 규칙**(rate-based rule)은 최근 몇 분 동안 같은 손님의 요청을 세고, 한도를 넘으면 막아요. 보는 시간은 1분, 2분, 5분(기본), 10분 가운데 골라요. 한도는 10부터 돼요.

진짜 WAF도 한도 근처에서 막을 뿐 정확한 수를 약속하지 않아요. 알아차리는 데 대개 30초 안쪽이고, 몇 분이 걸릴 수도 있어요.

그래서 **홍수를 줄이는 데** 쓰고, "로그인 5번 실패하면 잠금"처럼 정확해야 하는 것은 앱에서 세요([[22-09_Rate_Limiting|22-09 Rate Limiting]]).

### 4.4 누구를 한 손님으로 볼지가 더 중요해요

속도 기반 규칙의 기본은 **연결한 상대의 주소**로 세는 거예요. WAF를 어디에 붙였는지에 따라 그 주소가 달라요.

- **CloudFront에 붙이면** 진짜 손님의 주소예요.
- **CloudFront 뒤의 ALB에 붙이면** CloudFront의 주소예요. 손님 수천 명이 한 명으로 세어져 **모두 막힐 수 있어요.**

`X-Forwarded-For` 머리의 주소로 세게 할 수도 있어요. 그런데 속도 기반 규칙은 그 머리의 **첫 번째** 주소를 써요. 첫 번째는 손님이 지어낼 수 있는 자리예요([[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]]). 실습에서 요청마다 다른 주소를 적어 보냈더니 200번이 모두 통과했어요.

**정리하면 WAF는 손님을 가장 먼저 만나는 문에 붙여요.** CloudFront가 있으면 CloudFront예요.

### 4.5 본문은 앞부분만 읽어요

![[네트워크_27-12_본문.svg]]

막으려는 말이 100번째 바이트에 있으면 403이었는데, 9,000번째에 있으면 200이었어요. WAF가 읽지 않은 자리예요.

규칙마다 **넘쳤을 때 할 일**(oversize handling)을 정해요.

- `CONTINUE`: 읽은 데까지만 보고 정해요. 콘솔 밖에서는 이것이 기본이에요.
- `MATCH`: 넘치면 걸린 것으로 쳐요. 안전하지만 큰 파일 올리기도 막혀요.
- `NO_MATCH`: 넘치면 안 걸린 것으로 쳐요.

큰 본문이 올 이유가 없는 로그인 같은 경로는 `MATCH`로, 파일을 받는 경로는 앱에서 따로 검사해요.

> [!note]- 더 깊이: 읽는 양의 한도
> ALB는 기본 8KB, CloudFront와 API Gateway는 기본 16KB예요. 둘 다 돈을 더 내고 64KB까지 늘릴 수 있어요. AppSync는 8KB로 고정이에요.
> 머리와 쿠키는 전체를 검사할 때 각각 8KB, 200개까지만 봐요.

### 4.6 Shield의 기본 등급은 이미 켜져 있어요

| | Shield Standard | Shield Advanced |
|---|---|---|
| 켜는 법 | 저절로 | 구독하고 지킬 자원을 골라요 |
| 막는 것 | 흔한 3, 4계층 공격 | 더 큰 공격과 7계층 공격의 자동 대응 |
| 돈 | 무료 | 매달 3,000달러부터, 1년 약속, 나간 양의 요금 |
| 함께 오는 것 | 없음 | WAF의 기본 요금, 공격 때문에 늘어난 비용의 보호 |

CloudFront, Route 53, Global Accelerator는 Standard만으로도 알려진 3, 4계층 공격을 폭넓게 막아 줘요. 그래서 **먼저 할 일은 구독이 아니라 배치**예요. ALB를 인터넷에 바로 내놓지 말고 그 뒤에 둬요([[27-10_Route_53과_CloudFront와_Global_Accelerator|27-10 Route 53과 CloudFront와 Global Accelerator]]).

### 4.7 인증서는 문마다, 그 문의 리전에서 받아요

- **CloudFront에 달 인증서**는 서울에서 만들어도 못 써요. **us-east-1**(버지니아 북부)에서 받아야 해요.
- **ALB에 달 인증서**는 ALB가 있는 리전에서 받아요.
- CloudFront와 ALB 사이도 https로 하려면 **두 곳에 하나씩** 필요해요.

발급과 갱신이 되는 조건은 [[13-13_HTTPS_적용|13-13 HTTPS 적용]]에서 다뤘어요. WAF의 web ACL도 같아요. CloudFront용은 us-east-1에, ALB용은 그 리전에 만들어요.

## 5. 내부 구조

| 부품 | 하는 일 | 예 |
|---|---|---|
| web ACL | 규칙의 묶음과 기본 동작. 자원 하나에 하나만 붙어요 | `shop-acl` |
| 규칙 | 조건 하나와 할 일 | 60초에 50번 넘으면 `Block` |
| 규칙 그룹 | 여러 규칙의 묶음. AWS가 만든 것도 있어요 | `AWSManagedRulesCommonRuleSet` |
| IP 집합 | 주소의 목록 | 사무실의 주소 |
| 기록 | 요청마다 누가 정했는지 | `terminatingRuleId` |

규칙마다 **무게**(WCU)가 있어요. web ACL 하나는 1,500까지가 기본 요금이에요. 기본 관리형 묶음이 700이라서 큰 묶음을 여럿 넣으면 금방 차요.

붙일 수 있는 곳은 CloudFront, ALB, API Gateway의 REST API, AppSync, Cognito, App Runner 등이에요. **NLB에는 못 붙여요.** NLB는 HTTP를 읽지 않아요.

## 6. 내부 동작 원리

ALB에 web ACL을 붙였을 때 요청 하나가 지나는 순서예요.

1. 손님이 ALB와 TCP를 맺어요. 보안 그룹이 주소와 포트를 봐요.
2. ALB가 ACM의 인증서로 TLS를 맺고 암호를 풀어요.
3. ALB가 요청을 WAF에 물어요. WAF가 규칙을 작은 번호부터 봐요.
4. `Block`이면 ALB가 403을 답해요. **대상 그룹에는 아무것도 안 가요.**
5. 통과하면 ALB의 규칙을 보고 대상에 보내요.

규칙을 바꾸면 몇 초에서 몇 분 사이에 퍼져요. 그동안은 같은 요청이 어떤 때는 막히고 어떤 때는 지나갈 수 있어요.

> [!note]- 더 깊이: WAF가 대답하지 못하면
> ALB는 기본으로 **막는 쪽**을 골라 500을 답해요. 서비스가 계속 되는 것이 더 중요하면 ALB의 속성 `waf.fail_open.enabled`를 켜서 검사 없이 보내게 할 수 있어요.

## 7. 시각화

손님의 요청이 앱에 닿기까지 어디서 무엇을 거르는지 한 장에 모았어요.

```mermaid
flowchart TB
    U["손님의 요청"] --> S["Shield<br>패킷의 홍수를 걸러요"]
    S --> C["CloudFront<br>ACM 인증서로 암호를 풀어요"]
    C --> W{"WAF의 규칙에<br>걸리나요?"}
    W -->|"네"| B["403"]
    W -->|"아니요"| L["ALB<br>CloudFront에서 온 것만 받아요"]
    L --> A["앱<br>로그인과 권한을 검사해요"]
```

## 8. 실제 데이터 예시

**WAF의 기록에서 누가 막았는지 봐요.** 10,000바이트를 올린 요청이에요. 실습 상자가 진짜의 이름을 따라 남긴 것이고, 진짜 기록은 칸이 더 많아요.

```json
{
  "action": "BLOCK",
  "terminatingRuleId": "common/SizeRestrictions_BODY",
  "nonTerminatingMatchingRules": [],
  "clientIp": "203.0.113.10",
  "httpMethod": "POST",
  "uri": "/reviews"
}
```

- `terminatingRuleId`가 `Default_Action`이면 어느 규칙도 막거나 허락하지 않은 거예요.
- `Count`로 둔 규칙은 `nonTerminatingMatchingRules`에 남아요. **지켜보는 동안 볼 칸**이에요.
- 진짜 기록에서는 `terminatingRuleId`에 묶음의 규칙 이름(`common`)이 남고, 묶음 안의 이름은 `ruleGroupList`에 있어요.

**막힌 요청은 ALB의 접근 기록에 이렇게 남아요.** 대상과 앱의 번호가 모두 `-`예요.

```text
손님의 주소          대상  걸린 시간  ALB  앱
203.0.113.10:34766  -     -1 -1 -1  403  -
```

앱이 준 403이면 앱의 번호에도 403이 남아요. **WAF의 403인지 앱의 403인지**를 여기서 갈라요.

**계산(한 달 요금)**: web ACL 하나에 규칙 셋, 요청 1억 개예요. 2027년 1월 31일까지의 요금은 web ACL 5달러, 규칙마다 1달러, 요청 100만 개에 0.60달러예요.

```text
5 + 1 × 3 + 0.60 × 100 = 68달러
```

2027년 2월 1일부터는 web ACL과 규칙의 요금이 없어지고 지키는 자원마다 시간당 0.01달러가 돼요. 한 달을 730시간으로 보면 `0.01 × 730 + 60 = 67.3달러`예요.

## 9. 실제 코드 및 설정 예시

**설정: 한 손님이 60초에 50번을 넘으면 막아요.** 실습의 `rate.json`이에요. 바꿀 값은 `Limit`과 `EvaluationWindowSec`이에요.

```json
{
  "Name": "too-many",
  "Priority": 1,
  "Statement": { "RateBasedStatement": {
    "Limit": 50,
    "EvaluationWindowSec": 60,
    "AggregateKeyType": "IP"
  } },
  "Action": { "Block": {} }
}
```

뒤에 `VisibilityConfig`(지표의 이름)가 더 있어야 해요. 실제 서비스에서는 평소 가장 많이 부르는 손님의 수를 먼저 재고, 그보다 넉넉히 크게 잡아요.

**설정: 관리형 묶음에서 규칙 하나만 `Count`로 바꿔요.** 실습의 `common-count.json`에서 핵심만 옮겼어요.

```json
"ManagedRuleGroupStatement": {
  "VendorName": "AWS",
  "Name": "AWSManagedRulesCommonRuleSet",
  "RuleActionOverrides": [
    { "Name": "SizeRestrictions_BODY",
      "ActionToUse": { "Count": {} } }
  ]
}
```

**설정: 쿠버네티스의 `Ingress`에 web ACL과 인증서를 달아요.** 실행하지 않은 예시예요. 두 값은 각자의 ARN으로 바꿔요.

```yaml
metadata:
  annotations:
    alb.ingress.kubernetes.io/wafv2-acl-arn: arn:aws:wafv2:…
    alb.ingress.kubernetes.io/certificate-arn: arn:aws:acm:…
```

## 10. 장점과 단점

**좋은 점**

- 앱을 다시 배포하지 않고 몇 분 안에 막을 수 있어요. 새로 알려진 취약점에 패치하기 전까지 시간을 벌어요.
- 앱의 서버가 나쁜 요청을 처리하느라 힘을 쓰지 않아요.

**나쁜 점**

- 정상 요청을 막을 수 있어요. 기록을 보는 사람이 있어야 해요.
- 앞부분만 읽고, 우리 서비스의 권한을 몰라요.
- 요청마다 돈이 들어요. 막은 요청도 세요.

## 11. 관련 기술과 비교

| | 보안 그룹 | WAF | Shield | 앱의 검사 |
|---|---|---|---|---|
| 보는 것 | 주소, 포트 | HTTP의 내용 | 패킷의 양과 모양 | 누구이고 무엇을 할 수 있나 |
| 층 | 3, 4 | 7 | 주로 3, 4 | 서비스 |
| 막힌 손님이 보는 것 | 시간 초과 | 403 | 모르거나 느려짐 | 401, 403, 429 |
| 못 막는 것 | 열린 포트의 나쁜 요청 | 멀쩡하게 생긴 요청 | 양이 적은 공격 | 서버를 넘치게 하는 양 |

API Gateway의 사용량 제한은 **손님의 키마다** 세고, WAF는 **주소나 머리의 값마다** 세요([[20-10_API_Gateway_제품_비교|20-10 API Gateway 제품 비교]]).

## 12. 실제 서비스 적용 사례

- **로그인 경로만 더 엄하게**: 속도 기반 규칙에 범위(scope-down)를 넣어 `/login`만 세요. 다른 경로의 정상 손님은 영향이 없어요.
- **관리자 화면**: `/admin`으로 시작하고 사무실의 IP 집합이 **아니면** 막아요. 로그인은 따로 있어야 해요.
- **취약점이 발표된 날**: AWS가 관리형 규칙을 갱신하면 먼저 막고, 그사이 라이브러리를 올려요.

## 13. 장애 상황과 해결 방법

### 13.1 WAF를 켠 뒤 사진 올리기만 403이에요

**상황**: 다른 기능은 되는데 사진과 긴 글만 실패해요. 앱의 로그에는 요청이 없어요.

**원인**: 기본 관리형 묶음의 `SizeRestrictions_BODY`가 8KB를 넘는 본문을 막아요.

**확인**: ALB의 접근 기록에서 앱의 번호가 `-`인지 보고, WAF의 기록에서 막은 규칙의 이름을 찾아요.

**임시 해결**: 그 규칙만 `Count`로 바꿔요. **근본 해결**: 올리는 경로에서만 빼고 다른 경로에서는 다시 막아요. 파일의 크기와 종류는 앱이 검사해요. **재발 방지**: 새 묶음은 `Count`로 며칠 지켜본 뒤 켜요.

### 13.2 이벤트를 연 날 모든 손님이 403이에요

**상황**: 손님이 몰리자 한꺼번에 모두 403이에요. 한 사람이 많이 부른 흔적은 없어요.

**원인**: CloudFront 뒤의 ALB에 속도 기반 규칙을 붙였어요. WAF가 본 손님은 CloudFront의 주소 몇 개뿐이에요.

**확인**: WAF의 기록에서 `clientIp`를 세요. 몇 개의 주소에 요청이 몰려 있고 그것이 CloudFront의 대역이면 이 경우예요.

**임시 해결**: 그 규칙을 `Count`로 바꿔요. **근본 해결**: 규칙을 CloudFront의 web ACL로 옮겨요. **재발 방지**: 규칙을 켜기 전에 WAF가 누구를 손님으로 보는지 기록에서 확인해요.

### 13.3 막은 줄 알았던 요청이 계속 들어와요

**상황**: 규칙을 넣은 지 2주가 됐는데 같은 모양의 요청이 앱의 로그에 계속 보여요.

**원인**: 지켜보려고 `Count`로 켠 뒤 `Block`으로 바꾸지 않았어요. 묶음의 `OverrideAction`이 `Count`여도 같아요.

**확인**: 기록에서 그 규칙이 `nonTerminatingMatchingRules`에만 나오는지 봐요.

**임시 해결**: 잘못 걸린 것이 없는지 보고 `Block`으로 바꿔요. **근본 해결**: 지켜보는 기간의 끝 날짜를 정해 일감으로 남겨요. **재발 방지**: `Count`인 규칙의 목록을 매달 확인해요.

## 14. 자주 하는 오해

- **"WAF가 있으니 앱의 입력 검사는 필요 없어요."** WAF는 알려진 모양을 앞부분에서만 찾아요. SQL은 앱에서 매개변수로 나눠 보내야 해요.
- **"Shield Advanced를 사야 DDoS를 막아요."** Standard가 이미 켜져 있어요. CloudFront 뒤에 두는 것이 먼저예요.
- **"속도 기반 규칙에 100을 적으면 101번째부터 막혀요."** 한도 근처에서, 조금 늦게 막아요.
- **"403이면 WAF예요."** 앱이나 S3도 403을 줘요. 접근 기록에서 앱의 번호를 봐요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. 관리형 묶음은 진짜의 규칙 스물셋 가운데 둘만 흉내 냈고, 속도는 5초마다 셈을 맞춰요. 내 컴퓨터 안의 앱에만 요청을 보내요.

**준비: VPC와 ALB를 만들어요.** `alb`는 [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]에서 한 일을 한 번에 해요.

```bash
. _examples/27-01/lib.sh; . _examples/27-11/more.sh; . _examples/27-12/more.sh
up; shop; alb
ALB=$(dns shop-alb)
```

**web ACL 붙이기: 관리형 묶음 하나로 만들어 ALB에 붙여요.** 평소 요청은 그대로 돼요.

```bash
aws wafv2 create-web-acl --name shop-acl --scope REGIONAL \
  --default-action Allow={} --rules file:///ex/27-12/common.json \
  --visibility-config $VIEW --query Summary.Name
ACL=$(aws wafv2 list-web-acls --scope REGIONAL --output text \
  --query 'WebACLs[0].ARN')
aws wafv2 associate-web-acl --web-acl-arn $ACL \
  --resource-arn $(arn lb shop-alb)
sleep 1; on guest curl -s $ALB
```

**잘못 걸리는 요청: 1,000바이트는 200, 10,000바이트와 `User-Agent` 없는 요청은 403이에요.**

```bash
send 1000; send 10000
on guest curl -s -o /dev/null -w '%{http_code}\n' -H 'User-Agent:' $ALB
waf_log shop-alb | tail -2
```

**규칙 하나만 세게 하기: 10,000바이트가 200이 되고, 기록에는 걸린 이름이 남아요.**

```bash
rules common-count.json; send 10000
waf_log shop-alb | tail -1
```

**속도 기반 규칙: 60초에 50번이 한도인데 98번쯤 통과하고 막혀요.** 20초쯤 걸려요.

```bash
rules rate.json; load $ALB 200 0.1
alb_log shop-alb | tail -1 | cut -d' ' -f4-10
```

**지어낸 주소: `X-Forwarded-For`의 첫 주소로 세게 하면, 매번 다른 주소를 적은 200번이 모두 통과해요.**

```bash
rules rate-header.json
on guest sh -c "for i in \$(seq 200); do curl -s -o /dev/null \
  -H \"X-Forwarded-For: 1.1.1.\$i\" -w '%{http_code}\n' $ALB
  sleep 0.05; done | sort | uniq -c"
```

**본문의 앞부분: 같은 말이 100번째에 있으면 403, 9,000번째에 있으면 200이에요.** `MATCH`로 바꾸면 403이 돼요.

```bash
rules body.json; send 10000 100; send 10000 9000
rules body-strict.json; send 10000 9000
```

**대신 치르는 값: `MATCH`에서는 그 말이 없어도 큰 본문이면 403이에요.** 작은 본문은 200이에요.

```bash
send 10000; send 1000
```

**정리**: `down`

## 16. 핵심 요약

- 보안 그룹은 주소와 포트, WAF는 HTTP의 내용, Shield는 패킷의 홍수를 봐요.
- web ACL은 작은 번호부터 보고 `Allow`나 `Block`에서 끝나요.
- 관리형 규칙은 `Count`로 켜서 잘못 걸리는 것을 뺀 뒤 `Block`으로 바꿔요.
- 속도 기반 규칙은 대략이에요. WAF는 손님을 처음 만나는 문에 붙여요.
- 본문은 앞부분만 읽어요. 앱의 검사를 대신하지 못해요.
- CloudFront에 달 인증서와 web ACL은 us-east-1에서 만들어요.

**실무에서 특히**: 규칙을 켜기 전에 기록부터 켜고, 누가 손님으로 보이는지 확인해요.
**면접에서 특히**: 보안 그룹, WAF, Shield, 앱의 검사가 막는 것의 차이를 말해요.
**장애 분석에서 특히**: 403이 나면 접근 기록에서 앱의 번호가 `-`인지 봐요.

## 17. 이해도 검증

1. **(객관식)** AWS WAF를 바로 붙일 수 **없는** 것은? ① CloudFront ② ALB ③ NLB ④ API Gateway의 REST API
2. **(단답형)** 규칙에 맞는 요청을 막지 않고 기록만 하는 할 일의 이름은요?
3. **(단답형)** CloudFront에 달 ACM 인증서를 만들어야 하는 리전은요?
4. **(계산)** 2027년 1월의 요금으로 web ACL 하나, 규칙 다섯, 요청 5,000만 개면 한 달에 얼마인가요?
5. **(계산)** 한 손님이 초당 20번 불러요. 한도는 5분에 1,000번이고, 넘친 것을 30초 뒤에 알아차린다면 막히기 전까지 몇 번이 통과하나요?
6. **(서술형)** 관리형 규칙을 처음 켤 때의 순서와 그 까닭을 설명해 보세요.
7. **(동작 원리)** WAF가 막으면 왜 앱의 로그에 아무것도 없나요?
8. **(장애 분석)** 이벤트 날 모든 손님이 403을 받았어요. WAF의 기록에서 무엇을 보고 무엇을 의심하나요?
9. **(설계)** CloudFront, ALB, 앱으로 된 서비스에서 로그인 경로를 지키려고 해요. WAF, 보안 그룹, 앱이 각각 무엇을 맡나요?

> [!success]- 정답과 해설
> 1. **못 붙이는 곳**: NLB예요. HTTP를 읽지 않아서 규칙으로 볼 내용이 없어요.
> 2. **지켜보기**: `Count`예요.
> 3. **CloudFront의 인증서**: us-east-1(버지니아 북부)이에요.
> 4. **한 달 요금**: `5 + 1 × 5 + 0.60 × 50 = 40달러`예요.
> 5. **통과하는 수**: 1,000번에 닿는 데 `1,000 ÷ 20 = 50초`, 그 뒤 30초 동안 `20 × 30 = 600번`이 더 가요. 모두 1,600번이에요.
> 6. **켜는 순서**: `Count`로 켜고, 기록에서 정상 요청이 걸리는 규칙을 찾아 그 규칙만 빼고, `Block`으로 바꿔요. 우리 서비스를 모르고 만든 규칙이라 멀쩡한 요청을 막을 수 있기 때문이에요.
> 7. **앱에 닿기 전**: ALB나 CloudFront가 대상에 보내기 전에 403을 만들어 답해요. 앱은 요청이 온 줄 몰라요.
> 8. **모두 막힐 때**: `clientIp`가 몇 개로 몰려 있는지 봐요. CloudFront의 대역이면 ALB에 붙은 속도 기반 규칙이 모두를 한 손님으로 센 거예요.
> 9. **로그인 지키기**: CloudFront의 WAF가 `/login`에만 속도 기반 규칙과 관리형 규칙을 걸어요. ALB의 보안 그룹은 CloudFront에서 온 것만 받아요. 앱은 계정마다 실패 횟수를 정확히 세고 잠가요.

## 18. 예상 기술 면접 질문

**Q1. 보안 그룹이 있는데 WAF가 왜 필요한가요?**

- 답변: 보안 그룹은 주소와 포트만 봐요. 웹 서비스는 443번을 모두에게 열어야 해서, 나쁜 요청도 정상 손님과 똑같이 통과해요. WAF는 암호를 푼 뒤의 HTTP를 읽어서 경로, 머리, 본문, 부르는 횟수로 갈라요. 다만 알려진 모양만 찾고 본문의 앞부분만 보기 때문에 앱의 입력 검사와 권한 검사는 그대로 필요해요.
- 꼬리 질문: WAF는 어디에 붙이나요? (손님을 가장 먼저 만나는 HTTP의 문이에요. CloudFront가 있으면 거기예요.)

**Q2. WAF를 켰더니 일부 정상 요청이 막혔어요. 어떻게 하나요?**

- 답변: 먼저 접근 기록에서 앱의 번호가 비어 있는지 봐서 WAF가 막은 것이 맞는지 확인해요. 다음에 WAF의 기록에서 규칙의 이름을 찾아 그 규칙만 `Count`로 바꿔요. 묶음 전체를 끄면 다른 보호까지 사라져요. 그 뒤 필요한 경로에서만 예외를 두고 나머지는 다시 막아요. 다음부터는 새 규칙을 `Count`로 먼저 켜요.
- 꼬리 질문: 예외를 너무 넓게 두면 무엇이 위험한가요? (`Allow`로 예외를 두면 뒤의 규칙을 모두 건너뛰어요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 규칙의 순서, `Count`, 속도 기반 규칙, 지어낸 주소, 본문의 한도는 작은 AWS의 흉내로 직접 봤어요. Shield, ACM의 리전, 요금, 붙일 수 있는 곳은 문서로 확인했어요. **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [AWS WAF: 동작 방식](https://docs.aws.amazon.com/waf/latest/developerguide/how-aws-waf-works.html): web ACL, 규칙, 규칙 그룹
- [AWS WAF: 지킬 수 있는 자원](https://docs.aws.amazon.com/waf/latest/developerguide/how-aws-waf-works-resources.html): 붙일 수 있는 곳, 리전, 자원마다 하나
- [AWS WAF: 규칙의 할 일](https://docs.aws.amazon.com/waf/latest/developerguide/web-acl-rule-actions.html): 끝나는 것과 이어지는 것, 순서
- [AWS WAF: 속도 기반 규칙의 설정](https://docs.aws.amazon.com/waf/latest/developerguide/waf-rule-statement-type-rate-based-high-level-settings.html): 보는 시간과 한도
- [AWS WAF: 속도 기반 규칙의 주의점](https://docs.aws.amazon.com/waf/latest/developerguide/waf-rule-statement-type-rate-based-caveats.html): 정확하지 않은 까닭과 늦는 시간
- [AWS WAF: 전달된 IP 주소](https://docs.aws.amazon.com/waf/latest/developerguide/waf-rule-statement-forwarded-ip-address.html): 첫 번째 주소, 지어낸 머리의 위험
- [AWS WAF: 크기가 넘치는 부분](https://docs.aws.amazon.com/waf/latest/developerguide/waf-oversize-request-components.html): 읽는 양과 넘쳤을 때
- [AWS WAF: 기본 관리형 규칙](https://docs.aws.amazon.com/waf/latest/developerguide/aws-managed-rule-groups-baseline.html): `SizeRestrictions_BODY`, WCU 700
- [AWS WAF: 시험과 조정](https://docs.aws.amazon.com/waf/latest/developerguide/web-acl-testing.html): `Count`로 먼저, 퍼지는 시간
- [AWS WAF: 기록의 칸](https://docs.aws.amazon.com/waf/latest/developerguide/logging-fields.html): `terminatingRuleId`와 `ruleGroupList`
- [AWS WAF 요금](https://aws.amazon.com/waf/pricing/): 지금 요금과 2027년 2월의 새 요금
- [AWS: DDoS와 Shield](https://docs.aws.amazon.com/waf/latest/developerguide/ddos-overview.html): Standard는 저절로, 무료
- [AWS Shield Standard](https://docs.aws.amazon.com/waf/latest/developerguide/ddos-standard-summary.html): CloudFront, Route 53, Global Accelerator의 보호
- [AWS: ALB와 함께 쓰는 서비스](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-integrations.html): WAF가 대답하지 못할 때
- [AWS Shield 요금](https://aws.amazon.com/shield/pricing/): Advanced의 월 요금과 약속 기간
- [AWS ACM: 함께 쓰는 서비스](https://docs.aws.amazon.com/acm/latest/userguide/acm-services.html): CloudFront의 인증서는 us-east-1
- [AWS Load Balancer Controller: Ingress 주석](https://kubernetes-sigs.github.io/aws-load-balancer-controller/latest/guide/ingress/annotations/): web ACL과 인증서의 주석
