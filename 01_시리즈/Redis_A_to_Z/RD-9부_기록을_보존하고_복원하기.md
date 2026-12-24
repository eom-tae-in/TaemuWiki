---
tags: [database, spring]
---
# 9부. 기록을 보존하고 복원하기 ^part-9

이전: [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기|8부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-10부_Redis_Cluster와_용량_확장|10부]]

> [!abstract] 9부에서 할 수 있게 되는 일
> Redis를 갑자기 끄고, 파일을 깨고, 주 노드를 얼려 봐요. 무엇이 남고 무엇이 사라지는지 눈으로 보고, 되살린 뒤 정말 써도 되는지 확인해요. 모든 실험은 일회용 컨테이너 안에서만 해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] | 메모리 속 데이터를 디스크에 얼마나 남길까? | 잃어도 되는 시간에 맞춰 저장 방식을 골라요 |
| [[RD-9부_기록을_보존하고_복원하기#^rd-33\|33장]] | 백업 파일이 있으면 복구할 수 있을까? | 백업을 되살리고, 열어도 되는지 판정해요 |
| [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] | 쓰기 성공 직후 복제본에서 왜 이전 값이 보일까? | 어디서 읽을지, 무엇을 기다릴지 정해요 |
| [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]] | Sentinel이 감지한 장애와 실제 서비스 복구는 어떻게 다를까? | 서버가 바뀐 때와 앱이 다시 된 때를 따로 재요 |

---

## 32장. 메모리 속 데이터를 디스크에 얼마나 남길까? ^rd-32

### 먼저 답부터

**잃어도 되는 시간만큼만 남겨요. 사진(RDB)은 마지막으로 찍은 뒤의 것을 잃고, 일기(AOF)는 길어야 1초쯤을 잃어요.**

![[rd-32-1_사진과_일기.svg]]

- **RDB**는 어느 순간의 전체를 담은 사진이에요. 작고 옮기기 쉬워요.
- **AOF**는 쓰기 명령을 차례로 적은 일기예요. 덜 잃지만 파일이 길어져요.
- 원본이 DB에 있는 캐시라면 **아무것도 안 남기는 것**도 좋은 답이에요.

### 어떤 일이 있었나요

> 새벽에 Redis가 있던 서버가 다시 켜졌어요. 자전거 상태 캐시는 금방 다시 찼어요. 그런데 오늘 쓴 대여 횟수가 40번에서 25번으로 돌아가 있었어요. 마지막 사진을 찍은 때가 네 시간 전이었던 거예요.

이 장을 마치면 어떤 키를 얼마나 잃어도 되는지 묻고, 그에 맞는 저장 설정과 비용을 말할 수 있어요.

### 실험 전에 정해요: 같은 순서로 넣고 끄기

| 항목 | 이 장의 내용 |
|---|---|
| 서버 | Redis 8.2.13 둘. 하나는 RDB만, 하나는 AOF만 켜요 |
| 넣는 순서 | v1, (RDB만 사진 찍기), v2 |
| 끄는 방법 | 처음에는 정상 종료, 다음에는 `kill -9` |
| 보고 싶은 것 | 다시 켰을 때 남은 값, 남기는 데 든 시간과 메모리 |
| 하지 않은 것 | 진짜 정전. 대신 디스크에 적힐 때까지의 시간을 재요 |

### 사진에는 v1이, 일기에는 v2가 남아요

#### 실행 직전: 저장 설정만 달라요

```text out=cli/32-restart lines=24-25
rdb: appendfsync everysec, appendonly no, save (없음)
aof: appendfsync always, appendonly yes, save (없음)
```

`save (없음)`은 자동으로 사진을 찍지 않는다는 뜻이에요. 결과가 섞이지 않게 일부러 껐어요.

#### 실행 직후: 다시 켜면

**RDB만: v1을 찍고 v2를 넣은 뒤**

```text out=cli/32-restart lines=2-7
rdb> SET lab05:recover v1  → OK
rdb> SAVE                  → OK
rdb> SET lab05:recover v2  → OK
rdb> SHUTDOWN NOSAVE
# 같은 폴더로 다시 켜요
rdb> GET lab05:recover  → "v1"
```

**AOF만: v1과 v2를 넣은 뒤. 사진은 안 찍었어요**

```text out=cli/32-restart lines=9-13
aof> SET lab05:recover v1  → OK
aof> SET lab05:recover v2  → OK
aof> SHUTDOWN
# 같은 폴더로 다시 켜요
aof> GET lab05:recover  → "v2"
```

일기 파일을 열어 보면 친 명령이 글자 그대로 있어요. 다시 켤 때는 이 명령을 처음부터 다시 실행해요.

> [!quote]- 실행 기록: 폴더에 생긴 파일과 일기의 끝부분
> ```text out=cli/32-restart lines=15-22
> $ cd /data && find rdb aof -type f ! -name log ! -name pid | sort
> aof/appendonlydir/appendonly.aof.1.base.rdb
> aof/appendonlydir/appendonly.aof.1.incr.aof
> aof/appendonlydir/appendonly.aof.manifest
> rdb/dump.rdb
> # AOF 파일에는 친 명령이 글자 그대로 있어요
> $ tail -c 60 /data/aof/appendonlydir/*.incr.aof | tr -d '\r' | paste -sd' '
> 5:recover $2 v1 *3 $3 SET $13 lab05:recover $2 v2
> ```
> AOF는 폴더 하나예요. `base`는 다시 쓴 때의 전체, `incr`는 그 뒤의 명령, `manifest`는 무엇을 어떤 순서로 읽을지 적은 목록이에요. Redis 7.0부터 이렇게 여러 파일이에요.

### OK는 디스크에 적었다는 뜻이 아니에요

![[rd-32-2_디스크까지_가는_길.svg]]

Redis가 "적었다"고 해도 글은 아직 운영체제의 메모리에 있을 수 있어요. **fsync**를 얼마나 자주 시킬지는 `appendfsync`로 정해요.

| 설정 | 언제 fsync하나 |
|---|---|
| `always` | 답을 보내기 전에. 그사이 모인 쓰기는 함께 |
| `everysec` | 1초마다. AOF를 켜면 이것이 기본이에요 |
| `no` | 운영체제가 알아서 |

1씩 더하는 도중에 Redis를 `kill -9`로 죽였어요.

**결과: Redis만 죽으면 일기는 하나도 안 잃어요**

```text out=cli/32-kill
설정                     답을 받은 마지막 수       다시 켜니     사라진 수
저장 안 함                         16,268                0        16,268
RDB, 중간에 한 번                  16,712            9,212         7,500
AOF, 1초마다 fsync                 16,515           16,515             0
AOF, 매번 fsync                     3,918            3,919             0
```

AOF everysec도 0개예요. 글이 이미 운영체제에 가 있었기 때문이에요. 다만 **전원까지 나가면** 달라져요. 디스크에 적힐 때까지 걸리는 시간을 쟀어요.

**결과: everysec이면 길게는 1초 가까이 디스크에 없어요**

```text out=cli/32-window
appendfsync always    확정까지 가운데값    0.4ms, 가장 긴 것    0.5ms
appendfsync everysec  확정까지 가운데값  567.4ms, 가장 긴 것  939.2ms
appendfsync no        0.2초 안에 확정된 것 0개 (운영체제가 알아서 내려써요)
```

![[rd-32-3_설정마다_위험한_만큼.svg]]

`always`에서 다시 켠 값이 답을 받은 수보다 하나 많은 것도 보이나요? 적기는 했는데 **답을 보내기 전에** 죽은 거예요. 답을 못 받았다고 해서 안 된 것은 아니에요([[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]]).

> [!note]- 결과: fsync를 기다리는 값
> ```text out=cli/32-cost
> 연결  1개, no        초당   27,624번, 가운데값 0.031ms
> 연결  1개, everysec  초당   27,322번, 가운데값 0.039ms
> 연결  1개, always    초당    5,701번, 가운데값 0.135ms
> 연결 50개, no        초당  117,096번, 가운데값 0.223ms
> 연결 50개, everysec  초당  124,378번, 가운데값 0.215ms
> 연결 50개, always    초당   77,279번, 가운데값 0.543ms
> ```
> 연결이 하나면 `always`가 훨씬 느려요. 이 실행에서는 다섯 배 가까이, 다시 돌린 때는 열여덟 배였어요. 연결이 50개면 여러 쓰기를 모아 한 번에 fsync해서 차이가 줄어요. 이 컴퓨터의 디스크로 잰 값이라, 디스크가 다르면 크게 달라져요.

### 일기는 가끔 결과만 남기고 다시 써요

![[rd-32-4_다시_쓰면_결과만_남아요.svg]]

같은 키에 1을 십만 번 더하면 일기도 십만 줄이에요. 필요한 것은 마지막 값 하나예요. 그래서 지금 상태만 담은 새 파일을 만들고, 목록을 한 번에 바꿔 적어요. 이것이 **다시 쓰기**(rewrite)예요.

> [!quote]- 실행 기록: 다시 쓰기 전과 후
> ```text out=cli/32-rewrite
> # 같은 키에 1을 십만 번 더해요
> aof> GET lab05:n  → "100000"
> $ cd /data/aof/appendonlydir && ls -l | awk 'NR>1{print $5, $9}'
> 89 appendonly.aof.1.base.rdb
> 2700023 appendonly.aof.1.incr.aof
> 102 appendonly.aof.manifest
> # 지금 상태만 남기도록 다시 써요
> aof> BGREWRITEAOF  → Background append only file rewriting started
> $ cd /data/aof/appendonlydir && ls -l | awk 'NR>1{print $5, $9}'
> 108 appendonly.aof.2.base.rdb
> 0 appendonly.aof.2.incr.aof
> 107 appendonly.aof.manifest
> # 어떤 파일을 어떤 순서로 읽을지 적힌 목록
> $ cat /data/aof/appendonlydir/appendonly.aof.manifest
> file appendonly.aof.2.base.rdb seq 2 type b
> file appendonly.aof.2.incr.aof seq 2 type i startoffset 100000
> ```
> 파일이 지난번 다시 쓴 때보다 100% 커지고 64MB를 넘으면 저절로 해요(`auto-aof-rewrite-percentage`, `auto-aof-rewrite-min-size`).

### 사진을 찍는 동안에도 Redis는 답해요

![[rd-32-5_사진을_찍는_동안.svg]]

`BGSAVE`는 프로세스를 둘로 갈라요(**fork**). 갈라진 쪽은 그 순간의 값을 천천히 적고, 원래 쪽은 계속 답해요. 둘은 같은 메모리를 보다가 **바뀌는 부분만** 복사해요.

**결과: 키 100만 개를 찍고, 다시 켤 때**

```text out=cli/32-big
키 1,000,000개, 메모리 174.4MB
쓰기가 없을 때:   갈라지느라 멈춘 시간 3.2ms, 사진 1.7초, 그동안 더 쓴 메모리 0.9MB
쓰기가 몰릴 때:   갈라지느라 멈춘 시간 2.6ms, 사진 1.7초, 그동안 더 쓴 메모리 62.5MB
RDB          파일 118.3MB, 다시 켜서 답하기까지 1.4초
명령으로 적은 AOF  파일 141.1MB, 다시 켜서 답하기까지 1.5초
키 1,000개를 200만 번 덮어쓴 AOF  파일 282.3MB, 다시 켜서 답하기까지 1.3초
```

- 갈라지는 순간에는 멈춰요. 자료가 클수록 길어져요.
- 쓰기가 몰리면 메모리를 더 써요. `maxmemory`를 장비 메모리에 꽉 채우면 안 되는 까닭이에요.
- 마지막 줄을 보세요. 키는 1,000개뿐인데, 100만 개짜리와 비슷하게 걸려요. 켜지는 시간은 **다시 실행할 명령 수**가 정해요.

`SAVE`는 갈라지지 않고 직접 적어요. 그동안 아무도 답을 못 받으니 운영에서는 `BGSAVE`를 써요.

### 일부러 깨 봐요: 일기를 찢어요

`a`, `b`, `c`를 차례로 넣고, 전원이 나간 것처럼 파일 끝의 5바이트를 잘랐어요.

**결과: 끝이 잘리면 마지막 것만 버리고 켜져요**

```text out=cli/32-broken lines=4-8
Truncating the AOF appendonly.aof.1.incr.aof at offset 77 !!!
aof> MGET a b c
1) "1"
2) "2"
3) (nil)
```

**결과: 가운데의 2바이트가 바뀌면 켜지지 않아요. 고치면 a만 남아요**

```text out=cli/32-broken lines=12-12,15-20
Bad file format reading the append only file appendonly.aof.1.incr.aof: make a backup 
ok_up_to=50, ok_up_to_line=13, diff=54
Successfully truncated AOF appendonly.aof.1.incr.aof
aof> MGET a b c
1) "1"
2) (nil)
3) (nil)
```

`redis-check-aof --fix`는 깨진 자리 **뒤를 모두** 버려요. 그래서 고치기 전에 폴더를 복사해 둬요.

> [!quote]- 실행 기록: 파일을 깨고 고친 명령 전체
> ```text out=cli/32-broken
> # 마지막 명령을 쓰는 도중에 전원이 나간 것처럼, 끝의 5바이트를 잘라요
> $ truncate -s -5 /data/aof/appendonlydir/appendonly.aof.1.incr.aof
> $ grep -o 'Truncating the AOF.*\|AOF loaded anyway.*' /data/aof/log | head -2
> Truncating the AOF appendonly.aof.1.incr.aof at offset 77 !!!
> aof> MGET a b c
> 1) "1"
> 2) "2"
> 3) (nil)
> # 이번에는 가운데의 바이트를 바꿔요
> $ printf 'XX' | dd of=/data/aof/appendonlydir/appendonly.aof.1.incr.aof bs=1 seek=50 conv=notrunc 2>/dev/null
> $ grep -o 'Bad file format.*' /data/aof/log | cut -c1-86 | head -1
> Bad file format reading the append only file appendonly.aof.1.incr.aof: make a backup 
> # 고치기 전에 복사부터. 고치면 깨진 자리 뒤는 모두 버려요
> $ cd /data/aof/appendonlydir && yes | redis-check-aof --fix appendonly.aof.manifest | grep -o 'ok_up_to.*\|Successfully truncated.*' | tail -2
> ok_up_to=50, ok_up_to_line=13, diff=54
> Successfully truncated AOF appendonly.aof.1.incr.aof
> aof> MGET a b c
> 1) "1"
> 2) (nil)
> 3) (nil)
> ```

> [!warning] 켜지게 하려고 서둘러 고치지 마세요
> `--fix`가 버린 것은 되돌릴 수 없어요. 원본 DB나 복제본에 온전한 것이 있는지 먼저 봐요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"다시 만들 수 있나?<br/>(원본이 DB에 있나)"} -->|네, 금방| B["저장 안 함<br/>빈 채로 켜고 다시 채움"]
    A -->|네, 오래 걸려요| C["RDB<br/>덜 데워진 채로 켜짐"]
    A -->|아니요| D{"1초를 잃어도 되나?"}
    D -->|네| E["AOF everysec + RDB"]
    D -->|아니요| F["원본을 DB에 두기<br/>Redis는 사본만"]
```

| 이 책의 자료 | 고른 것 | 까닭 |
|---|---|---|
| 자전거 상태 캐시 | 저장 안 해도 됨 | 원본이 MySQL. 다만 버전 기억이 사라지니 다시 만들어요([[RD-5부_캐시_설계와_데이터_정합성#^rd-18\|18장]]) |
| 로그인 세션 | AOF everysec | 1초를 잃으면 몇 명이 다시 로그인 |
| 대여 승인 | Redis에 맡기지 않음 | 답을 준 승인이 사라지면 안 돼요 |

RDB와 AOF를 함께 켜면 다시 켤 때 **AOF를 읽어요**. 더 온전하기 때문이에요. 공식 문서는 잃으면 안 되는 자료라면 둘 다 켜라고 권해요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `BGSAVE` | 갈라져서 사진 찍기 | O(전체 키 수) | 끝났는지는 `INFO persistence`로 따로 확인 |
| `SAVE` | 직접 사진 찍기 | O(전체 키 수) | 그동안 모두 멈춰요 |
| `BGREWRITEAOF` | 일기를 결과만으로 다시 쓰기 | O(전체 키 수) | 이것도 갈라져요 |
| `WAITAOF 1 0 밀리초` | 내 쓰기가 디스크에 갈 때까지 기다림 | O(1) | 같은 연결에서 쳐야 해요. 7.2부터 |
| `SHUTDOWN` | 정상 종료 | 저장하면 O(전체 키 수) | 자동 사진이 꺼져 있고 AOF도 없으면 안 남기고 꺼져요 |

### 스스로 확인하기

**핵심 세 문장**

1. RDB는 마지막 사진 뒤를, AOF는 마지막 fsync 뒤를 잃을 수 있어요.
2. Redis만 죽는 것과 전원이 나가는 것은 잃는 양이 달라요.
3. 저장에는 값이 있어요. 갈라지는 멈춤, 더 드는 메모리, 느려진 쓰기, 긴 재시작이에요.

**직접 바꿔 볼 과제**: `operations/p32_restart.py`에서 RDB 서버를 `SHUTDOWN NOSAVE`가 아니라 `SHUTDOWN`으로 꺼 보세요. `--save`를 `300 100`으로 바꾸고도 해 보세요. [[RD_연습문제#^ex-32|연습문제 32]] · [[RD_연습문제_해설#^sol-32|해설 32]]

**면접 질문**: "Redis를 재시작하면 데이터가 남나요?" [[RD_면접_질문#^iv-32|면접 질문 32]]

- 꼬리 질문: `everysec`이면 왜 프로세스가 죽을 때는 안 잃고 정전에서는 잃나요?

**다음 장으로 넘어갈 기준**: 어떤 키를 고르고 "몇 초를 잃어도 되는지", 그래서 어떤 설정인지 말할 수 있으면 돼요. 이제 남긴 파일로 **정말 되살릴 수 있는지** 봐요.

### 출처

- RDB와 AOF, fsync, 여러 파일로 된 AOF, 함께 쓰기: [Redis persistence](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/)
- 디스크 확인: [WAITAOF](https://redis.io/docs/latest/commands/waitaof/)
- 직접 실행: `operations/p32_*.py`. 시나리오 [[RD_검증_기록과_참고자료#^f01|F01]]. **증거의 수준**: 프로세스 종료는 실제로 했고, 정전은 하지 않았어요. 정전의 유실은 fsync까지 걸린 시간으로 짐작한 값이에요.

---

## 33장. 백업 파일이 있으면 복구할 수 있을까? ^rd-33

### 먼저 답부터

**파일이 있는 것과 복구된 것은 달라요. 다른 서버에서 켜 보고, 원본과 맞춰 본 다음에야 복구예요.**

![[rd-33-1_켜진_때와_열어도_되는_때.svg]]

- **RPO**는 얼마만큼을 잃어도 되는지, **RTO**는 얼마 안에 다시 써야 하는지예요.
- 켜진 서버에는 **백업한 때의 값**이 있어요. 그 뒤에 바뀐 것은 옛것이에요.
- 키 수가 맞아도 버전은 틀릴 수 있어요. 업무의 값으로 견줘요.

### 어떤 일이 있었나요

> 누가 운영 Redis를 비웠어요. 다행히 새벽 백업이 있어서 10분 만에 되살렸고, 키 수도 백업할 때와 똑같았어요. "복구 완료"라고 알린 지 5분 뒤, 이미 빌려 간 자전거가 "대여 가능"으로 보인다는 문의가 쏟아졌어요.

이 장을 마치면 백업을 안전하게 복사하고, 되살린 서버를 열어도 되는지 숫자로 판정할 수 있어요.

### 실험 전에 정해요: 자전거 1,000대와 40번의 변화

| 항목 | 이 장의 내용 |
|---|---|
| 원본 | MySQL의 자전거 1,000대, 모두 v7 |
| Redis | 자전거마다 버전 기억과 화면용 사본, 거기에 작업표 하나 |
| 백업한 뒤 | 40대가 v8로 바뀌고, 그다음 Redis가 비워져요 |
| 확인할 것 | 켜지는지, 키 수, 버전, 만료 시각, 업무별 표본 |

### 찍고, 확인하고, 옮기고, 다른 서버에서 열어요

#### 실행 직전: 끝난 것과 성공한 것을 따로 봐요

```text out=cli/33-rdb lines=5-10
app> BGSAVE  → Background saving started
$ redis-cli INFO persistence | grep rdb_last_bgsave_status
rdb_last_bgsave_status:ok
$ cp /data/app/dump.rdb /data/other/dump.rdb
$ redis-check-rdb /data/other/dump.rdb | grep -o 'RDB looks OK.*'
RDB looks OK! \o/
```

`BGSAVE`의 답은 "시작했다"예요. 끝났는지는 `rdb_bgsave_in_progress:0`, 성공했는지는 `rdb_last_bgsave_status:ok`로 봐요. RDB는 다른 이름으로 다 쓴 뒤 이름을 바꿔서, 켜진 채로 복사해도 반쪽짜리가 되지 않아요.

#### 실행 직후: 4초 뒤 다른 서버에서

```text out=cli/33-rdb lines=12-14
other> GET lab05:{A:B17}:rev  → "8"
other> TTL lab05:session:U1   → (integer) 55
other> GET lab05:hold:U2      → (nil)
```

60초짜리 세션은 55초, 3초짜리 예약은 이미 없어요. 끝나는 때가 **"몇 초 뒤"가 아니라 시각**으로 적혀 있어서, 파일로 있던 동안에도 시간이 흘러요.

![[rd-33-2_되살리면_달라지는_것.svg]]

지운 것이 **되살아나는** 것도 잊기 쉬워요. 백업한 뒤 로그아웃한 세션, 취소한 토큰, 지운 개인정보가 함께 돌아와요.

### 켜졌다고 열면 옛값이 보여요

**결과: 키 수는 맞는데 40대가 틀려요**

```text out=probe/RestoreCheck lines=1-4
자전거 1,000대. 백업하기 전 키 2001개
40대가 v8로 바뀐 뒤 사고. 남은 키 0개
되살린 서버: 키 2001개, 원본과 버전이 다른 자전거 40대
이대로 열면: B3 화면 7:AVAILABLE, 원본 8:HELD
```

키 수만 봤다면 "복구 완료"라고 했을 거예요. 이 책은 자전거마다 **버전**이 있어서 하나하나 견줄 수 있어요.

```java src=RestoreCheck#compare
/** 원본과 하나하나 견줘요. 다른 것의 번호를 모두 돌려줘요. */
static List<Integer> different(Map<Integer, Bikes.Snap> source, Lab restored) {
    var wrong = new ArrayList<Integer>();
    source.forEach((bike, now) -> {
        if (version(restored, bike) != now.version()) wrong.add(bike);
    });
    return wrong;
}
```

**다른 것만 원본으로 고쳐요**

```java src=RestoreCheck#repair
for (int bike : wrong) {
    var now = truth.get(bike);
    g.advance("A", "B" + bike, now.version());   // 버전 기억부터 올리고
    g.fill("A", "B" + bike, now);                // 지금 상태를 채워요
}
```

**결과: 고친 뒤에 열어요**

```text out=probe/RestoreCheck lines=5-6
원본으로 고친 뒤: 다른 자전거 0대, 느린 조회가 가져온 옛 v7 채우기 = STALE
백업 뒤 잃은 구간 2초, 켜지기까지 0.5초, 열어도 되기까지 0.9초
```

버전 기억도 함께 올렸으니, 느린 조회가 옛 v7을 들고 와도 `STALE`로 거절해요. 켜지기까지는 0.5초, **열어도 되기까지**는 더 걸렸어요. RTO에는 이 시간까지 넣어요.

> [!tip] 자료가 많아 다 견줄 수 없다면
> 백업한 때부터 사고까지 원본에서 바뀐 줄만 다시 알려요. 원본에 바뀐 시각이나 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30|Outbox]]가 있으면 그 구간을 골라낼 수 있어요. 나머지는 무작위로 뽑아 견줘요.

### 일부러 깨 봐요: 일기를 아무 때나 복사해요

![[rd-33-3_목록과_파일의_짝.svg]]

AOF는 파일이 여럿이라 **서로 같은 때의 것**이어야 해요. 목록을 복사하고 나서 다시 쓰기가 끝나면, 목록은 이미 지워진 1번을 찾아요.

**결과: 복사는 성공했는데 켜지지 않아요**

```text out=cli/33-copy lines=2-4,9-10
$ cp /data/aof/appendonlydir/*.manifest /data/bad/appendonlydir/
aof> BGREWRITEAOF  → Background append only file rewriting started
$ cp /data/aof/appendonlydir/*.rdb /data/aof/appendonlydir/*.aof /data/bad/appendonlydir/
$ grep -o 'AOF file.*' /data/bad/log | cut -c1-90 | head -1
AOF file appendonly.aof.1.base.rdb length. stat: No such file or directory
```

**결과: 다시 쓰기를 멈추고 복사하면 모두 있어요**

```text out=cli/33-copy lines=12-17
aof> CONFIG SET auto-aof-rewrite-percentage 0  → OK
$ redis-cli INFO persistence | grep aof_rewrite_in_progress
aof_rewrite_in_progress:0
$ cp -r /data/aof/appendonlydir /data/good/
aof> CONFIG SET auto-aof-rewrite-percentage 100  → OK
good> DBSIZE                                     → (integer) 1000
```

순서는 다시 쓰기 끄기 → 도는 것이 없는지 확인 → 폴더째 복사 → 되돌리기예요. 최신 Redis 8.10에는 이 일을 대신하는 `BACKUP` 명령이 생겼어요. 이 책의 8.2에는 없어요.

> [!note]- 결과: 낮은 버전에서는 안 열려요
> ```text out=cli/33-version
> 8.2.13 → 7.2.11: 안 켜져요. Can't handle RDB format version 12
> 7.2.11 → 8.2.13: 열려요, 키 1개
> ```
> 새 버전의 사진은 옛 버전이 못 읽어요. 버전을 올리기 전에 찍은 사진은 되돌아갈 때를 위해 따로 남겨요. 올린 뒤에 찍은 사진으로는 되돌아갈 수 없어요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A["백업을 다른 장비로 옮기기"] --> C["다른 서버에서 켜기"] --> D["키 수, 버전, 만료, 표본 견주기"] --> E{"틀린 것 0?"}
    E -->|네| F["열기"]
    E -->|아니요| G["원본으로 고치기"] --> D
```

| 확인할 것 | 어떻게 | 이것만으로는 모르는 것 |
|---|---|---|
| 파일이 온전한가 | `redis-check-rdb`, `redis-check-aof` | 언제의 값인지 |
| 켜지는가 | 다른 서버에서 켜기 | 값이 맞는지 |
| 키 수 | `DBSIZE` | 옛 버전인지. 만료된 키도 잠시 세요 |
| 버전 | 원본과 견주기 | 원본이 없는 자료 |
| 만료 | 표본의 `PEXPIRETIME` | 업무로 봐도 살아 있어야 하는지 |

- **사진(RDB) 백업**이 옮기고 보관하기 쉬워요. 시간마다, 날마다 하나씩 남겨요.
- **복제본은 백업이 아니에요.** 잘못 지운 것도 바로 따라 지워요.
- 백업 파일에는 세션과 개인정보가 그대로 있어요. 읽을 수 있는 사람을 [[RD-11부_관측과_성능과_보호와_운영#^rd-43|43장]]처럼 좁혀요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `LASTSAVE` | 마지막으로 성공한 사진의 시각 | O(1) | 오래됐으면 알려야 해요 |
| `DBSIZE` | 키 수 | O(1) | 만료됐지만 아직 안 치운 키도 세요 |
| `PEXPIRETIME 키` | 끝나는 시각(밀리초) | O(1) | 만료가 없으면 -1, 키가 없으면 -2 |
| `DEBUG RELOAD` | 저장하고 다시 읽기 | O(전체 키 수) | 실습에서만. 운영에서는 꺼져 있어요 |

### 스스로 확인하기

**핵심 세 문장**

1. 되살린 서버에는 백업한 때의 값이 있고, 그 뒤의 변화는 원본에서 채워야 해요.
2. 키 수가 아니라 버전과 업무의 표본으로 판정해요.
3. AOF 백업은 다시 쓰기를 멈추고 폴더째 복사해요.

**직접 바꿔 볼 과제**: 로그아웃하면 세션 키를 지우는 서비스가 있어요. 백업을 되살리면 누가 다시 로그인된 상태가 되나요? `operations/ex33_logout.py`로 확인하고 막을 방법을 적어 보세요. [[RD_연습문제#^ex-33|연습문제 33]] · [[RD_연습문제_해설#^sol-33|해설 33]]

**면접 질문**: "Redis 백업이 제대로 됐는지 어떻게 확인하나요?" [[RD_면접_질문#^iv-33|면접 질문 33]]

- 꼬리 질문: RPO와 RTO 가운데 "원본과 견주는 시간"은 어디에 들어가나요?

**다음 장으로 넘어갈 기준**: 되살린 서버를 열기 전에 볼 것 네 가지를 말할 수 있으면 돼요. 이제 되살리지 않고 **미리 하나 더 두는** 방법을 봐요.

### 출처

- 백업하는 순서, 다시 쓰기 멈추기, RDB를 켜진 채 복사해도 되는 까닭: [Redis persistence, Backing up](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/#backing-up-redis-data)
- 8.10의 `BACKUP`: 같은 문서의 `BACKUP START`와 `BACKUP SEAL`
- 직접 실행: `operations/p33_*.py`, `ch33.RestoreCheck`. **증거의 수준**: 한 컴퓨터에서 파일을 옮겨 다른 컨테이너로 되살렸어요. 다른 지역이나 저장소로 옮기는 시간은 재지 않았어요. `BACKUP`은 문서로만 확인했어요.

---

## 34장. 쓰기 성공 직후 복제본에서 왜 이전 값이 보일까? ^rd-34

### 먼저 답부터

**주 노드는 복제본을 기다리지 않고 먼저 답해요. 그래서 OK를 받은 순간에도 복제본에는 아직 옛값이 있을 수 있어요.**

![[rd-34-1_답은_먼저_복제는_나중.svg]]

- 쓰기를 받는 서버가 **주 노드**, 따라 적는 서버가 **복제본**이에요. 이렇게 나중에 맞춰지는 것을 **비동기 복제**라고 해요.
- 방금 쓴 사람이 바로 읽는 화면은 주 노드에서 읽어요.
- `WAIT`는 받은 복제본 수를 세어 줘요. 쓰기를 취소하거나 유실을 없애 주지는 않아요.

### 어떤 일이 있었나요

> 조회가 많아져 읽기를 복제본으로 돌렸어요. 그 뒤로 "방금 반납했는데 아직 대여 중이래요"라는 문의가 하루에 몇 건씩 와요. 새로 고치면 고쳐져 있어요. 서버 어디에도 오류가 없어요.

이 장을 마치면 무엇을 복제본에서 읽어도 되는지 가르고, `WAIT`가 답한 숫자의 뜻을 정확히 말할 수 있어요.

### 실험 전에 정해요: 0.002초 늦은 복제본

| 항목 | 이 장의 내용 |
|---|---|
| 서버 | 주 노드 P, 복제본 R. 저장은 껐어요 |
| 늦추기 | 복제본으로 가는 길에 0.002초를 더해요 |
| 하는 일 | 버전에 1을 더하고 곧바로 복제본에서 읽기 1,000번 |
| 세는 것 | 내가 쓴 버전보다 **작은 값**이 나온 횟수 |

### 0.002초만 늦어도 거의 매번 옛값이에요

#### 실행 직전: 세 가지로 막아 봐요

```java src=ReadYourWrite#reads
say("   WAIT 1로 기다린 뒤 복제본:  %s", run(two, (p, v) -> {
    p.primary.waitForReplication(1, 100); return p.replica.get(KEY); }));
say("   옛것이면 주 노드로 다시:    %s", run(two, (p, v) -> {
    String seen = p.replica.get(KEY);
    return Long.parseLong(seen) >= v ? seen : p.primary.get(KEY); }));
say("   주 노드에서:                %s", run(two, (p, v) -> p.primary.get(KEY)));
```

#### 실행 직후: 옛값이 나온 횟수

```text out=probe/ReadYourWrite
쓰고 바로 복제본에서 읽기 1,000번
   그냥 복제본에서:            옛값   998번, 한 번에 0.99ms
   WAIT 1로 기다린 뒤 복제본:  옛값     0번, 한 번에 6.26ms
   옛것이면 주 노드로 다시:    옛값     0번, 한 번에 0.69ms
   주 노드에서:                옛값     0번, 한 번에 0.47ms
```

같은 컴퓨터 안이라 길을 일부러 늦췄어요. 실제로는 다른 장비, 다른 지역이라 0.001초에서 수십 초까지 달라져요. 막는 방법마다 드는 것이 달라요.

- **주 노드에서 읽기**: 가장 단순해요. 읽기가 나뉘지 않아요.
- **옛것이면 주 노드로**: 내가 쓴 버전을 들고 있어야 해요. 이 책의 자전거처럼 버전이 있는 자료에 맞아요.
- **WAIT로 기다리기**: 쓰기가 느려져요. 그 복제본에서 읽을 때만 맞고, 복제본이 둘이면 다른 쪽은 여전히 옛값일 수 있어요.

### 끊겼다 이어지면 놓친 만큼만 다시 받아요

![[rd-34-2_놓친_만큼만_다시.svg]]

주 노드는 보낸 글마다 **몇 번째 바이트인지**(오프셋)를 세고, 최근 것을 조금 남겨 둬요. 복제본은 "이 이력의 여기까지 받았어요"라고 말해요. 남겨 둔 구간 안이면 이어서 보내고(**부분 동기화**), 밖이면 사진부터 통째로 보내요(**전체 동기화**).

**결과: 남겨 두는 양이 1MB일 때**

```text out=cli/34-sync lines=1-4
# 끊긴 사이에 500KB를 써요. 남겨 두는 양은 1MB
부분 동기화 1번, 전체 동기화 0번
# 끊긴 사이에 5,000KB를 써요. 남겨 두는 양은 1MB
부분 동기화 1번, 전체 동기화 1번
```

전체 동기화는 주 노드가 사진을 찍고 복제본이 가진 것을 비우고 다시 읽는 큰일이에요. 자주 일어나면 `repl-backlog-size`를 키워요. 초당 쓰기 바이트 × 견디고 싶은 끊김(초)이 기준이에요.

> [!quote]- 실행 기록: 이력의 이름과 위치
> ```text out=cli/34-sync lines=5-7
> # 이 이력의 이름과 어디까지 왔는지. 두 서버가 같아요
> P: b95b9f94c09a… 5525323
> R: b95b9f94c09a… 5525323
> ```
> `INFO replication`의 `master_replid`가 이력의 이름, `master_repl_offset`이 위치예요. 주 노드와 복제본의 위치 차이가 **복제 지연**이에요. 바이트라서, 초가 아니라 양이에요.

### WAIT는 세어 줄 뿐 지켜 주지 않아요

**결과: 복제본이 멈춘 사이의 쓰기**

```text out=cli/34-wait lines=6-8
P> SET lab05:{A:B17}:view 8:HELD  → OK
P> WAIT 1 500                     → (integer) 0
P> GET lab05:{A:B17}:view         → "8:HELD"
```

`WAIT 1 500`은 "내 쓰기를 받은 복제본이 1개가 될 때까지, 길어야 0.5초 기다려"예요. 답이 0인데도 값은 주 노드에 **그대로 있어요**. 실패로 처리하고 다시 쓰면 두 번 쓰는 거예요.

**결과: 새 연결에서 물으면 1이라고 해요**

```text out=cli/34-wait lines=10-10
P> WAIT 1 500  → (integer) 1
```

복제본은 여전히 멈춰 있어요. 그런데 이 연결은 쓴 것이 없으니 기다릴 것도 없는 거예요. 풀에서 연결을 바꿔 빌리면 앱에서도 똑같은 일이 생겨요. 쓰기와 `WAIT`는 **같은 연결**에서 해요.

![[rd-34-3_확인이_말해_주는_것.svg]]

> [!quote]- 실행 기록: 디스크까지 기다리는 WAITAOF
> ```text out=cli/34-waitaof
> # 같은 연결에서 쓰고, 1초마다 fsync하는 두 서버에 물어요
> P> SET lab05:pay:1 done  → OK
> P> WAIT 1 1000           → (integer) 1
> P> SET lab05:pay:2 done  → OK
> P> WAITAOF 1 1 3000
> 1) (integer) 1
> 2) (integer) 1
> # WAITAOF의 답: 이 서버 1, 복제본 1. 0.1초를 넘게 기다렸나: 네
> ```
> 답의 첫 숫자는 이 서버, 다음 숫자는 복제본 가운데 디스크에 적은 수예요. Redis 7.2부터 있어요.

### 일부러 깨 봐요: 확인을 받은 쓰기가 사라져요

![[rd-34-4_확인한_쪽이_이어받지_않으면.svg]]

복제본 R1과 R2가 있는데, R2가 밀려 있어요. v8을 쓰고 `WAIT 1`로 1을 받은 뒤 주 노드를 죽였어요.

**결과: R2가 이어받으면 확인받은 v8이 없어요**

```text out=cli/34-two lines=2-9
P> SET lab05:{A:B17}:view 8:HELD  → OK
P> WAIT 1 1000                    → (integer) 1
# 주 노드가 죽었어요. 두 복제본이 어디까지 받았는지
R1이 R2보다 더 많이 받았어요
R1> GET lab05:{A:B17}:view  → "8:HELD"
# 그런데 R2를 새 주 노드로 세우면
R2> REPLICAOF NO ONE        → OK
R2> GET lab05:{A:B17}:view  → "7:AVAILABLE"
```

> [!warning] 저장하지 않는 주 노드를 자동으로 다시 켜지 마세요
> 주 노드가 저장 없이 돌다가 죽고, 자동으로 다시 켜지면 **빈 채로** 켜져요. 복제본은 그 빈 상태를 그대로 따라 해요.

**결과: 복제본에 있던 1,000개까지 지워져요**

```text out=cli/34-empty lines=4-8
# 주 노드가 죽은 직후. 복제본에는 아직 다 있어요
R> DBSIZE  → (integer) 1000
# 자동 재시작으로 빈 주 노드가 켜졌고, 복제본이 다시 이어졌어요
P> DBSIZE  → (integer) 0
R> DBSIZE  → (integer) 0
```

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"옛값이 보이면<br/>무슨 일이 생기나?"} -->|조금 늦게 보일 뿐| B["복제본에서 읽기"]
    A -->|방금 바꾼 사람이 헷갈림| C["그 사람만 주 노드에서<br/>또는 버전으로 확인"]
    A -->|돈, 승인이 틀림| D["원본 DB에서 판정"]
```

| 설정 | 하는 일 | 대가 |
|---|---|---|
| `min-replicas-to-write 1` | 건강한 복제본이 없으면 쓰기를 거절 | 복제본이 죽으면 주 노드도 쓰기를 못 받아요 |
| `replica-serve-stale-data no` | 끊긴 복제본은 옛값 대신 오류 | 그동안 그 복제본은 못 읽어요 |
| `replica-read-only yes`(기본) | 복제본에 쓰기 금지 | 없음. 그대로 두세요 |

> [!quote]- 실행 기록: 쓰기를 거절하는 두 가지 오류
> ```text out=cli/34-wait lines=11-17
> # 건강한 복제본이 없으면 쓰기를 받지 않게 정하면
> P> SET lab05:{A:B17}:view 9:AVAILABLE
> (error) NOREPLICAS Not enough good replicas to write.
> # 복제본이 다시 움직인 뒤
> R> GET lab05:{A:B17}:view  → "8:HELD"
> R> SET lab05:{A:B17}:view 9:AVAILABLE
> (error) READONLY You can't write against a read only replica.
> ```
> `NOREPLICAS`는 주 노드가 "받아 줄 복제본이 없다"고 하는 거예요. `READONLY`는 복제본에 쓰려고 한 거예요. 장애 전환 뒤에 이 오류가 보이면 앱이 옛 주소를 쥐고 있는 거예요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `WAIT 수 밀리초` | 내 쓰기를 받은 복제본 수 | O(1) | 쓴 연결에서만 뜻이 있어요. `0`밀리초면 끝없이 |
| `WAITAOF 내것 수 밀리초` | 디스크에 적은 서버 수 | O(1) | 이 서버에 AOF가 켜져 있어야 첫 칸을 1로 |
| `REPLICAOF 주소 포트` | 이 서버를 복제본으로 | O(1) | 가진 것을 **버리고** 다시 받아요 |
| `ROLE` | 주 노드인지, 어디까지인지 | O(1) | 답의 모양이 역할마다 달라요 |

### 스스로 확인하기

**핵심 세 문장**

1. OK는 주 노드가 받았다는 뜻이고, 복제본은 나중에 받아요.
2. 방금 쓴 것을 바로 읽는 자리는 주 노드에서 읽거나 버전을 견줘요.
3. `WAIT`는 받은 수를 알려 줄 뿐이라, 확인받은 쓰기도 장애 전환에서 사라질 수 있어요.

**직접 바꿔 볼 과제**: 복제본이 둘이고 `WAIT 1`을 쓰는데도 옛값이 보인대요. `operations/ex34_which.py`를 읽고 까닭과 고치는 방법 두 가지를 적어 보세요. [[RD_연습문제#^ex-34|연습문제 34]] · [[RD_연습문제_해설#^sol-34|해설 34]]

**면접 질문**: "Redis의 복제는 동기인가요, 비동기인가요? WAIT를 쓰면 어떻게 달라지나요?" [[RD_면접_질문#^iv-34|면접 질문 34]]

- 꼬리 질문: `WAIT 1 500`이 0을 답하면 앱은 무엇을 해야 하나요?

**다음 장으로 넘어갈 기준**: `OK`, `WAIT`의 1, `WAITAOF`의 1과 1이 각각 무엇을 뜻하는지 말할 수 있으면 돼요. 이제 주 노드가 죽었을 때 **누가 복제본을 세우는지** 봐요.

### 출처

- 비동기 복제, 부분 동기화, 저장 없는 주 노드의 위험: [Redis replication](https://redis.io/docs/latest/operate/oss_and_stack/management/replication/)
- 세는 범위와 한계: [WAIT](https://redis.io/docs/latest/commands/wait/), [WAITAOF](https://redis.io/docs/latest/commands/waitaof/)
- 직접 실행: `operations/p34_*.py`, `ch34.ReadYourWrite`. 시나리오 [[RD_검증_기록과_참고자료#^f03|F03]]. **증거의 수준**: 한 컴퓨터 안에서 복제가 지나는 길을 늦춰 만든 지연이에요. 여러 지역 사이의 지연은 재지 않았어요.

---

## 35장. Sentinel이 감지한 장애와 실제 서비스 복구는 어떻게 다를까? ^rd-35

### 먼저 답부터

**Sentinel은 서버를 바꿔 줘요. 서비스가 돌아오는 때는 앱이 새 주소로 옮겨 가 첫 업무에 성공한 때예요.**

![[rd-35-1_서버가_바뀐_때와_앱이_된_때.svg]]

- **Sentinel**은 주 노드를 지켜보다가, 죽으면 복제본을 새 주 노드로 세우고 그 주소를 알려 주는 프로그램이에요.
- 전환에는 Sentinel **과반**의 찬성이 필요해요. 그래서 세 대부터 둬요.
- 전환이 끝나도 앱이 옛 연결을 쥐고 있으면 서비스는 멈춰 있어요.

### 어떤 일이 있었나요

> 주 노드가 멈췄고, Sentinel은 몇 초 만에 복제본을 세웠어요. 감시 화면에는 "전환 성공"이 떴어요. 그런데 앱은 20분 동안 시간 초과만 냈어요. 앱을 다시 켜고서야 돌아왔어요.

이 장을 마치면 감지, 전환, 앱의 회복을 따로 재고, 앱이 새 주소로 옮겨 가지 못하는 경우를 막을 수 있어요.

### 실험 전에 정해요: 프로세스 다섯 개

| 항목 | 이 장의 내용 |
|---|---|
| 서버 | 주 노드 하나, 복제본 하나, Sentinel 셋 |
| 감지 시간 | `down-after-milliseconds` 1초(기본은 30초) |
| 정족수 | 2. "안 보인다"에 동의해야 하는 수 |
| 앱 | 스프링의 Sentinel 설정, 명령 제한 시간 0.3초 |
| 하지 않은 것 | 장비 전체나 네트워크 구역이 끊기는 일. 모두 한 컴퓨터 안이에요 |

### 서버보다 앱이 늦게 돌아와요

#### 실행 직전: 앱은 주소가 아니라 이름을 알아요

![[rd-35-4_주소를_묻는_순서.svg]]

```java src=Failover#follow
var where = new RedisSentinelConfiguration()
        .master(Sentinels.NAME)                         // 서버 주소가 아니라 이름
        .sentinel("127.0.0.1", s.sentinel[0])           // 물어볼 곳 셋
        .sentinel("127.0.0.1", s.sentinel[1])
        .sentinel("127.0.0.1", s.sentinel[2]);
var client = LettuceClientConfiguration.builder()
        .commandTimeout(timeout).build();
var factory = new LettuceConnectionFactory(where, client);
```

#### 실행 직후: 주 노드를 죽인 때부터

```text out=spring/Failover
 0.0초  주 노드를 죽임
 1.1초  Sentinel 하나가 안 보인다고 판단 (+sdown)
 1.2초  정족수(2)가 같은 판단 (+odown)
 1.3초  전환을 맡을 하나를 뽑음 (+elected-leader)
 2.3초  복제본이 주 노드가 됨 (+promoted-slave)
 2.4초  Sentinel들이 새 주소를 말하기 시작 (+switch-master)
 3.0초  앱의 첫 성공. 그동안 실패 9번
옛 값 8:HELD, 성공이라고 답했는데 없는 쓰기 0건, 새 주 노드의 복제본 0개
```

Sentinel 하나가 안 보인다고 여기면 `+sdown`(혼자만의 판단), 정족수가 동의하면 `+odown`(함께한 판단)이에요. 그다음 전환을 맡을 하나를 뽑고, 복제본을 세워요. 앱은 연결이 끊긴 것을 알고 Sentinel에게 다시 물어 새 주소로 갔어요.

마지막 줄도 봐요. 새 주 노드에는 이제 **복제본이 없어요**. 다음 장애를 견디려면 옛 서버를 고쳐 다시 붙여야 해요. 그때까지는 복구가 끝난 것이 아니에요.

### 죽지 않고 얼어 있으면 앱은 못 옮겨 가요

이번에는 주 노드를 죽이지 않고 얼렸어요. 연결은 살아 있는데 답만 안 와요.

**결과: Sentinel은 옮겼는데 앱은 옛 연결에 매달려요**

```text out=spring/StuckLink
그냥 Sentinel 설정:       15초가 지나도 실패
readFrom(UPSTREAM)까지:   6.6초 뒤 성공
막힌 연결을 버리면:       6.1초 뒤 성공 (6초에 연결을 버리고 새로 이음)
```

![[rd-35-5_끊긴_연결과_멈춘_연결.svg]]

Lettuce는 **연결이 끊겨야** Sentinel에게 다시 물어봐요. 얼어 있는 서버는 끊어 주지 않아요. `readFrom`을 적으면 Sentinel의 전환 알림을 듣는 연결로 바뀌어서, 스스로 옮겨 가요.

```java src=StuckLink#listen
var client = LettuceClientConfiguration.builder()
        .commandTimeout(Duration.ofMillis(300));
if (listen) client.readFrom(ReadFrom.UPSTREAM); // Sentinel의 알림을 들어요
var factory = new LettuceConnectionFactory(where, client.build());
```

> [!note] 다른 방법: 시간 초과가 이어지면 연결을 버려요
> 시간 초과가 몇 번 이어지면 `LettuceConnectionFactory.resetConnection()`을 부르게 할 수도 있어요. 실험의 마지막 줄이에요. 어느 쪽이든 **얼리는 시험**을 해 봐야 알 수 있어요. 죽이는 시험만 하면 둘 다 통과해요.

### 일부러 깨 봐요: Sentinel의 과반을 없애요

![[rd-35-2_정족수와_과반.svg]]

정족수를 1로 정하고 Sentinel 셋 가운데 둘을 껐어요.

**결과: 죽은 줄은 알지만 아무것도 못 해요**

```text out=spring/NoMajority
살아 있는 Sentinel 3대, 정족수 1
   꺼졌다고 판단: 네, 대표로 뽑힘: 네, 뽑히지 못해 그만둠: 아니요
   지금 주 노드: 이어받은 복제본
살아 있는 Sentinel 1대, 정족수 1
   꺼졌다고 판단: 네, 대표로 뽑힘: 아니요, 뽑히지 못해 그만둠: 네
   지금 주 노드: 꺼진 옛 주소 그대로
```

정족수는 "죽었다"고 **판단**하는 데만 쓰여요. 실제로 바꾸려면 언제나 과반의 표가 필요해요. 네트워크가 갈라졌을 때 양쪽에서 저마다 주 노드를 세우는 것을 막기 위해서예요.

### 옛 주 노드가 깨어나면 받은 쓰기가 사라져요

![[rd-35-3_깨어난_옛_주_노드.svg]]

얼어 있던 옛 주 노드가 깨어나면, 자기가 바뀐 줄 모르고 잠깐 쓰기를 받아요. 곧 Sentinel이 복제본으로 바꾸면서 그 이력은 버려져요.

**결과: OK를 받은 9:HELD-BY-U9가 어디에도 없어요**

```text out=spring/OldPrimary
그냥
   깨어난 옛 주 노드에 쓰기: OK
   옛 주 노드는 이제 복제본, 두 서버의 값: 9:AVAILABLE, 9:AVAILABLE
min-replicas-to-write 1, 복제 늦음 1초까지
   깨어난 옛 주 노드에 쓰기: NOREPLICAS Not enough good replicas to write.
   옛 주 노드는 이제 복제본, 두 서버의 값: 8:HELD, 8:HELD
```

`min-replicas-to-write 1`을 적어 두면 옛 주 노드는 자기를 따르는 복제본이 없으니 `NOREPLICAS`로 거절해요. 대신 복제본이 하나뿐이면, 전환된 **새 주 노드도** 옛 서버가 붙을 때까지 쓰기를 못 받아요. 그래서 이 설정은 복제본을 둘 이상 둘 때 써요.

이렇게 사라질 수 있어서, 락이나 승인을 Redis의 답 하나에 맡기지 않았어요([[RD-6부_카운터와_멱등성과_분산_락#^rd-23|23장]]).

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"쓰는 서비스가<br/>관리형인가?"} -->|네| B["그 서비스의 전환을 쓰고<br/>앱의 회복만 시험"]
    A -->|아니요| C{"한 대의 메모리로<br/>충분한가?"}
    C -->|네| D["주 1 + 복제본 1~2<br/>+ Sentinel 3"]
    C -->|아니요| E["Redis Cluster"]
```

| 정할 값 | 작게 하면 | 크게 하면 |
|---|---|---|
| `down-after-milliseconds` | 빨리 바꾸지만, 잠깐 느린 것도 죽었다고 여겨요 | 멈춘 시간이 길어져요 |
| 정족수 | 혼자 착각해도 전환을 시작해요 | 동의가 안 모여 시작을 못 해요 |
| 앱의 명령 제한 시간 | 멀쩡한 느린 명령도 포기해요 | 멈춘 동안 스레드가 쌓여요 |

Sentinel 셋은 **서로 다른 장비**에 둬요. 주 노드와 같은 장비에 둘을 두면 그 장비와 함께 과반이 사라져요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `SENTINEL GET-MASTER-ADDR-BY-NAME 이름` | 지금 주 노드의 주소 | O(1) | Sentinel의 포트(보통 26379)에 물어요 |
| `SENTINEL CKQUORUM 이름` | 정족수와 과반이 되는지 | Sentinel 수만큼 | 감시에 걸어 두기 좋아요 |
| `SENTINEL FAILOVER 이름` | 동의 없이 지금 전환 | 시작은 O(1) | 점검 전에 연습할 때 |
| `ROLE` | 내가 붙은 곳이 주 노드인지 | O(1) | 전환 뒤 앱의 확인용 |

### 스스로 확인하기

**핵심 세 문장**

1. 감지, 전환, 앱의 첫 성공은 서로 다른 시각이고, 서비스의 복구는 마지막 것이에요.
2. 정족수는 판단에, 과반은 전환에 필요해요.
3. 주 노드가 얼어 있는 장애에서는 앱이 스스로 옮겨 가는지 따로 시험해야 해요.

**직접 바꿔 볼 과제**: Sentinel을 두 대만 두고, 그중 하나를 주 노드와 같은 장비에 뒀어요. 그 장비가 꺼지면 어떻게 될까요? `ch35.WatcherQuiz`로 확인해요. [[RD_연습문제#^ex-35|연습문제 35]] · [[RD_연습문제_해설#^sol-35|해설 35]]

**면접 질문**: "Sentinel로 장애 전환이 됐는데도 서비스가 안 돌아온다면 어디를 보나요?" [[RD_면접_질문#^iv-35|면접 질문 35]]

- 꼬리 질문: 전환 뒤 10분 동안 무엇을 확인해야 "복구됐다"고 말할 수 있나요?

**다음 장으로 넘어갈 기준**: 전환 시간을 "감지 + 전환 + 앱의 재연결"로 나눠 말할 수 있으면 돼요. Sentinel은 **죽음**에는 답하지만, 자료가 한 대에 안 들어가는 문제에는 답하지 못해요. 그때는 나눠 담아야 해요.

### 출처

- 정족수와 과반, 배치 예, 옛 주 노드의 쓰기 유실, 앱이 따라야 할 순서: [High availability with Redis Sentinel](https://redis.io/docs/latest/operate/oss_and_stack/management/sentinel/)
- Sentinel 설정과 `readFrom`: [Spring Data Redis, Drivers](https://docs.spring.io/spring-data/redis/reference/redis/drivers.html)
- 직접 실행: `ch35.Failover`, `ch35.StuckLink`, `ch35.NoMajority`, `ch35.OldPrimary`. 시나리오 [[RD_검증_기록과_참고자료#^f03|F03]]. **증거의 수준**: 한 컴퓨터의 프로세스 다섯 개로 했어요. 장비 전체, 가용 영역, 네트워크 갈라짐은 시험하지 않았어요. 앱의 결과는 Lettuce 7.5.2의 것이에요.

---

이전: [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기|8부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-10부_Redis_Cluster와_용량_확장|10부]]
