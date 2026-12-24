---
tags: [database]
---
# Redis 명령어 사전 ^cmd-top

**이 명령을 운영 서버에 쳐도 될까요? 값을 몇 개나 훑는지("빠르기" 칸)와 "조심할 것" 칸을 먼저 봐요.**

```mermaid
flowchart LR
    A["O(1)<br/>한 번에 찾아요"] --> B["O(log N)<br/>100만 개도<br/>스무 걸음쯤"]
    B --> C["O(N)<br/>N이 작을 때만"]
    C --> D["O(N), N이 모든 키<br/>운영에서 안 쳐요"]
```

- **N이 무엇인지**를 읽어요. 넘긴 키의 수면 내가 정하고, 안에 든 수면 자료가 정해요.
- 명령 하나가 도는 동안 **다른 사람의 명령은 기다려요**([[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-03|03장]]).
- 키가 둘 이상인 명령에는 `슬롯`이라고 적었어요. **클러스터에서는 모두 같은 슬롯이어야 해요**([[RD-10부_Redis_Cluster와_용량_확장#^rd-37|37장]]).

## 읽는 법 ^cmd-how

버전은 그 명령이 처음 들어온 버전이에요. 옵션이 더 늦게 들어왔으면 "조심할 것"에 따로 적었어요. 명령 192개를 모두 Redis 8.2.13에서 직접 쳤고, 친 그대로는 갈래마다 접어 뒀어요. 버전과 빠르기는 서버가 스스로 말하는 값(`COMMAND DOCS`)과 도구로 견줬어요.

```text out=verify/dictionary
사전의 명령 192개, 버전과 빠르기를 견준 것 191개, 정말 본 오류 20종, 친 기록 16묶음
모두 서버의 말과 같아요
```

| 단위가 헷갈리는 곳 | 단위 |
|---|---|
| `EX`, `EXPIRE`, `TTL`, `EXAT` | 초. `EXAT`은 1970년부터 센 초 |
| `PX`, `PEXPIRE`, `PTTL`, `PXAT` | 밀리초 |
| `BLPOP`, `BLMOVE`, `BZPOPMIN`의 기다림 | 초. 소수도 돼요. 0은 끝없이 |
| `XREAD`, `XREADGROUP`의 `BLOCK` | **밀리초**. 0은 끝없이 |
| `XCLAIM`, `XAUTOCLAIM`의 쉰 시간, `WAIT`, `WAITAOF`, `CLIENT PAUSE`, `MIGRATE` | 밀리초 |
| `SLOWLOG`의 기준과 걸린 시간 | **마이크로초** |
| `latency-monitor-threshold`, `LATENCY LATEST` | 밀리초 |
| `STRLEN`, `GETRANGE`, `MEMORY USAGE` | 바이트. "A역"은 2가 아니라 4예요 |
| `GEOADD`의 좌표 | 경도 먼저, 위도 나중 |

## 키와 유효기간 ^cmd-key

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `EXISTS 키 …` | 있는 키의 수 | O(N), N은 넘긴 키 · 1.0.0 | 확인하고 쓰는 사이에 남이 끼어요. `슬롯` | [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02\|02장]] |
| `TYPE 키` | 자료형. 없으면 `none` | O(1) · 1.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `DEL 키 …` | 지우고, 지운 수 | O(N), 큰 값은 안에 든 수만큼 · 1.0.0 | 큰 키는 `UNLINK`로. `슬롯` | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `UNLINK 키 …` | 이름만 떼고 비우기는 뒤에서. 지운 수 | O(1) 키마다 · 4.0.0 | 메모리는 조금 뒤에 돌아와요. `슬롯` | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `EXPIRE 키 초` | 유효기간. 걸면 1, 못 걸면 0 | O(1) · 1.0.0 | 0이나 음수면 바로 지워져요. `NX` `XX` `GT` `LT`는 7.0부터 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `PEXPIRE 키 밀리초` | 위와 같고 단위만 달라요 | O(1) · 2.6.0 | 초와 섞으면 1,000배 틀려요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `TTL 키` | 남은 초. 기한 없으면 -1, 키가 없으면 -2 | O(1) · 1.0.0 | -1과 -2를 "끝남"으로 묶지 않아요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `PTTL 키` | 남은 밀리초 | O(1) · 2.6.0 | 저장한 때를 거꾸로 셀 때도 써요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `EXPIRETIME 키` | 끝나는 시각(초) | O(1) · 7.0.0 | 서버 시계 기준이에요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `PERSIST 키` | 유효기간을 없애요. 없앴으면 1 | O(1) · 2.2.0 | 이제 스스로 안 사라져요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `RENAME 키 새이름` | 이름 바꾸기. `OK` | O(1) · 1.0.0 | 새이름에 있던 값은 사라져요. `슬롯` | [[RD-3부_키_설계와_실제_메모리_사용#^rd-09\|09장]] |
| `COPY 키 새키` | 복사. 했으면 1 | O(N), N은 안에 든 수 · 6.2.0 | 있는 키는 안 덮어요. 덮으려면 `REPLACE`. `슬롯` | [[RD-3부_키_설계와_실제_메모리_사용#^rd-09\|09장]] |
| `SCAN 자리 MATCH 무늬 COUNT 수` | 다음 자리와 키 몇 개 | O(1) 한 번에, 끝까지는 O(N) · 2.8.0 | 0이 돌아올 때까지. 같은 키가 또 올 수 있어요. 클러스터에서는 노드마다 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-09\|09장]] |
| `KEYS 무늬` | 맞는 키 전부 | O(N), N은 모든 키 · 1.0.0 | **운영에서 안 쳐요.** 끝날 때까지 모두 멈춰요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-09\|09장]] |
| `DBSIZE` | 키의 수 | O(1) · 1.0.0 | 끝났지만 아직 안 치운 키도 세요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `OBJECT ENCODING 키` | 안에서 쓰는 모양 | O(1) · 2.2.3 | 버전마다 달라요. 코드가 기대면 안 돼요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-08\|08장]] |
| `OBJECT IDLETIME 키` | 안 쓴 지 몇 초 | O(1) · 2.2.3 | LFU 정책이면 오류 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]] |
| `OBJECT FREQ 키` | 얼마나 자주 쓰나 | O(1) · 4.0.0 | LFU 정책이 아니면 오류 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]] |
| `MEMORY USAGE 키` | 키 하나의 바이트 | O(N), N은 표본 수 · 4.0.0 | 큰 값은 표본 5개로 어림해요. `SAMPLES 0`이면 다 세요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-08\|08장]] |

> [!note]- 직접 친 것: 키와 유효기간
> ```text out=cli/dict-key
> > MSET lab05:{A:B17}:status AVAILABLE lab05:{A:B18}:status HELD  → OK
> > HSET lab05:{A:S1}:info name A역 rack 20                 → (integer) 2
> > EXISTS lab05:{A:B17}:status lab05:{A:B99}:status        → (integer) 1
> > TYPE lab05:{A:S1}:info                                  → hash
> > RENAME lab05:{A:B18}:status lab05:{A:B19}:status        → OK
> > COPY lab05:{A:B17}:status lab05:{A:B17}:copy            → (integer) 1
> > DEL lab05:{A:B19}:status lab05:{A:B99}:status           → (integer) 1
> > UNLINK lab05:{A:B17}:copy                               → (integer) 1
> > SCAN 0 MATCH lab05:{A:S*}:* COUNT 100
> 1) "0"
> 2) 1) "lab05:{A:S1}:info"
> > KEYS lab05:{A:S*
> 1) "lab05:{A:S1}:info"
> > DBSIZE  → (integer) 2
> # 유효기간
> > EXPIRE lab05:{A:B17}:status 60            → (integer) 1
> > EXPIRE lab05:{A:B17}:status 90 NX         → (integer) 0
> > TTL lab05:{A:B17}:status                  → (integer) 60
> > PEXPIRE lab05:{A:B17}:status 60000 LT     → (integer) 0
> > TTL lab05:{A:S1}:info                     → (integer) -1
> > PTTL lab05:{A:B99}:status                 → (integer) -2
> > PERSIST lab05:{A:B17}:status              → (integer) 1
> > EXPIREAT lab05:{A:B17}:status 4102444800  → (integer) 1
> > EXPIRETIME lab05:{A:B17}:status           → (integer) 4102444800
> # 속을 들여다보기
> > OBJECT ENCODING lab05:{A:S1}:info  → "listpack"
> > OBJECT IDLETIME lab05:{A:S1}:info  → (integer) 1
> > OBJECT FREQ lab05:{A:S1}:info
> (error) ERR An LFU maxmemory policy is not selected, access frequency not tracked. Please note that when switching between policies at runtime LRU and LFU data will take some time to adjust.
> > MEMORY USAGE lab05:{A:S1}:info  → (integer) 72
> ```

## String ^cmd-string

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `SET 키 값` | 저장. `OK`, 조건이 안 맞으면 `(nil)` | O(1) · 1.0.0 | 있던 값과 **유효기간까지** 바꿔요. 남기려면 `KEEPTTL`(6.0) | [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02\|02장]] |
| `SET 키 값 NX PX 밀리초` | 없을 때만, 기한과 함께 | O(1) · 1.0.0 | 임대에 써요. 값에는 주인을 적어요 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-22\|22장]] |
| `GET 키` | 값. 없으면 `(nil)` | O(1) · 1.0.0 | String이 아니면 `WRONGTYPE` | [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02\|02장]] |
| `MSET 키 값 …` | 한꺼번에 저장. `OK` | O(N), N은 키 수 · 1.0.1 | 유효기간을 못 걸어요. `슬롯` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-12\|12장]] |
| `MGET 키 …` | 순서대로 값. 없는 자리는 `(nil)` | O(N), N은 키 수 · 1.0.0 | 없는 것을 0으로 읽지 않아요. `슬롯` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-12\|12장]] |
| `INCR 키` | 1 더하고 새 값 | O(1) · 1.0.0 | 없던 키는 0부터, **기한 없이** 생겨요 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]] |
| `INCRBY 키 수` | 그만큼 더하고 새 값 | O(1) · 1.0.0 | 64비트 정수를 넘으면 오류 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]] |
| `DECRBY 키 수` | 그만큼 빼고 새 값 | O(1) · 1.0.0 | 0 아래로도 내려가요 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]] |
| `INCRBYFLOAT 키 수` | 소수를 더하고 새 값(글자) | O(1) · 2.6.0 | 돈에는 쓰지 않아요. 가장 작은 단위의 정수로 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]] |
| `STRLEN 키` | 바이트 수. 없으면 0 | O(1) · 2.2.0 | 글자 수가 아니에요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `GETEX 키 EX 초` | 읽으면서 유효기간을 새로 | O(1) · 6.2.0 | 읽기인데 쓰기예요. 복제본에서 못 해요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `GETDEL 키` | 읽고 지우기 | O(1) · 6.2.0 | 답을 못 받으면 값도 사라져요 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]] |
| `SETEX 키 초 값` | 기한과 함께 저장 | O(1) · 2.0.0 | 옛 명령. 새 코드는 `SET … EX` | [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02\|02장]] |
| `APPEND 키 글` | 뒤에 붙이고 전체 바이트 | O(1) · 2.0.0 | 끝없이 커질 수 있어요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `GETRANGE 키 처음 끝` | 일부. 끝도 들어가요 | O(N), N은 돌려받는 길이 · 2.4.0 | 바이트로 잘라 한글이 깨질 수 있어요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |

> [!note]- 직접 친 것: String
> ```text out=cli/dict-string
> > SET lab05:{A:B17}:rev 7 EX 60                    → OK
> > SET lab05:{A:B17}:rev 8 NX                       → (nil)
> > SET lab05:{A:B17}:rev 8 XX GET KEEPTTL           → "7"
> > TTL lab05:{A:B17}:rev                            → (integer) 60
> > GET lab05:{A:B17}:rev                            → "8"
> > GET lab05:{A:B99}:rev                            → (nil)
> > MSET lab05:{A:S1}:bikes 12 lab05:{A:S2}:bikes 3  → OK
> > MGET lab05:{A:S1}:bikes lab05:{A:S9}:bikes lab05:{A:S2}:bikes
> 1) "12"
> 2) (nil)
> 3) "3"
> > INCR lab05:{A}:rides            → (integer) 1
> > INCRBY lab05:{A}:rides 10       → (integer) 11
> > DECRBY lab05:{A}:rides 1        → (integer) 10
> > INCRBYFLOAT lab05:{A}:km 1.5    → "1.5"
> > STRLEN lab05:{A:S1}:bikes       → (integer) 2
> > SET lab05:{A:S1}:name A역       → OK
> > STRLEN lab05:{A:S1}:name        → (integer) 4
> > INCR lab05:{A:S1}:name          → (error) ERR value is not an integer or out of range
> > GETEX lab05:{A:S1}:bikes EX 30  → "12"
> > GETDEL lab05:{A:S1}:bikes       → "12"
> > SETEX lab05:{A:S2}:bikes 30 4   → OK
> > APPEND lab05:{A}:log ab         → (integer) 2
> > GETRANGE lab05:{A}:log 0 0      → "a"
> > LPUSH lab05:{A}:rides 1
> (error) WRONGTYPE Operation against a key holding the wrong kind of value
> ```

## Hash ^cmd-hash

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `HSET 키 필드 값 …` | 넣기. **새로 생긴** 필드 수 | O(1) 필드마다 · 2.0.0 | 덮어쓴 것은 0으로 와요. 실패가 아니에요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `HGET 키 필드` | 값. 없으면 `(nil)` | O(1) · 2.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `HMGET 키 필드 …` | 순서대로 | O(N), N은 필드 수 · 2.0.0 | 함께 봐야 할 것은 한 번에 읽어요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `HGETALL 키` | 필드와 값 전부 | O(N), N은 든 필드 · 2.0.0 | 큰 Hash면 모두 멈춰요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-40\|40장]] |
| `HSETNX 키 필드 값` | 없는 필드만. 했으면 1 | O(1) · 2.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `HINCRBY 키 필드 수` | 더하고 새 값 | O(1) · 2.0.0 | 숫자가 아니면 오류 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `HEXISTS 키 필드` | 있으면 1 | O(1) · 2.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `HLEN 키` | 필드 수 | O(1) · 2.0.0 | 끝난 필드가 잠깐 섞일 수 있어요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `HSCAN 키 자리` | 나눠서 훑기 | O(1) 한 번에, 끝까지는 O(N) · 2.8.0 | 작은 Hash는 `COUNT`와 상관없이 다 와요. `NOVALUES`는 7.4부터 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-09\|09장]] |
| `HDEL 키 필드 …` | 지운 필드 수 | O(N), N은 필드 수 · 2.0.0 | 마지막 필드를 지우면 키도 사라져요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `HEXPIRE 키 초 FIELDS 수 필드 …` | 필드마다 1, 필드가 없으면 -2 | O(N), N은 필드 수 · 7.4.0 | `HSET`으로 덮으면 기한이 풀려요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `HTTL 키 FIELDS 수 필드 …` | 필드마다 남은 초. 기한 없으면 -1 | O(N), N은 필드 수 · 7.4.0 | | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `HPERSIST 키 FIELDS 수 필드 …` | 기한 없애기. 없앴으면 1 | O(N), N은 필드 수 · 7.4.0 | | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `HSETEX 키 EX 초 FIELDS 수 필드 값 …` | 값과 기한을 한 번에. 했으면 1 | O(N), N은 필드 수 · 8.0.0 | `SETEX`와 인자 순서가 달라요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `HGETEX 키 … FIELDS 수 필드 …` | 읽으면서 기한 바꾸기 | O(N), N은 필드 수 · 8.0.0 | | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |
| `HGETDEL 키 FIELDS 수 필드 …` | 읽고 지우기 | O(N), N은 필드 수 · 8.0.0 | 답을 못 받으면 값도 사라져요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]] |

> [!note]- 직접 친 것: Hash
> ```text out=cli/dict-hash
> > HSET lab05:{A:B17}:bike status AVAILABLE version 7  → (integer) 2
> > HSET lab05:{A:B17}:bike version 8                   → (integer) 0
> > HGET lab05:{A:B17}:bike status                      → "AVAILABLE"
> > HMGET lab05:{A:B17}:bike version battery
> 1) "8"
> 2) (nil)
> > HGETALL lab05:{A:B17}:bike
> 1) "status"
> 2) "AVAILABLE"
> 3) "version"
> 4) "8"
> > HINCRBY lab05:{A:B17}:bike version 1  → (integer) 9
> > HSETNX lab05:{A:B17}:bike version 1   → (integer) 0
> > HEXISTS lab05:{A:B17}:bike battery    → (integer) 0
> > HLEN lab05:{A:B17}:bike               → (integer) 2
> > HSCAN lab05:{A:B17}:bike 0 MATCH v* NOVALUES
> 1) "0"
> 2) 1) "version"
> > HDEL lab05:{A:B17}:bike status battery  → (integer) 1
> # 필드마다의 유효기간
> > HSET lab05:{A:B17}:bike hold U1  → (integer) 1
> > HEXPIRE lab05:{A:B17}:bike 60 FIELDS 2 hold none
> 1) (integer) 1
> 2) (integer) -2
> > HTTL lab05:{A:B17}:bike FIELDS 2 hold version
> 1) (integer) 60
> 2) (integer) -1
> > HPERSIST lab05:{A:B17}:bike FIELDS 1 hold
> 1) (integer) 1
> > HSETEX lab05:{A:B17}:bike EX 60 FIELDS 1 hold U2  → (integer) 1
> > HGETEX lab05:{A:B17}:bike PERSIST FIELDS 1 hold
> 1) "U2"
> > HGETDEL lab05:{A:B17}:bike FIELDS 1 hold
> 1) "U2"
> > HINCRBY lab05:{A:B17}:bike version x
> (error) ERR value is not an integer or out of range
> ```

## List ^cmd-list

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `LPUSH 키 값 …` | 왼쪽에 넣고 길이 | O(1) 값마다 · 1.0.0 | 여럿을 넣으면 순서가 뒤집혀요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `RPUSH 키 값 …` | 오른쪽에 넣고 길이 | O(1) 값마다 · 1.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `LRANGE 키 처음 끝` | 구간. 끝도 들어가요 | O(S+N), S는 처음까지의 거리 · 1.0.0 | `0 -1`은 전부예요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `LINDEX 키 자리` | 하나 | O(N), 양 끝은 O(1) · 1.0.0 | 가운데는 느려요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `LLEN 키` | 길이 | O(1) · 1.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `LPOP 키`, `RPOP 키 수` | 꺼내기. 비면 `(nil)` | O(N), N은 꺼낸 수 · 1.0.0 | 꺼낸 뒤 죽으면 사라져요. 수는 6.2부터 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `LMOVE 키 새키 LEFT RIGHT` | 꺼내서 다른 줄에. 옮긴 값 | O(1) · 6.2.0 | 처리 중인 것을 남길 때. `슬롯` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `BLPOP 키 초`, `BLMOVE … 초` | 올 때까지 기다려 꺼내기 | O(N), N은 키 수 · 2.0.0 | 연결 하나를 붙잡아요. `BLMOVE`는 6.2부터. `슬롯` | [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31\|31장]] |
| `LTRIM 키 처음 끝` | 그 구간만 남기기. `OK` | O(N), N은 지울 수 · 1.0.0 | 넣기와 함께 `MULTI`로 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `LREM 키 수 값` | 같은 값을 지운 수 | O(N+M) · 1.0.0 | 줄이 길면 느려요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |

> [!note]- 직접 친 것: List
> ```text out=cli/dict-list
> > RPUSH lab05:{A}:jobs j1 j2 j3  → (integer) 3
> > LPUSH lab05:{A}:jobs j0        → (integer) 4
> > LRANGE lab05:{A}:jobs 0 -1
> 1) "j0"
> 2) "j1"
> 3) "j2"
> 4) "j3"
> > LINDEX lab05:{A}:jobs 0  → "j0"
> > LLEN lab05:{A}:jobs      → (integer) 4
> > LPOP lab05:{A}:jobs      → "j0"
> > RPOP lab05:{A}:jobs 2
> 1) "j3"
> 2) "j2"
> > LMOVE lab05:{A}:jobs lab05:{A}:doing LEFT RIGHT       → "j1"
> > LREM lab05:{A}:doing 1 j1                             → (integer) 1
> > LPOP lab05:{A}:jobs                                   → (nil)
> > BLPOP lab05:{A}:jobs 0.1                              → (nil)
> > BLMOVE lab05:{A}:jobs lab05:{A}:doing LEFT RIGHT 0.1  → (nil)
> > RPUSH lab05:{A}:recent a b c d                        → (integer) 4
> > LTRIM lab05:{A}:recent -2 -1                          → OK
> > LRANGE lab05:{A}:recent 0 -1
> 1) "c"
> 2) "d"
> ```

## Set ^cmd-set

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `SADD 키 값 …` | 새로 들어간 수 | O(1) 값마다 · 1.0.0 | 0이면 이미 있던 거예요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SREM 키 값 …` | 지운 수 | O(N), N은 값의 수 · 1.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SISMEMBER 키 값` | 있으면 1 | O(1) · 1.0.0 | 키가 없어도 0이에요. 둘을 가르려면 `EXISTS` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SMISMEMBER 키 값 …` | 값마다 1이나 0 | O(N), N은 값의 수 · 6.2.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SCARD 키` | 몇 개 | O(1) · 1.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SMEMBERS 키` | 전부 | O(N), N은 든 수 · 1.0.0 | 순서가 없고, 크면 멈춰요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SSCAN 키 자리` | 나눠서 훑기 | O(1) 한 번에, 끝까지는 O(N) · 2.8.0 | 겹쳐 올 수 있어요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-09\|09장]] |
| `SINTER 키 …` | 함께 든 것 | O(N\*M), N은 가장 작은 쪽, M은 키 수 · 1.0.0 | `슬롯` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SINTERCARD 수 키 … LIMIT 끝` | 함께 든 수만 | O(N\*M) · 7.0.0 | `LIMIT`에 닿으면 그만 세요. `슬롯` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SDIFF 키 …` | 첫 키에만 든 것 | O(N), N은 모두 더한 수 · 1.0.0 | 순서를 바꾸면 답이 달라요. `슬롯` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SRANDMEMBER 키` | 아무거나 하나, 남겨 둠 | O(1), 수를 주면 O(N) · 1.0.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `SPOP 키` | 아무거나 하나, 꺼냄 | O(1), 수를 주면 O(N) · 1.0.0 | 답을 못 받으면 누구였는지 몰라요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |

> [!note]- 직접 친 것: Set
> ```text out=cli/dict-set
> > SADD lab05:{A:U1}:fav S1 S2 S2  → (integer) 2
> > SADD lab05:{A:U1}:fav S1        → (integer) 0
> > SISMEMBER lab05:{A:U1}:fav S1   → (integer) 1
> > SMISMEMBER lab05:{A:U1}:fav S1 S9
> 1) (integer) 1
> 2) (integer) 0
> > SCARD lab05:{A:U1}:fav        → (integer) 2
> > SADD lab05:{A:U1}:near S2 S3  → (integer) 2
> > SINTER lab05:{A:U1}:fav lab05:{A:U1}:near
> 1) "S2"
> > SINTERCARD 2 lab05:{A:U1}:fav lab05:{A:U1}:near LIMIT 1  → (integer) 1
> > SDIFF lab05:{A:U1}:fav lab05:{A:U1}:near
> 1) "S1"
> > SMEMBERS lab05:{A:U1}:near
> 1) "S2"
> 2) "S3"
> > SSCAN lab05:{A:U1}:near 0
> 1) "0"
> 2) 1) "S2"
>    2) "S3"
> > SREM lab05:{A:U1}:near S3 S9   → (integer) 1
> > SRANDMEMBER lab05:{A:U1}:near  → "S2"
> > SPOP lab05:{A:U1}:near         → "S2"
> ```

## Sorted Set ^cmd-zset

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `ZADD 키 점수 값 …` | 새로 들어간 수 | O(log N) 값마다 · 1.2.0 | 점수만 바뀌면 0. 바뀐 수는 `CH`. `GT` `LT`는 6.2부터 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZINCRBY 키 수 값` | 점수를 더하고 새 점수 | O(log N) · 1.2.0 | 다시 보내면 두 번 올라요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZSCORE 키 값` | 점수. 없으면 `(nil)` | O(1) · 1.2.0 | 2의 53제곱 위의 정수는 어긋나요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZMSCORE 키 값 …` | 값마다 점수 | O(N), N은 값의 수 · 6.2.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZRANGE 키 처음 끝 REV WITHSCORES` | 등수의 구간 | O(log N + M), M은 돌려받는 수 · 1.2.0 | 등수는 0부터. `REV` `BYSCORE` `LIMIT`은 6.2부터 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZRANGE 키 낮음 높음 BYSCORE` | 점수의 구간 | O(log N + M) · 1.2.0 | `(31`은 31을 빼요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZRANK 키 값`, `ZREVRANK` | 낮은 쪽, 높은 쪽에서 몇째 | O(log N) · 2.0.0 | 0이 첫째예요. 없으면 `(nil)` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZCARD 키` | 몇 개 | O(1) · 1.2.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZCOUNT 키 낮음 높음` | 그 점수 안의 수 | O(log N) · 2.0.0 | | [[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]] |
| `ZREM 키 값 …` | 지운 수 | O(M log N) · 1.2.0 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZREMRANGEBYSCORE 키 낮음 높음` | 점수로 지운 수 | O(log N + M), M은 지운 수 · 1.2.0 | 한꺼번에 많이 지우면 멈춰요 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]] |
| `ZREMRANGEBYRANK 키 처음 끝` | 등수로 지운 수 | O(log N + M) · 2.0.0 | `0 -101`은 위의 100개만 남겨요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]] |
| `ZPOPMIN 키 수` | 가장 낮은 것을 꺼내기 | O(M log N) · 5.0.0 | 꺼낸 뒤 죽으면 사라져요 | [[RD-7부_알림과_저장된_메시지#^rd-25\|25장]] |
| `BZPOPMIN 키 초` | 올 때까지 기다려 꺼내기 | O(log N) · 5.0.0 | 연결 하나를 붙잡아요. `슬롯` | [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31\|31장]] |

> [!note]- 직접 친 것: Sorted Set
> ```text out=cli/dict-zset
> > ZADD lab05:{A}:rank 30 S1 12 S2 25 S3  → (integer) 3
> > ZADD lab05:{A}:rank CH 31 S1 12 S2     → (integer) 1
> > ZADD lab05:{A}:rank GT 20 S1           → (integer) 0
> > ZINCRBY lab05:{A}:rank 5 S2            → "17"
> > ZSCORE lab05:{A}:rank S2               → "17"
> > ZMSCORE lab05:{A}:rank S1 S9
> 1) "31"
> 2) (nil)
> > ZRANGE lab05:{A}:rank 0 1 REV WITHSCORES
> 1) "S1"
> 2) "31"
> 3) "S3"
> 4) "25"
> > ZRANGE lab05:{A}:rank 20 (31 BYSCORE LIMIT 0 10
> 1) "S3"
> > ZREVRANK lab05:{A}:rank S1     → (integer) 0
> > ZRANK lab05:{A}:rank S9        → (nil)
> > ZCARD lab05:{A}:rank           → (integer) 3
> > ZCOUNT lab05:{A}:rank 20 +inf  → (integer) 2
> > ZPOPMIN lab05:{A}:rank 1
> 1) "S2"
> 2) "17"
> > ZREMRANGEBYSCORE lab05:{A}:rank -inf 25  → (integer) 1
> > ZREMRANGEBYRANK lab05:{A}:rank 0 -101    → (integer) 0
> > ZREM lab05:{A}:rank S1 S9                → (integer) 1
> > BZPOPMIN lab05:{A}:rank 0.1              → (nil)
> > ZADD lab05:{A}:rank abc S1               → (error) ERR value is not a valid float
> ```

## 비트맵, HyperLogLog, GEO ^cmd-count

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `SETBIT 키 번호 1` | 칸을 켜고 **전의** 값 | O(1) · 2.2.0 | 번호가 크면 거기까지 메모리를 잡아요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `GETBIT 키 번호` | 그 칸 | O(1) · 2.2.0 | 없는 칸도 0이에요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `BITCOUNT 키` | 켜진 칸의 수 | O(N), N은 바이트 · 2.6.0 | 구간은 바이트로 세요. `BIT`는 7.0부터 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `BITPOS 키 1` | 처음 켜진 번호 | O(N) · 2.8.7 | | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `BITOP AND 새키 키 …` | 겹쳐 새 키에. 바이트 수 | O(N) · 2.6.0 | 긴 비트맵이면 멈춰요. `슬롯` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `PFADD 키 값 …` | 어림이 바뀌었으면 1 | O(1) 값마다 · 2.8.9 | 0이라고 온 적 있다는 뜻은 아니에요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `PFCOUNT 키 …` | 몇 종류쯤인지 | O(1), 여러 키면 O(N) · 2.8.9 | 표준 오차 0.81%. `슬롯` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `PFMERGE 새키 키 …` | 합치기. `OK` | O(N), N은 키 수 · 2.8.9 | `슬롯` | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |
| `GEOADD 키 경도 위도 값 …` | 새로 들어간 수 | O(log N) 값마다 · 3.2.0 | 위도를 먼저 쓰면 오류거나 엉뚱한 곳이에요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-06\|06장]] |
| `GEODIST 키 값 값 m` | 곧은 거리 | O(1) · 3.2.0 | 둥근 지구로 어림해 0.5%까지 달라요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-06\|06장]] |
| `GEOPOS 키 값` | 경도와 위도 | O(1) 값마다 · 3.2.0 | 넣은 숫자와 끝자리가 달라요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-06\|06장]] |
| `GEOSEARCH 키 FROMLONLAT … BYRADIUS …` | 가까운 것 | O(N+log M), N은 둘레 안의 수 · 6.2.0 | `COUNT`를 줘요. 빈 대여소도 와요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-06\|06장]] |

> [!note]- 직접 친 것: 비트맵, HyperLogLog, GEO
> ```text out=cli/dict-count
> # 비트맵
> > SETBIT lab05:{A}:visit:d1 7 1  → (integer) 0
> > SETBIT lab05:{A}:visit:d2 7 1  → (integer) 0
> > SETBIT lab05:{A}:visit:d2 9 1  → (integer) 0
> > GETBIT lab05:{A}:visit:d1 8    → (integer) 0
> > BITCOUNT lab05:{A}:visit:d2    → (integer) 2
> > BITOP AND lab05:{A}:visit:both lab05:{A}:visit:d1 lab05:{A}:visit:d2
> (integer) 2
> > BITCOUNT lab05:{A}:visit:both  → (integer) 1
> > BITPOS lab05:{A}:visit:d2 1    → (integer) 7
> # HyperLogLog
> > PFADD lab05:{A}:hll:d1 U1 U2 U3                         → (integer) 1
> > PFADD lab05:{A}:hll:d1 U1                               → (integer) 0
> > PFADD lab05:{A}:hll:d2 U3 U4                            → (integer) 1
> > PFCOUNT lab05:{A}:hll:d1 lab05:{A}:hll:d2               → (integer) 4
> > PFMERGE lab05:{A}:hll:both lab05:{A}:hll:d1 lab05:{A}:hll:d2  → OK
> # GEO
> > GEOADD lab05:{A}:geo 126.9780 37.5665 S1 126.9820 37.5700 S2  → (integer) 2
> > GEODIST lab05:{A}:geo S1 S2 m                           → "525.4147"
> > GEOPOS lab05:{A}:geo S1
> 1) 1) "126.977998316288"
>    2) "37.566500306287246"
> > GEOSEARCH lab05:{A}:geo FROMLONLAT 126.978 37.566 BYRADIUS 300 m ASC COUNT 5 WITHDIST
> 1) 1) "S1"
>    2) "55.6474"
> > GEOADD lab05:{A}:geo 37.5665 126.9780 S3
> (error) ERR invalid longitude,latitude pair 37.566500,126.978000
> ```

## Streams ^cmd-stream

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `XADD 키 * 필드 값 …` | 적고 번호 | O(1), 자르면 O(N) · 5.0.0 | 다시 보내면 둘이 돼요. 번호를 직접 주면 늘 커야 해요 | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `XLEN 키` | 몇 줄 | O(1) · 5.0.0 | 밀린 일의 수가 아니에요 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XRANGE 키 - + COUNT 수` | 앞에서부터. 뒤에서는 `XREVRANGE` | O(N), N은 돌려받는 수 · 5.0.0 | `COUNT` 없이는 전부 | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `XREAD COUNT 수 STREAMS 키 번호` | 그 번호 **뒤**의 것 | O(N), N은 돌려받는 수 · 5.0.0 | `$`로 다시 기다리면 사이의 것을 놓쳐요. `슬롯` | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `XGROUP CREATE 키 그룹 0` | 그룹. `OK` | O(1) · 5.0.0 | `0`은 처음부터, `$`는 지금부터. 있으면 `BUSYGROUP` | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `XREADGROUP GROUP 그룹 이름 COUNT 수 STREAMS 키 >` | 아직 안 준 것 | O(M), M은 돌려받는 수 · 5.0.0 | `>` 대신 `0`이면 내가 확인 안 한 것. `슬롯` | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `XACK 키 그룹 번호 …` | 확인한 수 | O(1) 번호마다 · 5.0.0 | **처리를 마친 뒤에** 보내요 | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `XPENDING 키 그룹` | 주고 확인 못 받은 것 | O(N), N은 돌려받는 수 · 5.0.0 | 준 횟수는 `- + 10`을 붙여야 나와요 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XCLAIM 키 그룹 이름 밀리초 번호` | 골라서 이어받기 | O(log N) · 5.0.0 | 느릴 뿐인 사람의 일도 가져와요 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XAUTOCLAIM 키 그룹 이름 밀리초 0` | 오래된 것을 훑어 이어받기 | O(1), `COUNT`가 작을 때 · 6.2.0 | 셋째 답은 본문이 사라진 번호예요(7.0부터) | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XINFO GROUPS 키` | `lag`과 `pending` | O(1) · 5.0.0 | `lag`은 7.0부터. 중간을 지우면 `(nil)`일 수 있어요 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XINFO CONSUMERS 키 그룹` | 소비자마다 쥔 수와 쉰 시간 | O(1) · 5.0.0 | 떠난 소비자도 남아 있어요 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XTRIM 키 MAXLEN ~ 수` | 자른 수 | O(N), N은 자른 수 · 5.0.0 | **확인 안 한 것도 잘라요** | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XDEL 키 번호 …` | 지운 수 | O(1) 번호마다 · 5.0.0 | 그룹의 확인 안 된 목록에는 남아요 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XACKDEL 키 그룹 ACKED IDS 수 번호 …` | 확인하고, 모두 확인했으면 지움. 지웠으면 1 | O(1) 번호마다 · 8.2.0 | 다른 그룹이 남았으면 2 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| `XDELEX 키 DELREF IDS 수 번호 …` | 지우며 그룹의 목록에서도 뺌 | O(1) 번호마다 · 8.2.0 | 기본(`KEEPREF`)은 `XDEL`처럼 남겨요 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |

> [!note]- 직접 친 것: Streams
> ```text out=cli/dict-stream
> > XADD lab05:{A}:events 1-0 type RETURNED ride R1         → "1-0"
> > XADD lab05:{A}:events MAXLEN ~ 1000 2-0 type RETURNED ride R2  → "2-0"
> > XADD lab05:{A}:events 2-0 type RETURNED ride R3
> (error) ERR The ID specified in XADD is equal or smaller than the target stream top item
> > XLEN lab05:{A}:events  → (integer) 2
> > XRANGE lab05:{A}:events - + COUNT 1
> 1) 1) "1-0"
>    2) 1) "type"
>       2) "RETURNED"
>       3) "ride"
>       4) "R1"
> > XREVRANGE lab05:{A}:events + - COUNT 1
> 1) 1) "2-0"
>    2) 1) "type"
>       2) "RETURNED"
>       3) "ride"
>       4) "R2"
> > XREAD COUNT 1 STREAMS lab05:{A}:events 1-0
> 1) 1) "lab05:{A}:events"
>    2) 1) 1) "2-0"
>          2) 1) "type"
>             2) "RETURNED"
>             3) "ride"
>             4) "R2"
> # 그룹
> > XGROUP CREATE lab05:{A}:events rewards 0  → OK
> > XGROUP CREATE lab05:{A}:events rewards 0
> (error) BUSYGROUP Consumer Group name already exists
> > XREADGROUP GROUP rewards w1 COUNT 2 STREAMS lab05:{A}:events >
> 1) 1) "lab05:{A}:events"
>    2) 1) 1) "1-0"
>          2) 1) "type"
>             2) "RETURNED"
>             3) "ride"
>             4) "R1"
>       2) 1) "2-0"
>          2) 1) "type"
>             2) "RETURNED"
>             3) "ride"
>             4) "R2"
> > XPENDING lab05:{A}:events rewards
> 1) (integer) 2
> 2) "1-0"
> 3) "2-0"
> 4) 1) 1) "w1"
>       2) "2"
> > XACK lab05:{A}:events rewards 1-0 9-0  → (integer) 1
> > XCLAIM lab05:{A}:events rewards w2 0 2-0 JUSTID
> 1) "2-0"
> > XAUTOCLAIM lab05:{A}:events rewards w3 0 0 COUNT 10 JUSTID
> 1) "0-0"
> 2) 1) "2-0"
> 3) (empty array)
> > XINFO GROUPS lab05:{A}:events
> 1)  1) "name"
>     2) "rewards"
>     3) "consumers"
>     4) (integer) 3
>     5) "pending"
>     6) (integer) 1
>     7) "last-delivered-id"
>     8) "2-0"
>     9) "entries-read"
>    10) (integer) 2
>    11) "lag"
>    12) (integer) 0
> > XINFO CONSUMERS lab05:{A}:events rewards
> 1) 1) "name"
>    2) "w1"
>    3) "pending"
>    4) (integer) 0
>    5) "idle"
>    6) (integer) 315
>    7) "inactive"
>    8) (integer) 315
> 2) 1) "name"
>    2) "w2"
>    3) "pending"
>    4) (integer) 0
>    5) "idle"
>    6) (integer) 156
>    7) "inactive"
>    8) (integer) 156
> 3) 1) "name"
>    2) "w3"
>    3) "pending"
>    4) (integer) 1
>    5) "idle"
>    6) (integer) 104
>    7) "inactive"
>    8) (integer) 104
> # 지우기
> > XACKDEL lab05:{A}:events rewards ACKED IDS 1 2-0
> 1) (integer) 1
> > XDELEX lab05:{A}:events DELREF IDS 1 1-0
> 1) (integer) 1
> > XLEN lab05:{A}:events                            → (integer) 0
> > XDEL lab05:{A}:events 1-0                        → (integer) 0
> > XADD lab05:{A}:events 3-0 type RETURNED ride R3  → "3-0"
> > XTRIM lab05:{A}:events MAXLEN 0                  → (integer) 1
> ```

## 묶어 실행하기 ^cmd-atomic

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `MULTI` | 모으기 시작. 이제 명령마다 `QUEUED` | O(1) · 1.2.0 | 읽은 값을 중간에 못 써요 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]] |
| `EXEC` | 한꺼번에 실행. 답의 목록 | 든 명령만큼 · 1.2.0 | 하나가 틀려도 나머지는 남아요. 되돌리지 않아요. `슬롯` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]] |
| `DISCARD` | 모은 것을 버리기 | O(N), N은 모은 수 · 2.0.0 | 지켜보기도 풀려요 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]] |
| `WATCH 키 …` | 바뀌면 `EXEC`이 `(nil)` | O(1) 키마다 · 2.2.0 | 연결에 붙어요. 함께 쓰는 연결에서 쓰면 섞여요. `슬롯` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-14\|14장]] |
| `UNWATCH` | 지켜보기를 그만두기 | O(1) · 2.2.0 | 연결을 돌려주기 전에 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-14\|14장]] |
| `EVAL 글 수 키 … 인자 …` | 스크립트를 한 덩어리로 | 스크립트에 달림 · 2.6.0 | 도는 동안 모두 기다려요. 키는 꼭 `KEYS`로. `슬롯` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `EVALSHA 지문 수 …` | 올려 둔 것을 지문으로 | 스크립트에 달림 · 2.6.0 | 서버가 잊으면 `NOSCRIPT`. 그때 `EVAL` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `EVAL_RO 글 수 …` | 읽기만 하는 스크립트 | 스크립트에 달림 · 7.0.0 | 쓰면 오류. 복제본에서도 돼요 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `SCRIPT LOAD 글` | 올리고 지문 | O(N), N은 글의 길이 · 2.6.0 | 다시 켜면 사라져요 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `SCRIPT KILL` | 도는 스크립트 멈추기 | O(1) · 2.6.0 | 이미 썼으면 `UNKILLABLE` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `FUNCTION LOAD 글` | 이름 있는 함수 올리기 | O(1) · 7.0.0 | 저장되고 복제돼요. 클러스터는 노드마다 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `FCALL 이름 수 키 …` | 함수 부르기 | 함수에 달림 · 7.0.0 | `슬롯` | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `FUNCTION LIST` | 올라와 있는 것 | O(N), N은 함수 수 · 7.0.0 | | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |

> [!note]- 직접 친 것: 묶어 실행하기
> ```text out=cli/dict-atomic
> A> SET lab05:{A:B17}:rev 7      → OK
> A> WATCH lab05:{A:B17}:rev      → OK
> B> SET lab05:{A:B17}:rev 8      → OK
> A> MULTI                        → OK
> A(TX)> SET lab05:{A:B17}:rev 9  → QUEUED
> A(TX)> EXEC                     → (nil)
> A> MULTI                        → OK
> A(TX)> INCR lab05:{A:B17}:rev   → QUEUED
> A(TX)> GET lab05:{A:B17}:rev    → QUEUED
> A(TX)> EXEC
> 1) (integer) 9
> 2) "9"
> A> MULTI                    → OK
> A(TX)> DISCARD              → OK
> A> WATCH lab05:{A:B17}:rev  → OK
> A> UNWATCH                  → OK
> A> EXEC                     → (error) ERR EXEC without MULTI
> # 스크립트
> > EVAL "return redis.call('GET', KEYS[1])" 1 lab05:{A:B17}:rev  → "9"
> > SCRIPT LOAD "return ARGV[1] + 1"                        → "84834ee62a493ae7cb74fa5841a3a02222e583ba"
> > EVALSHA 84834ee62a493ae7cb74fa5841a3a02222e583ba 0 7    → (integer) 8
> > EVALSHA 0000000000000000000000000000000000000000 0
> (error) NOSCRIPT No matching script. Please use EVAL.
> > EVAL_RO "return redis.call('SET', KEYS[1], 1)" 1 lab05:{A:B17}:rev
> (error) ERR Write commands are not allowed from read-only scripts. script: 897afd4d23ee70efe0ede1685c1c94834429da77, on @user_script:1.
> > SCRIPT KILL  → (error) NOTBUSY No scripts in execution right now.
> # 함수
> > FUNCTION LOAD "#!lua name=bike\nredis.register_function('rev', function(k) return redis.call('GET', k[1]) end)"
> "bike"
> > FCALL rev 1 lab05:{A:B17}:rev  → "9"
> > FUNCTION LIST
> 1) 1) "library_name"
>    2) "bike"
>    3) "engine"
>    4) "LUA"
>    5) "functions"
>    6) 1) 1) "name"
>          2) "rev"
>          3) "description"
>          4) (nil)
>          5) "flags"
>          6) (empty array)
> > FCALL none 0  → (error) ERR Function not found
> ```

## Pub/Sub ^cmd-pubsub

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `PUBLISH 채널 글` | 받은 연결의 수 | O(N+M), 구독자와 무늬의 수 · 2.0.0 | 수는 읽었다는 뜻이 아니에요. 클러스터에서는 모든 노드로 퍼져요 | [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] |
| `SUBSCRIBE 채널 …` | 듣기 시작 | O(N), N은 채널 수 · 2.0.0 | RESP2에서는 그 연결로 다른 일을 거의 못 해요 | [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] |
| `PSUBSCRIBE 무늬 …` | 무늬에 맞는 채널 | O(N), N은 무늬 수 · 2.0.0 | 채널과 무늬를 함께 들으면 두 번 와요 | [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] |
| `PUBSUB NUMSUB 채널 …` | 채널마다 듣는 수 | O(N), N은 채널 수 · 2.8.0 | 무늬로 듣는 수는 빠져요 | [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] |
| `PUBSUB NUMPAT` | 무늬의 수 | O(1) · 2.8.0 | | [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] |
| `PUBSUB CHANNELS 무늬` | 듣는 이가 있는 채널 | O(N), N은 채널 수 · 2.8.0 | | [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] |
| `SSUBSCRIBE 채널`, `SPUBLISH 채널 글` | 슬롯의 노드에서만 | O(N) · 7.0.0 | 일반 채널과 따로예요. 슬롯이 옮겨지면 구독이 끊겨요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-37\|37장]] |

> [!note]- 직접 친 것: Pub/Sub
> ```text out=cli/dict-pubsub
> S> SUBSCRIBE lab05:{A}:changed
> 1) "subscribe"
> 2) "lab05:{A}:changed"
> 3) (integer) 1
> P> PSUBSCRIBE lab05:{A}:*
> 1) "psubscribe"
> 2) "lab05:{A}:*"
> 3) (integer) 1
> A> PUBLISH lab05:{A}:changed B17
> (integer) 2
> S│ 1) "message"
> S│ 2) "lab05:{A}:changed"
> S│ 3) "B17"
> P│ 1) "pmessage"
> P│ 2) "lab05:{A}:*"
> P│ 3) "lab05:{A}:changed"
> P│ 4) "B17"
> A> PUBLISH lab05:{B}:changed B17  → (integer) 0
> A> PUBSUB NUMSUB lab05:{A}:changed
> 1) "lab05:{A}:changed"
> 2) (integer) 1
> A> PUBSUB NUMPAT  → (integer) 1
> A> PUBSUB CHANNELS lab05:*
> 1) "lab05:{A}:changed"
> T> SSUBSCRIBE lab05:{A}:shard
> 1) "ssubscribe"
> 2) "lab05:{A}:shard"
> 3) (integer) 1
> A> SPUBLISH lab05:{A}:shard B17  → (integer) 1
> ```

## 연결, 상태, 설정 ^cmd-server

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `PING` | `PONG` | O(1) · 1.0.0 | 답이 와도 자료가 맞다는 뜻은 아니에요 | [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02\|02장]] |
| `AUTH 사용자 비밀값` | 들어가기. `OK` | O(N), N은 비밀값 수 · 1.0.0 | 명령줄에 적으면 기록에 남아요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `HELLO 3` | 통신 규칙을 바꾸고 서버 소개 | O(1) · 6.0.0 | 답의 모양이 달라져요 | [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31\|31장]] |
| `SELECT 번호` | 논리 DB 바꾸기 | O(1) · 1.0.0 | 연결에 붙어요. 클러스터는 0번만 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `CLIENT SETNAME 이름` | 연결에 이름표 | O(1) · 2.6.9 | `SLOWLOG`에서 누군지 보여요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-40\|40장]] |
| `CLIENT ID` | 연결의 번호 | O(1) · 5.0.0 | | [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31\|31장]] |
| `CLIENT LIST` | 붙어 있는 연결 | O(N), N은 연결 수 · 2.4.0 | 주소가 들어 있어요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-40\|40장]] |
| `CLIENT KILL ID 번호` | 끊은 수 | O(N), N은 연결 수 · 2.4.0 | `USER`나 `TYPE`으로도. 앱은 다시 이어요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `CLIENT PAUSE 밀리초 WRITE` | 쓰기를 잠깐 세우기 | O(1) · 3.0.0 | `WRITE`는 6.2부터. 풀기는 `CLIENT UNPAUSE` | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |
| `CLIENT TRACKING on` | 읽은 키가 바뀌면 알림 | O(1) · 6.0.0 | RESP3이거나 받을 연결(`REDIRECT`)이 있어야 와요 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-19\|19장]] |
| `CLIENT NO-EVICT on` | 메모리가 모자라도 안 끊기게 | O(1) · 7.0.0 | 관리용 연결 하나에만 | [[RD-11부_관측과_성능과_보호와_운영#^rd-42\|42장]] |
| `INFO 갈래` | 상태 | O(1) · 1.0.0 | 대부분 켠 뒤로 쌓인 값이에요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-41\|41장]] |
| `CONFIG GET 이름` | 설정 | O(N), N은 이름 수 · 2.0.0 | 비밀값도 나올 수 있어요 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]] |
| `CONFIG SET 이름 값` | 바로 바꾸기. `OK` | O(N), N은 이름 수 · 2.0.0 | 다시 켜면 돌아가요. 남기려면 `CONFIG REWRITE` | [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]] |
| `CONFIG REWRITE` | 설정 파일에 적기 | O(1) · 2.8.0 | 설정 파일 없이 켰으면 오류 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `CONFIG RESETSTAT` | 쌓인 수를 0으로 | O(1) · 2.0.0 | 다른 사람의 관측도 지워요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-41\|41장]] |
| `SLOWLOG GET 수` | 오래 걸린 명령 | O(N), N은 돌려받는 수 · 2.2.12 | 줄 선 시간은 빠져요. 값이 남아요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-40\|40장]] |
| `SLOWLOG RESET` | 비우기 | O(N) · 2.2.12 | | [[RD-11부_관측과_성능과_보호와_운영#^rd-40\|40장]] |
| `LATENCY LATEST` | 멈춘 사건의 최근과 최대 | O(1) · 2.8.13 | 기준이 0이면 아무것도 안 적어요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-40\|40장]] |
| `LATENCY RESET` | 지운 사건의 수 | O(1) · 2.8.13 | | [[RD-11부_관측과_성능과_보호와_운영#^rd-40\|40장]] |
| `TIME` | 서버의 시각(초, 마이크로초) | O(1) · 2.6.0 | | [[RD-6부_카운터와_멱등성과_분산_락#^rd-22\|22장]] |
| `FLUSHDB` | 이 DB의 키를 모두 지움 | O(N), N은 모든 키 · 1.0.0 | **되돌릴 수 없어요.** 일회용 서버에서만 | [[RD-11부_관측과_성능과_보호와_운영#^rd-42\|42장]] |

> [!note]- 직접 친 것: 연결, 상태, 설정
> ```text out=cli/dict-server
> > PING  → PONG
> > HELLO 2 SETNAME map-app
>  3) "version"
>  4) "8.2.13"
>  5) "proto"
>  6) (integer) 2
> > CLIENT GETNAME            → "map-app"
> > CLIENT SETNAME map-app-2  → OK
> > CLIENT ID                 → (integer) 12
> $ docker exec $LAB redis-cli CLIENT LIST | cut -d' ' -f1,5-8,29
> id=12 name=map-app-2 age=1 idle=1 flags=N resp=2
> id=13 name= age=0 idle=0 flags=N resp=2
> > CLIENT NO-EVICT on     → OK
> > CLIENT PAUSE 50 WRITE  → OK
> > CLIENT UNPAUSE         → OK
> > CLIENT KILL ID 999     → (integer) 0
> > CLIENT TRACKING on     → OK
> > SELECT 1
> OK
> [1]> SELECT 0
> OK
> # 상태와 설정
> > SET lab05:{A:B17}:rev 7 EX 60  → OK
> > INFO keyspace                  → db0:keys=1,expires=1,avg_ttl=0,subexpiry=0
> > CONFIG GET maxmemory-policy
> 1) "maxmemory-policy"
> 2) "noeviction"
> > CONFIG SET maxmemory 64mb  → OK
> > CONFIG SET maxmemory lots
> (error) ERR CONFIG SET failed (possibly related to argument 'maxmemory') - argument must be a memory value
> > CONFIG RESETSTAT                          → OK
> > CONFIG REWRITE                            → (error) ERR The server is running without a config file
> > CONFIG SET slowlog-log-slower-than 0      → OK
> > GET lab05:{A:B17}:rev                     → "7"
> > CONFIG SET slowlog-log-slower-than 10000  → OK
> > SLOWLOG GET 2
> 1) 1) (integer) 1
>    2) (integer) 1798127840
>    3) (integer) 6
>    4) 1) "GET"
>       2) "lab05:{A:B17}:rev"
>    5) "127.0.0.1:51412"
>    6) "map-app-2"
> 2) 1) (integer) 0
>    2) (integer) 1798127840
>    3) (integer) 15
>    4) 1) "CONFIG"
>       2) "SET"
>       3) "slowlog-log-slower-than"
>       4) "0"
>    5) "127.0.0.1:51412"
>    6) "map-app-2"
> > SLOWLOG RESET   → OK
> > LATENCY LATEST  → (empty array)
> > LATENCY RESET   → (integer) 0
> > TIME
> 1) "1798127841"
> 2) "159991"
> > FLUSHDB  → OK
> ```

## 저장과 복제 ^cmd-save

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `BGSAVE` | 뒤에서 사진 찍기 | O(1) · 1.0.0 | 답은 시작했다는 뜻. 끝은 `LASTSAVE`나 `INFO persistence` | [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] |
| `SAVE` | 앞에서 사진 찍기. `OK` | O(N), N은 모든 키 · 1.0.0 | **끝날 때까지 모두 멈춰요** | [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] |
| `LASTSAVE` | 마지막으로 성공한 시각(초) | O(1) · 1.0.0 | | [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] |
| `BGREWRITEAOF` | AOF를 짧게 다시 쓰기 | O(1) · 1.0.0 | 메모리와 디스크를 더 써요 | [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] |
| `SHUTDOWN` | 저장하고 끄기 | O(N), 저장 안 하면 O(1) · 1.0.0 | `NOSAVE`는 저장 없이 꺼요 | [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] |
| `REPLICAOF 주소 포트` | 복제본이 되기. `OK` | O(1) · 5.0.0 | **자기 자료를 모두 버려요** | [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] |
| `REPLICAOF NO ONE` | 혼자 서기 | O(1) · 5.0.0 | 옛 주 노드가 살아 있으면 둘이 돼요 | [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] |
| `ROLE` | 역할과 복제본의 자리 | O(1) · 2.8.12 | | [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] |
| `WAIT 수 밀리초` | 받은 복제본의 수 | O(1) · 3.0.0 | 모자라도 **쓰기는 남아요.** 수를 꼭 봐요 | [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] |
| `WAITAOF 내것 복제본 밀리초` | 디스크까지 간 수 둘 | O(1) · 7.2.0 | AOF가 꺼져 있으면 내것에 1을 못 써요 | [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] |
| `FAILOVER TO 주소 포트` | 다 맞춘 뒤 역할 바꾸기 | O(1) · 6.2.0 | 그동안 쓰기가 멈춰요. 클러스터에서는 못 써요 | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |

> [!note]- 직접 친 것: 저장과 복제
> ```text out=cli/dict-save
> # 파일로 남기기
> P> BGSAVE        → Background saving started
> P> BGREWRITEAOF  → Background append only file rewriting started
> P> SAVE          → OK
> P> LASTSAVE      → (integer) 1798127810
> # 복제
> R> REPLICAOF 127.0.0.1 7001  → OK
> R> SET lab05:{A:B17}:rev 8
> (error) READONLY You can't write against a read only replica.
> P> ROLE
> 1) "master"
> 2) (integer) 1
> 3) 1) 1) "127.0.0.1"
>       2) "7002"
>       3) "1"
> P> WAIT 1 1000  → (integer) 1
> P> WAIT 2 100   → (integer) 1
> P> WAITAOF 1 1 2000
> 1) (integer) 1
> 2) (integer) 1
> P> FAILOVER TO 127.0.0.1 7002 TIMEOUT 5000  → OK
> R> REPLICAOF NO ONE                         → OK
> R> SHUTDOWN NOSAVE
> ```

## Sentinel ^cmd-sentinel

Sentinel 서버(기본 포트 26379)에 쳐요. 일반 서버에는 없는 명령이에요.

| 명령 | 하는 일과 답 | 조심할 것 | 장 |
|---|---|---|---|
| `SENTINEL GET-MASTER-ADDR-BY-NAME 이름` | 지금 주 노드의 주소 | 모르는 이름은 `(nil)` | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |
| `SENTINEL REPLICAS 이름` | 복제본들 | 옛 이름은 `SLAVES`(5.0 전) | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |
| `SENTINEL CKQUORUM 이름` | 지금 전환할 수 있나 | 배포 뒤에 한 번씩 쳐요 | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |
| `SENTINEL FAILOVER 이름` | 묻지 않고 바꾸기 | 다른 Sentinel의 동의 없이 해요 | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |

> [!note]- 직접 친 것: Sentinel
> ```text out=cli/dict-sentinel
> S1> SENTINEL GET-MASTER-ADDR-BY-NAME lab05
> 1) "127.0.0.1"
> 2) "7001"
> S1> SENTINEL CKQUORUM lab05
> OK 3 usable Sentinels. Quorum and failover authorization can be reached
> S1> SENTINEL GET-MASTER-ADDR-BY-NAME none  → (nil)
> S1> SENTINEL REPLICAS lab05                →    port=7002, flags=slave, master-link-status=ok
> S1> SENTINEL FAILOVER lab05                → OK
> S1> SENTINEL GET-MASTER-ADDR-BY-NAME lab05
> 1) "127.0.0.1"
> 2) "7002"
> ```

## 클러스터 ^cmd-cluster

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `CLUSTER KEYSLOT 키` | 슬롯 번호 | O(N), N은 키의 길이 · 3.0.0 | 첫 `{ }` 안만 세요. 비면 전체 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `CLUSTER INFO` | 건강과 슬롯 수 | O(1) · 3.0.0 | 물은 노드의 눈으로 본 거예요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `CLUSTER MYID` | 이 노드의 번호 | O(1) · 3.0.0 | | [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]] |
| `CLUSTER SHARDS` | 슬롯마다 누가 맡나 | O(N), N은 노드 수 · 7.0.0 | `CLUSTER SLOTS`를 대신해요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `CLUSTER COUNTKEYSINSLOT 번호` | 슬롯의 키 수 | O(1) · 3.0.0 | 맡은 노드에 물어요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]] |
| `CLUSTER GETKEYSINSLOT 번호 수` | 슬롯의 키 | O(N), N은 달라고 한 수 · 3.0.0 | | [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]] |
| `CLUSTER SLOT-STATS SLOTSRANGE …` | 슬롯마다 키 수와 부하 | O(N), 줄 세우면 O(N log N) · 8.2.0 | CPU와 네트워크는 `cluster-slot-stats-enabled yes`여야 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-39\|39장]] |
| `CLUSTER SETSLOT 번호 …` | 옮기는 중, 끝, 되돌림 | O(1) · 3.0.0 | 손으로 하기보다 `redis-cli --cluster` | [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]] |
| `CLUSTER FAILOVER` | 복제본이 주 노드가 되기 | O(1) · 3.0.0 | 복제본에 쳐요. `FORCE`는 못 받은 것을 잃어요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `READONLY` | 이 연결로 복제본에서 읽기 | O(1) · 3.0.0 | 늦은 값을 볼 수 있어요. 풀기는 `READWRITE` | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `ASKING` | 바로 다음 한 명령만 옮기는 중인 노드에 | O(1) · 3.0.0 | 드라이버가 알아서 해요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]] |
| `MIGRATE 주소 포트 키 0 밀리초` | 키를 다른 서버로. 없으면 `NOKEY` | O(N), N은 안에 든 수 · 2.6.0 | 큰 키면 두 서버가 함께 멈춰요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-39\|39장]] |

> [!note]- 직접 친 것: 클러스터
> ```text out=cli/dict-cluster
> N1> CLUSTER KEYSLOT lab05:{A:B17}:rev  → (integer) 15526
> N3> SET lab05:{A:B17}:rev 7            → OK
> N1> GET lab05:{A:B17}:rev              → (error) MOVED 15526 127.0.0.1:7003
> N1> MGET lab05:{A:B17}:rev lab05:{A:B18}:rev
> (error) CROSSSLOT Keys in request don't hash to the same slot
> N3> CLUSTER COUNTKEYSINSLOT 15526  → (integer) 1
> N3> CLUSTER GETKEYSINSLOT 15526 10
> 1) "lab05:{A:B17}:rev"
> N3> CLUSTER SLOT-STATS SLOTSRANGE 15526 15526
> 1) 1) (integer) 15526
>    2) 1) "key-count"
>       2) (integer) 1
> N1> CLUSTER INFO
> cluster_state:ok
> cluster_slots_assigned:16384
> cluster_slots_ok:16384
> N1> CLUSTER MYID  → 21219084…
> N1> CLUSTER SHARDS
> slots
> 5461
> 10922
> nodes
> id
> 18d96eee…
> port
> 7002
> N1> ASKING                                            → OK
> R2> GET lab05:{A:B17}:rev                             → (error) MOVED 15526 127.0.0.1:7003
> R2> READONLY                                          → OK
> R2> GET lab05:{A:B17}:rev                             → "7"
> R2> CLUSTER FAILOVER                                  → OK
> R2> CLUSTER SETSLOT 15526 MIGRATING (N1의 id)         → OK
> R2> GET lab05:{A:B17}:none                            → (error) ASK 15526 127.0.0.1:7001
> R2> MIGRATE 127.0.0.1 7001 lab05:{A:B17}:none 0 1000  → NOKEY
> R2> CLUSTER SETSLOT 15526 STABLE                      → OK
> ```

## 권한 ^cmd-acl

| 명령 | 하는 일과 답 | 빠르기 · 버전 | 조심할 것 | 장 |
|---|---|---|---|---|
| `ACL SETUSER 이름 규칙 …` | 만들거나 **더하기**. `OK` | O(N), N은 규칙 수 · 6.0.0 | 처음부터 다시 쓰려면 `reset`을 앞에 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `ACL DRYRUN 이름 명령 …` | 될지 미리 보기 | O(1) · 7.0.0 | 실행하지 않아요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `ACL WHOAMI` | 지금 누구인지 | O(1) · 6.0.0 | | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `ACL LIST` | 규칙 전부 | O(N), N은 사용자 수 · 6.0.0 | 비밀값의 지문이 나와요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `ACL USERS` | 이름만 | O(N), N은 사용자 수 · 6.0.0 | | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `ACL LOG 수` | 막힌 기록 | O(N), N은 돌려받는 수 · 6.0.0 | 같은 까닭은 `count`로 묶여요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `ACL CAT 갈래` | 그 갈래의 명령 | O(1) · 6.0.0 | 버전이 오르면 갈래에 새 명령이 들어와요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `ACL DELUSER 이름` | 지우고 연결도 끊기 | O(1) · 6.0.0 | `default`는 못 지워요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |

> [!note]- 직접 친 것: 권한
> ```text out=cli/dict-acl
> A> ACL WHOAMI                                             → "default"
> A> ACL SETUSER map-read on nopass ~lab05:{A:* resetchannels -@all +get  → OK
> A> ACL DRYRUN map-read GET lab05:{A:B17}:rev              → OK
> A> ACL DRYRUN map-read SET lab05:{A:B17}:rev 1
> "User map-read has no permissions to run the 'set' command"
> B> AUTH map-read any  → OK
> B> SET lab05:{A:B17}:rev 1
> (error) NOPERM User map-read has no permissions to run the 'set' command
> B> GET lab05:{B:B17}:rev  → (error) NOPERM No permissions to access a key
> A> ACL LOG 1              →    10) "map-read"
> A> ACL USERS
> 1) "default"
> 2) "map-read"
> A> ACL LIST
> 1) "user default on nopass sanitize-payload ~* &* +@all"
> 2) "user map-read on nopass sanitize-payload ~lab05:{A:* resetchannels -@all +get"
> A> ACL CAT hash
>  1) "hexpireat"
>  2) "hmset"
>  3) "hsetex"
> A> ACL SETUSER map-read +nosuch
> (error) ERR Error in ACL SETUSER modifier '+nosuch': Unknown command or category name in ACL
> A> ACL DELUSER map-read  → (integer) 1
> ```

## 오류의 첫 낱말에서 찾기 ^cmd-errors

앱은 **첫 낱말**로 가려요. 뒤의 글은 버전마다 바뀌어요.

| 첫 낱말 | 뜻 | 다시 보내도 되나 | 장 |
|---|---|---|---|
| `WRONGTYPE` | 키에 다른 자료형이 있어요 | 아니요. 키 이름을 봐요 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]] |
| `OOM` | 메모리가 차서 쓰기를 거절 | 비운 뒤에 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]] |
| `NOSCRIPT` | 스크립트를 잊었어요 | 네, `EVAL`로 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `BUSY` | 끝나지 않는 스크립트가 있어요 | 끝난 뒤에 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] |
| `EXECABORT` | 모으는 중에 틀린 명령이 있어 모두 안 했어요 | 고친 뒤에 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]] |
| `BUSYGROUP` | 그룹이 이미 있어요 | 필요 없어요. 성공으로 봐요 | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `NOGROUP` | 키나 그룹이 없어요 | 그룹을 만든 뒤에 | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] |
| `READONLY` | 여기는 복제본이에요 | 주 노드로 | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |
| `NOREPLICAS` | 따라오는 복제본이 모자라요 | 돌아온 뒤에 | [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] |
| `MOVED` | 키가 다른 노드에 있어요 | 알려 준 곳으로, 지도도 새로 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `ASK` | 옮기는 중이라 이번만 저쪽 | `ASKING` 뒤에 한 번 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]] |
| `TRYAGAIN` | 옮기는 중이라 키가 갈라져 있어요 | 잠깐 뒤에 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]] |
| `CROSSSLOT` | 키들의 슬롯이 달라요 | 아니요. 태그를 붙이거나 나눠요 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-37\|37장]] |
| `CLUSTERDOWN` | 맡은 노드가 없는 슬롯이 있어요 | 돌아온 뒤에 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-36\|36장]] |
| `LOADING` | 켜지며 파일을 읽고 있어요 | 잠깐 뒤에 | [[RD-11부_관측과_성능과_보호와_운영#^rd-42\|42장]] |
| `MASTERDOWN` | 주 노드와 끊긴 복제본이 답을 안 줘요 | 다른 노드로 | [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] |
| `NOAUTH`, `WRONGPASS` | 안 들어왔거나 비밀값이 달라요 | 아니요. 비밀값을 봐요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `NOPERM` | 권한이 없어요 | 아니요. 규칙을 봐요 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]] |
| `MISCONF` | 사진 저장에 실패해 쓰기를 막았어요 | 디스크를 고친 뒤에 | [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] |

> [!note]- 일부러 낸 오류
> ```text out=cli/dict-errors
> > GET lab05:{A}:jobs
> (error) WRONGTYPE Operation against a key holding the wrong kind of value
> > XREADGROUP GROUP rewards w1 STREAMS lab05:{A}:events >
> (error) NOGROUP No such key 'lab05:{A}:events' or consumer group 'rewards' in XREADGROUP with GROUP option
> > XGROUP CREATE lab05:{A}:events rewards 0 MKSTREAM  → OK
> > XGROUP CREATE lab05:{A}:events rewards 0
> (error) BUSYGROUP Consumer Group name already exists
> # 모으는 중에 틀린 명령
> R> MULTI  → OK
> R> INCRR lab05:{A}:n
> (error) ERR unknown command 'INCRR', with args beginning with: 'lab05:{A}:n' 
> R> EXEC  → (error) EXECABORT Transaction discarded because of previous errors.
> # 사진 저장이 실패하게 만들어요
> > SET lab05:{A:B17}:rev 7
> (error) MISCONF Redis is configured to save RDB snapshots, but it's currently unable to persist to disk. Commands that may modify the data set are disabled, because this instance is configured to report errors during writes if RDB snapshotting fails (stop-writes-on-bgsave-error option). Please check the Redis logs for details about the RDB error.
> # 비밀값을 켜고, 안 들어온 연결로
> > GET lab05:{A:B17}:rev  → (error) NOAUTH Authentication required.
> > AUTH wrong
> (error) WRONGPASS invalid username-password pair or user is disabled.
> ```

나머지 오류는 표의 장에서 냈어요. **답이 아예 안 온 것은 오류와 달라요.** 됐는지 모르니 같은 요청 번호로 다시 물어요([[RD-4부_여러_명령을_정확하게_실행하기#^rd-12|12장]], [[RD-12부_공공자전거_서비스_통합_설계#^rd-45|45장]]).
