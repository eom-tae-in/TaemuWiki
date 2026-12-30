---
id: 30-36
title: 장애 Redis 연결 실패
part: "30 네트워크 장애 분석과 트러블슈팅"
status: 초안
verified: 2026-12-25
lab: true
tags: [network]
aliases: [Redis 연결 실패, NOAUTH, WRONGPASS, LOADING, NOPERM, RedisConnectionException, rediss]
---

# 30-36. 장애 Redis 연결 실패

**포트는 열려 있는데, 왜 Redis에 연결하지 못할까요?**

> **한 문장 답**: 포트에 닿은 뒤에도 **암호, 비밀번호, 준비**라는 계단이 남아 있고, 앱은 그 가운데 하나에서 막혀도 "연결 실패"라고만 말하기 때문이에요.

![[네트워크_30-36_대표.svg]]

**기억할 세 줄**

1. "연결할 수 없음"은 맨 바깥의 글이에요. **맨 안쪽의 글**을 읽어요.
2. 앱은 TLS로 말하고 Redis는 평문이면, 오류 없이 **시간 초과**가 나요.
3. 켜지는 중인 Redis는 포트를 열어 두고 `LOADING`이라고 답해요.

## 0. 학습 정보

- **목표**: Redis에 연결이 안 될 때 어느 계단에서 막혔는지 1분 안에 찾아요.
- **선행 지식**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]], [[13-06_TLS_1.3_핸드셰이크|13-06 TLS 1.3 핸드셰이크]]
- **난이도**: 보통
- **관련 장**: [[23-04_Redis_장애와_캐시_계층|23-04 Redis 장애와 캐시 계층]], [[30-05_장애_Connection_Refused|30-05 장애 Connection Refused]], [[30-21_장애_TLS_Handshake_실패|30-21 장애 TLS Handshake 실패]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:---:|:---:|:---:|:---:|:---:|
| Redis 연결 실패의 단계 | 2 | 5 | 4 | 3 | 5 |

## 1. 한 문장 정의

**Redis 연결 실패는** 앱이 Redis에 첫 명령을 보내기까지의 단계 가운데 하나가 끝나지 않은 상태예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회원제 도서관에 들어가기
> 주소를 찾고, 문에 닿고, 사서와 같은 언어로 인사하고, 회원증을 보이고, 문 여는 시간이어야 책을 빌려요. 어디서 막혀도 집에 돌아와서는 "못 빌렸어"라고 말해요.

**비유와 다른 점**: 말이 안 통하면 사람은 바로 알아채요. Redis는 말이 **아직 안 끝난 줄 알고** 가만히 기다려요.

## 4. 핵심 개념

### 4.1 발생 상황

보안 점검을 앞두고 앱의 설정에서 Redis의 TLS를 켰어요. 운영 환경은 잘 되는데, 스테이징의 앱은 켜지지 않아요. 오류는 **시간 초과**예요. 그래서 방화벽 담당자를 불렀는데, 포트는 열려 있대요.

### 4.2 누가 무엇을 보나요

| 누가 | 보는 것 |
|---|---|
| 앱 | `Unable to connect`, 안쪽에는 시간 초과 |
| 포트 검사 | 열려 있음 |
| Redis | 아무 기록이 없어요 |
| 사용자 | 로그인이 풀리거나 화면이 느려요 |

### 4.3 예상 로그

자바의 Redis 도구인 Lettuce가 남긴 글이에요. 바깥의 글은 모두 `RedisConnectionException: Unable to connect to redis`로 같아요. **안쪽의 글은** 이렇게 달라요.

| 막힌 까닭 | 안쪽의 글 |
|---|---|
| 방화벽이 조용히 버림 | `connection timed out after 2000 ms` |
| 앱은 TLS, Redis는 평문 | `Connection initialization timed out` |
| 앱은 평문, Redis는 TLS | `Connection reset by peer` |
| 인증서를 못 믿음 | `PKIX path building failed` |
| 비밀번호를 안 보냄 | `NOAUTH HELLO must be called …` |
| 비밀번호가 틀림 | `WRONGPASS invalid username-password pair` |
| 켜지는 중 | `LOADING Redis is loading the dataset` |

방화벽과 TLS의 시간 초과는 글이 **비슷해요.** `initialization`이 있으면 TCP는 이미 연결된 거예요.

### 4.4 둘 다 상대의 말을 기다려요

![[네트워크_30-36_서로_기다림.svg]]

Redis는 `*`로 시작하지 않는 글을 "사람이 직접 친 명령"으로 보고 **줄이 끝날 때까지** 기다려요. TLS의 인사도 그렇게 읽어요. 줄 끝이 없으니 틀렸다는 답도 안 해요.

반대로 TLS만 받는 Redis는 평문을 받으면 TLS가 아니라며 바로 끊어요.

### 4.5 원인은 하나가 아니에요

| 원인 | 단서 |
|---|---|
| TLS를 한쪽만 켬 | 설정을 바꾼 직후, 또는 환경 하나만 |
| 비밀번호를 바꿈 | 새로 여는 연결만 실패해요. 열려 있던 연결은 살아 있어요 |
| 권한이 모자람 | 읽기는 되고 쓰기만 `NOPERM` |
| Redis가 막 다시 켜짐 | 몇 초에서 몇 분 동안 `LOADING` |
| 연결 수가 참 | `max number of clients reached`([[23-01_Redis의_통신_구조\|23-01 Redis의 통신 구조]]) |
| 주 서버가 바뀜 | 쓰기만 `READONLY`([[23-03_Redis_복제와_Sentinel과_Cluster\|23-03 Redis 복제와 Sentinel과 Cluster]]) |
| 보안 그룹, 이름 | TCP가 안 돼요([[30-06_장애_Connection_Timeout\|30-06 장애 Connection Timeout]], [[30-03_장애_UnknownHostException\|30-03 장애 UnknownHostException]]) |

## 6. 내부 동작 원리

### 6.1 먼저 볼 것

1. 맨 안쪽 예외의 글을 읽어요.
2. 모든 앱인지, 한 환경이나 막 배포한 앱만인지 봐요.
3. 방금 바뀐 것을 물어요. TLS, 비밀번호, Redis의 버전이에요.

### 6.2 명령과 지표

**명령: 도구 없이 Redis에 말 걸어 보기.** 앱의 컨테이너 안에서 해요. `redis`를 실제 주소로 바꿔요. bash만 있으면 돼요.

```bash
exec 3<>/dev/tcp/redis/6379        # 연결을 열어요
printf 'PING\r\n' >&3              # 평문으로 말을 걸어요
timeout 2 head -1 <&3              # 답 한 줄을 2초까지 기다려요
```

| 답 | 뜻 |
|---|---|
| `+PONG` | 평문으로 바로 쓸 수 있어요 |
| `-NOAUTH …` | 평문이 통해요. 비밀번호가 필요해요 |
| `Connection reset by peer` | TLS만 받을 가능성이 커요 |
| `Connection refused` | 그 포트를 아무도 안 열었어요 |

TLS는 `redis-cli -h 주소 --tls ping`으로 확인해요. 비밀번호는 명령에 적지 말고 `REDISCLI_AUTH` 환경 변수에 넣어요.

**지표**: 앱의 연결 실패 수를 **안쪽 예외의 종류별로** 세요. Redis에서는 `connected_clients`와 `rejected_connections`를 봐요.

### 6.3 좁혀 가기

1. 안쪽의 글이 `Connection initialization timed out`이에요. TCP는 됐어요.
2. 위의 명령에 `+PONG`이 왔어요. 이 Redis는 **평문이에요.**
3. 앱의 주소를 보니 `rediss://`예요. `s`가 하나 더 있으면 TLS로 연결해요.
4. 스테이징의 Redis만 TLS를 켜지 않은 것이 원인이에요.

## 7. 시각화

**Redis에 연결이 안 될 때**

```mermaid
flowchart TB
    A{"평문 PING에<br/>무엇이 오나요?"}
    A -- 연결도 안 됨 --> B["이름과 보안 그룹<br/>Redis가 켜졌는지"]
    A -- 바로 끊김 --> C["TLS로 연결<br/>인증서 확인"]
    A -- 답이 옴 --> D["앱의 설정<br/>TLS, 비밀번호"]
```

## 13. 장애 상황과 해결 방법

### 13.1 지금 할 일

- 앱의 설정을 Redis에 맞춰 되돌려요. 스프링 부트는 `spring.data.redis.ssl.enabled`예요.
- `LOADING`이면 기다려요. `INFO persistence`의 `loading_eta_seconds`가 남은 시간이에요. **다시 켜면 처음부터** 또 읽어요.

### 13.2 근본 해결

TLS와 비밀번호는 **둘 다 받는 기간을** 두고 바꿔요.

- **TLS**: Redis에서 평문 포트와 TLS 포트를 함께 열어요(`port`와 `tls-port`를 다르게). 앱을 모두 옮긴 뒤 `port 0`으로 평문을 닫아요. ElastiCache는 `preferred`로 바꿨다가 `required`로 올려요.
- **비밀번호**: Redis의 ACL은 사용자 하나에 비밀번호를 여럿 둘 수 있어요. 새것을 더하고, 앱을 바꾸고, 옛것을 지워요.

### 13.3 다시 안 나게

- 스테이징과 운영의 Redis를 같은 설정으로 만들어요.
- 연결 제한 시간을 짧게 둬요. Lettuce의 명령 제한은 기본 60초라, 말이 안 통해도 1분을 기다려요.
- Redis가 없어도 켜지고, 느리더라도 일하게 해요([[23-04_Redis_장애와_캐시_계층|23-04 Redis 장애와 캐시 계층]]).

### 13.4 하면 안 되는 것

| 하기 쉬운 것 | 왜 안 되나 |
|---|---|
| 인증서 확인을 꺼요 | 가짜 서버에도 비밀번호를 보내요 |
| 비밀번호를 없애요 | 포트에 닿는 누구나 데이터를 지울 수 있어요 |
| `LOADING`인 Redis를 다시 켜요 | 읽기를 처음부터 다시 해요 |

## 14. 자주 하는 오해

- **"시간 초과면 방화벽이에요."** TLS와 평문이 어긋나도 시간 초과예요. TCP가 연결됐는지부터 봐요.
- **"포트가 열렸으니 Redis는 정상이에요."** 데이터를 읽는 동안에도 포트는 열려 있어요.

## 15. 실습

**환경**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]]의 실습망에서 Redis 8.4를 모습을 바꿔 가며 켜요. `step`은 자바 앱처럼 연결해 예외를 안쪽까지 적고, `knock`은 앞에서 본 "도구 없이 말 걸어 보기"예요.

**준비**

```bash
cd _examples/23-01 && . ./lib.sh; . ../30-36/more.sh; up 1
```

**앱은 TLS, Redis는 평문: 3초 뒤 시간 초과예요. 그런데 `knock`에는 `+PONG`이 와요.**

```bash
door plain; step 'rediss://redis:6379'; knock
```

**방화벽이 막음: 같은 시간 초과인데 글이 `connection timed out`이에요.**

```bash
wall; step redis://redis:6379; nowall
```

**앱은 평문, Redis는 TLS: 바로 끊기고, Redis에는 `wrong version number`가 남아요.**

```bash
door tls; step redis://redis:6379; rlog 1
```

**비밀번호: 안 보내면 `NOAUTH`, 틀리면 `WRONGPASS`, 맞으면 됨이에요.**

```bash
door pass; step redis://redis:6379 redis://:wrong@redis:6379 \
  redis://:practice@redis:6379
```

**켜지는 중: `LOADING`과 남은 시간이 나와요.** 일부러 17초쯤 걸리게 했어요.

```bash
door load; step redis://redis:6379; r info persistence | grep eta
```

**정리**: `end36`

## 16. 핵심 요약

- 이름, 포트, 암호, 비밀번호, 준비의 차례로 봐요.
- 맨 안쪽 예외의 글이 막힌 계단이에요.
- TLS와 비밀번호는 둘 다 받는 기간을 두고 바꿔요.

**장애 분석에서 특히**: 시간 초과를 보면 "**TCP까지는 됐나**"를 먼저 갈라요.

## 17. 이해도 검증

1. **(객관식)** 앱의 안쪽 예외가 `Connection reset by peer`예요. 포트는 열려 있고 어제 Redis의 보안 설정을 바꿨어요. 먼저 의심할 것은? ① DNS ② Redis가 TLS만 받음 ③ 메모리 부족 ④ 서브넷
2. **(단답형)** `redis://`와 `rediss://`의 차이는 무엇인가요?
3. **(동작 원리)** 평문 Redis에 TLS로 말을 걸면 왜 오류 답이 안 오나요?
4. **(서술형)** 비밀번호를 바꿨는데 앱이 두 시간은 멀쩡하다가 실패하기 시작했어요. 까닭을 쓰세요.
5. **(장애 분석)** Redis를 다시 켠 뒤 2분 동안 모든 앱이 `LOADING`이에요. 담당자가 다시 켜려고 해요. 뭐라고 말할까요?
6. **(응용)** 앱 30개가 쓰는 평문 Redis를 멈추지 않고 TLS로 옮기는 차례를 쓰세요.

> [!success]- 정답과 해설
> 1. **바로 끊김**: Redis가 TLS만 받게 됐을 가능성이 커요. 평문을 받으면 바로 끊어요.
> 2. **주소의 차이**: `rediss://`는 TLS로 연결해요.
> 3. **조용한 까닭**: Redis는 TLS의 인사를 줄이 안 끝난 명령으로 보고 나머지를 기다려요.
> 4. **두 시간 뒤의 실패**: 열려 있던 연결은 이미 확인을 마쳐서 그대로 써요. 앱이 다시 켜지거나 연결이 끊겨 새로 열 때 옛 비밀번호로 실패해요.
> 5. **다시 켜기**: 하지 말라고 해요. 지금까지 읽은 것을 버리고 처음부터 읽어요. `loading_eta_seconds`로 남은 시간을 봐요.
> 6. **TLS로 옮기기**: TLS 포트를 더 열고, 앱에 인증서를 믿게 하고, 몇 개씩 TLS로 바꿔요. 평문으로 들어온 연결이 없는 것을 `CLIENT LIST`로 확인한 뒤 평문 포트를 닫아요.

## 18. 예상 기술 면접 질문

**Q1. Redis에 연결이 안 된다는 연락을 받으면 어떻게 확인하나요?**

- 답변: 예외의 맨 안쪽 글로 단계를 가려요. 이름, TCP, TLS, 인증, 준비의 차례예요. 앱의 컨테이너에서 평문으로 `PING`을 보내 보면 TCP와 TLS 여부, 비밀번호가 필요한지를 한 번에 알 수 있어요. 그다음 최근에 바뀐 설정과 견줘요.
- 꼬리 질문: 시간 초과인데 포트는 열려 있다면요? (앱과 Redis 가운데 한쪽만 TLS를 쓰는지 봐요. 평문 Redis는 TLS의 인사에 답하지 않아요)

## 19. 참고 자료

2026-12-25에 확인했어요. 오류 글은 Redis 8.4와 Lettuce 7.8로 실습망에서 본 것이고, 읽기 쉽게 뒤를 줄였어요. ElastiCache의 동작은 문서로만 봤어요. 스테이징의 이야기는 설명을 위해 만든 것이에요.

- [Redis: TLS](https://redis.io/docs/latest/operate/oss_and_stack/management/security/encryption/): `tls-port`, 평문 포트와 함께 열기, `port 0`
- [Redis: 프로토콜 규격](https://redis.io/docs/latest/develop/reference/protocol-spec/): `*`로 시작하지 않는 글을 한 줄 명령으로 읽는 것
- [Redis: ACL](https://redis.io/docs/latest/operate/oss_and_stack/management/security/acl/): 사용자 하나에 비밀번호를 여럿 두기
- [ElastiCache: ModifyReplicationGroup](https://docs.aws.amazon.com/AmazonElastiCache/latest/APIReference/API_ModifyReplicationGroup.html): `preferred`를 거쳐 `required`로 올리는 차례
