---
id: "16-08"
title: "AWS CloudFront"
part: "16 HTTP 캐시와 CDN"
status: 초안
verified: 2026-12-24
lab: "JDK 25 (AWS에는 접속하지 않음)"
tags: [network]
aliases: [CloudFront, 배포, Distribution, 캐시 동작, Cache Behavior, 캐시 정책, Cache Policy, 원본 요청 정책, Origin Request Policy, OAC, VPC Origin]
---

# 16-08. AWS CloudFront

**로그인한 손님인데 CloudFront만 거치면 왜 401이 나올까요?**

> **한 문장 답**: CloudFront는 원본에 **보내라고 한 것만** 보내고, 로그인 정보는 말하지 않으면 지우기 때문이에요.

![[네트워크_16-08_대표.svg]]

**기억할 세 줄**

1. 주소의 앞부분마다 **캐시할 것과 안 할 것을 나눠요.**
2. "이름표에 넣기"와 "원본에 보내기"는 **다른 설정**이에요.
3. `Vary`로 나누지 않아요. **정책에 적은 것만** 이름표에 들어가요.

## 0. 학습 정보

- **목표**
  - 정적 파일과 API에 맞는 정책을 골라요.
  - 원본의 헤더와 정책으로 저장 시간을 계산해요.
  - 401, 섞인 답, 안 바뀌는 404의 원인을 찾아요.
- **선행 지식**: [[16-04_Vary와_캐시_키|16-04 Vary와 캐시 키]], [[16-05_무효화와_캐시_버스팅|16-05 무효화와 캐시 버스팅]], [[16-07_CDN의_구조|16-07 CDN의 구조]]
- **난이도**: 보통
- **관련 장**: [[16-09_여러_캐시가_함께_있을_때|16-09 여러 캐시가 함께 있을 때]], [[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]], [[27-10_Route_53과_CloudFront와_Global_Accelerator|27-10 Route 53과 CloudFront와 Global Accelerator]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 캐시 정책 | 1 | 4 | 5 | 3 | 5 |
| 원본 요청 정책 | 1 | 4 | 5 | 2 | 5 |
| 동적 콘텐츠 | 2 | 4 | 5 | 3 | 4 |

## 1. 한 문장 정의

- **CloudFront**는 AWS의 CDN이에요. 설정 한 벌을 **배포**(Distribution)라고 불러요.
- **캐시 동작**(Cache Behavior)은 "`/api/*`는 이렇게 다뤄요"처럼 주소의 모양마다 정하는 규칙이에요.
- **캐시 정책**(Cache Policy)은 이름표에 넣을 것과 저장하는 시간을 정해요.

## 2. 쉽게 이해하기

> [!tip] 비유: 대신 주문해 주는 사람
> 심부름꾼에게 "김밥 하나요"라고 하면 김밥집에는 그 말만 전해요. "단골이라 할인돼요"를 전해 달라고 따로 말하지 않으면 가게는 내가 누구인지 몰라요.

**비유와 다른 점**은 CloudFront가 빠뜨린 것이 아니라 **일부러** 지운다는 거예요. 덜 보낼수록 여러 손님이 같은 답을 나눠 쓸 수 있어요.

## 3. 등장 배경

예전에는 "모든 헤더와 쿠키를 보내기"를 켜는 곳이 많았어요. 그러면 손님마다 이름표가 달라져 **적중률이 0에 가까웠어요.** 원본에 필요한 값과 답을 나누는 값이 한 설정에 묶여 있었기 때문이에요.

지금은 둘을 정책으로 나눠요. 흔한 조합은 AWS가 만들어 둔 **관리형 정책**을 골라요.

## 4. 핵심 개념

### 4.1 주소의 모양마다 다르게 다뤄요

| 주소 | 원본 | 캐시 정책 | 원본 요청 정책 |
|---|---|---|---|
| `/assets/*` | S3 | `CachingOptimized` | 없음 |
| `/api/*` | 로드밸런서 | `CachingDisabled` | `AllViewer` |
| 그 밖(`*`) | S3의 `index.html` | `UseOriginCacheControlHeaders` | 없음 |

위에서부터 견줘 **처음 맞는 것** 하나만 써요. `/api/*`를 `/*.json`보다 뒤에 적으면 `/api/me.json`이 엉뚱한 규칙을 타요.

### 4.2 이름표에 넣는 것과 보내기만 하는 것

![[네트워크_16-08_두_정책.svg]]

- **캐시 정책**에 넣은 값은 이름표에도 들어가고 원본에도 가요.
- **원본 요청 정책**에 넣은 값은 원본에만 가요.

`Authorization`을 보내기만 하고 답을 저장하면, mina용 답이 jun에게 나갈 수 있어요. AWS 문서도 이것을 경고해요. 로그인한 사람의 답은 `CachingDisabled`로 저장하지 않아요.

### 4.3 최소 시간은 `no-store`보다 세요

![[네트워크_16-08_얼마나_두나.svg]]

- 1초는 `CachingOptimized` 정책의 **최소 시간**이에요. 로그인한 사람의 답에는 1초도 위험해요.
- 헤더가 없으면 기본인 **하루**를 둬요. "헤더를 안 붙였으니 저장 안 하겠지"가 가장 흔한 실수예요.

**정확히 말하면** CloudFront가 두는 시간은 `s-maxage`(없으면 `max-age`)를 최소와 최대 사이로 맞춘 값이에요.

### 4.4 `Vary`를 붙여도 나눠 저장하지 않아요

nginx는 `Vary: Accept-Language`를 보고 언어마다 따로 저장했어요([[16-04_Vary와_캐시_키|16-04 Vary와 캐시 키]]). CloudFront는 **캐시 정책에 적은 헤더로만** 나눠요. 언어로 답이 달라지면 정책에 `Accept-Language`를 넣거나, 더 좋게는 주소를 나눠요.

## 5. 내부 구조

### 5.1 원본이 받는 헤더

| 헤더 | 정책이 없으면 | `AllViewer` | `AllViewerExceptHostHeader` |
|---|---|---|---|
| `Host` | 원본의 이름 | `www.example.com` | 원본의 이름 |
| `Authorization`(GET) | 지움 | 보냄 | 보냄 |
| `Cookie` | 지움 | 보냄 | 보냄 |
| `X-Forwarded-For` | 손님 주소를 덧붙임 | 덧붙임 | 덧붙임 |

API Gateway와 Lambda 주소는 `Host`로 자기 것인지 확인해요. `www.example.com`을 받으면 거절하니 `AllViewerExceptHostHeader`를 써요.

### 5.2 원본을 숨기는 방법은 원본마다 달라요

- **S3**: OAC(Origin Access Control)를 켜고 버킷을 비공개로 둬요. CloudFront가 서명한 요청만 받아요.
- **로드밸런서**: VPC 원본을 쓰면 인터넷에 **아예 열지 않은** 내부 로드밸런서에 이어요.
- **그 밖**: 비밀 헤더를 붙이고 원본이 확인해요([[16-07_CDN의_구조|16-07 CDN의 구조]]).

## 6. 내부 동작 원리

### 6.1 오류도 저장해요

원본의 4xx, 5xx 답은 기본으로 **10초** 저장해요. 원본이 잠깐 실수해도 10초 동안 모두가 오류를 봐요. 대신 원본이 힘들 때 같은 요청이 덜 가요.

`no-store`를 붙이면 404, 410, 414, 501은 저장하지 않아요. **500, 502, 503은 `no-store`여도** 정한 시간만큼 저장해요.

### 6.2 같은 요청은 모아서 보내요

같은 이름표의 요청이 한꺼번에 오면 첫 요청만 원본에 보내고 나머지는 잠깐 멈춰요([[16-06_캐시_스탬피드|16-06 캐시 스탬피드]]). `CachingDisabled`에서는 하지 않아요. 손님마다 답이 다를 수 있으니까요.

> [!note]- 더 깊이: 엣지에서 코드를 돌릴 수도 있어요
> | 기준 | CloudFront Functions | Lambda@Edge |
> |---|---|---|
> | 도는 때 | 손님 쪽 요청과 답 | 원본 쪽까지 네 곳 |
> | 시간 | 1ms도 안 걸리는 일 | 30초까지 |
> | 언어 | JavaScript | Node.js, Python |
> | 어울리는 일 | 주소 바꾸기, 이름표 다듬기, 토큰 모양 확인 | 바깥 서비스 부르기, 본문 바꾸기 |
>
> `Accept-Language`를 `ko`나 `en`으로 줄여 이름표에 넣는 일은 Functions가 어울려요.

## 7. 시각화

```mermaid
flowchart LR
    A["요청"] --> B{"주소의 모양"}
    B -->|"/assets/*"| C{"이름표로<br/>찾기"}
    C -->|있음| D["바로 답"]
    C -->|없음| E["S3"]
    B -->|"/api/*"| F["모든 헤더 보내기"]
    F --> G["로드밸런서"]
```

## 8. 실제 데이터 예시

두 헤더로 어느 곳에서 어떻게 답했는지 알아요. 흔히 보는 모양을 적은 예시이고, 여기서 받은 답은 아니에요.

```text
x-cache: Hit from cloudfront
x-amz-cf-pop: ICN57-P1        ICN은 인천공항, 서울의 엣지
```

접속 기록의 `x-edge-result-type`은 이렇게 읽어요.

| 값 | 뜻 |
|---|---|
| `Hit` | 엣지에 있었음 |
| `RefreshHit` | 오래돼서 원본에 물었고 안 바뀜 |
| `Miss` | 원본에서 받음 |
| `Error` | 오류이거나, 손님이 다 받기 전에 끊음 |

**저장 시간 계산**: 정책이 최소 60초, 기본 하루, 최대 1시간이라고 해요.

- `max-age=10` → 최소보다 작으니 **60초**
- `max-age=600` → 사이에 있으니 **600초**
- `s-maxage=86400` → 최대보다 크니 **3,600초**

## 9. 실제 코드 및 설정 예시

**설정: `/api/*`는 저장하지 않고 모두 보내요.** CloudFormation의 일부예요. 실행하지는 않았어요. 정책 번호는 AWS가 정한 값이라 그대로 쓰고, 원본의 이름만 바꿔요.

```yaml
CacheBehaviors:
  - PathPattern: /api/*
    TargetOriginId: alb          # 우리가 붙인 원본의 이름
    ViewerProtocolPolicy: redirect-to-https
    AllowedMethods: [GET, HEAD, OPTIONS, PUT, POST, PATCH, DELETE]
    # CachingDisabled와 AllViewer
    CachePolicyId: 4135ea2d-6df8-44a3-9df3-4b5a84be39ad
    OriginRequestPolicyId: 216adef6-5c7f-47e4-b989-5492eafa07d3
  - PathPattern: /assets/*
    TargetOriginId: s3
    ViewerProtocolPolicy: redirect-to-https
    # CachingOptimized
    CachePolicyId: 658327ea-f89d-4fab-a63d-7e88639e58f6
```

**코드: 공개 API는 앱이 시간을 정해요.** `UseOriginCacheControlHeaders-QueryStrings`와 함께 쓰면 물음표 뒤마다 따로 저장하고, 헤더가 없는 답은 저장하지 않아요. 이 정책은 **쿠키도 모두** 이름표에 넣으니, 쿠키가 붙는 화면이라면 이름표에서 쿠키를 뺀 정책을 따로 만들어요.

```java
return ResponseEntity.ok()
    .cacheControl(CacheControl.maxAge(0, SECONDS).sMaxAge(60, SECONDS)
        .staleWhileRevalidate(30, SECONDS))
    .body(list);
```

**명령: 저장된 오류를 지워요.** 배포 번호를 우리 것으로 바꿔요.

```bash
aws cloudfront create-invalidation --distribution-id E123 \
  --paths '/assets/app.92ef0ab0.js'
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| S3, 로드밸런서와 쉽게 이어요 | 정책의 종류가 많아 처음에 헷갈려요 |
| 원본을 인터넷에서 숨길 수 있어요 | `Vary`를 쓰던 앱은 그대로 옮기면 섞여요 |
| 관리형 정책으로 흔한 실수를 줄여요 | 최소 시간이 원본의 `no-store`를 이겨요 |

## 11. 관련 기술과 비교

| 기준 | CloudFront | 우리 nginx의 캐시 |
|---|---|---|
| 이름표 | 정책에 적은 것만 | 주소와 `Vary` |
| 헤더가 없는 답 | 정책의 기본 시간(하루일 수 있음) | 저장 안 함(기본) |
| 로그인 헤더 | 기본으로 지움 | 그대로 보냄 |
| 오류 답 | 10초 저장 | 헤더가 시키면 저장 |

## 12. 실제 서비스 적용 사례

- **화면은 S3, API는 로드밸런서**: 한 도메인으로 묶으면 CORS가 필요 없고 쿠키도 단순해져요.
- **그림 크기 바꾸기**: `?w=300`을 캐시 정책에 넣고, 크기를 바꾸는 서버 앞에 Origin Shield를 켜요. 비싼 일을 한 번만 해요.
- **해외 손님의 API**: `CachingDisabled`로 저장하지 않고 연결만 가깝게 맺어요.

## 13. 장애 상황과 해결 방법

### 13.1 CloudFront를 붙인 뒤 로그인한 API가 모두 401이에요

**상황**: 로드밸런서에 직접 부르면 200이에요.

**원인**: 원본 요청 정책이 없어서 `Authorization`이 지워졌어요.

**확인**: 원본의 접속 기록에 `Authorization`이 **있는지 여부만** 남겨 봐요. 토큰의 값은 남기지 않아요.

**임시 해결**: `/api/*`에 `AllViewer`를 붙여요. **근본 해결**: 같은 규칙에 `CachingDisabled`를 함께 써서 저장도 막아요. **재발 방지**: 로그인한 두 사람으로 CloudFront를 거쳐 부르는 시험을 배포에 넣어요.

### 13.2 파일을 올렸는데 한동안 404가 나와요

**상황**: 방금 올린 파일이 어떤 손님에게는 404예요.

**원인**: 올리기 **전에** 누가 불러서 404가 저장됐어요.

**확인**: 답에 `x-cache: Error from cloudfront`와 `Age`가 있는지 봐요.

**임시 해결**: 그 주소를 지워요. **근본 해결**: 파일을 먼저 올리고 HTML을 나중에 올려요. **재발 방지**: 404의 저장 시간을 짧게 정해요.

### 13.3 내 정보 화면에 남의 이름이 잠깐 보였어요

**상황**: 사람이 몰린 시각에만 드물게 생겨요.

**원인**: `/me`가 기본 규칙의 `CachingOptimized`를 탔고, `AllViewer`로 쿠키는 원본에 갔어요. 원본이 `no-store`를 붙여도 **최소 1초** 동안 저장돼 같은 순간의 다른 사람이 받았어요.

**확인**: `/me`를 두 사람으로 1초 안에 불러 봐요. `Hit`가 한 번이라도 나오면 이 경우예요.

**임시 해결**: 그 주소에 `CachingDisabled`를 붙여요. **근본 해결**: 기본 규칙을 `CachingDisabled`로 두고 **저장할 주소만** 따로 적어요. **재발 방지**: 최소 시간이 0보다 큰 정책은 정적 파일에만 쓰기로 정해요.

## 14. 자주 하는 오해

- **"헤더를 안 붙이면 저장하지 않는다."** 정책의 기본 시간이 하루면 하루를 둬요.
- **"`no-store`를 붙였으니 안전하다."** 최소 시간이 0일 때만 그래요.
- **"원본에 보내기만 하면 답도 나뉜다."** 이름표에 넣어야 나뉘어요.
- **"CloudFront는 정적 파일용이다."** 저장하지 않는 API에도 연결을 가깝게 맺으려고 써요.

## 15. 실습

**환경**: JDK 25. AWS에 가지 않아요. 개발자 안내서의 표를 옮긴 프로그램으로 셈해요. 실제 CloudFront의 동작을 확인한 것은 아니에요.

**저장 시간: `private, no-store`에 `CachingOptimized`만 1초가 나와요.**

```bash
cd _examples/16-08
J="docker run --rm -v $PWD:/w -w /w eclipse-temurin:25-jdk java"
$J Policy.java ttl
```

**원본이 받는 헤더: 정책에 따라 `Authorization`과 `Host`가 달라져요.**

```bash
$J Policy.java request
```

**내 정책으로 셈하기**: `Policy.java`의 `TTL`에 우리 정책의 최소, 기본, 최대를 한 줄 더하고 다시 돌려요.

**AWS 계정이 있다면** 답의 `x-cache`를 두 번 불러 견줘요. 주소를 우리 것으로 바꿔요. 남의 서비스에 여러 번 부르지 않아요.

```text
curl -sI https://<우리 배포>.cloudfront.net/assets/app.js | grep -i x-cache
```

## 16. 핵심 요약

- 주소의 모양마다 규칙을 두고, 처음 맞는 규칙 하나를 써요.
- 캐시 정책은 이름표와 시간, 원본 요청 정책은 보내기만 정해요.
- 최소 시간이 0보다 크면 `no-store`도 듣지 않아요.
- 오류도 10초 저장해요.

- 실무에서 특히: 기본 규칙은 저장하지 않게 두고, 저장할 주소만 적어요.
- 면접에서 특히: 정적 파일과 로그인한 API의 정책을 나눠 설명해요.
- 장애 분석에서 특히: 원본에 직접 부른 답과 견줘 정책이 지운 것을 찾아요.

## 17. 이해도 검증

1. **(객관식)** 로그인한 사람의 `/api/me`에 맞는 조합은?
   ① `CachingOptimized` ② `CachingOptimized`와 `AllViewer` ③ `CachingDisabled`와 `AllViewer` ④ `CachingDisabled`만
2. **(단답형)** 이름표와 저장 시간을 정하는 정책은?
3. **(단답형)** S3 버킷을 비공개로 두고 CloudFront만 읽게 하는 기능은?
4. **(계산)** 최소 0, 기본 86,400, 최대 31,536,000초인 정책에서 원본이 `max-age=60, s-maxage=600`을 줘요. CloudFront와 브라우저는 몇 초씩 두나요?
5. **(계산)** 최소 1초인 정책의 `/me`에 1초에 30명이 고르게 와요. 원본이 `no-store`를 줘도 길게 1초 동안 같은 답이 나가면, 한 사람의 답을 많게는 몇 명이 받나요?
6. **(서술형)** 이름표에 쿠키를 모두 넣으면 안 되는 까닭은?
7. **(동작 원리)** `Vary: Accept-Language`를 붙였는데 언어가 섞인 까닭은?
8. **(장애 분석)** API Gateway 앞에 CloudFront를 두고 `AllViewer`를 켜니 403이에요. 왜 그럴까요?
9. **(설계)** `?w=300`처럼 너비를 받는 그림 서버가 있어요. 정책을 정하고, 아무 값이나 넣어 원본을 바쁘게 하는 것을 막아 보세요.

> [!success]- 정답과 해설
> 1. **내 정보의 조합**: `CachingDisabled`와 `AllViewer`예요. 저장하지 않고, 로그인 정보는 원본에 보내요.
> 2. **이름표와 시간**: 캐시 정책(Cache Policy)이에요.
> 3. **S3만 읽게**: OAC(Origin Access Control)예요.
> 4. **두는 시간**: CloudFront는 `s-maxage`인 600초, 브라우저는 `max-age`인 60초예요.
> 5. **섞이는 수**: 1초에 30명이니 많게는 30명이에요. 그래서 1초도 위험해요.
> 6. **쿠키를 모두 넣으면**: 사람마다, 광고 도구의 값마다 이름표가 달라져 거의 적중하지 않아요.
> 7. **섞인 언어**: CloudFront는 정책에 적은 헤더로만 나눠요. 정책에 `Accept-Language`가 없었어요.
> 8. **403의 까닭**: 손님의 `Host`가 그대로 가서 API Gateway가 자기 이름이 아니라고 거절했어요. `AllViewerExceptHostHeader`로 바꿔요.
> 9. **그림의 정책**: 캐시 정책에 `w`만 넣고 1년 둬요. 엣지의 함수에서 300, 600, 1200 가운데 가까운 값으로 바꿔 이름표의 수를 묶어요. 원본 앞에 Origin Shield를 켜요.

## 18. 예상 기술 면접 질문

**Q1. 정적 파일과 API를 한 도메인에서 CDN으로 서비스하려면요?**

- 답변: 주소의 앞부분으로 규칙을 나눠요. 파일은 S3로 보내 오래 저장하고, API는 로드밸런서로 보내 저장하지 않고 헤더를 모두 전달해요.
- 꼬리 질문: 기본 규칙은 무엇으로 두나요? (저장하지 않는 쪽으로 둬요. 빠뜨린 주소가 섞이는 것보다 느린 것이 나아요.)

**Q2. 캐시 정책과 원본 요청 정책은 왜 나뉘어 있나요?**

- 답변: 원본이 알아야 하지만 답을 바꾸지는 않는 값이 있어요. 이름표에 넣으면 적중률이 떨어지니 보내기만 해요.
- 꼬리 질문: 보내기만 하면 위험한 값은요? (`Authorization`이나 쿠키예요. 답이 달라지는데 이름표에 없으면 남의 답이 나가요.)

**Q3. 원본을 어떻게 숨기나요?**

- 답변: S3는 OAC로 비공개로 두고, 로드밸런서는 VPC 원본으로 인터넷에 열지 않아요. 못 하면 비밀 헤더를 확인해요.
- 꼬리 질문: 손님의 진짜 주소는 어떻게 아나요? (CloudFront가 `X-Forwarded-For`의 끝에 붙여요. 손님이 미리 적은 앞의 값은 믿지 않아요.)

## 19. 참고 자료

2026-12-24에 문서로 확인했어요. AWS에 접속해 확인하지 않았고, 15절의 프로그램은 문서의 표를 옮긴 셈이에요.

- [AWS: Use managed cache policies](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/using-managed-cache-policies.html): 최소, 기본, 최대 시간과 이름표
- [AWS: Manage how long content stays in the cache](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/Expiration.html): 헤더와 정책으로 정해지는 시간
- [AWS: Use managed origin request policies](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/using-managed-origin-request-policies.html): `AllViewer`, `AllViewerExceptHostHeader`
- [AWS: Add custom headers to origin requests](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/add-origin-custom-headers.html): `Authorization`을 보내는 방법과 경고
- [AWS: Request and response behavior for custom origins](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/RequestAndResponseBehaviorCustomOrigin.html): 지우거나 바꾸는 헤더, `Vary`
- [AWS: Control how long CloudFront caches errors](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/custom-error-pages-expiration.html): 오류의 10초
- [AWS: Cache behavior settings](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/DownloadDistValuesCacheBehavior.html): 주소의 모양을 견주는 차례
- [AWS: Use various origins](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/DownloadDistS3AndCustomOrigins.html): OAC, VPC 원본
- [AWS: CloudFront Functions와 Lambda@Edge의 차이](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/edge-functions-choosing.html): 도는 때와 한계
- [AWS: Standard logging reference](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/standard-logs-reference.html): `x-edge-result-type`
