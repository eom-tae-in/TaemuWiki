---
id: "25-05"
title: "Docker DNS와 Compose 네트워크"
part: "25 Docker 네트워크"
status: 초안
verified: 2026-12-25
lab: "Docker 29.10.2, Compose 5.8.1, nginx 1.29.8"
tags: [network]
aliases: [127.0.0.11, 도커 DNS, 서비스 이름, Compose 네트워크, host not found in upstream, network alias]
---

# 25-05. Docker DNS와 Compose 네트워크

**Compose 파일에 `db`라고만 적었는데 앱이 `db:3306`으로 붙어요. `db`라는 이름을 누가 주소로 바꿔 줄까요?**

> **한 문장 답**: Docker가요. 컨테이너마다 **Docker가 답하는 전화번호부**를 넣어 주고, 거기 없는 이름만 바깥에 물어요.

![[네트워크_25-05_대표.svg]]

**기억할 세 줄**

1. 이름은 **직접 만든 네트워크**에서만 풀려요. Compose는 저절로 만들어 줘요.
2. 이름은 **같은 네트워크 안에서만** 보여요. 네트워크를 나누면 DB가 숨어요.
3. 다시 켜면 이름은 그대로인데 **주소가 바뀔 수 있어요.** 주소를 외워 두는 프로그램이 사고를 내요.

## 0. 학습 정보

- **목표**
  - 컨테이너 이름이 주소로 바뀌는 과정을 따라가요.
  - Compose가 만드는 네트워크와 이름을 말하고, 네트워크를 나눠요.
  - 컨테이너를 다시 켠 뒤에 생기는 502를 고쳐요.
- **선행 지식**: [[11-03_DNS_조회_전체_과정|11-03 DNS 조회 전체 과정]], [[25-02_Docker_네트워크_드라이버|25-02 Docker 네트워크 드라이버]], [[25-04_컨테이너의_localhost|25-04 컨테이너의 localhost]]
- **난이도**: 보통
- **관련 장**: [[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]], [[25-08_Spring_Boot와_Redis와_Kafka와_MariaDB_구성|25-08 Spring Boot와 Redis와 Kafka와 MariaDB 구성]], [[26-07_CoreDNS와_서비스_탐색|26-07 CoreDNS와 서비스 탐색]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 127.0.0.11과 이름 찾기 | 3 | 5 | 5 | 4 | 5 |
| Compose의 네트워크와 이름 | 1 | 5 | 5 | 3 | 5 |
| 네트워크 나누기 | 3 | 4 | 5 | 4 | 3 |
| 바뀐 주소와 옛 기억 | 3 | 5 | 5 | 4 | 5 |

## 1. 한 문장 정의

- **Docker의 내장 DNS는** 같은 네트워크의 컨테이너 이름을 주소로 바꿔 주는 서버예요. 컨테이너 안에서 `127.0.0.11`로 보여요.
- **Compose 네트워크는** `docker compose up`이 그 묶음만을 위해 만드는 사용자 정의 브리지예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사 내선 안내
> 0번을 누르고 "경리팀"이라고 하면 내선으로 이어 줘요. 회사에 없는 이름을 말하면 바깥 114에 물어봐 줘요. 자리가 바뀌어도 "경리팀"이라고만 하면 돼요.

**비유와 다른 점**: 안내원은 한 회사 전체를 알아요. Docker의 DNS는 **묻는 컨테이너가 속한 네트워크**의 이름만 알려 줘요. 같은 서버에 있어도 다른 네트워크의 이름은 "그런 이름 없음"이에요.

## 3. 등장 배경

컨테이너의 주소는 켤 때마다 바뀔 수 있어요. 주소를 설정에 적을 수가 없어요.

처음에는 `--link`가 상대의 주소를 `/etc/hosts`에 적어 줬어요. 상대가 바뀌면 다시 적어야 하고 한 방향만 됐어요. 지금은 이름을 **물어볼 때마다** 답하는 DNS로 해요. `--link`는 옛 기능이에요.

## 4. 핵심 개념

### 4.1 컨테이너 안의 질문을 Docker가 가로채요

사용자 정의 네트워크에 있는 컨테이너의 `/etc/resolv.conf`예요.

```text
nameserver 127.0.0.11
options ndots:0
# ExtServers: [host(192.0.2.53)]
```

`ExtServers`는 Docker가 남긴 메모예요. 모르는 이름은 **서버(host)가 쓰는** 192.0.2.53에 묻겠다는 뜻이에요.

| 물은 이름 | 답 | 답한 곳 |
|---|---|---|
| `db` | 172.30.2.2 | Docker |
| `api.example.com` | 198.51.100.20 | 바깥 DNS |
| `dd`(잘못 적은 이름) | 없음(`NXDOMAIN`) | **바깥 DNS까지 물어본 뒤** |

이름을 잘못 적으면 그 이름이 바깥 DNS로 나가요. 바깥 DNS가 느리면 **오타 하나가 몇 초짜리 대기**가 돼요.

### 4.2 기본 bridge에서는 이름이 안 돼요

`docker run`에 `--network`를 안 적으면 들어가는 곳이에요. 여기에는 서버의 `/etc/resolv.conf`가 그대로 복사되고, 127.0.0.11이 없어요.

```text
wget: bad address 'db:8080'
```

`docker network create`로 만든 곳이나 Compose를 쓰면 돼요. 기본 bridge와의 다른 차이는 [[25-02_Docker_네트워크_드라이버|25-02 Docker 네트워크 드라이버]]에 있어요.

### 4.3 Compose가 붙여 주는 이름

폴더 이름이 `shop`이고 서비스가 `api`와 `db`일 때예요.

| 만드는 것 | 이름 | 다른 컨테이너가 부를 때 |
|---|---|---|
| 네트워크 | `shop_default` | |
| 컨테이너 | `shop-api-1` | 되지만 쓰지 않아요 |
| 서비스 | `api` | **이것을 써요** |
| 별명(`aliases`) | `mysql`처럼 적은 것 | 옛 이름을 살릴 때 |

포트는 **안쪽 포트**예요. `ports: ["13306:3306"]`이라도 이웃은 `db:3306`으로 불러요.

**어디서 다치나**: 서비스 이름에 밑줄(`my_api`)을 쓰면 자바가 못 불러요. 호스트 이름의 규칙에 밑줄이 없어서예요. 붙임표(`my-api`)로 지어요.

```text
java.lang.IllegalArgumentException: unsupported URI http://my_api:8080/
```

### 4.4 네트워크를 나누면 이름부터 사라져요

![[네트워크_25-05_두_네트워크.svg]]

nginx에서 `db`를 물으면 "그런 이름 없음"이에요. 주소를 알아내도 다른 브리지라서 못 닿아요. nginx가 뚫려도 DB까지 가려면 api를 한 번 더 뚫어야 해요.

`back`에 `internal: true`를 적으면 바깥 인터넷으로 나가는 길도 없어요. DB는 나갈 일이 없으니 알맞아요. api는 `front`로 나가요.

### 4.5 다시 켜면 주소가 바뀌고, 옛 주소에는 남이 살 수 있어요

![[네트워크_25-05_옛_주소.svg]]

nginx는 `proxy_pass http://api:8080;`의 이름을 **켤 때 한 번만** 찾아요. api만 다시 배포하면 옛 주소를 계속 불러요.

| 옛 주소에 | 손님이 보는 것 |
|---|---|
| 아무도 없음 | 3초쯤 뒤 502. nginx의 기록은 `No route to host` |
| **다른 컨테이너가 들어옴** | 엉뚱한 앱의 200 응답 |
| 우연히 api가 다시 받음 | 정상. 그래서 "가끔만" 고장 나요 |

nginx가 이름을 다시 찾게 해요. 이름을 변수에 담으면 요청 때마다 기억을 확인해요.

```nginx
resolver 127.0.0.11 valid=5s;
set $api http://api:8080;
location / { proxy_pass $api; }
```

`valid=5s`를 빼면 안 돼요. Docker의 답에는 "600초 동안 기억해도 돼요"라고 적혀 있어서 **10분 동안** 옛 주소를 써요.

앱의 연결 풀도 같아요. 맺어 둔 연결이 끊기면 이름부터 다시 찾는지 봐요([[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]).

> [!note]- 더 깊이: 같은 이름에 컨테이너가 여럿이면
> `docker compose up -d --scale api=3`으로 셋을 켜면 `api`의 답에 주소가 셋 들어 있어요. 물을 때마다 차례가 섞여요.
>
> ```text
> api -> 172.30.1.3 172.30.1.4 172.30.1.5
> ```
>
> 주소를 고르는 것은 **받은 쪽**이에요. 켤 때 한 번만 찾는 nginx는 뒤에 늘린 컨테이너를 모르고, 하나만 켜져 있을 때 켠 nginx는 셋으로 늘려도 하나에만 보내요. 연결 풀을 쓰는 앱도 한 번 맺은 곳에 머물러요. 나눠 보내는 일은 [[11-08_DNS_기반_부하_분산과_장애_조치|11-08 DNS 기반 부하 분산과 장애 조치]]과 [[20-04_부하_분산_알고리즘|20-04 부하 분산 알고리즘]]에 있어요.

## 5. 내부 구조

컨테이너 안에 DNS 서버 프로그램이 들어 있지는 않아요. 컨테이너의 네트워크 공간을 들여다보면 이래요.

```text
-A DOCKER_OUTPUT -d 127.0.0.11/32 -p udp --dport 53
          -j DNAT --to-destination 127.0.0.11:40936
UNCONN  127.0.0.11:40936   users:(("dockerd",pid=32,fd=44))
```

| 부품 | 하는 일 |
|---|---|
| `/etc/resolv.conf` | 앱이 127.0.0.11에 묻게 해요 |
| 컨테이너 안의 `nat` 규칙 | 53번을 Docker가 연 포트로 돌려요 |
| `dockerd` | **컨테이너의 방 안에** 문을 열고 답해요 |

53번을 직접 안 여는 덕분에, 컨테이너 안에서 진짜 DNS 서버를 53번으로 켤 수 있어요.

## 6. 내부 동작 원리

api 컨테이너의 앱이 `db:3306`에 붙으려고 해요.

1. 앱이 `/etc/hosts`에서 `db`를 찾아요. 없어요.
2. `127.0.0.11:53`으로 물어요. 규칙이 Docker의 포트로 돌려요.
3. `dockerd`가 api가 속한 `front`와 `back`의 명부에서 `db`를 찾아요.
4. `back`에 있어요. 172.30.2.2라고 답해요. 바깥에는 안 물어요.
5. 앱이 172.30.2.2:3306으로 SYN을 보내요. 여기부터는 이름과 상관없어요.

## 7. 시각화

컨테이너에서 이름이 안 풀릴 때 가르는 길이에요.

```mermaid
flowchart TB
    A{"부른 이름이<br>컨테이너인가요?"} -->|"네"| B{"resolv.conf가<br>127.0.0.11인가요?"}
    A -->|"바깥 이름"| E["서버에서도<br>안 풀리면 바깥 DNS 문제"]
    B -->|"아니요"| B1["기본 bridge예요<br>네트워크를 만들어요"]
    B -->|"네"| C{"둘이 같은<br>네트워크인가요?"}
    C -->|"아니요"| C1["networks에 더해요"]
    C -->|"네"| D{"상대가<br>켜져 있나요?"}
    D -->|"아니요"| D1["꺼지면 이름도 사라져요"]
    D -->|"네"| D2["이름의 글자를<br>다시 봐요"]
```

## 8. 실제 데이터 예시

같은 물음을 두 컨테이너에서 했어요.

| 묻는 곳 | `db` | `api` |
|---|---|---|
| `shop-api-1`(front, back) | 172.30.2.2 | 172.30.1.2 |
| `shop-nginx-1`(front) | `NXDOMAIN` | 172.30.1.2 |

Docker가 준 답의 원래 모양이에요. `600`이 기억해도 되는 초예요.

```text
db.			600	IN	A	172.30.2.2
```

## 9. 실제 코드 및 설정 예시

**설정: 두 네트워크로 나눈 Compose 파일이에요.** 손님은 nginx만, DB는 api만 볼 수 있어요.

```yaml
services:
  nginx:
    image: nginx:1.29
    ports: ["80:80"]
    networks: [front]
  api:
    image: my-api
    networks: [front, back]
  db:
    image: mariadb:11.8
    networks: [back]
networks:
  front:
  back:
    internal: true
```

**설정: 다른 Compose 묶음과 이어요.** 저쪽이 만든 네트워크에 들어가요. `name`에는 `docker network ls`에 보이는 이름을 적어요.

```yaml
services:
  report:
    image: my-report
    networks: [shop]
networks:
  shop:
    external: true
    name: shop_back
```

**명령: 컨테이너 안에 도구가 없을 때 이름을 물어봐요.** `getent`는 웬만한 이미지에 있어요.

```bash
docker compose exec api getent hosts db
```

**명령: 그 네트워크에 누가 있는지 봐요.**

```bash
docker network inspect shop_back \
  -f '{{range .Containers}}{{.Name}} {{.IPv4Address}}{{"\n"}}{{end}}'
```

## 10. 장점과 단점

| 좋은 점 | 나쁜 점 |
|---|---|
| 주소를 안 적어도 돼요 | 이름을 외워 두는 프로그램과 안 맞아요 |
| 네트워크마다 명부가 따로예요 | 서버 한 대 안에서만 통해요 |
| 앱을 안 고쳐요 | 건강하지 않은 컨테이너의 주소도 알려 줘요 |

## 11. 관련 기술과 비교

| | Docker의 DNS | `/etc/hosts`에 적기 | 쿠버네티스의 DNS |
|---|---|---|---|
| 이름이 가리키는 것 | 컨테이너의 주소 | 적은 주소 | 안 바뀌는 Service의 주소 |
| 다시 켜면 | 답이 바뀌어요 | 손으로 고쳐야 | 답이 그대로예요 |
| 범위 | 서버 한 대(overlay면 여러 대) | 컨테이너 하나 | 클러스터 전체 |

쿠버네티스는 "주소가 바뀌는 문제"를 안 바뀌는 주소를 하나 앞에 두어 풀었어요([[26-05_Service의_종류|26-05 Service의 종류]]).

## 12. 실제 서비스 적용 사례

- **개발 환경**: `docker compose up` 하나로 DB, Redis, Kafka가 이름으로 이어져요([[25-08_Spring_Boot와_Redis와_Kafka와_MariaDB_구성|25-08 Spring Boot와 Redis와 Kafka와 MariaDB 구성]]).
- **서버 한 대의 운영**: 앞단과 뒷단을 네트워크로 나누고 nginx에만 문을 내요.
- **옮겨 가는 중**: 새 DB 컨테이너에 옛 이름을 별명으로 달아 앱을 안 고치고 바꿔요.

## 13. 장애 상황과 해결 방법

### 13.1 API만 새로 배포했더니 502가 나요

**상황**: nginx는 안 건드렸어요. nginx를 다시 켜면 나아요.

**원인**: nginx가 켤 때 찾은 옛 주소로 보내요.

**확인**: nginx의 오류 기록에 적힌 `upstream` 주소와 `docker inspect`로 본 api의 주소가 달라요.

**임시 해결**: `docker compose exec nginx nginx -s reload`. 이름을 다시 찾아요. **근본 해결**: `resolver`와 변수를 써요. **재발 방지**: 배포 순서에 "nginx가 새 주소로 보내는지" 확인을 넣어요.

### 13.2 nginx가 켜지자마자 꺼져요

**상황**: 기록에 `host not found in upstream "api"`가 있어요.

**원인**: nginx는 켤 때 이름이 안 풀리면 **켜지기를 그만둬요.** api가 아직 안 켜졌거나 네트워크가 달라요.

**확인**: `docker compose ps -a`에서 api가 켜져 있는지, 둘이 같은 네트워크인지 봐요.

**임시 해결**: api를 먼저 켜고 nginx를 켜요. **근본 해결**: `depends_on`을 적고, 변수를 써서 켤 때 안 찾게 해요. **재발 방지**: 묶음 전체를 지웠다 켜는 시험을 자동으로 돌려요.

### 13.3 개발 DB에 운영 앱이 붙었어요

**상황**: 한 서버에 두 묶음을 켰어요. 앱이 가끔 다른 자료를 보여 줘요.

**원인**: 두 묶음이 같은 `external` 네트워크를 쓰고, 양쪽에 `db`라는 서비스가 있어요. `db`의 답에 주소가 둘 들어 있어요.

**확인**: 앱에서 `db`를 물으면 주소가 둘이에요.

**임시 해결**: 개발 묶음을 멈춰요. **근본 해결**: 함께 쓰는 네트워크에는 꼭 필요한 서비스만 넣고, `db`는 묶음마다의 네트워크에 둬요. **재발 방지**: 함께 쓰는 네트워크에서는 `prod-db`처럼 묶음의 이름을 붙인 별명을 써요.

## 14. 자주 하는 오해

- **"컨테이너 이름은 어디서나 통해요."** 직접 만든 네트워크 안에서만요. 서버의 셸에서도 안 돼요.
- **"`depends_on`이면 준비될 때까지 기다려요."** 켜지는 순서만 정해요. 준비를 기다리려면 `condition: service_healthy`가 필요해요([[25-08_Spring_Boot와_Redis와_Kafka와_MariaDB_구성|25-08 Spring Boot와 Redis와 Kafka와 MariaDB 구성]]).
- **"127.0.0.11은 컨테이너 안의 프로그램이에요."** `dockerd`가 그 방에 문을 열어 둔 것이에요.
- **"`links`를 적어야 이름이 통해요."** 같은 네트워크면 필요 없어요.
- **"주소를 고정하면 해결돼요."** 부딪칠 일만 늘어요. 이름을 다시 찾게 고쳐요.

## 15. 실습

**환경**: [[25-01_컨테이너_네트워크의_원리|25-01 컨테이너 네트워크의 원리]]의 상자에서 `_examples/25-05/compose.yaml`을 켜요. 글과 같은 주소가 나오게 대역을 적어 두었어요. `ask 컨테이너 이름…`은 그 컨테이너 자리에서 이름을 물어요.

**준비: 상자를 켜고 nginx, api, db를 켜요.**

```bash
cd _examples/25-05 && . ./more.sh && up && nginx
shop up -d; ips shop-nginx-1 shop-api-1 shop-db-1
guest curl -sS http://198.51.100.20/
```

**이름 묻기: api는 db를 찾고 nginx는 못 찾아요.** 잘못 적은 `dd`는 어디서도 없어요.

```bash
ask shop-api-1 db mysql dd api.example.com; echo; ask shop-nginx-1 db api
```

**기본 bridge: 이름이 안 돼요.**

```bash
run web; run db; call web http://db:8080/
```

**가로채는 규칙: 53번이 `dockerd`가 연 포트로 가요.**

```bash
P=$(server docker inspect -f '{{.State.Pid}}' shop-api-1)
server nsenter -n -t $P iptables -t nat -S DOCKER_OUTPUT
server nsenter -n -t $P ss -lnup
```

**옛 주소: api를 멈춘 사이 `other`가 그 주소를 받아요. 손님에게 `other`가 답해요.**

```bash
shop stop -t 1 api; run other --network shop_front; shop start api; sleep 1
ips shop-api-1 other; guest curl -sS http://198.51.100.20/
```

**고치기: nginx가 이름을 다시 찾게 하면 api가 답해요.** api의 이름 자리에는 컨테이너의 짧은 id가 나와요.

```bash
CONF=./nginx-resolver.conf shop up -d nginx; sleep 1
guest curl -sS http://198.51.100.20/
```

**늘리기: api를 셋으로 늘리면 답하는 곳이 여럿이에요.** 몇 번씩 갔는지는 돌릴 때마다 달라요.

```bash
CONF=./nginx-resolver.conf shop up -d --scale api=3; sleep 6
ask shop-nginx-1 api
for i in $(seq 12); do guest curl -sS http://198.51.100.20/; done \
  | cut -d, -f1 | sort | uniq -c
```

**정리**: `down`

## 16. 핵심 요약

- 직접 만든 네트워크의 컨테이너는 `127.0.0.11`에 묻고, `dockerd`가 답해요.
- 같은 네트워크의 이름만 보여요. 나머지는 바깥 DNS로 가요.
- Compose는 묶음마다 네트워크를 만들고 서비스 이름을 달아 줘요.
- 실무에서 특히: 앞단과 뒷단을 네트워크로 나눠요.
- 면접에서 특히: 기본 bridge와 사용자 정의 네트워크의 이름 찾기를 견줘요.
- 장애 분석에서 특히: 배포 뒤 502면 앞의 프록시가 기억한 주소를 봐요.

## 17. 이해도 검증

1. **(객관식)** 컨테이너 이름으로 부를 수 없는 곳은?
   ① Compose가 만든 네트워크 ② `docker network create`로 만든 네트워크 ③ 기본 bridge ④ 두 컨테이너가 함께 든 `external` 네트워크
2. **(단답형)** 컨테이너 안에서 보이는 Docker DNS의 주소는?
3. **(단답형)** 폴더가 `blog`이고 네트워크를 안 적었어요. Compose가 만드는 네트워크의 이름은?
4. **(계산)** nginx에 `resolver 127.0.0.11;`만 적었어요. api의 주소가 바뀐 뒤 길게는 몇 분 동안 옛 주소를 쓸 수 있나요?
5. **(계산)** api 3개가 있고 nginx가 켤 때 셋을 모두 찾았어요. 그 뒤 6개로 늘렸어요. 요청이 고르게 나뉜다면 새 컨테이너가 받는 비율은 몇 %인가요?
6. **(서술형)** 네트워크를 둘로 나누면 무엇이 좋아지나요?
7. **(동작 원리)** 컨테이너 안에서 53번 포트로 DNS 서버를 켤 수 있는 까닭은요?
8. **(장애 분석)** api를 다시 배포한 뒤 어떤 날은 괜찮고 어떤 날은 502예요. 왜 날마다 다른가요?
9. **(설계)** nginx, api, 관리자 화면(admin), db, redis가 있어요. 관리자 화면은 사내에서만 써요. 네트워크를 어떻게 나누겠어요?

> [!success]- 정답과 해설
> 1. **이름이 안 되는 곳**: 기본 bridge예요. 서버의 `resolv.conf`를 복사해 쓰고 Docker의 DNS가 없어요.
> 2. **Docker DNS의 주소**: 127.0.0.11이에요.
> 3. **네트워크 이름**: `blog_default`예요.
> 4. **옛 주소의 수명**: Docker의 답은 600초예요. 600 ÷ 60 = 10분이에요.
> 5. **새 컨테이너의 몫**: 0%예요. nginx는 켤 때 찾은 셋만 알아요. 다시 찾게 하거나 설정을 다시 읽혀야 해요.
> 6. **나눠서 좋은 것**: 필요 없는 상대는 이름도 안 보이고 닿지도 않아요. 앞의 컨테이너가 뚫려도 DB로 바로 못 가요.
> 7. **53번이 비어 있는 까닭**: `dockerd`는 다른 포트를 열고, 127.0.0.11의 53번으로 가는 것만 규칙이 돌려요. 다른 주소의 53번은 비어 있어요.
> 8. **날마다 다른 까닭**: 다시 켠 api가 같은 주소를 받으면 괜찮고, 다른 주소를 받으면 nginx가 옛 주소로 보내요. 그사이 다른 컨테이너가 켜졌는지에 달려 있어요.
> 9. **네트워크 나누기**: `front`에 nginx와 api, `back`에 api, admin, db, redis를 둬요. `back`은 `internal`로 해요. admin은 따로 `ops` 네트워크에도 넣고 `-p 127.0.0.1:`로만 열어 SSH 터널로 들어가요. admin이 바깥으로 나갈 길이 필요하면 `ops`로 나가요.

## 18. 예상 기술 면접 질문

**Q1. Docker Compose에서 서비스 이름으로 통신할 수 있는 원리는 무엇인가요?**

- 답변: Compose가 프로젝트별 사용자 정의 브리지 네트워크를 만들고 서비스 이름을 네트워크 별칭으로 등록해요. 컨테이너의 resolv.conf는 127.0.0.11을 가리키고, 이 주소로 가는 질의는 도커 데몬의 내장 DNS가 받아 같은 네트워크의 컨테이너 IP로 답해요. 등록되지 않은 이름은 호스트의 DNS 서버로 전달해요.
- 꼬리 질문: 기본 브리지에서도 되나요? (안 돼요. IP로만 통신해요.)

**Q2. 백엔드 컨테이너만 재배포했는데 Nginx가 502를 반환해요. 왜 그런가요?**

- 답변: Nginx는 정적인 proxy_pass의 호스트 이름을 시작할 때 한 번만 해석해요. 재배포로 컨테이너 IP가 바뀌면 이전 IP로 연결을 시도해서 실패해요. `resolver 127.0.0.11 valid=…`과 변수를 쓰거나 배포 뒤에 설정을 다시 읽혀요.
- 꼬리 질문: 쿠버네티스에서도 같은 문제가 있나요? (Service의 가상 IP는 바뀌지 않아서 보통은 없어요. 헤드리스 서비스를 쓰면 같은 문제가 생겨요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 이름마다의 답, 잘못 적은 이름이 바깥 DNS로 나가는 것, 컨테이너 안의 규칙과 `dockerd`가 연 포트, 옛 주소에서 엉뚱한 컨테이너가 답한 것, 셋으로 늘렸을 때, nginx가 켜지지 않는 글, 밑줄이 든 이름의 자바 오류는 직접 봤어요. 옛 주소에 아무도 없으면 3초쯤 뒤 502가 나는 것도 봤어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Docker Docs: Networking overview](https://docs.docker.com/engine/network/): 내장 DNS와 기본 bridge의 `resolv.conf`
- [Docker Docs: Networking in Compose](https://docs.docker.com/compose/how-tos/networking/): 네트워크 이름, 안쪽 포트, 다시 켠 뒤 바뀌는 주소
- [Docker Docs: Bridge network driver](https://docs.docker.com/engine/network/drivers/bridge/): 기본 bridge와 사용자 정의 브리지의 차이
- [nginx: ngx_http_core_module](https://nginx.org/en/docs/http/ngx_http_core_module.html): `resolver`와 `valid`
