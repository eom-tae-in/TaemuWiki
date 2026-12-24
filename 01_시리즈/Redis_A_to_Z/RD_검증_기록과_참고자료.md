---
tags: [database, spring]
---
# Redis 검증 기록과 참고자료 ^vf-top

**시나리오 36개를 모두 직접 돌렸고, 실험과 따로 적어 둔 기대로 다시 판정했어요. 다만 모두 한 컴퓨터였고, 둘에는 모형이 섞여 있어요.**

![[rd-vf-1_어디까지_진짜였나.svg]]

- 색은 **어디까지 진짜였나**예요. 진할수록 좋다는 뜻이 아니에요. 명령의 뜻은 명령만으로 충분해요.
- **통과**는 "기대한 답이 나왔다"는 뜻이에요. 늦은 저장이 정말 남는 것처럼 **사고가 난 것**이 기대일 때도 있어요.
- 걸린 시간은 이 컴퓨터의 값이에요. 바뀐 행, 남은 건수, 거절처럼 **세는 값**이 결론이에요.

## 판정은 두 번 했어요 ^vf-how

| | 하는 일 | 틀리면 |
|---|---|---|
| `record.sh` | 실험을 돌려 화면에 나온 그대로 `기록/`에 | 본문의 결과가 바뀌어요 |
| `verify/verify.py` | 기록을 **자기에게 적힌 기대**와 견줌. 검사 84개 | 무엇이 어떻게 다른지 말하고 멈춰요 |

실험 코드가 스스로 "성공"이라고 찍는 말은 믿지 않았어요. 판정 코드가 아무거나 통과시키지 않는지도 봤어요. 다른 시나리오의 기록을 바꿔 넣으니 84개 가운데 81개가 실패했고, 나머지 셋은 두 기록에 같은 결과가 정말 있는 경우였어요.

```bash
python3 verify/verify.py C04          # 새로 돌려서 판정
python3 verify/verify.py --saved all  # 있는 기록만 판정
```

공식 문서는 이렇게 읽었어요. `redis.io`에 바로 갈 수 없는 환경이어서, 같은 문서의 원본인 GitHub `redis/docs` 저장소와 Redis 8.2.13의 소스를 2026-12-24에 읽었어요. 본문의 링크는 읽기 편한 `redis.io` 주소로 적었어요.

## 실습 A · 캐시의 첫 요청과 버전

### A01 · 삭제 0건과 1건 이후 늦은 저장 ^a01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 캐시를 지운 뒤에도 옛값이 보일 수 있음을 안다. "삭제 성공" 로그만 믿는 위험 |
| 관련 장, 파일 | [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-00\|00장]], `_실습/standalone/cli/00-first.redis` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 일회용 컨테이너, redis-cli. DB의 일은 표의 가정 |
| 입력과 순서 | 빈 상태에서 `DEL` 뒤 7 저장, 8을 넣고 `DEL` 뒤 7 저장 |
| 기대의 근거 | `DEL`은 그 순간의 키만 지운다는 명령 설명 |
| 명령 | `./record.sh 1`(처음 만들기), `python3 verify/verify.py A01`(판정) |
| 관측값 | 지운 개수 0과 1, 두 경우 모두 마지막 `GET`이 `"7:AVAILABLE"` |
| 판정 | **통과**. 지운 개수와 상관없이 늦은 저장이 남음 |
| 한계와 다음 확인 | 실제 DB와 겹치는 순서는 [[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]]의 A02~A06에서 확인 |

### A02 · 원본의 조건으로 한 번만 승인 ^a02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 같은 자전거를 두 번 빌려주지 않는다. 캐시가 틀려도 지켜야 할 마지막 선 |
| 관련 장, 파일 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]], `app/shared/java/lab/Bikes.java`, `ch17/TwoApprovals.java` |
| 환경, 실제로 돈 것 | MySQL 8.4.13 컨테이너. Redis는 쓰지 않음 |
| 입력과 순서 | A/B17이 7:AVAILABLE. 버전 7을 본 두 스레드가 함께 조건부 갱신 |
| 기대의 근거 | `WHERE version_no = 7`은 먼저 커밋한 쪽 다음에는 맞지 않음 |
| 명령 | `./record.sh 5`, `python3 verify/verify.py A02` |
| 관측값 | 바뀐 행 0과 1, 최종 8:HELD, A/B18과 B/B17은 7:AVAILABLE 그대로 |
| 판정 | **통과**. 정확히 한 요청만 승인 |
| 한계와 다음 확인 | 같은 요청이 다시 왔을 때의 답은 [[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]]에서, 이력과 함께 저장하는 것은 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30\|30장]]에서 확인 |

### A03 · 새 버전을 본 뒤에 온 늦은 저장 ^a03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 원본이 8이 된 뒤에는 7의 화면 값이 남지 않는다 |
| 관련 장, 파일 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]], [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]], `standalone/scripts/guard.lua`, `ch17/GuardCases.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2 |
| 입력과 순서 | 7을 심고 `advance 8`, 늦은 `fill 7`, 그다음 `fill 8` |
| 기대의 근거 | 문지기는 본 최고 버전보다 낮은 저장을 거절 |
| 명령 | `./record.sh 5`, `python3 verify/verify.py A03` |
| 관측값 | ADVANCED, STALE, FILLED. 화면은 8:HELD |
| 판정 | **통과** |
| 한계와 다음 확인 | 소식이 먼저 와야 막음. 소식이 늦는 경우는 A06 |

### A04 · 중복, 역순, 다른 본문, 앞선 버전 ^a04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 늦거나 겹친 소식이 값과 만료 시각을 바꾸지 않는다 |
| 관련 장, 파일 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]], [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]], `standalone/scripts/guard.lua`, `ch17/GuardCases.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2 |
| 입력과 순서 | 8:HELD를 채운 뒤 `advance 8`, `fill 8 HELD`, `advance 7`, `fill 8 AVAILABLE`, `fill 9` |
| 기대의 근거 | 스크립트의 답 표. 만료 시각은 `PEXPIRETIME`으로 앞뒤를 견줌 |
| 명령 | `./record.sh 5`, `python3 verify/verify.py A04` |
| 관측값 | UNCHANGED, UNCHANGED, STALE, CONFLICT, AHEAD. 값 8:HELD와 만료 시각 그대로 |
| 판정 | **통과** |
| 한계와 다음 확인 | CONFLICT는 알려 줄 뿐 어느 쪽이 맞는지 모름. 원본을 다시 읽어 판단해야 함 |

### A05 · 버전 기억만 사라짐 ^a05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 견줄 상대가 없으면 남은 화면 값을 믿지 않는다 |
| 관련 장, 파일 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]], [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]], `ch17/GuardCases.java`, `ch17/Rebuild.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2, MySQL 8.4.13 |
| 입력과 순서 | 8:HELD에서 `rev`만 지우고 읽기와 `fill 7`. 따로, 다시 세우는 사이에 승인이 일어나는 순서 |
| 기대의 근거 | 두 키가 모두 있고 버전이 맞을 때만 적중이라는 계약 |
| 명령 | `./record.sh 5`, `python3 verify/verify.py A05` |
| 관측값 | 화면 값 없음, NEED_REBUILD. 한 번만 읽고 심으면 화면이 7로 틀리고, 심은 뒤 다시 읽으면 늦은 7이 STALE |
| 판정 | **통과** |
| 한계와 다음 확인 | 두 키가 함께 옛 시점으로 돌아가면 서로 맞아서 못 가려냄. [[RD-9부_기록을_보존하고_복원하기#^rd-33\|33장]]과 [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]]의 비우기 절차가 필요 |

### A06 · 원본은 바뀌었는데 소식이 아직 안 옴 ^a06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 문지기의 한계를 숨기지 않는다. 옛 화면이 보여도 추가 승인은 없어야 한다 |
| 관련 장, 파일 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]], `ch17/GuardCases.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2, MySQL 8.4.13 |
| 입력과 순서 | 원본을 하나 올리고 소식은 보내지 않은 채 옛 버전 `fill`, 옛 화면으로 승인 시도, 늦은 `advance` |
| 기대의 근거 | 문지기는 들은 버전까지만 앎. 원본의 조건은 소식과 상관없이 지켜짐 |
| 명령 | `./record.sh 5`, `python3 verify/verify.py A06` |
| 관측값 | 옛 8이 FILLED로 저장됨. 옛 화면으로 누른 승인은 0행. 소식 뒤 9:AVAILABLE로 맞춰짐 |
| 판정 | **통과**. 지시서의 7과 8 대신, 앞 시나리오에 이어 8과 9로 돌림 |
| 한계와 다음 확인 | 소식이 영영 안 오면 유효기간까지 옛값. 소식을 원본과 함께 저장하는 방법은 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30\|30장]] |

## 실습 B · 자료형과 메모리 선택

### B01 · TTL이 사라지는 덮어쓰기 ^b01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 유효기간이 있는 값을 고칠 때 기한이 어떻게 되는지 정확히 안다. 기한 없는 캐시가 쌓일 위험 |
| 관련 장, 파일 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-10\|10장]], `standalone/cli/10-ttl.redis`, `10-which.redis`, `10-field.redis`, `10-lazy.redis`, `ch10.ExpireLate` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 일회용 컨테이너. `10-lazy`만 `DEBUG` 명령을 켠 서버 |
| 입력과 순서 | 없는 키의 `TTL`, `EX 120`으로 저장, 그냥 `SET`, `EXPIRE` 뒤 `KEEPTTL`, 지우기 |
| 기대의 근거 | `SET` 문서의 "이전 유효기간은 버려진다"와 `KEEPTTL` |
| 명령 | `./record.sh 3`, `python3 verify/verify.py B01` |
| 관측값 | -2, 양수(밀리초), -1, 양수, -2 / 기한 없던 키에 `KEEPTTL`은 -1 / `PX 400`의 `TTL`은 0 / 30만 개가 함께 끝난 뒤 다 치우는 데 4초 안쪽, 읽기는 처음부터 없음 |
| 판정 | **통과**. 밀리초 숫자는 매번 달라서 양수인지만 판정 |
| 한계와 다음 확인 | 치우는 데 걸리는 시간은 `hz`, CPU, 키 수에 따라 달라짐. 만료 알림의 때는 [[RD-7부_알림과_저장된_메시지#^rd-25\|25장]]에서 확인 |

### B02 · 같은 정보의 다섯 모양과 전환 경계 ^b02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 값의 크기만으로 메모리를 어림하지 않는다. 칸 하나가 전체의 모양을 바꿀 위험 |
| 관련 장, 파일 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-08\|08장]], `standalone/cli/08-encoding.redis`, `ch08.SameData`, `ch08.EmbedLimit` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 64비트 리눅스, 기본 설정 |
| 입력과 순서 | 만 곳을 JSON, Hash, 항목별 키, 64바이트와 65바이트 메모를 더한 Hash로 저장 |
| 기대의 근거 | `redis.conf`의 기본값 512개, 64바이트. 소스의 `kvobjSet` |
| 명령 | `./record.sh 3`, `python3 verify/verify.py B02` |
| 관측값 | 한 곳에 120, 123, 195, 185, 410바이트 / 필드 512개 4,128바이트 listpack, 513개 28,800바이트 hashtable / 지워도 hashtable / 다른 자료형 명령은 `WRONGTYPE`([[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04\|04장]]) |
| 판정 | **통과** |
| 한계와 다음 확인 | 바이트 수는 할당기와 버전에 따라 다름. 이름을 한글로 바꾸면 JSON과 Hash의 순위가 달라짐 |

### B03 · 최근 목록, 즐겨찾기, 순위 ^b03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 중복과 순서와 동점 규칙을 자료형이 정한다. 재전송으로 점수가 부풀 위험 |
| 관련 장, 파일 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05\|05장]], `standalone/cli/05-shapes.redis`, `05-tie.redis`, `05-recent.redis` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 일회용 컨테이너 |
| 입력과 순서 | S1, S2, S1을 넣기. 90, 120, 90점. U1에 40점 더하기를 두 번 |
| 기대의 근거 | List는 중복을 남기고 Set은 하나로 친다. 동점은 바이트 순서 |
| 명령 | `./record.sh 2`, `python3 verify/verify.py B03` |
| 관측값 | `LRANGE` S1, S2, S1 / `SCARD` 2 / 내림차순 U2 120, U3 90, U1 90 / 더한 뒤 1위 U1 130 / 한 번 더 온 뒤 170 |
| 판정 | **통과**. 재전송으로 170이 되는 것은 의도한 반례 |
| 한계와 다음 확인 | 원장과 맞추는 것은 [[RD-12부_공공자전거_서비스_통합_설계#^rd-46\|46장]]에서 확인 |

### B04 · 반경 검색과 대여 가능 여부 ^b04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 반경 150m에서 S1, S2만. 0대인 곳을 추천하거나 먼 후보를 숨길 위험 |
| 관련 장, 파일 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-06\|06장]], `standalone/cli/06-geo.redis`, `ch06.NearestAvailable` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2. 좌표는 연습용으로 만든 값 |
| 입력과 순서 | 세 곳을 넣고 검색, 남은 대수 확인, S2를 0대로 바꿔 다시 |
| 기대의 근거 | 위도 37.5도에서 경도 0.001도는 약 88m |
| 명령 | `./record.sh 2`, `python3 verify/verify.py B04` |
| 관측값 | S1 0.2071m, S2 88.3248m / 빌릴 수 있는 곳 S2 / S2까지 비면 먼저 자른 답은 빈 목록, 넓힌 답은 S3 883m |
| 판정 | **통과** |
| 한계와 다음 확인 | 도로와 강을 따르는 이동 거리는 확인하지 않음 |

### B05 · 비트맵과 HyperLogLog의 수와 메모리 ^b05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 정확한 수와 어림한 수를 구분. 어림한 수로 보상할 위험 |
| 관련 장, 파일 | [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]], `standalone/cli/07-count.redis`, `ch07.CountVisitors` |
| 환경, 실제로 돈 것 | Redis 8.2.13(기본 배포에 든 Bloom 모듈 포함) |
| 입력과 순서 | 비트 1, 5, 다시 1. 방문자 100명부터 100만 명까지, 간격 1과 800 |
| 기대의 근거 | 켜진 비트의 수를 손으로 셈. 문서의 표준 오차 0.81%와 12KB |
| 명령 | `./record.sh 2`, `python3 verify/verify.py B05` |
| 관측값 | `BITCOUNT` 2, `PFCOUNT` 2 / 100만 명에서 Set 38.5MB, Bitmap 128KB, HyperLogLog 14KB, 오차 +1.00% / 간격 800이면 Bitmap 10MB가 Set 5.3MB보다 큼 |
| 판정 | **통과**. Set과 Bitmap의 수는 모든 크기에서 정확 |
| 한계와 다음 확인 | 오차는 입력 한 벌의 결과. 다른 입력에서는 달라짐 |

### B06 · SCAN으로 훑기와 큰 키의 비용 ^b06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 있던 키를 빠뜨리지 않고 훑는다. 빈 답을 끝으로 읽거나 큰 키 하나가 서버를 세울 위험 |
| 관련 장, 파일 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-09\|09장]], [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-03\|03장]], `standalone/cli/09-scan.redis`, `ch09.ScanWhole`, `ch09.BigOrSmall`, `ch03.SlowNeighbor` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 일회용 컨테이너. 키 21,000개 |
| 입력과 순서 | 고정한 1,000개를 끝까지 훑기. 훑는 동안 500개는 지우고 500개는 넣기 |
| 기대의 근거 | `SCAN` 문서의 약속(내내 있던 원소는 반드시 나옴, 겹칠 수 있음) |
| 명령 | `./record.sh 3`, `python3 verify/verify.py B06` |
| 관측값 | 조용할 때 209번 불러 1,000개, 빈 답 4번, 빠짐 0 / 바뀌는 동안 내내 있던 500개는 빠짐 0, 지운 것 46개와 넣은 것 461개가 나옴 / 10만 칸 Hash를 `DEL`하는 데 12ms쯤 |
| 판정 | **통과**. 내내 있던 키만 판정하고, 바뀐 키의 수는 기록만 함 |
| 한계와 다음 확인 | 겹쳐 나온 키는 이번에 없었지만 약속은 아님. `DEL`과 `UNLINK`의 차이는 [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-03\|03장]] |

## 실습 C · 원자성과 락과 멱등

### C01 · 파이프라인과 두 가지 MULTI 오류 ^c01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 왕복을 줄이는 것과 끼어들기를 막는 것을 구분한다. 부분 실패를 성공으로 적을 위험 |
| 관련 장, 파일 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-12\|12장]], [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]], `standalone/cli/12-pipe.redis`, `13-multi.redis`, `13-see.redis`, `ch12.RoundTrips`, `ch12.CutIn`, `ch12.LostReplies`, `ch13.MoveBike` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2, MySQL 8.4.13. 왕복 2ms는 실습의 가짜 길 |
| 입력과 순서 | 글자에 더하기를 가운데 둔 묶음, 인자를 빠뜨린 묶음. 천 개 더하기 도중 연결 끊기 |
| 기대의 근거 | 문서의 "실행 뒤의 오류는 나머지를 막지 않는다", "줄 세우기 오류는 전체를 버린다" |
| 명령 | `./record.sh 4`, `python3 verify/verify.py C01` |
| 관측값 | 첫 묶음 1, HELD, 1 / 둘째 묶음 `EXECABORT`, 키 없음 / 파이프라인 2만 개 안에서 값이 여러 가지로 보이고 `MULTI`에서는 한 가지 / 답 351개, 실행 1,000개 |
| 판정 | **통과** |
| 한계와 다음 확인 | 파이프라인에 남이 끼어든 횟수는 매번 달라 1보다 큰지만 봄. 진짜 네트워크의 흔들림은 확인하지 않음 |

### C02 · WATCH 충돌과 무충돌 ^c02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 내가 읽은 뒤 바뀐 값을 덮지 않는다. 지켜보기가 연결에 붙는 것을 모르고 쓸 위험 |
| 관련 장, 파일 | [[RD-4부_여러_명령을_정확하게_실행하기#^rd-14\|14장]], `standalone/cli/14-watch.redis`, `14-empty.redis`, `14-broken.redis`, `ch14.Retry`, `ch14.SharedLink` |
| 환경, 실제로 돈 것 | Redis 8.2.13. 연결 두 개를 따로 유지 |
| 입력과 순서 | A가 지켜보고 읽은 뒤 B가 8로 바꾸기. B 없이 한 번 더. 1~64명이 함께 고치기 |
| 기대의 근거 | `WATCH` 문서의 조건부 `EXEC` |
| 명령 | `./record.sh 4`, `python3 verify/verify.py C02` |
| 관측값 | 충돌하면 `(nil)`과 8, 충돌이 없으면 9 / 빈 묶음은 빈 배열 / 고친 수 + 포기한 수 = 요청 수 / 연결을 나눠 쓰면 남의 저장이 취소에 휩쓸림 |
| 판정 | **통과** |
| 한계와 다음 확인 | 충돌 횟수는 컴퓨터와 때에 따라 달라짐. 판단에 오래 걸리는 업무에서는 더 늘어남 |

### C03 · 10초에 세 번, 거절은 기한을 늘리지 않음 ^c03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 한 창에서 세 번만 허용한다. 거절당한 사람의 기한이 늘거나 남의 한도와 섞이지 않는다 |
| 관련 장, 파일 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-20\|20장]], `standalone/scripts/quota.lua`, `cli/20-quota`, `ch20/Quota40.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, redis-cli와 Lettuce 7.5.2 |
| 입력과 순서 | 다섯 번 차례로, 10초 뒤 한 번. 따로 40번을 한꺼번에. 다른 사용자와 다른 지역 |
| 기대의 근거 | 판단과 증가와 기한이 스크립트 하나. 창의 끝은 `PEXPIRETIME`으로 견줌 |
| 명령 | `./record.sh 6`, `python3 verify/verify.py C03` |
| 관측값 | (1,1) (1,2) (1,3) (0,3) (0,3), 끝나는 시각 그대로, 새 창에서 (1,1). 40번 가운데 3번 허용, 37번 거절이고 같은 창 안. U2와 B 지역의 U1은 따로 (1,1) |
| 판정 | **통과**. 읽고 나서 더하는 코드는 같은 조건에서 37번을 허용 |
| 한계와 다음 확인 | 답을 잃고 다시 보낸 요청은 두 번 셈. 장애 전환으로 증가가 사라지는 것은 시험하지 않음 |

### C04 · 기한이 끝난 작업자의 해제 ^c04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 늦게 깬 A가 B의 임대를 지우지 않는다 |
| 관련 장, 파일 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-22\|22장]], `standalone/scripts/release.lua`, `cli/22-lease`, `ch22/Gap.java`, `ch22/Frozen.java`, `ch22/LostInFailover.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2, 따로 띄운 자바 프로세스, 복제본 하나 |
| 입력과 순서 | A 획득 1초, 만료, B 획득 `OK` 확인, A 해제, B 해제. 방법을 셋으로 바꿔 견줌 |
| 기대의 근거 | 이름이 같을 때만 지우는 스크립트 |
| 명령 | `./record.sh 6`, `python3 verify/verify.py C04` |
| 관측값 | 스크립트는 A에게 0, 주인은 owner-B 그대로, B에게 1. 그냥 지우거나 읽고 따로 지우면 B의 임대가 사라지고 C가 획득 |
| 판정 | **통과** |
| 한계와 다음 확인 | 임대가 막지 못하는 경우도 재현함. 1.3초 멈춘 A가 깨어나 B의 결과를 덮었고, 복제 전 장애 전환 뒤 둘 다 획득 |

### C05 · 42 다음에 온 41 ^c05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 임대를 잃은 작업자의 늦은 쓰기를 저장소가 거절한다 |
| 관련 장, 파일 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-23\|23장]], `ch23/Fence.java`, `ch23/NumberGoesBack.java` |
| 환경, 실제로 돈 것 | MySQL 8.4.13. 번호 발급 시험은 Redis 8.2.13 두 대 |
| 입력과 순서 | 마지막 번호 40인 행에 42로 저장, 41로 저장. 반대 순서도 |
| 기대의 근거 | `last_fence < 내 번호`일 때만 갱신 |
| 명령 | `./record.sh 6`, `python3 verify/verify.py C05` |
| 관측값 | 1행과 0행, 결과 `new·42`. 41이 먼저 오면 1행으로 지나가고 이어서 42가 덮음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 저장소가 큰 번호를 보기 전에는 못 막음. Redis가 발급한 번호는 복제 전 장애 전환으로 42가 두 번 나왔음 |

### C06 · 표시 직후와 커밋 직후의 죽음 ^c06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 어느 자리에서 죽어도 같은 요청이 처음 승인으로 모인다 |
| 관련 장, 파일 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]], `app/shared/java/lab/Approvals.java`, `ch21/Gate.java`, `ch21/Crash.java`, `ch21/SameTime.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, MySQL 8.4.13, `halt`로 없앤 자바 프로세스(종료 코드 137) |
| 입력과 순서 | 세 가지 구현을 두 자리에서 죽이고 같은 요청을 다시 보냄. 진행 중이라는 답이면 3초 뒤 한 번 더 |
| 기대의 근거 | 승인과 요청 번호가 한 트랜잭션. 고유 키가 최종 판정 |
| 명령 | `./record.sh 6`, `python3 verify/verify.py C06` |
| 관측값 | 원본이 판정하는 구현은 두 자리 모두 `409 IN_PROGRESS` 뒤 `201 R1 버전 8`, 승인 1건. 표시만 믿으면 승인 0건인데 "이미 처리", 끝나고 표시하면 내 자전거에 409 |
| 판정 | **통과** |
| 한계와 다음 확인 | DB가 커밋 도중 끊겨 결과를 모르는 경우는 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30\|30장]]과 [[RD-12부_공공자전거_서비스_통합_설계#^rd-44\|44장]]에서 다룸 |

## 실습 D · 알림과 메시지

### D01 · 끊긴 사이 나간 v9 ^d01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 구독자가 끊긴 동안의 소식을 놓쳐도 화면이 지금 상태로 돌아온다 |
| 관련 장, 파일 | [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]], `cli/24-gap.redis`, `cli/24-leave.redis`, `ch24/Resync.java`, `ch24/SlowListener.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2. 연결은 `CLIENT KILL`과 중간 다리를 끊어서 없앰 |
| 입력과 순서 | 구독 확인 → v8 발행 → 연결 끊음 → v9 발행 → 다시 구독 확인 → v10 발행 |
| 기대의 근거 | 공식 문서의 많아야 한 번 전달. 저장하지 않으니 다시 이어도 안 옴 |
| 명령 | `./record.sh 7`, `python3 verify/verify.py D01` |
| 관측값 | `PUBLISH`의 답 1, 0, 1. 받은 소식 v8과 v10. 다시 이을 때 원본을 읽으니 화면은 v9, 이어서 v10 |
| 판정 | **통과**. 구독 해제(`UNSUBSCRIBE`)는 연결이 남은 채 그 채널만 0이 되는 것을 따로 확인 |
| 한계와 다음 확인 | 선이 조용히 끊겨 양쪽이 모르는 경우는 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31\|31장]]에서 다룸. 클러스터의 전달 범위는 [[RD-10부_Redis_Cluster와_용량_확장#^rd-37\|37장]] |

### D02 · 만료 소식의 늦음과 빠짐 ^d02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 만료 소식이 늦거나 빠져도 요금이 한 번씩 붙는다 |
| 관련 장, 파일 | [[RD-7부_알림과_저장된_메시지#^rd-25\|25장]], `cli/25-expired.redis`, `ch25/LateNotice.java`, `events/ExpiryCharge.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13을 `notify-keyspace-events Ex`로 시작, MySQL 8.4.13 |
| 입력과 순서 | 같은 시각에 끝나는 키 1개, 10만 개, 40만 개. 따로 대여 10건이 끝나는 도중 두 서버를 0.4초 끔 |
| 기대의 근거 | 공식 문서의 "서버가 키를 지울 때 이벤트가 생긴다" |
| 명령 | `./record.sh 7`, `python3 verify/verify.py D02` |
| 관측값 | 마지막 소식이 각각 123ms, 941ms, 2,977ms 뒤. 소식으로 붙은 요금 6건, 훑어서 4건, 다시 훑으면 0건 |
| 판정 | **통과**. 요금 10건, 두 서버가 함께 받은 중복은 기본 키가 막음 |
| 한계와 다음 확인 | 늦는 시간은 컴퓨터와 키 수에 따라 달라 약속으로 쓸 수 없음. 클러스터의 구독 범위는 [[RD-10부_Redis_Cluster와_용량_확장#^rd-37\|37장]] |

### D03 · 읽은 직후 1건, 확인 뒤 0건, 본문 1건 ^d03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 읽음, 확인, 보존이 서로 다른 상태임을 관측한다 |
| 관련 장, 파일 | [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]], `cli/26-read.redis`, `cli/26-group.redis`, `cli/26-start.redis`, `ch26/ThreeWorkers.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 일회용 컨테이너 |
| 입력과 순서 | 그룹 만들기 → `1000-0` 넣기 → w1이 읽기 → 확인 → 길이 보기. 시작 자리 `$`와 `0`인 그룹도 비교 |
| 기대의 근거 | 공식 문서의 소비자 그룹과 확인 목록 설명 |
| 명령 | `./record.sh 7`, `python3 verify/verify.py D03` |
| 관측값 | 읽은 직후 확인 안 된 것 1건, 확인 뒤 0건, `XLEN` 1. `$` 그룹은 `1001-0`만, `0` 그룹은 둘 다 받음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 세 작업자가 3,000건을 나누면 겹침은 0건이지만 자전거별 순서는 334번 뒤집힘. 횟수는 매번 다름 |

### D04 · 죽은 w1의 일을 w2가 이어받기 ^d04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 처리 도중 작업자가 죽어도 지급이 빠지거나 겹치지 않는다 |
| 관련 장, 파일 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]], `cli/27-claim.redis`, `events/Takeover.java`, `events/StillAlive.java`, `events/Poison.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, MySQL 8.4.13, `halt`로 없앤 자바 프로세스(종료 코드 137) |
| 입력과 순서 | w1을 읽은 직후와 커밋 직후에 죽이고, 0.5초 뒤 w2가 0.3초 넘게 멈춘 것을 넘겨받음 |
| 기대의 근거 | 커밋 다음에 확인하는 순서와 원장의 고유 키 |
| 명령 | `./record.sh 7`, `python3 verify/verify.py D04` |
| 관측값 | 두 자리 모두 지급 1건, 잔액 1,200점, 확인 안 된 것 0건. 새것을 기다리는 w2에게는 아무것도 오지 않음 |
| 판정 | **통과**. 살아 있는 느린 w1과 겹쳐도 지급 1건. 깨진 메시지는 3번째 배달에서 격리 |
| 한계와 다음 확인 | Redis가 장애 전환으로 기록을 잃는 경우는 넘겨받기로 못 찾음. 대사가 필요(D05) |

### D05 · 확인 전에 본문이 잘림 ^d05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 본문이 사라진 메시지의 지급 누락을 찾아낸다 |
| 관련 장, 파일 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]], `cli/27-trim.redis`, `cli/27-keep.redis`, `events/Reconcile.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, MySQL 8.4.13 |
| 입력과 순서 | `1001-0`을 w1이 읽은 뒤 `XTRIM MAXLEN = 0`, w2가 넘겨받기, 원본의 반납과 원장을 건별로 견줌 |
| 기대의 근거 | 기본값 `KEEPREF`는 본문만 지우고 확인 목록의 번호를 남김 |
| 명령 | `./record.sh 7`, `python3 verify/verify.py D05` |
| 관측값 | 확인 안 된 것 1건에 본문 0건. `XAUTOCLAIM`은 빈 목록과 지워진 번호 `1001-0`을 주고 목록이 0건이 됨. 대사가 R2의 누락을 찾아 다시 지급 |
| 판정 | **통과**. 합계 400점이 같아도 R1 2건, R2 0건인 사례를 건별 비교로 찾음 |
| 한계와 다음 확인 | `ACKED`로 자르면 본문이 남지만, 멈춘 그룹이 있으면 메모리가 계속 늘어남 |

### D06 · 네 번 도착해도 1,200점 ^d06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 하나의 반납에는 200점을 한 번만 준다 |
| 관련 장, 파일 | [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]], `events/Rewards.java`, `events/SameReward.java` |
| 환경, 실제로 돈 것 | MySQL 8.4.13 |
| 입력과 순서 | E1·200점, 같은 E1·200점, 같은 반납의 E2·200점, E1·900점. 따로 작업자 20명이 같은 반납을 함께 처리 |
| 기대의 근거 | 수신 기록은 지역·소비자·이벤트 ID, 지급은 지역·대여·규칙이 고유 키 |
| 명령 | `./record.sh 7`, `python3 verify/verify.py D06` |
| 관측값 | 지급, 이미 받은 이벤트, 이미 준 보상, 본문 충돌로 격리. 인정한 이벤트 1, 1, 2, 2건, 지급 1건, 잔액 1,200점. 20명이 함께 해도 지급 1건 |
| 판정 | **통과** |
| 한계와 다음 확인 | MySQL은 고유 키가 겹쳐도 그 문장만 취소됨. PostgreSQL이라면 `ON CONFLICT DO NOTHING`을 써야 트랜잭션이 이어짐 |

## 실습 E · Java, Kotlin, Spring 연결

### E01 · 자바에서 넣고 CLI에서 확인 ^e01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 자바가 넣은 키와 값을 다른 프로그램도 읽고, 내 값일 때만 지운다 |
| 관련 장, 파일 | [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-28\|28장]], `app/roundtrip`, `ch28/FourShapes.java`, `ch28/Rolling.java`, `ch28/KotlinRead.kt` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Spring Data Redis 4.1.3, Lettuce 7.5.2, Jackson 3.1.8 |
| 입력과 순서 | A의 B17에 `8:HELD`, B의 B17에 `7:AVAILABLE`을 30초로 넣고 읽기. 옛값 7로 지우기, 지금 값 8로 지우기. 따로 직렬화 네 가지 |
| 기대의 근거 | 키와 값은 UTF-8 글자. 값이 같을 때만 지우는 Lua. 지역이 다르면 다른 키 |
| 명령 | `./record.sh 8`, `python3 verify/verify.py E01` |
| 관측값 | `read=[8:HELD, 7:AVAILABLE] ttl=positive delete=0,1`. CLI에서 B의 값만 남음. 기본 `RedisTemplate`의 키는 앞에 자바 직렬화 표시가 붙어 글자 키와 다름 |
| 판정 | **통과** |
| 한계와 다음 확인 | Lettuce 하나만 봄. Jedis나 다른 언어의 클라이언트로는 읽어 보지 않음 |

### E02 · 캐시 표시의 실제 동작 ^e02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 같은 조회는 원본을 한 번만 부르고, 지우기 실패가 드러난다 |
| 관련 장, 파일 | [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-29\|29장]], `ch29/WhyEveryTime.java`, `ch29/DefaultTraps.java`, `ch29/RedisDown.java`, `ch29/SyncTrue.java` |
| 환경, 실제로 돈 것 | Spring Boot 4.1.3, Redis 8.2.13. 앱과 Redis 사이에 끊을 수 있는 중계 프로그램 |
| 입력과 순서 | 같은 자전거를 같은 객체 안, 밖, 다른 빈에서 세 번. Redis를 끊은 채 읽기와 지우기, 그사이 재시작 |
| 기대의 근거 | 표시는 대리 객체를 거칠 때만 동작함. 실제 키는 `lab05:v2:bikes::{A:B17}`, 유효기간 30초 |
| 명령 | `./record.sh 8`, `python3 verify/verify.py E02` |
| 관측값 | 원본 3번, 1번, 0번. 기본 설정의 지우기는 실패해도 오류가 없고, 재시작하면 옛값이 남음. `immediateWrites()`를 켜면 오류가 드러남. `sync = true`만으로는 50명이 원본을 50번 부름 |
| 판정 | **통과** |
| 한계와 다음 확인 | 기본값은 버전에 따라 바뀔 수 있음. 여러 서버로 나눈 시험은 `sync`에서만 두 컨텍스트로 흉내 |

### E03 · 서버 안 캐시의 버전, 연결 세대, 원본 시각 ^e03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 서버 안 캐시가 되살린 옛값과 한도를 넘은 값을 내놓지 않는다 |
| 관련 장, 파일 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-19\|19장]], `standalone/LocalProbe.java`, `ch19/Levels.java`, `ch19/AgeAdds.java` |
| 환경, 실제로 돈 것 | Java 21 단일 파일 모형. 따로 Redis 8.2.13, Caffeine 3.2.4, MySQL 8.4.13로 두 서버를 한 프로세스 안에서 흉내 |
| 입력과 순서 | 8을 본 뒤 늦은 7, 다시 이은 뒤 옛 세대의 답, 원본을 2초에 읽은 값을 29초에 옮기고 31초와 32초에 읽기 |
| 기대의 근거 | 원본을 읽은 뒤 30초가 한도. 옮긴 시각은 기준이 아님 |
| 명령 | `./record.sh 5`, `python3 verify/verify.py E03` |
| 관측값 | `stale=false oldEpoch=false at31=HELD at32=MISS`. 구독이 끊긴 서버는 7을 보이다가 다시 이으며 비운 뒤 8 |
| 판정 | **통과** |
| 한계와 다음 확인 | 모형은 스레드와 네트워크를 증명하지 않음. 서버를 실제로 나눈 시험은 하지 않음 |

### E04 · DB는 커밋됐는데 Redis가 실패 ^e04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 승인은 원본에서 끝나고, 못 알린 일은 나중에 빠짐없이 알려진다 |
| 관련 장, 파일 | [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30\|30장]], `app/service`, `ch30/RolledBack.java`, `ch30/OutboxCrash.java` |
| 환경, 실제로 돈 것 | MySQL 8.4.13, Redis 8.2.13, 앱 프로세스를 강제 종료(137), Redis 컨테이너 일시 정지 |
| 입력과 순서 | 커밋 직후 앱 종료, Redis가 멈춘 동안 반납 v9와 승인 v10, 이미 알린 v8과 v9를 다시 알리기 |
| 기대의 근거 | 승인, 자전거 상태, Outbox 줄은 한 트랜잭션. 사본은 버전이 더 클 때만 바뀜 |
| 명령 | `./record.sh 8`, `python3 verify/verify.py E04` |
| 관측값 | 죽은 뒤 안 알린 일 1건, 새 앱이 알려 `8:HELD`. 멈춘 동안의 v9와 v10은 원본에서 성공, 돌아온 뒤 `10:HELD`. 옛것을 다시 알려도 `10:HELD` 유지 |
| 판정 | **통과** |
| 한계와 다음 확인 | 일꾼이 하나일 때만 봄. 여러 일꾼이 줄을 나눠 옮길 때의 순서는 버전이 지키지만 따로 재지 않음 |

### E05 · 오래된 표시와 동시 승인, 재전송 ^e05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 화면이 늦어도 자전거 한 버전에 승인은 하나다. 같은 요청은 처음 답을, 다른 지역은 거절을 받는다 |
| 관련 장, 파일 | [[RD-12부_공공자전거_서비스_통합_설계#^rd-45\|45장]], [[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]], `app/service`, `ch45/OneMorning.java`, `ch45/LostCommit.java`, `ch45/Rush.java`, `verify/ledger.sql` |
| 환경, 실제로 돈 것 | Redis 8.2.13, MySQL 8.4.13, Spring Boot 4.1.3 앱 서버 두 대(실제 HTTP), 사이에 답을 버리는 길 |
| 입력과 순서 | 옛값 7을 들고 멈춘 조회, U1(k1)과 U2(k2)의 겹친 승인, U1의 답 버리기, k1 재전송, k1로 B18 요청, B 지역 요청, 반납, 새 번호 k3, 옛 k1 재전송. 따로, 손님 200명이 자전거 20대에 5번씩, 답의 30% 버리기, Redis 1초 정지 |
| 기대의 근거 | 승인은 원본의 상태와 버전 조건, 요청 번호의 고유 키. 결과는 앱 코드를 쓰지 않는 SQL 여섯 개로 견줌 |
| 명령 | `./record.sh 12`, `python3 verify/verify.py E05` |
| 관측값 | k1은 201 R1 v8, k2는 409, k1 재전송은 201 R1 v8, k1로 B18은 409 `KEY_REUSED`(B18은 v7 그대로), B 지역은 403(v7 그대로), k3는 201 R2 v10, 그 뒤의 k1도 201 R1 v8. 몰아치기는 1,400번 요청에 승인 539건, 여섯 검사 모두 0 |
| 판정 | **통과** |
| 한계와 다음 확인 | 앱 서버 둘은 한 컴퓨터에 있음. 원본의 장애 조치 도중은 보지 않음 |

### E06 · 인기 키가 사라진 순간 100명 ^e06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 원본이 받는 조회를 줄이고, 원본이 아파도 끝없이 기다리지 않는다 |
| 관련 장, 파일 | [[RD-5부_캐시_설계와_데이터_정합성#^rd-18\|18장]], `ch18/SingleFlight.java`, `ch18/Stampede.java`, `ch18/LeaderFails.java` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Lettuce 7.5.2, Caffeine 3.2.4. 원본은 시간을 정해 둔 가짜 함수 |
| 입력과 순서 | 첫 원본 조회를 붙잡고 100명이 모두 도착한 뒤 풀기. 따로, 0.2초 뒤 실패하는 원본에 20명 |
| 기대의 근거 | 겹친 요청은 하나의 읽기를 나눠 가짐. 기다림은 정한 한도까지 |
| 명령 | `./record.sh 5`, `python3 verify/verify.py E06` |
| 관측값 | 원본 조회 100번, 1번, 서버 둘이면 2번, Redis 표시를 더하면 1번. 네 방법 모두 100명이 답을 받음(실패 0). 실패할 때는 Caffeine `get`이 20번에 4.0초, 실패를 나누면 1번에 0.2초, 한도 0.1초면 0.1초에 시간 초과 |
| 판정 | **통과** |
| 한계와 다음 확인 | 실제 DB의 부하가 아니라 횟수를 셈. 서버를 실제로 나누지 않음 |

## 실습 F · 저장, 복제, 클러스터, 운영

### F01 · RDB와 AOF를 따로 다시 켜기 ^f01

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 저장 방식마다 어디까지 남는지, 파일이 아니라 다시 켜서 확인한다 |
| 관련 장, 파일 | [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]], [[RD-9부_기록을_보존하고_복원하기#^rd-33\|33장]], `operations/p32_restart.py`, `p32_kill.py`, `p32_window.py`, `p32_broken.py`, `ch33.RestoreCheck` |
| 환경, 실제로 돈 것 | Redis 8.2.13. 컨테이너 하나 안의 서버 둘, 폴더가 따로 |
| 입력과 순서 | v1, (RDB만 `SAVE`), v2, 종료, 같은 폴더로 다시 켜기. 따로, 더하는 도중 `kill -9` |
| 기대의 근거 | RDB는 찍은 순간까지, `appendfsync always`의 AOF는 답한 쓰기까지. 실제 설정은 RDB 서버가 `appendonly no, save (없음)`, AOF 서버가 `appendonly yes, appendfsync always, save (없음)` |
| 명령 | `./record.sh 9`, `python3 verify/verify.py F01` |
| 관측값 | RDB만은 v1, AOF만은 v2. `kill -9` 뒤 잃은 수는 저장 안 함 16,268개, 중간에 한 번 찍은 RDB 7,500개, AOF 둘은 0개. everysec에서 디스크까지는 가운데값 0.57초, 최장 0.94초 |
| 판정 | **통과**. 값과 "0개"로 판정. 잃은 개수와 시간은 매번 다름 |
| 한계와 다음 확인 | 정전과 디스크 고장은 하지 않음. 정전의 유실은 fsync까지의 시간으로 짐작 |

### F02 · 메모리 한계와 축출 정책 ^f02

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 정책마다 거절과 축출을 구분하고, 잃으면 안 되는 키가 사라지는 것을 본다 |
| 관련 장, 파일 | [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]], `standalone/cli/11-refuse.redis`, `11-script.redis`, `11-memory.redis`, `ch11.MemoryFull`, `ch11.WhoSurvives`, `ch11.Fragmented` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 일회용 컨테이너. 한계는 시작할 때 쓰는 양 + 512KB |
| 입력과 순서 | 기한 없는 버전 키를 넣고, 16KB 사진 90장을 정책을 바꿔 가며 넣기 |
| 기대의 근거 | 문서의 정책 설명. `volatile-*`는 후보가 없으면 `noeviction`처럼 동작 |
| 명령 | `./record.sh 3`, `python3 verify/verify.py F02` |
| 관측값 | noeviction 66번 거절, 밀려남 0 / allkeys-lru 거절 0, 밀려남 68, 버전 키 사라짐 / volatile-lru는 기한이 없으면 66번 거절, 있으면 67개 밀려나고 버전 키 남음 / 만료는 모두 0 |
| 판정 | **통과**. 거절과 축출 수의 합이 아니라 어느 쪽이 0인지로 판정 |
| 한계와 다음 확인 | 어느 사진이 밀려나는지는 매번 다름. 실제 트래픽의 적중률은 확인하지 않음 |

### F03 · 복제와 Sentinel ^f03

| 항목 | 내용 |
|---|---|
| 요구와 위험 | `WAIT`의 답, 복제본의 값, 바뀐 주소, 옛 값과 새 쓰기를 따로 확인한다 |
| 관련 장, 파일 | [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]], [[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]], `operations/p34_wait.py`, `p34_two.py`, `ch34.ReadYourWrite`, `ch35.Failover`, `ch35.StuckLink`, `ch35.OldPrimary` |
| 환경, 실제로 돈 것 | Redis 8.2.13 주 1, 복제본 1~2, Sentinel 3. 앱은 Spring Data Redis 4.1.3, Lettuce 7.5.2. 모두 한 컴퓨터 |
| 입력과 순서 | 복제본을 멈추고 쓰기와 `WAIT`, 주 노드 강제 종료, 주 노드 얼리기와 풀기 |
| 기대의 근거 | 비동기 복제와 과반 투표의 문서 설명. `WAIT`는 쓰기를 취소하지 않음 |
| 명령 | `./record.sh 9`, `python3 verify/verify.py F03` |
| 관측값 | 멈춘 복제본에서 `WAIT`의 답 0, 값은 주 노드에 있음. 종료 때 승격 2.3초, 앱의 첫 성공 3.0초, 옛 값 `8:HELD`와 새 쓰기 확인. 얼렸을 때는 Sentinel이 옮긴 뒤에도 기본 설정의 앱이 15초 넘게 실패, `readFrom`을 정하면 6.6초 |
| 판정 | **통과**. 주소가 바뀌었는지, 옛 값이 있는지, 새 쓰기가 되는지를 따로 판정 |
| 한계와 다음 확인 | 장비 전체, 가용 영역, 네트워크 갈라짐은 하지 않음. 이번 종료에서 유실은 0건이었지만, 유실이 없다는 보장은 아님 |

### F04 · 세 주 노드의 슬롯과 돌려보내기 ^f04

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 네 키의 슬롯, 같은 슬롯의 스크립트, 거절과 돌려보내는 답을 실제로 확인한다 |
| 관련 장, 파일 | [[RD-10부_Redis_Cluster와_용량_확장#^rd-37\|37장]], [[RD-10부_Redis_Cluster와_용량_확장#^rd-38\|38장]], `operations/p37_tag.py`, `p38_move.py`, `ch37.SplitRead`, `ch38.CountWhileMoving` |
| 환경, 실제로 돈 것 | Redis 8.2.13 주 노드 셋(복제본 없음), 이어받기 실험만 복제본을 하나씩 더함. Lettuce 7.5.2. 한 컴퓨터 |
| 입력과 순서 | `CLUSTER KEYSLOT` 넷, `guard.lua`를 seed 7, fill 7, advance 8, fill 7 차례로, 슬롯이 다른 `MGET`, 맡지 않은 노드에 `GET`, 슬롯 15526 옮기기 |
| 기대의 근거 | 클러스터 명세의 해시 태그 규칙과 돌려보내기 규칙 |
| 명령 | `./record.sh 10`, `python3 verify/verify.py F04` |
| 관측값 | 슬롯 15526, 15526, 4724, 3401. 스크립트의 마지막 답은 `STALE`. 다른 슬롯은 `CROSSSLOT`, 맡지 않은 노드는 `MOVED 15526`, 옮기는 중에는 `ASK`와 `TRYAGAIN`, `ASKING` 뒤에는 `"8"`. 옮기는 동안의 `INCR`은 답을 받은 수와 저장된 수가 같음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 장비를 나누지 않음. 키가 많은 슬롯을 옮길 때의 지연은 39장에서 큰 키로만 확인 |

### F05 · 적중률과 원본 부하 ^f05

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 65%, 80%, 93%와 5배의 분모를 설명하고, 키 하나와 지도 화면을 구분한다 |
| 관련 장, 파일 | [[RD-11부_관측과_성능과_보호와_운영#^rd-41\|41장]], [[RD-11부_관측과_성능과_보호와_운영#^rd-42\|42장]], `ch41.TwoFloors`, `ch41.MapOf40`, `ch41.ThreeShapes` |
| 환경, 실제로 돈 것 | Redis 8.2.13, Caffeine 3.2.4, Lettuce 7.5.2, MySQL 8.4.13. 한 컴퓨터 |
| 입력과 순서 | 대여소 10,000곳을 한 번씩. L1에 6,500곳, Redis에 나머지 가운데 2,800곳. 지도는 화면 20,000개가 키 40개씩 |
| 기대의 근거 | 적중 수는 Caffeine의 통계와 `keyspace_hits`의 늘어난 만큼, 원본은 실제 SQL 실행 수 |
| 명령 | `./record.sh 11`, `python3 verify/verify.py F05` |
| 관측값 | L1 6,500/10,000, Redis 2,800/3,500, DB 700. Redis를 건너뛰면 DB 3,500번으로 5배. 키마다 따로 95%면 화면의 12.8%만 통째로 적중(계산 12.85%), 함께 만료되면 95.0% |
| 판정 | **통과** |
| 한계와 다음 확인 | 인기의 모양과 만료의 겹침은 가정한 것. 실제 서비스의 적중률은 아님 |

### F06 · 최소 권한과 데이터 범위 ^f06

| 항목 | 내용 |
|---|---|
| 요구와 위험 | 허용 한 건과 금지 두 건을 검증하고, 새 연결과 백업의 접근 범위를 확인한다 |
| 관련 장, 파일 | [[RD-11부_관측과_성능과_보호와_운영#^rd-43\|43장]], `operations/p43_acl.py`, `p43_change.py`, `p43_backup.py` |
| 환경, 실제로 돈 것 | Redis 8.2.13, 일회용 컨테이너. 비밀값은 실행할 때 무작위로 만들고 출력에서 가림 |
| 입력과 순서 | `~lab05:{A:* resetchannels -@all +get`인 `region-a`로 A/B17 읽기, A/B17 쓰기, B/B17 읽기 |
| 기대의 근거 | 서버의 답과 `ACL LOG`의 거절 까닭 |
| 명령 | `./record.sh 11`, `python3 verify/verify.py F06` |
| 관측값 | 읽기는 `AVAILABLE`, 쓰기는 명령 때문에, B 읽기는 키 때문에 `NOPERM`. 비밀값을 바꾸거나 계정을 꺼도 들어와 있던 연결은 계속 읽었고, `CLIENT KILL USER` 뒤에 끊김. 새 연결은 옛 비밀값을 거절. 백업으로 켠 다른 서버에서는 모든 키를 읽을 수 있었음 |
| 판정 | **통과** |
| 한계와 다음 확인 | 관리형 Redis의 접근 제어와 백업 암호화는 확인하지 않음 |

## 새 폴더에서 처음부터 다시 돌렸어요 ^vf-again

**결론은 하나도 뒤집히지 않았어요.** 실습 폴더만 새로 복사하고, 빌드한 것과 기록을 비운 뒤 1부부터 다시 돌렸어요(2026-12-24, 38분 37초).

| 견준 것 | 결과 |
|---|---|
| 시나리오 36개 | 새 기록으로도 **36개 모두 통과** |
| 기록 274개 | 185개는 시각과 포트를 빼면 글자까지 같음. 89개는 걸린 시간, 만들어진 번호, 나온 순서, 겹친 횟수가 다름 |
| 돌리다 실패한 것 | 하나. 명령어 사전 검사는 옆에 사전 노트가 있어야 하는데 실습 폴더만 복사했어요. 이제 까닭을 말하고 멈추고, 노트를 놓으니 통과했어요 |

방향은 같아도 크기가 크게 달라진 값이 있어요. 본문의 숫자를 외우지 말아야 하는 까닭이에요.

| 잰 것 | 책의 실행 | 다시 돌린 실행 | 그대로인 결론 |
|---|---|---|---|
| 고치고 지울 때 옛값이 남은 자전거, 300대 가운데 ([[RD-5부_캐시_설계와_데이터_정합성#^rd-17\|17장]]) | 71대 | 109대 | 버전을 견주면 0대 |
| 만료 소식만 듣고 붙인 요금, 10건 가운데 ([[RD-7부_알림과_저장된_메시지#^rd-25\|25장]]) | 6건 | 8건 | 원본을 훑어야 10건 |
| 연결 하나에서 `always`가 느린 정도 ([[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]]) | 5배 가까이 | 18배 | 연결이 많으면 차이가 줄어요 |
| `kill -9` 뒤 중간 RDB가 잃은 쓰기 ([[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]]) | 7,500개 | 16,262개 | AOF 둘은 0개 |
| 주 노드가 바뀌는 3초 동안 앱의 실패 ([[RD-9부_기록을_보존하고_복원하기#^rd-35\|35장]]) | 9번 | 112번 | 성공이라 답하고 사라진 쓰기 0건 |

**아직 확인하지 못한 것**이에요. 여러분의 환경에서 `./record.sh`와 `verify.py`로 다시 볼 수 있어요.

- Windows, Mac, ARM 컴퓨터. 모두 리눅스(x86) 한 대에서 돌렸어요.
- 서버와 네트워크가 떨어진 환경, 가용 영역 장애, 관리형 Redis.
- 이미지와 라이브러리를 처음부터 내려받는 과정. 이 컴퓨터에는 받아 둔 것이 있었어요.

## 참고자료 ^vf-refs

<!-- 참고자료: _설계문서/도구/refs.py가 만들어요 -->

본문이 근거로 든 바깥 글 95개예요. 뒤의 숫자는 그 글을 쓴 장이에요.

> [!note]- Redis 설명 32개
> - [ACL](https://redis.io/docs/latest/operate/oss_and_stack/management/security/acl/) [[RD-11부_관측과_성능과_보호와_운영#^rd-43|43장]]
> - [Bloom filter](https://redis.io/docs/latest/develop/data-types/probabilistic/bloom-filter/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07|07장]]
> - [Client handling](https://redis.io/docs/latest/develop/reference/clients/) [[RD-7부_알림과_저장된_메시지#^rd-24|24장]]
> - [Client-side caching reference](https://redis.io/docs/latest/develop/reference/client-side-caching/) [[RD-5부_캐시_설계와_데이터_정합성#^rd-19|19장]]
> - [Client-side caching](https://redis.io/docs/latest/develop/clients/client-side-caching/) [[RD-12부_공공자전거_서비스_통합_설계#^rd-44|44장]]
> - [Diagnosing latency issues](https://redis.io/docs/latest/operate/oss_and_stack/management/optimization/latency/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-03|03장]], [[RD-11부_관측과_성능과_보호와_운영#^rd-40|40장]]
> - [Distributed Locks with Redis](https://redis.io/docs/latest/develop/clients/patterns/distributed-locks/) [[RD-6부_카운터와_멱등성과_분산_락#^rd-22|22장]], [[RD-6부_카운터와_멱등성과_분산_락#^rd-23|23장]]
> - [Functions](https://redis.io/docs/latest/develop/programmability/functions-intro/) [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15|15장]]
> - [High availability with Redis Sentinel](https://redis.io/docs/latest/operate/oss_and_stack/management/sentinel/) [[RD-9부_기록을_보존하고_복원하기#^rd-35|35장]]
> - [HyperLogLog](https://redis.io/docs/latest/develop/data-types/probabilistic/hyperloglogs/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07|07장]]
> - [Key eviction](https://redis.io/docs/latest/develop/reference/eviction/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-11|11장]], [[RD-5부_캐시_설계와_데이터_정합성#^rd-16|16장]]
> - [Keys and values](https://redis.io/docs/latest/develop/using-commands/keyspace/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-09|09장]]
> - [Keyspace notifications](https://redis.io/docs/latest/develop/pubsub/keyspace-notifications/) [[RD-7부_알림과_저장된_메시지#^rd-25|25장]]
> - [Latency monitoring](https://redis.io/docs/latest/operate/oss_and_stack/management/optimization/latency-monitor/) [[RD-11부_관측과_성능과_보호와_운영#^rd-40|40장]]
> - [Lua API reference](https://redis.io/docs/latest/develop/programmability/lua-api/) [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15|15장]]
> - [Memory optimization](https://redis.io/docs/latest/operate/oss_and_stack/management/optimization/memory-optimization/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-08|08장]], [[RD-3부_키_설계와_실제_메모리_사용#^rd-09|09장]], [[RD-3부_키_설계와_실제_메모리_사용#^rd-11|11장]]
> - [Multi-key operations](https://redis.io/docs/latest/develop/using-commands/multi-key-operations/) [[RD-10부_Redis_Cluster와_용량_확장#^rd-37|37장]]
> - [Persistence](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-01|01장]], [[RD-9부_기록을_보존하고_복원하기#^rd-32|32장]], [[RD-9부_기록을_보존하고_복원하기#^rd-33|33장]]
> - [Pipelining](https://redis.io/docs/latest/develop/using-commands/pipelining/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02|02장]], [[RD-4부_여러_명령을_정확하게_실행하기#^rd-12|12장]]
> - [Pub/Sub](https://redis.io/docs/latest/develop/pubsub/) [[RD-5부_캐시_설계와_데이터_정합성#^rd-19|19장]], [[RD-7부_알림과_저장된_메시지#^rd-24|24장]]
> - [Redis cluster specification](https://redis.io/docs/latest/operate/oss_and_stack/reference/cluster-spec/) [[RD-10부_Redis_Cluster와_용량_확장#^rd-36|36장]], [[RD-10부_Redis_Cluster와_용량_확장#^rd-37|37장]], [[RD-10부_Redis_Cluster와_용량_확장#^rd-38|38장]], [[RD-12부_공공자전거_서비스_통합_설계#^rd-47|47장]]
> - [Redis replication](https://redis.io/docs/latest/operate/oss_and_stack/management/replication/) [[RD-9부_기록을_보존하고_복원하기#^rd-34|34장]]
> - [Redis security](https://redis.io/docs/latest/operate/oss_and_stack/management/security/) [[RD-11부_관측과_성능과_보호와_운영#^rd-43|43장]]
> - [redis-cli](https://redis.io/docs/latest/develop/tools/cli/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02|02장]]
> - [RESP 명세](https://redis.io/docs/latest/develop/reference/protocol-spec/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-02|02장]]
> - [Scale with Redis Cluster](https://redis.io/docs/latest/operate/oss_and_stack/management/scaling/) [[RD-10부_Redis_Cluster와_용량_확장#^rd-36|36장]], [[RD-10부_Redis_Cluster와_용량_확장#^rd-39|39장]]
> - [Scripting with Lua](https://redis.io/docs/latest/develop/programmability/eval-intro/) [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15|15장]], [[RD-5부_캐시_설계와_데이터_정합성#^rd-17|17장]]
> - [Sorted sets](https://redis.io/docs/latest/develop/data-types/sorted-sets/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05|05장]]
> - [Streams](https://redis.io/docs/latest/develop/data-types/streams/) [[RD-7부_알림과_저장된_메시지#^rd-26|26장]], [[RD-7부_알림과_저장된_메시지#^rd-27|27장]]
> - [Strings](https://redis.io/docs/latest/develop/data-types/strings/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04|04장]]
> - [TLS](https://redis.io/docs/latest/operate/oss_and_stack/management/security/encryption/) [[RD-11부_관측과_성능과_보호와_운영#^rd-43|43장]]
> - [Transactions](https://redis.io/docs/latest/develop/using-commands/transactions/) [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13|13장]], [[RD-4부_여러_명령을_정확하게_실행하기#^rd-14|14장]]

> [!note]- Redis 명령 34개
> - [ACL SETUSER](https://redis.io/docs/latest/commands/acl-setuser/) [[RD-11부_관측과_성능과_보호와_운영#^rd-43|43장]]
> - [CLUSTER SLOT STATS](https://redis.io/docs/latest/commands/cluster-slot-stats/) [[RD-10부_Redis_Cluster와_용량_확장#^rd-39|39장]]
> - [DEL](https://redis.io/docs/latest/commands/del/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-00|00장]]
> - [EXPIRE](https://redis.io/docs/latest/commands/expire/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-10|10장]], [[RD-6부_카운터와_멱등성과_분산_락#^rd-20|20장]], [[RD-7부_알림과_저장된_메시지#^rd-25|25장]]
> - [GEOADD](https://redis.io/docs/latest/commands/geoadd/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-06|06장]]
> - [GEOSEARCH](https://redis.io/docs/latest/commands/geosearch/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-06|06장]], [[RD-12부_공공자전거_서비스_통합_설계#^rd-44|44장]]
> - [HEXPIRE](https://redis.io/docs/latest/commands/hexpire/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-10|10장]]
> - [HINCRBY](https://redis.io/docs/latest/commands/hincrby/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04|04장]], [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-28|28장]]
> - [HSET](https://redis.io/docs/latest/commands/hset/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04|04장]]
> - [HSETEX](https://redis.io/docs/latest/commands/hsetex/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-10|10장]]
> - [INCR](https://redis.io/docs/latest/commands/incr/) [[RD-6부_카운터와_멱등성과_분산_락#^rd-20|20장]]
> - [INCREX](https://redis.io/docs/latest/commands/increx/) [[RD-6부_카운터와_멱등성과_분산_락#^rd-20|20장]]
> - [INFO](https://redis.io/docs/latest/commands/info/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-01|01장]], [[RD-3부_키_설계와_실제_메모리_사용#^rd-11|11장]], [[RD-11부_관측과_성능과_보호와_운영#^rd-41|41장]]
> - [MGET](https://redis.io/docs/latest/commands/mget/) [[RD-5부_캐시_설계와_데이터_정합성#^rd-17|17장]], [[RD-12부_공공자전거_서비스_통합_설계#^rd-44|44장]]
> - [OBJECT ENCODING](https://redis.io/docs/latest/commands/object-encoding/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-08|08장]]
> - [OBJECT IDLETIME](https://redis.io/docs/latest/commands/object-idletime/) [[RD-12부_공공자전거_서비스_통합_설계#^rd-47|47장]]
> - [PFCOUNT](https://redis.io/docs/latest/commands/pfcount/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07|07장]]
> - [PTTL](https://redis.io/docs/latest/commands/pttl/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-00|00장]]
> - [SCAN](https://redis.io/docs/latest/commands/scan/) [[RD-3부_키_설계와_실제_메모리_사용#^rd-09|09장]]
> - [SET](https://redis.io/docs/latest/commands/set/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-00|00장]], [[RD-3부_키_설계와_실제_메모리_사용#^rd-10|10장]], [[RD-5부_캐시_설계와_데이터_정합성#^rd-18|18장]], [[RD-6부_카운터와_멱등성과_분산_락#^rd-21|21장]]
> - [SETBIT](https://redis.io/docs/latest/commands/setbit/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07|07장]]
> - [SLOWLOG GET](https://redis.io/docs/latest/commands/slowlog-get/) [[RD-11부_관측과_성능과_보호와_운영#^rd-40|40장]]
> - [UNLINK](https://redis.io/docs/latest/commands/unlink/) [[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-03|03장]]
> - [WAIT](https://redis.io/docs/latest/commands/wait/) [[RD-9부_기록을_보존하고_복원하기#^rd-34|34장]]
> - [WAITAOF](https://redis.io/docs/latest/commands/waitaof/) [[RD-9부_기록을_보존하고_복원하기#^rd-32|32장]], [[RD-9부_기록을_보존하고_복원하기#^rd-34|34장]]
> - [XACKDEL](https://redis.io/docs/latest/commands/xackdel/) [[RD-7부_알림과_저장된_메시지#^rd-27|27장]]
> - [XAUTOCLAIM](https://redis.io/docs/latest/commands/xautoclaim/) [[RD-7부_알림과_저장된_메시지#^rd-27|27장]]
> - [XCLAIM](https://redis.io/docs/latest/commands/xclaim/) [[RD-12부_공공자전거_서비스_통합_설계#^rd-46|46장]]
> - [XGROUP CREATE](https://redis.io/docs/latest/commands/xgroup-create/) [[RD-7부_알림과_저장된_메시지#^rd-26|26장]]
> - [XINFO GROUPS](https://redis.io/docs/latest/commands/xinfo-groups/) [[RD-12부_공공자전거_서비스_통합_설계#^rd-46|46장]]
> - [XREADGROUP](https://redis.io/docs/latest/commands/xreadgroup/) [[RD-7부_알림과_저장된_메시지#^rd-26|26장]]
> - [XTRIM](https://redis.io/docs/latest/commands/xtrim/) [[RD-7부_알림과_저장된_메시지#^rd-27|27장]]
> - [ZADD](https://redis.io/docs/latest/commands/zadd/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05|05장]]
> - [ZRANGE](https://redis.io/docs/latest/commands/zrange/) [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-05|05장]]

> [!note]- 드라이버와 Spring 19개
> - [Caffeine, Population](https://github.com/ben-manes/caffeine/wiki/Population) [[RD-5부_캐시_설계와_데이터_정합성#^rd-18|18장]]
> - [Caffeine, Refresh](https://github.com/ben-manes/caffeine/wiki/Refresh) [[RD-5부_캐시_설계와_데이터_정합성#^rd-16|16장]]
> - [Client Options](https://redis.github.io/lettuce/advanced-usage/client-options/) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]], [[RD-10부_Redis_Cluster와_용량_확장#^rd-38|38장]]
> - [HikariCP README](https://github.com/brettwooldridge/HikariCP) [[RD-12부_공공자전거_서비스_통합_설계#^rd-45|45장]]
> - [Lettuce 연결 문서](https://github.com/redis/lettuce/blob/main/docs/user-guide/connecting-redis.md) [[RD-11부_관측과_성능과_보호와_운영#^rd-42|42장]]
> - [Lettuce, Command Execution Reliability](https://redis.github.io/lettuce/advanced-usage/command-execution-reliability/) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]]
> - [Lettuce, Connection Pooling](https://redis.github.io/lettuce/advanced-usage/connection-pooling/) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]]
> - [Lettuce, Connection thread-safety](https://redis.github.io/lettuce/user-guide/connecting-redis/) [[RD-4부_여러_명령을_정확하게_실행하기#^rd-14|14장]]
> - [Lettuce, Pipelining and command flushing](https://redis.github.io/lettuce/advanced-usage/pipelining/) [[RD-4부_여러_명령을_정확하게_실행하기#^rd-12|12장]]
> - [Lettuce, Transactions](https://redis.github.io/lettuce/user-guide/transactions-multi/) [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13|13장]]
> - [Redisson, Locks and synchronizers](https://redisson.pro/docs/data-and-services/locks-and-synchronizers/) [[RD-6부_카운터와_멱등성과_분산_락#^rd-22|22장]]
> - [Resilience4j CircuitBreaker](https://resilience4j.readme.io/docs/circuitbreaker) [[RD-11부_관측과_성능과_보호와_운영#^rd-42|42장]]
> - [Spring Data Redis, Drivers](https://docs.spring.io/spring-data/redis/reference/redis/drivers.html) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]], [[RD-9부_기록을_보존하고_복원하기#^rd-35|35장]]
> - [Spring Data Redis, Redis Cache](https://docs.spring.io/spring-data/redis/reference/redis/redis-cache.html) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-29|29장]]
> - [Spring Data Redis, Redis Transactions](https://docs.spring.io/spring-data/redis/reference/redis/transactions.html) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30|30장]]
> - [Spring Data Redis, Working with Objects through RedisTemplate](https://docs.spring.io/spring-data/redis/reference/redis/template.html) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-28|28장]]
> - [Spring Framework, Declarative Annotation-based Caching](https://docs.spring.io/spring-framework/reference/integration/cache/annotations.html) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-29|29장]]
> - [Spring Framework, Transaction-bound Events](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30|30장]]
> - [Spring의 @Scheduled](https://docs.spring.io/spring-framework/reference/integration/scheduling.html) [[RD-12부_공공자전거_서비스_통합_설계#^rd-46|46장]]

> [!note]- DB, 메시지, 표준, 글 10개
> - [antirez, Is Redlock safe?](http://antirez.com/news/101) [[RD-6부_카운터와_멱등성과_분산_락#^rd-23|23장]]
> - [Apache Kafka, Design](https://kafka.apache.org/documentation/) [[RD-7부_알림과_저장된_메시지#^rd-27|27장]]
> - [Documenting Architecture Decisions](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions) [[RD-12부_공공자전거_서비스_통합_설계#^rd-47|47장]]
> - [Google SRE 책 21장](https://sre.google/sre-book/handling-overload/) [[RD-11부_관측과_성능과_보호와_운영#^rd-42|42장]]
> - [Idempotency-Key](https://datatracker.ietf.org/doc/draft-ietf-httpapi-idempotency-key-header/) [[RD-12부_공공자전거_서비스_통합_설계#^rd-45|45장]]
> - [Martin Kleppmann, How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) [[RD-6부_카운터와_멱등성과_분산_락#^rd-23|23장]]
> - [MySQL 8.4, Unique Indexes](https://dev.mysql.com/doc/refman/8.4/en/create-index.html) [[RD-6부_카운터와_멱등성과_분산_락#^rd-21|21장]]
> - [OpenJDK, JEP 491](https://openjdk.org/jeps/491) [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]]
> - [OWASP IDOR 막기](https://cheatsheetseries.owasp.org/cheatsheets/Insecure_Direct_Object_Reference_Prevention_Cheat_Sheet.html) [[RD-11부_관측과_성능과_보호와_운영#^rd-43|43장]]
> - [wrk2의 설명](https://github.com/giltene/wrk2) [[RD-11부_관측과_성능과_보호와_운영#^rd-40|40장]]
