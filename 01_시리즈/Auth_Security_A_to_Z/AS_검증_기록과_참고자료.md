---
tags: [java, spring, security]
---
# 인증·인가 & 보안 검증 기록과 참고자료 ^vf-top

[[AS_학습_로드맵|학습 로드맵]] · 카드마다의 자세한 기록: [[AS_실습_과제와_기록|실습 과제와 기록]]

**이 책의 결과는 모두 로컬에서 새로 돌려 얻었어요. 진짜 카카오, 네이버, 구글, PASS와 이어 본 것은 하나도 없어요. 어디까지가 진짜였는지를 여기에 모았어요.**

![[as-a7_증거의_계단.svg]]

- **통과**는 "적어 둔 기준과 본 것이 맞았다"는 뜻이에요. 운영해도 안전하다는 뜻이 아니에요.
- 예상이 틀린 과제도 통과예요. **틀린 까닭까지 확인했을 때만** 그렇게 적었어요.
- **확인하지 못한 것**에는 어떻게 확인하면 되는지를 함께 적었어요.

## 모든 기록에 공통인 것 ^vf-env

| 항목 | 내용 |
|---|---|
| 날짜와 컴퓨터 | 2026-12-25. 리눅스(x86_64, Ubuntu 24.04) 한 대, CPU 4개, 메모리 15GB |
| 자바와 빌드 | OpenJDK 21.0.13.1, Maven 3.9.11 |
| 스프링 | Spring Boot 4.1.3, Spring Framework 7.0.11, Spring Security 7.1.3(인가 서버 포함), Tomcat 11.0.27 |
| 토큰과 암호 | Nimbus JOSE JWT 10.9.1, Bouncy Castle 1.82, webauthn4j 0.31.10 |
| 저장소와 길목 | H2 2.4.240, PostgreSQL 17.12, Redis 8.2, nginx 1.29 |
| 그 밖 | Python 3.12.3, Node 22.24, Playwright 1.63.0의 Chromium, Docker 29.10.2 |
| 쓰고 돌린 주체 | 이 책을 쓴 AI가 본문을 쓰고 실험도 돌렸어요. **사람이 따로 다시 돌린 결과는 아직 없어요** |
| 데이터 | 모두 지어냈어요. 비밀번호와 키는 켤 때마다 새로 만들었고, `127.0.0.1` 밖의 서비스에 로그인하지 않았어요 |

> [!note]- 이 버전들의 상태
> nginx 1.29는 2026-05-13에 지원이 끝난 갈래예요. 실험에서만 썼어요. 버전은 이 책의 결과를 **다시 만들려고** 고정했어요. 새로 시작하는 프로젝트라면 지금 지원되는 버전부터 확인하세요([[AS-16부_보안_운영과_장애_대응#^as-63|63장]]).

## 72개를 한눈에 ^vf-all

| 통과 | 일부 확인 | 실패 | 미실행 | 모두 |
|---:|---:|---:|---:|---:|
| **72** | **0** | **0** | **0** | 72 |

과제가 밟은 가장 높은 계단은 진짜 HTTP 50개, 네 프로세스 6개, 진짜 DB 4개, 계산과 모형 3개, 진짜 브라우저 3개, 진짜 Redis 3개, 설정과 보고서 2개, 앱 안의 시험 1개예요.

> [!note] 통과라고 적은 특별한 과제
> - [[AS_실습_과제와_기록#^g01|G01]]처럼 **일부러 깬 반례**가 든 과제는, 깬 쪽이 정말로 뚫리고 고친 쪽이 막혀야 통과예요.
> - [[AS_실습_과제와_기록#^l03|L03]]과 [[AS_실습_과제와_기록#^l04|L04]]는 처음에 **실패했고**, 프로젝트의 결함을 고친 뒤에 통과했어요. 고치기 전의 모습은 [[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-69|69장]]과 [[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-70|70장]]에 있어요.

### 과제마다의 상태와 증거 ^vf-table

아래 과제의 상태는 **모두 통과**예요. 번호를 누르면 예상, 관찰, 남은 한계가 있는 카드로 가요. 출력 전체는 `_실습/기록/cards/번호.txt`에 있어요.

**A 토큰을 배우기 전에 허용 여부부터**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^a01\|A01]] | 실행하기 전에 아홉 경우의 답을 적기 | 계산과 모형 | `scripts/lab10-one` |
| [[AS_실습_과제와_기록#^a02\|A02]] | u1의 범위를 조회에서 반납으로 바꾸기 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^a03\|A03]] | 같은 지역의 R1과 R2 견주기 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^a04\|A04]] | A의 R1과 B의 R1 견주기 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^a05\|A05]] | 관리자의 조회와 대리 변경 견주기 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^a06\|A06]] | 소속을 끝내기 전과 뒤 견주기 | 진짜 HTTP | `cards.Access` |

**B 회원, 본인확인, 외부 계정**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^b01\|B01]] | 사람을 가리키는 값 다섯 가지 | 계산과 모형 | `models/34_identity` |
| [[AS_실습_과제와_기록#^b02\|B02]] | 재확인 없이 연결하려 하기 | 진짜 HTTP | `ch33.Linking` |
| [[AS_실습_과제와_기록#^b03\|B03]] | 같은 외부 계정을 다시 연결하기 | 진짜 HTTP | `ch33.Linking` |
| [[AS_실습_과제와_기록#^b04\|B04]] | 두 제공자가 같은 번호를 줄 때 | 진짜 HTTP | `ch33.Linking` |
| [[AS_실습_과제와_기록#^b05\|B05]] | 이미 다른 회원과 이어진 계정 | 진짜 HTTP | `ch33.Linking` |
| [[AS_실습_과제와_기록#^b06\|B06]] | 마지막 로그인 방법, 번호 변경, 복구 | 진짜 HTTP | `ch33.Linking` |

**C 스프링 프로젝트와 관찰 지점**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^c01\|C01]] | 적힌 버전과 진짜로 쓰는 버전 | 설정과 보고서 | `scripts/C01-versions` |
| [[AS_실습_과제와_기록#^c02\|C02]] | 기준 파일을 새 폴더에서 돌리기 | 앱 안의 시험 | `scripts/lab10-maven` |
| [[AS_실습_과제와_기록#^c03\|C03]] | 소속 넷과 대여 셋 | 진짜 HTTP | `cards.Baseline` |
| [[AS_실습_과제와_기록#^c04\|C04]] | 세션과 두 가지 토큰의 시험이 건너뛴 자리 | 진짜 브라우저 | `ch43.WhatMocksSkip`, `browser/43-real` |
| [[AS_실습_과제와_기록#^c05\|C05]] | 세 보안 문이 고른 길 그리기 | 진짜 HTTP | `ch20.WhichChain` |
| [[AS_실습_과제와_기록#^c06\|C06]] | 비밀값이 없는 시험 보고서 만들기 | 설정과 보고서 | `scripts/C06-report` |

**D 쿠키 로그인과 Bearer API**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^d01\|D01]] | 로그인 앞뒤의 세션 번호 견주기 | 진짜 HTTP | `cards.Portal` |
| [[AS_실습_과제와_기록#^d02\|D02]] | 브라우저 세션만으로 API 부르기 | 진짜 HTTP | `cards.Portal` |
| [[AS_실습_과제와_기록#^d03\|D03]] | 같은 세션으로 CSRF 값 있고 없고 | 진짜 HTTP | `cards.Portal` |
| [[AS_실습_과제와_기록#^d04\|D04]] | 로그아웃에 필요한 조건 확인하기 | 진짜 HTTP | `cards.Portal` |
| [[AS_실습_과제와_기록#^d05\|D05]] | 허락한 출처, 안 한 출처, 토큰 없는 요청 견주기 | 진짜 HTTP | `cards.Portal` |
| [[AS_실습_과제와_기록#^d06\|D06]] | 쿠키 여덟 개가 언제 따라가는지 브라우저로 보기 | 진짜 브라우저 | `browser/10-cookies` |

**E 인가 코드와 PKCE**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^e01\|E01]] | 안내서와 설정 견주기 | 진짜 HTTP | `cards.Oidc` |
| [[AS_실습_과제와_기록#^e02\|E02]] | state, nonce, PKCE의 자리 적기 | 진짜 HTTP | `ch30.ThreeValues` |
| [[AS_실습_과제와_기록#^e03\|E03]] | PKCE를 넣은 요청과 빼먹은 요청 | 진짜 HTTP | `cards.Oidc` |
| [[AS_실습_과제와_기록#^e04\|E04]] | 두 토큰을 제자리에 내기 | 진짜 HTTP | `cards.Oidc` |
| [[AS_실습_과제와_기록#^e05\|E05]] | 포털에서 로그아웃한 뒤의 액세스 토큰 | 진짜 HTTP | `cards.Oidc` |
| [[AS_실습_과제와_기록#^e06\|E06]] | 따로 도는 로그인 앱 만들기 | 진짜 HTTP | `ch32.OidcClient` |

**F JWT 확인**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^f01\|F01]] | 토큰이 없을 때와 키가 다를 때 | 진짜 HTTP | `cards.Tokens` |
| [[AS_실습_과제와_기록#^f02\|F02]] | 네 칸을 하나씩 바꾸기 | 진짜 HTTP | `cards.Tokens` |
| [[AS_실습_과제와_기록#^f03\|F03]] | 끝난 토큰과 아직 시작 안 한 토큰 | 진짜 HTTP | `cards.Tokens` |
| [[AS_실습_과제와_기록#^f04\|F04]] | 같은 주소에서 401과 403 가르기 | 진짜 HTTP | `cards.Tokens` |
| [[AS_실습_과제와_기록#^f05\|F05]] | 시계를 손에 쥐고 경계 보기 | 진짜 HTTP | `cards.Tokens` |
| [[AS_실습_과제와_기록#^f06\|F06]] | 키 바꾸기와 상태 물어보기 견주기 | 진짜 HTTP | `ch38.Rotation`, `ch39.LocalOrAsk` |

**G 범위와 현재 권한**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^g01\|G01]] | 같은 지역의 본인과 다른 사람이 R1을 볼 때 | 진짜 HTTP | `cards.Access`, `ch56.Fields` |
| [[AS_실습_과제와_기록#^g02\|G02]] | 서로 다른 지역의 R1 조회 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^g03\|G03]] | 지역 관리자의 범위와 동작 바꾸기 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^g04\|G04]] | 토큰은 그대로 두고 소속만 끝내기 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^g05\|G05]] | 거절과 성공에서 바뀐 줄 세기 | 진짜 HTTP | `cards.Access` |
| [[AS_실습_과제와_기록#^g06\|G06]] | 권한 회수와 동시에 부딪히기 | 진짜 DB | `ch27.CheckThenAct` |

**H 갱신과 로그아웃**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^h01\|H01]] | 로그인에 딸린 상태를 모두 적기 | 진짜 HTTP | `ch46.WhatEnds` |
| [[AS_실습_과제와_기록#^h02\|H02]] | 갱신한 뒤 답이 사라졌을 때 | 진짜 DB | `ch45.Family` |
| [[AS_실습_과제와_기록#^h03\|H03]] | 두 연결이 같은 토큰을 함께 낼 때 | 진짜 DB | `ch45.Family` |
| [[AS_실습_과제와_기록#^h04\|H04]] | 새 줄을 못 적었을 때 | 진짜 DB | `ch45.Family` |
| [[AS_실습_과제와_기록#^h05\|H05]] | 화면 다섯이 함께 갱신할 때 | 진짜 HTTP | `ch45.OneRefresh` |
| [[AS_실습_과제와_기록#^h06\|H06]] | 이 기기 로그아웃과 모든 기기 로그아웃 | 진짜 HTTP | `ch46.WhatEnds` |

**I 웹소켓 권한**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^i01\|I01]] | 내 방과 남의 방 구독하기 | 진짜 HTTP | `ch50.Live` |
| [[AS_실습_과제와_기록#^i02\|I02]] | 구독한 뒤 소속을 뺐다가 되돌리기 | 진짜 HTTP | `ch50.Live` |
| [[AS_실습_과제와_기록#^i03\|I03]] | 59초, 60초, 61초 | 진짜 HTTP | `ch50.Live` |
| [[AS_실습_과제와_기록#^i04\|I04]] | 전화기 한 대만 로그아웃 | 진짜 HTTP | `ch50.Live` |
| [[AS_실습_과제와_기록#^i05\|I05]] | 모든 기기 로그아웃: 막힌 때와 닫힌 때 | 진짜 HTTP | `ch50.Live` |
| [[AS_실습_과제와_기록#^i06\|I06]] | 진짜 연결의 한살이 | 진짜 HTTP | `ch50.Live` |

**J 브라우저와 내부 서비스**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^j01\|J01]] | 네 구조를 같은 요구로 견주기 | 진짜 브라우저 | `browser/48-homes` |
| [[AS_실습_과제와_기록#^j02\|J02]] | 게이트웨이와 대여 API의 신뢰 계약 | 진짜 HTTP | `ch52.Gateway` |
| [[AS_실습_과제와_기록#^j03\|J03]] | 사용자 위임과 서비스 계정 호출 비교 | 진짜 HTTP | `ch53.FourCalls` |
| [[AS_실습_과제와_기록#^j04\|J04]] | 캐시와 알림이 있을 때 옛 허락의 시간 | 진짜 Redis | `models/54_window`, `ch54.StaleWindow` |
| [[AS_실습_과제와_기록#^j05\|J05]] | 지역이 멈췄을 때 새 대여와 기존 반납 | 진짜 Redis | `ch54.StaleWindow` |
| [[AS_실습_과제와_기록#^j06\|J06]] | 등록된 가짜 장치와 사용자 요청 나누기 | 진짜 HTTP | `ch55.MockLock` |

**K 비밀값 없는 조사**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^k01\|K01]] | 예제 로그 다섯 건과 부적합한 입력 네 개 | 계산과 모형 | `scripts/lab10-one` |
| [[AS_실습_과제와_기록#^k02\|K02]] | 합성 민감값을 사용한 로컬 로그 점검 | 진짜 HTTP | `ch60.Events` |
| [[AS_실습_과제와_기록#^k03\|K03]] | 비밀번호 저장 방식 옮기기 | 진짜 HTTP | `ch12.Encoders`, `ch12.Upgrade` |
| [[AS_실습_과제와_기록#^k04\|K04]] | 인증 기기 바꾸기와 계정 되찾기 | 진짜 HTTP | `cards.Recover` |
| [[AS_실습_과제와_기록#^k05\|K05]] | 401, 403, 404 급증을 각각 모의하기 | 진짜 HTTP | `ch60.Events` |
| [[AS_실습_과제와_기록#^k06\|K06]] | 비밀값 노출 의심과 인증 의존성 장애를 따로 연습하기 | 진짜 Redis | `ch61.Outage`, `ch62.Drill` |

**L 통합 프로젝트**

| 번호 | 과제 | 가장 높은 계단 | 돌린 것 |
|---|---|---|---|
| [[AS_실습_과제와_기록#^l01\|L01]] | 시민·기사·지역 관리자·플랫폼 운영자의 권한 행렬 만들기 | 네 프로세스 | `cap/L01` |
| [[AS_실습_과제와_기록#^l02\|L02]] | 클라이언트·인가 서버·대여 API를 나눠서 잇기 | 네 프로세스 | `cap/boundary`, `cap/L02`, `cap/browser` |
| [[AS_실습_과제와_기록#^l03\|L03]] | 지역 중지와 진행 중인 반납 겹치기 | 네 프로세스 | `cap/L03` |
| [[AS_실습_과제와_기록#^l04\|L04]] | 분실한 기기 끊기와 모든 기기 끊기 견주기 | 네 프로세스 | `cap/L04` |
| [[AS_실습_과제와_기록#^l05\|L05]] | 계정 연결 충돌, 늦은 회수, 모르는 자물쇠를 따로 시험하기 | 네 프로세스 | `cap/L05` |
| [[AS_실습_과제와_기록#^l06\|L06]] | 마지막 설계를 시연하고 인수 문서로 다시 만들기 | 네 프로세스 | `models/67_handover`, `cap/contract`, `cap/table` |

## 통합 프로젝트 ^vf-capstone

과제 72개와 따로 센 것이에요. 증거는 `_실습/기록/cap/`에 있어요.

| 확인한 것 | 결과 | 증거 |
|---|---|---|
| 인수 시험 열네 가지 | 모두 바란 대로 | `table` |
| 네 사람의 권한 행렬 | 표의 답과 서버의 답이 모두 같음 | `L01` |
| 문서와 코드의 문 견주기 | 한쪽에만 있는 문 0개 | `contract` |
| 진짜 브라우저로 로그인부터 반납까지 | 통과. 토큰이 브라우저에 안 보임 | `browser` |
| 끊는 단추 일곱 가지가 끝내는 것 | 표와 같음 | `ends` |
| 운영 안내서의 명령 | 적힌 대로 돌고, 적힌 답이 나옴 | `runbook` |

> [!warning] 이 통과에 없는 것
> - 네 프로세스가 **한 컴퓨터, 한 계정**으로 돌았어요.
> - 두 DB는 **H2 파일**이에요. 잠금과 동시에 바꾸기는 PostgreSQL에서 작은 코드로만 따로 봤어요([[AS-7부_사용자_지역_자원별_인가_모델#^as-27|27장]], [[AS-12부_갱신_회수_로그아웃#^as-45|45장]]).
> - 자물쇠와 외부 제공자는 우리가 만든 **모의 서버**예요.

**인수 시험의 전체 결과.** 줄이지 않은 출력이에요.

> [!note]- 1~3. 정상 로그인, 취소, 다른 용도의 토큰
> ```text out=cap/table part=1-3
> == 1. 등록한 앱의 정상 로그인
> 다른 검증값으로 코드를 바꾸기                 400
> 바른 검증값으로 바꾸기                        true
> ID 토큰의 aud                                 [ride-mobile]
> 액세스 토큰의 aud                             [urn:ride:rental-api]
> 앱에 알려 준 범위와 토큰의 범위가 같음        true
> 내 대여를 API에 묻기                          200
> 같은 코드를 한 번 더                          400
> 등록 안 한 돌아올 주소                        400 보내지 않음
> 
> == 2. 사용자가 로그인을 취소
> 취소하고 돌아온 응답                          302
> 화면 서버의 '지금 누구?'                      401
> 늘어난 로그인, 연결, 장부                     0 0 0
> 
> == 3. 다른 용도의 토큰으로 반납하기
> ID 토큰                                       401
> 다른 API용 토큰(aud만 다름)                   401
> 알림용 토큰(typ만 다름)                       401
> 대여 상태, 자물쇠 명령, 움직임                ACTIVE 0 0
> ```

> [!note]- 4~6. 다른 시민, 다른 지역, 관리자
> ```text out=cap/table part=4-6
> == 4. 같은 지역의 다른 시민
> 한 건                                         404
> 목록                                          []
> 보상 목록                                     []
> 반납 요청                                     404
> 없는 번호의 반납 요청                         404
> 
> == 5. 다른 지역의 같은 번호 R1
> A의 시민이 A의 R1, B의 R1                     200 404
> B의 시민이 A의 R1, B의 R1                     404 200
> B의 시민이 반납한 뒤 A의 R1, B의 R1           ACTIVE CLOSED
> 
> == 6. 지역 관리자의 대리 반납
> 관리자가 보기                                 200
> 관리자가 받은 토큰으로 반납                   403
> 반납 범위까지 적힌 토큰이라면                 404
> 대여 상태, 자물쇠 명령, 움직임                ACTIVE 0 0
> ```

> [!note]- 7~9. 로그아웃, 기기 끊기, 소속 끝내기
> ```text out=cap/table part=7-9
> == 7. 인가 서버의 세션만 로그아웃
> 로그아웃                                      302
> 그 세션으로 내 기기 보기                      401
> 전에 받은 액세스 토큰                         200
> 전에 받은 갱신 토큰                           200
> 
> == 8. 기기 하나 끊기와 모두 끊기
> 비밀번호를 틀리면                             403
> 전화만 끊기                                   200
> 전화의 액세스 토큰이 막힘                     true
> 전화의 갱신, 태블릿의 토큰                    400 200
> 모두 끊기                                     200
> 태블릿의 액세스 토큰이 막힘                   true
> 
> == 9. 토큰이 살아 있는데 소속만 끝남
> 끝나기 전                                     200
> 같은 토큰으로 바로 다시                       404
> 토큰은 여전히 통함(목록은 열리고 비어 있음)   200 []
> 새로 빌리기                                   404
> 타고 있던 것의 반납                           202 REVIEW
> ```

> [!note]- 10~12. 겹친 갱신, 사라진 답, 늦은 알림
> ```text out=cap/table part=10-12
> == 10. 두 화면이 같은 갱신 토큰을 동시에
> 둘 다 성공한 일은 없음                        true
> 그 뒤에도 쓸 수 있는 갱신 토큰                0
> 표에 적힌 까닭                                갱신 토큰을 다시 씀
> 다시 로그인하면                               true
> 
> == 11. 자물쇠는 닫혔는데 답이 사라짐
> 반납 요청                                     202 RETURNING
> 답이 없는 동안 상태, 요금                     UNKNOWN null
> 다시 물은 뒤 상태, 요금                       CLOSED 3000
> 움직인 횟수, 장부의 줄                        1 1
> 
> == 12. 끊었다는 알림이 늦음
> 끊은 직후 갱신, 액세스                        400 200
> 알림 없이도 막히는 때가 약속 안               true
>   약속: 토큰 20초 + 시계 오차 5초
> 알림이 다시 가면 남은 것                      true
> ```

> [!note]- 13~14. 멈춘 인가 서버, 비밀번호와 키 바꾸기
> ```text out=cap/table part=13-15
> == 13. 인가 서버가 멈춤
> 공개 지도                                     200
> 이미 받은 토큰(공개키를 기억함)               200
> API까지 다시 켜면                             503 Retry-After 5
> 그때 공개 지도                                200
> 그때 토큰 없는 요청                           401
> 인가 서버가 돌아온 뒤 갱신                    200
> 그 뒤 반납                                    true
> 
> == 14. 비밀번호 바꾸기와 서명 키 갈아 끼우기
> 비밀번호 바꾸기                               200
> 옛 비밀번호로 로그인                          null
> 전에 받은 갱신 토큰                           400
> 전에 받은 액세스 토큰이 막힘                  true
> 새 키로 바뀜                                  true
> 바꾼 직후 옛 키의 토큰                        200
> 새 키의 토큰이 7초 안에 통함                  true
> 그 뒤 옛 키의 토큰                            거절
> 로그와 감사 기록에서 찾은 원문                0
> 
> 바란 것과 모두 같아요
> ```

## 기준 파일 19개 ^vf-lab10

지시서에도 미리 확인한 결과가 적혀 있었어요. 그 표를 옮겨 적지 않고 **새로 돌려** 같은지 봤어요. 파일은 [[AS_기준_코드|기준 코드]]에 있고, 한 글자도 고치지 않았어요.

| 범위 | 새로 돌린 결과 | 증거 |
|---|---|---|
| 파이썬 모형 다섯 | 모두 끝까지 돌고, 적힌 답이 나옴 | `scripts/lab10-python` |
| 스프링 시험 | **30개 통과.** RentalTest 9, TokenTest 9, PortalTest 7, CodeFlowTest 5 | `scripts/lab10-maven` |
| 파일의 지문 | 19개가 처음과 같음 | `scripts/lab10-maven` |

> [!note]- 두 출력의 전체
> ```text out=scripts/lab10-maven
> Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 · TokenTest
> Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 · CodeFlowTest
> Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 · PortalTest
> Tests run: 9, Failures: 0, Errors: 0, Skipped: 0 · RentalTest
> Tests run: 30, Failures: 0, Errors: 0, Skipped: 0
> BUILD SUCCESS
> 원본 파일: 19개가 처음 꺼낸 그대로
> ```
>
> ```text out=scripts/lab10-python
> # python3.12 quick.py
> not signed in 401
> own rental 200
> no write scope 403
> same region, other rider 404
> other region, same id 404
> local manager reads 200
> manager requests return 404
> owner requests return 204
> membership removed 404
> # python3.12 identity.py
> fresh confirmation missing NEED_CONFIRMATION
> first link LINKED
> repeat link LINKED
> other issuer same sub LINKED
> different account CONFLICT
> links 2
> # python3.12 rotation.py
> lost response: phone=closed tablet=active
> race: rotated=1 reuse=1 usable_phone_successors=0
> failed insert: initial marker usable after rollback
> # python3.12 channel.py
> subscription: A allowed B denied, removal drops A
> expiration: t59 deliver t60 closed
> logout: phone only, then all devices closed
> # python3.12 audit.py
> decision events=5 fields=4 invalid combinations rejected=4
> ```

**이 서른 개가 안 본 것**: 진짜 포트, 진짜 브라우저의 쿠키, HTTPS, 키를 바꾸는 동안, 진짜 DB의 잠금이에요. 이 다섯은 책의 실험이 따로 봤어요([[AS-11부_Spring_인가_서버와_자원_서버#^as-43|43장]]).

## 처음부터 다시 돌려 봤어요 ^vf-again

원고를 다 쓴 뒤에 실습 폴더만 새 폴더로 복사하고, 필요한 DB도 새로 켜서 **처음부터 다시** 돌렸어요. 본문에 실은 기록과 하나씩 견줬어요.

| 견준 결과 | 기록 수 |
|---|---:|
| 글자까지 같음 | 173 |
| 걸린 시간, 겹친 횟수 같은 숫자만 다름 | 12 |
| 뜻이 달라짐 | 0 |
| **합** | **185** |

같은 컴퓨터에서 **20분** 걸렸어요. 숫자가 다른 열두 개도 어떤 요청이 통하고 어떤 요청이 막혔는지는 같았어요.

| 숫자가 달라진 것 | 처음 | 다시 |
|---|---|---|
| [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-09\|09장]]의 1초에 계산한 횟수(SHA-256 / bcrypt) | 약 425만 / 14 | 약 475만 / 16 |
| [[AS-4부_비밀번호_다중_인증_계정_복구#^as-12\|12장]]의 bcrypt 강도 10, 한 번 확인 | 75ms | 66ms |
| [[AS-10부_토큰_형식과_검증_정책#^as-39\|39장]]의 매번 물어보기, 한 번 | 83.5ms | 91.7ms |
| [[AS-12부_갱신_회수_로그아웃#^as-45\|45장]]의 두 화면이 함께 갱신해 둘 다 받은 횟수(30번 가운데) | 16번 | 13번 |
| [[AS-16부_보안_운영과_장애_대응#^as-61\|61장]]의 차단기를 둔 요청이 Redis를 두드린 횟수 | 9번 | 8번 |
| [[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-70\|70장]]의 전화 끊기, 첫 401 / 연결 끊김 | 333ms / 351ms | 447ms / 467ms |

크기는 흔들려도 **어느 쪽이 큰지**와 **약속한 시간 안인지**는 바뀌지 않았어요. 본문의 결론은 이 둘에 기대요. 여러분의 컴퓨터에서도 숫자는 다르게 나와요.

> [!warning] 다시 돌리면서 고친 것
> - **브라우저 실험 둘이 처음에는 멈췄어요.** 폼을 보낸 뒤 화면이 다 바뀌기 전에 다음 주소를 열어, 이동 둘이 부딪혔어요([[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-10|10장]]의 쿠키 표, [[AS-5부_세션과_브라우저_보안#^as-17|17장]]의 CSRF). 앞의 이동이 끝나기를 기다리게 고쳤고, 고친 뒤 새 폴더에서 다시 돌려 처음 기록과 글자까지 같았어요. 위의 173은 그 뒤에 센 것이에요.
> - **과제 셋의 기록이 옛 프로그램의 것이었어요**(K03, L02, L06). 뒤에 프로그램의 출력을 다듬고 기록을 다시 안 만든 거예요. 지금 프로그램으로 다시 만들었고, 판정은 그대로예요.

**이 결과가 말하지 않는 것**: 같은 컴퓨터, 같은 버전에서 다시 했을 뿐이에요. Mac, 윈도우, ARM 컴퓨터에서는 돌려 보지 않았어요. 다른 사람이 따로 돌린 결과도 아직 없어요.

## 확인하지 못한 것과 확인하는 방법 ^vf-open

| 확인하지 못한 것 | 이 책에서 한 만큼 | 이렇게 확인하세요 |
|---|---|---|
| 카카오, 네이버, 구글 로그인 | 모의 제공자 둘과 공식 문서. **네이버 문서는 열지 못했어요** | 개발용 앱을 등록하고 [[AS-9부_OIDC_본인확인_계정_연결#^as-33\|33장]]의 연결 표를 채워요. 오는 항목과 번호의 범위를 봐요 |
| PASS 같은 본인확인 | 공개된 제도 설명만. 방식은 `계약 확인 필요` | 본인확인 회사의 계약 문서와 시험 환경([[AS-9부_OIDC_본인확인_계정_연결#^as-34\|34장]]) |
| 진짜 전화의 키 보관함과 앱 링크 | 문서로만 | iOS와 안드로이드 실물 한 대씩. [[AS-13부_브라우저_모바일_실시간_연결#^as-49\|49장]]의 표를 기기에서 |
| 진짜 기기의 패스키, 기기 사이 동기화 | 크로미움의 가상 인증기 | 전화와 노트북 하나씩으로 [[AS-4부_비밀번호_다중_인증_계정_복구#^as-14\|14장]]의 흐름을 |
| 푸시 알림의 전달과 토큰 교체 | 모의 푸시 | 시험용 푸시 프로젝트에서, 로그아웃한 전화에 알림이 오는지 |
| 진짜 자물쇠 | 모의 장치와 시험용 인증서 | 제조사의 신원 방식과 키 바꾸는 법을 받고 [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-55\|55장]]의 표를 채워요 |
| 여러 대의 서버와 진짜 네트워크 | 한 컴퓨터 안의 프로세스 | 대여 API 두 대와 인가 서버 두 대로 L04, L05를 다시 |
| PostgreSQL 위의 통합 프로젝트 | H2 파일. 경쟁은 작은 코드로 따로 | DB 주소와 표를 만드는 SQL을 PostgreSQL로 바꾸고 인수 시험 10번과 11번을 다시 |
| 큰 부하와 오래 켜 두기 | 길어야 몇 분 | 평소의 1.5배를 하루. 로그인, 갱신, 상태 조회의 걸린 시간을 나눠 봐요 |
| 모르는 취약점을 찾는 침투 시험 | 정해 둔 공격만 스스로 | 허락받은 범위에서 바깥의 전문가에게. ASVS로 범위를 정해요 |
| 비밀 관리 제품과 하드웨어 키 | 파일과 환경 변수 | 쓰는 클라우드의 보관소로 바꾸고 [[AS-15부_애플리케이션과_데이터_보호#^as-58\|58장]]의 순서로 키를 바꿔요 |
| 다른 사람에게 하는 인수 | 같은 컴퓨터에서 문서만 보고 다시 | 처음 보는 동료가 [[AS_운영_안내서\|운영 안내서]]만으로 끊어 봐요 |
| 개인정보의 보관 기간, 알릴 의무 | 법 이름만 | 개인정보 담당자와 법무([[AS-15부_애플리케이션과_데이터_보호#^as-59\|59장]], [[AS-16부_보안_운영과_장애_대응#^as-62\|62장]]) |
| 윈도우, Mac, ARM | 리눅스(x86_64)만 | [[AS_실습_안내\|실습 안내]]의 순서대로 |

## 다시 검증한다면 이 순서로 ^vf-next

1. **규칙부터.** `./lab A01`, `./lab C02`. 아홉 답과 시험 30개가 같아야 해요.
2. **토큰.** `./lab F02`, `./lab F05`. 발급자, 대상, 종류를 바꾼 토큰이 모두 401이어야 해요.
3. **데이터의 주인.** `./lab G02`, `./lab G05`. 거절할 때 바뀐 줄이 0이어야 해요.
4. **진짜 DB와 브라우저.** `./lab H03`, `./lab D06`. 둘 중 하나만 갱신에 성공해야 해요.
5. **통합 프로젝트.** `./run cap/table`. 마지막 줄이 "바란 것과 모두 같아요"여야 해요.

버전을 올렸다면 관계있는 부만 다시 해도 돼요. `./record.sh 부번호`예요.

| 올린 것 | 다시 돌릴 부 |
|---|---|
| Spring Boot, Spring Security | 모두. 급하면 0(기준 코드), 6, 10, 11, 18부터 |
| Nimbus JOSE JWT | 0, 10, 11, 18 |
| PostgreSQL | 7, 12 |
| Redis | 14, 16 |
| Playwright, 크로미움 | 3, 4, 5, 11, 13, 18 |
| nginx | 3, 14, 16 |
| Java | 모두 |

## 장마다 읽은 원문 ^vf-sources

줄마다 구분했어요. 링크는 **원문에서 확인한 것**이고, "실행한 것"은 **로컬 실험**이에요. "증거의 수준"에는 그 실험이 어디까지 진짜였는지를 적었어요. 모두 2026-12-25에 열어 봤어요. 주소에 판 번호가 있으면 그 판이고, 없으면 나중에 내용이 바뀔 수 있어요.

모두 189곳이에요. IETF의 RFC와 초안 42, Spring 공식 문서 41, OWASP 35, 브라우저와 웹 표준 13, 저장소와 길목의 문서 11, 로그인과 모바일 제공자 11, NIST 10, 클라우드와 도구 문서 9, 법령과 KISA 6, 그 밖의 글 6, OpenID 5.

> [!note]- 1부. 한 번의 요청으로 이해하는 인증과 인가
>
> **[[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-00|00장]]**
>
> - [RFC 6749 1.1절과 1.4절](https://www.rfc-editor.org/rfc/rfc6749.html): 액세스 토큰은 특정 범위와 기간의 접근 권한을 나타내는 문자열이에요
> - [RFC 9110 15.5절](https://www.rfc-editor.org/rfc/rfc9110.html): 401, 403, 404의 뜻과 404로 숨겨도 된다는 문장
> - [OWASP API 보안 2023, API1 객체 단위 인가의 깨짐](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/)
> - 실행한 것: `quick.py`, `ch00.SevenCalls`, `ch00.OnlyLoggedIn`. **증거의 수준**: 답과 바뀐 줄은 로컬 실험, 사람과 대여는 교육용 가정, 대리 반납의 허용 여부는 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-01|01장]]**
>
> - [RFC 9068 2.2절](https://www.rfc-editor.org/rfc/rfc9068.html): `sub`와 `client_id`가 필수이고, 자원 소유자가 없는 발급에서 `sub`가 무엇인지
> - [NIST SP 800-63-4](https://pages.nist.gov/800-63-4/): 신원 확인 등급과 인증 등급을 나누는 까닭. 미국 연방기관용 지침이고 국내의 의무는 아니에요
> - [Spring Security 7.1, 익명 인증](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/anonymous.html)
> - 실행한 것: `ch01.FiveSubjects`. **증거의 수준**: 이름 칸과 객체의 종류는 로컬 실험, 네 칸으로 나누는 방법은 이 책의 설계, 공용 기기의 규칙은 팀이 정할 것. 자물쇠와 통계 프로그램은 시험용 토큰으로 흉내 냈어요. 확인한 날 2026-12-25
>
> **[[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-02|02장]]**
>
> - [RFC 9110 15.5.2절과 15.5.4절](https://www.rfc-editor.org/rfc/rfc9110.html): 401과 403, 숨기려고 404를 쓰는 경우
> - [RFC 6750 3절과 3.1절](https://www.rfc-editor.org/rfc/rfc6750.html): `invalid_request` 400, `invalid_token` 401, `insufficient_scope` 403
> - [RFC 9728](https://www.rfc-editor.org/rfc/rfc9728.html): `resource_metadata`가 가리키는 보호 자원 메타데이터
> - [MDN, Response.redirected](https://developer.mozilla.org/en-US/docs/Web/API/Response/redirected): `fetch`가 이동을 따라간 뒤의 답을 돌려준다는 것
> - 실행한 것: `ch02.FourRefusals`, `ch02.WrongReactions`. **증거의 수준**: 상태와 머리글은 로컬 실험, 스크립트의 따라가기는 자바로 흉내 낸 것(진짜 브라우저는 [[AS-5부_세션과_브라우저_보안#^as-18|18장]]에서), 숨길 자원은 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-03|03장]]**
>
> - [RFC 6749 1.1절](https://www.rfc-editor.org/rfc/rfc6749.html): 네 역할의 정의와, 인가 서버와 자원 서버가 같은 서버일 수 있다는 문장
> - [RFC 9700 2.1.1절](https://www.rfc-editor.org/rfc/rfc9700.html): 공개 클라이언트가 코드 흐름과 PKCE를 쓰는 것
> - [OWASP API 보안 2023, API1](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/): 요청에 실린 식별자를 그대로 믿을 때의 위험
> - 실행한 것: `ch03.Journey`, `ch03.BodySaysSo`. **증거의 수준**: 여섯 걸음의 답은 로컬 실험, 앱은 자바로 흉내 낸 것, 어떤 사실을 토큰에 적을지는 팀이 정할 것. 확인한 날 2026-12-25

> [!note]- 2부. 신뢰 경계와 개인정보 최소화
>
> **[[AS-2부_신뢰_경계와_개인정보_최소화#^as-04|04장]]**
>
> - [OWASP 위협 모형 안내서](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html): 네 질문으로 진행하는 방법
> - [NIST 용어집, Confidentiality·Integrity·Availability](https://csrc.nist.gov/glossary): 세 성질의 정의
> - 실행한 것: `ch04.NoNames`, `ch04.Ledger`. **증거의 수준**: 도장이 안 맞는 자리는 로컬 실험, 이동 기록은 지어낸 여덟 줄, 자산의 순서는 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[AS-2부_신뢰_경계와_개인정보_최소화#^as-05|05장]]**
>
> - [RFC 7239 8.1절](https://www.rfc-editor.org/rfc/rfc7239.html): 전달 머리글의 값을 그대로 믿을 수 없다는 경고
> - [Spring Boot, 프록시 뒤에서 실행하기](https://docs.spring.io/spring-boot/how-to/webserver.html#howto.webserver.use-behind-a-proxy-server): `server.forward-headers-strategy`와 `internal-proxies`
> - [OWASP 입력 검증](https://cheatsheetseries.owasp.org/cheatsheets/Input_Validation_Cheat_Sheet.html)
> - 실행한 것: `ch05.WhoSaysSo`, `ch05.ForwardedFor`, `ch05.HeaderIdentity`. **증거의 수준**: 여섯 자리의 결과와 네 설정은 로컬 실험, 비밀값 견주기는 원리를 보이려는 흉내, 경계의 담당자는 팀이 정할 것. 확인한 날 2026-12-25
>
> **[[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]**
>
> - [RFC 9470 3절과 5절](https://www.rfc-editor.org/rfc/rfc9470.html): 단계 올리기 오류 코드와 `max_age`
> - [OpenID Connect Core 3.1.2.1절](https://openid.net/specs/openid-connect-core-1_0.html): `max_age`와 `auth_time`
> - [Spring Security 7.1, 다중 인증](https://docs.spring.io/spring-security/reference/7.1/servlet/authentication/mfa.html): `FactorGrantedAuthority`와 `validDuration`
> - [OWASP 민감 업무 승인](https://cheatsheetseries.owasp.org/cheatsheets/Transaction_Authorization_Cheat_Sheet.html)
> - 실행한 것: `ch06.StepUp`, `ch06.FreshToken`. **증거의 수준**: 답과 이동 주소는 로컬 실험, 2초와 5분은 교육용 값, 민감한 일의 목록은 팀이 정할 것. 인가 서버가 `auth_time`을 넣는 과정은 시험용 토큰으로 대신했어요. 확인한 날 2026-12-25
>
> **[[AS-2부_신뢰_경계와_개인정보_최소화#^as-07|07장]]**
>
> - [찾기쉬운 생활법령정보, 개인정보의 처리](https://www.easylaw.go.kr/CSA/template/hwp/csm/1257/2-1-1-10/parsed/content.view.html): 개인정보 보호법 제16조 제1항과 제3항의 설명. 페이지에 기준일이 없어서, 적용할 때는 국가법령정보센터의 지금 조문을 다시 확인하세요
> - [OpenID Connect Core 5.3절과 5.4절](https://openid.net/specs/openid-connect-core-1_0.html): 사용자 정보와 클레임 요청
> - [OWASP 로그 기록 안내서](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html): 로그에 남기지 말아야 할 정보
> - 실행한 것: `ch07.Canary`, `models/07_inventory.py`. **증거의 수준**: 퍼진 자리의 수는 흉내 낸 다섯 상자의 로컬 실험, 보존 기간과 근거는 담당자 확인 필요. 확인한 날 2026-12-25

> [!note]- 3부. HTTP·HTTPS와 브라우저의 경계
>
> **[[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-08|08장]]**
>
> - [RFC 8446 TLS 1.3](https://www.rfc-editor.org/rfc/rfc8446.html), [RFC 9325 TLS를 안전하게 쓰는 권고](https://www.rfc-editor.org/rfc/rfc9325.html), [RFC 6797 HSTS](https://www.rfc-editor.org/rfc/rfc6797.html)
> - [OWASP 전송 계층 보안](https://cheatsheetseries.owasp.org/cheatsheets/Transport_Layer_Security_Cheat_Sheet.html)
> - 실행한 것: `ch08.Wire`, `ch08.WhoIsServer`. **증거의 수준**: 보인 것과 멈춘 까닭은 로컬 실험(자바 21 클라이언트, 직접 만든 인증 기관), 뒤쪽 구간의 선택은 설계. 확인한 날 2026-12-25
>
> **[[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-09|09장]]**
>
> - [OWASP 비밀번호 저장](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), [OWASP 암호화 저장](https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html)
> - [Java 21 `Cipher`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/javax/crypto/Cipher.html), [표준 이름 목록](https://docs.oracle.com/en/java/javase/21/docs/specs/security/standard-names.html)
> - 실행한 것: `ch09.FourTools`, `ch09.FastHash`. **증거의 수준**: 속은 것과 알아챈 것은 로컬 실험, 초당 횟수는 이 컴퓨터의 스레드 하나로 잰 값이라 여러분의 숫자와 달라요. 확인한 날 2026-12-25
>
> **[[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-10|10장]]**
>
> - [MDN Set-Cookie](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Set-Cookie): 속성, 접두어, 안 적은 `SameSite`의 2분 예외
> - [RFC 6265](https://www.rfc-editor.org/rfc/rfc6265.html), [쿠키 표준 개정안](https://datatracker.ietf.org/doc/draft-ietf-httpbis-rfc6265bis/), [RFC 10017 6.1절](https://www.rfc-editor.org/rfc/rfc10017.html)
> - 실행한 것: `browser/10-cookies`. **증거의 수준**: 전송표는 이 컴퓨터의 Chromium 하나에서 본 것이고 Firefox와 Safari는 돌려 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-11|11장]]**
>
> - [RFC 9111 HTTP 캐싱](https://www.rfc-editor.org/rfc/rfc9111.html) 3.5절과 5.2.2절, [RFC 9700 4.11절과 4.12절](https://www.rfc-editor.org/rfc/rfc9700.html)
> - [Spring Security 7.1, 보안 응답 머리글](https://docs.spring.io/spring-security/reference/7.1/features/exploits/headers.html), [MDN Referrer-Policy](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Referrer-Policy)
> - [OWASP 검증하지 않은 이동](https://cheatsheetseries.owasp.org/cheatsheets/Unvalidated_Redirects_and_Forwards_Cheat_Sheet.html), [OWASP 웹 캐시 보안](https://cheatsheetseries.owasp.org/cheatsheets/Web_Cache_Security_Cheat_Sheet.html)
> - 실행한 것: `ch11.SharedCache`(nginx 1.29), `browser/11-leaves`. **증거의 수준**: nginx와 Chromium에서 본 로컬 실험. 브라우저가 화면을 통째로 얼려 두는 기능(bfcache)이 쓰였는지는 따로 재지 않아서, 다른 브라우저의 뒤로 가기는 결과가 다를 수 있어요. 확인한 날 2026-12-25

> [!note]- 4부. 비밀번호·다중 인증·계정 복구
>
> **[[AS-4부_비밀번호_다중_인증_계정_복구#^as-12|12장]]**
>
> - [OWASP 비밀번호 저장](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), [NIST SP 800-63B-4 3.1.1절](https://pages.nist.gov/800-63-4/sp800-63b/authenticators/#password), [RFC 9106 Argon2](https://www.rfc-editor.org/rfc/rfc9106)
> - [Spring Security 비밀번호 저장](https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html)
> - 실행한 것: `ch12.Encoders`, `ch12.Upgrade`. **증거의 수준**: 옮겨진 것과 72바이트는 로컬 실험, 시간은 이 컴퓨터의 코어 하나로 잰 값. 다른 라이브러리가 말없이 자르는 것은 OWASP 문서에서 옮겼고 직접 해 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-4부_비밀번호_다중_인증_계정_복구#^as-13|13장]]**
>
> - [OWASP 인증](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html), [OWASP 크리덴셜 스터핑 막기](https://cheatsheetseries.owasp.org/cheatsheets/Credential_Stuffing_Prevention_Cheat_Sheet.html)
> - [NIST SP 800-63B-4 3.2.2절](https://pages.nist.gov/800-63-4/sp800-63b/authenticators/#throttle)
> - [Spring Security `DaoAuthenticationProvider`](https://docs.spring.io/spring-security/reference/servlet/authentication/passwords/dao-authentication-provider.html)
> - 실행한 것: `ch13.Throttle`, `ch13.SameAnswer`. **증거의 수준**: 횟수는 흉내 낸 시계로 만든 모형이고, 걸린 시간은 이 컴퓨터에서 잰 가운데 값이에요. 실제 공격 기록은 쓰지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-4부_비밀번호_다중_인증_계정_복구#^as-14|14장]]**
>
> - [RFC 6238 TOTP](https://www.rfc-editor.org/rfc/rfc6238), [RFC 4226 HOTP](https://www.rfc-editor.org/rfc/rfc4226), [W3C WebAuthn Level 3](https://www.w3.org/TR/webauthn-3/)
> - [NIST SP 800-63B-4 3.2.5절](https://pages.nist.gov/800-63-4/sp800-63b/authenticators/), [OWASP 다중 인증](https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html)
> - [Spring Security 패스키](https://docs.spring.io/spring-security/reference/servlet/authentication/passkeys.html)
> - 실행한 것: `ch14.Totp`(RFC의 시험 값 포함), `browser/14-passkey`. **증거의 수준**: 가상 인증기로 본 로컬 실험이에요. 진짜 휴대전화, 문자, 앱 알림은 해 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-4부_비밀번호_다중_인증_계정_복구#^as-15|15장]]**
>
> - [OWASP 비밀번호 찾기](https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html), [OWASP 다중 인증 다시 설정하기](https://cheatsheetseries.owasp.org/cheatsheets/Multifactor_Authentication_Cheat_Sheet.html)
> - [NIST SP 800-63B-4 4.2절 계정 복구](https://pages.nist.gov/800-63-4/sp800-63b/events/#recovery)
> - 실행한 것: `ch15.Reset`, 과제 `cards.Recover`. **증거의 수준**: H2와 스레드 두 개로 본 로컬 실험. 메일과 문자는 보내지 않았어요. 확인한 날 2026-12-25

> [!note]- 5부. 세션과 브라우저 보안
>
> **[[AS-5부_세션과_브라우저_보안#^as-16|16장]]**
>
> - [OWASP 세션 관리](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html), [NIST SP 800-63B-4 5절](https://pages.nist.gov/800-63-4/sp800-63b/session/)
> - [Spring Security 세션 관리](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)
> - 실행한 것: `ch16.SessionLife`, 과제 `cards.Portal`. **증거의 수준**: 서버 하나의 로컬 실험. 시간은 빨리 보려고 초 단위로 줄였어요. 서버 여러 대는 해 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-5부_세션과_브라우저_보안#^as-17|17장]]**
>
> - [OWASP CSRF 막기](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html), [RFC 9110 9.2.1절 안전한 메서드](https://www.rfc-editor.org/rfc/rfc9110#section-9.2.1)
> - [Spring Security CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html), [Fetch Metadata](https://w3c.github.io/webappsec-fetch-metadata/)
> - 실행한 것: `browser/17-csrf`(서버는 `ch17.Csrf`), 과제 `cards.Portal`. **증거의 수준**: Chromium 하나로 본 로컬 실험. Firefox와 Safari는 해 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-5부_세션과_브라우저_보안#^as-18|18장]]**
>
> - [WHATWG Fetch의 CORS](https://fetch.spec.whatwg.org/#http-cors-protocol), [MDN CORS](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CORS)
> - [Spring Security CORS](https://docs.spring.io/spring-security/reference/servlet/integrations/cors.html)
> - 실행한 것: `browser/18-cors`(서버는 `ch18.Cors`), 과제 `cards.Portal`. **증거의 수준**: Chromium 하나로 본 로컬 실험. 확인한 날 2026-12-25
>
> **[[AS-5부_세션과_브라우저_보안#^as-19|19장]]**
>
> - [OWASP XSS 막기](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html), [OWASP CSP](https://cheatsheetseries.owasp.org/cheatsheets/Content_Security_Policy_Cheat_Sheet.html), [W3C CSP Level 3](https://www.w3.org/TR/CSP3/)
> - [Spring Security 응답 머리글](https://docs.spring.io/spring-security/reference/servlet/exploits/headers.html)
> - 실행한 것: `browser/19-xss`(서버는 `ch19.Board`). **증거의 수준**: 무해한 표식으로 본 Chromium 로컬 실험. 정리 도구(DOMPurify 등)는 돌려 보지 않았어요. 확인한 날 2026-12-25

> [!note]- 6부. Spring Security 내부 동작
>
> **[[AS-6부_Spring_Security_내부_동작#^as-20|20장]]**
>
> - [Spring Security 구조](https://docs.spring.io/spring-security/reference/servlet/architecture.html), [여러 개의 HttpSecurity](https://docs.spring.io/spring-security/reference/servlet/configuration/java.html)
> - [OWASP 인가](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
> - Spring Security 7.1.3 소스: `FilterChainProxy`, `WebSecurityFilterChainValidator`, `RequestMatcherDelegatingAuthorizationManager`
> - 실행한 것: `ch20.WhichChain`, 과제 `cards.Portal`. **증거의 수준**: 소스에서 확인하고 로컬 서버에서 실행. 확인한 날 2026-12-25
>
> **[[AS-6부_Spring_Security_내부_동작#^as-21|21장]]**
>
> - [Spring Security 인증 구조](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html), [상자 보관](https://docs.spring.io/spring-security/reference/servlet/authentication/persistence.html), [다른 스레드](https://docs.spring.io/spring-security/reference/servlet/integrations/concurrency.html)
> - Spring Security 7.1.3 소스: `FilterOrderRegistration`, `ProviderManager`, `AbstractAuthenticationProcessingFilter`, `SecurityContextHolderFilter`
> - 실행한 것: `ch21.Walkthrough`, `ch21.OtherThread`. **증거의 수준**: 소스에서 확인하고 로컬에서 실행. 물려받기 실험은 스레드 하나짜리 풀이에요. 확인한 날 2026-12-25
>
> **[[AS-6부_Spring_Security_내부_동작#^as-22|22장]]**
>
> - [Spring Security 메서드 보안](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html), [인가 구조](https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html), [Spring 프록시 이해하기](https://docs.spring.io/spring-framework/reference/core/aop/proxying.html)
> - [OWASP API1:2023 객체 단위 인가 빠짐](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/)
> - 실행한 것: `ch22.ThreeDoors`. **증거의 수준**: 로컬 서버와 메모리 DB에서 실행. `final`과 `private`은 문서로만 확인. 확인한 날 2026-12-25
>
> **[[AS-6부_Spring_Security_내부_동작#^as-23|23장]]**
>
> - [RFC 9110 15.5.2, 15.5.4](https://www.rfc-editor.org/rfc/rfc9110.html#name-401-unauthorized), [RFC 6750 3절](https://www.rfc-editor.org/rfc/rfc6750.html#section-3), [RFC 9457 오류 본문](https://www.rfc-editor.org/rfc/rfc9457.html)
> - [Spring Security 예외 다루기](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-exceptiontranslationfilter), [모든 보내기를 검사](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
> - Spring Security 7.1.3 소스: `ExceptionTranslationFilter`, `HttpStatusRequestRejectedHandler`
> - 실행한 것: `ch23.WhoAnswers`, 과제 `cards.Tokens`. **증거의 수준**: 소스에서 확인하고 로컬 서버에서 실행. 확인한 날 2026-12-25

> [!note]- 7부. 사용자·지역·자원별 인가 모델
>
> **[[AS-7부_사용자_지역_자원별_인가_모델#^as-24|24장]]**
>
> - [RFC 6749 3.3절 범위](https://www.rfc-editor.org/rfc/rfc6749.html#section-3.3), [RFC 9700 2.3절](https://www.rfc-editor.org/rfc/rfc9700.html#section-2.3), [RFC 9110 404](https://www.rfc-editor.org/rfc/rfc9110.html#name-404-not-found)
> - [Spring Security 인가 구조](https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html)
> - 실행한 것: `ch24.RoleScopeOwner`, 과제 `cards.Access`. **증거의 수준**: 두 규칙은 견주려고 만든 함수, 서버의 답은 로컬 실행. 확인한 날 2026-12-25
>
> **[[AS-7부_사용자_지역_자원별_인가_모델#^as-25|25장]]**
>
> - [NIST SP 800-162 속성 기반 접근 제어](https://nvlpubs.nist.gov/nistpubs/specialpublications/NIST.SP.800-162.pdf), [Zanzibar 논문](https://www.usenix.org/conference/atc19/presentation/pang)
> - [OWASP 인가](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
> - 실행한 것: `ch25.ThreeModels`. **증거의 수준**: 규칙의 모양을 견주려고 만든 작은 모형이에요. 전용 정책 도구는 돌려 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-7부_사용자_지역_자원별_인가_모델#^as-26|26장]]**
>
> - [PostgreSQL 행 단위 보안](https://www.postgresql.org/docs/current/ddl-rowsecurity.html)
> - [OWASP 멀티테넌트 보안](https://cheatsheetseries.owasp.org/cheatsheets/Multi_Tenant_Security_Cheat_Sheet.html)
> - 실행한 것: `ch26.SameR1`(H2), `ch26.RowRules`(PostgreSQL 17.12). **증거의 수준**: 로컬 실행. 캐시는 메모리의 지도로 흉내 냈어요. 확인한 날 2026-12-25
>
> **[[AS-7부_사용자_지역_자원별_인가_모델#^as-27|27장]]**
>
> - [PostgreSQL 거래 격리](https://www.postgresql.org/docs/current/transaction-iso.html), [줄 잠금](https://www.postgresql.org/docs/current/explicit-locking.html)
> - [OWASP 인가: 요청마다 확인](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
> - 실행한 것: `ch27.CheckThenAct`(PostgreSQL 17.12, 연결 셋). **증거의 수준**: 순서를 정해 돌린 로컬 실험이에요. 부하를 걸어 확률을 재지는 않았어요. 확인한 날 2026-12-25

> [!note]- 8부. OAuth 2.0 권한 위임
>
> **[[AS-8부_OAuth_권한_위임#^as-28|28장]]**
>
> - [RFC 6749 1.1절 역할, 3.3절 범위](https://www.rfc-editor.org/rfc/rfc6749.html), [RFC 9700 2.3절](https://www.rfc-editor.org/rfc/rfc9700.html)
> - [Spring 인가 서버 설정](https://docs.spring.io/spring-security/reference/servlet/oauth2/authorization-server/index.html)
> - 실행한 것: `ch28.FourRoles`. **증거의 수준**: 로컬 인가 서버에서 실행. 제공자마다의 허락 화면은 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-8부_OAuth_권한_위임#^as-29|29장]]**
>
> - [RFC 6749 4.1절](https://www.rfc-editor.org/rfc/rfc6749.html#section-4.1), [RFC 9700 2.1절, 4.1절](https://www.rfc-editor.org/rfc/rfc9700.html)
> - Spring Security 7.1.3 소스: `OAuth2AuthorizationCodeAuthenticationProvider`
> - 실행한 것: `ch29.CodeOnce`. **증거의 수준**: 소스에서 확인하고 로컬에서 실행. 앞부분과 호스트만 견주는 두 방법은 견주려고 만든 함수예요. 확인한 날 2026-12-25
>
> **[[AS-8부_OAuth_권한_위임#^as-30|30장]]**
>
> - [RFC 7636 PKCE](https://www.rfc-editor.org/rfc/rfc7636.html), [RFC 9700 2.1.1절, 4.5절](https://www.rfc-editor.org/rfc/rfc9700.html), [OIDC Core 3.1.3.7절](https://openid.net/specs/openid-connect-core-1_0.html#IDTokenValidation)
> - 실행한 것: `ch30.ThreeValues`, 과제 `cards.Oidc`. **증거의 수준**: 로컬 인가 서버와 직접 만든 작은 클라이언트로 실행. ID 토큰의 서명 확인은 이 실험에서 생략했어요([[AS-10부_토큰_형식과_검증_정책#^as-37|37장]]에서 봐요). 확인한 날 2026-12-25
>
> **[[AS-8부_OAuth_권한_위임#^as-31|31장]]**
>
> - [RFC 9700 2.1.2절, 2.4절](https://www.rfc-editor.org/rfc/rfc9700.html), [RFC 8628 기기 흐름](https://www.rfc-editor.org/rfc/rfc8628.html), [RFC 8252 네이티브 앱](https://www.rfc-editor.org/rfc/rfc8252.html), [OAuth 2.1 초안](https://datatracker.ietf.org/doc/draft-ietf-oauth-v2-1/)
> - [Spring 인가 서버의 처음 설정](https://docs.spring.io/spring-security/reference/servlet/oauth2/authorization-server/configuration-model.html)
> - 실행한 것: `ch31.Grants`. **증거의 수준**: 로컬 인가 서버에서 실행. 진짜 TV와 휴대전화는 쓰지 않았어요. 확인한 날 2026-12-25

> [!note]- 9부. OIDC, 본인확인, 계정 연결
>
> **[[AS-9부_OIDC_본인확인_계정_연결#^as-32|32장]]**
>
> - [OpenID Connect Core 1.0](https://openid.net/specs/openid-connect-core-1_0.html), [Discovery 1.0](https://openid.net/specs/openid-connect-discovery-1_0.html)
> - [Spring OAuth 2.0 로그인](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html), Spring Security 7.1.3 소스: `OidcIdTokenValidator`, `OidcUserService`
> - 실행한 것: `ch32.OidcClient`, `ch32.WrongProof`. **증거의 수준**: 두 서버를 따로 켜고 진짜 HTTP로 실행. 두 서버 사이는 시험이라 HTTP예요. 확인한 날 2026-12-25
>
> **[[AS-9부_OIDC_본인확인_계정_연결#^as-33|33장]]**
>
> - [OIDC Core 5.7절, 8.1절](https://openid.net/specs/openid-connect-core-1_0.html), [구글 OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect), [OWASP 인증](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
> - 실행한 것: `ch33.MergeByEmail`, `ch33.Linking`, 기준 파일 `identity.py`. **증거의 수준**: 로컬 웹과 H2에서 실행. 제공자의 확인은 끝난 것으로 두고 뒤쪽만 시험했어요. 확인한 날 2026-12-25
>
> **[[AS-9부_OIDC_본인확인_계정_연결#^as-34|34장]]**
>
> - [KISA 본인확인 용어](https://identity.kisa.or.kr/web/main/contents/M010-05), [KISA 본인확인·연계정보 자료실](https://www.kisa.or.kr/2060308)
> - 정보통신망법 제23조의6: 조문을 옮긴 [IT위키 사본](https://www.itwiki.kr/w/%EC%A0%95%EB%B3%B4%ED%86%B5%EC%8B%A0%EB%A7%9D_%EC%9D%B4%EC%9A%A9%EC%B4%89%EC%A7%84_%EB%B0%8F_%EC%A0%95%EB%B3%B4%EB%B3%B4%ED%98%B8_%EB%93%B1%EC%97%90_%EA%B4%80%ED%95%9C_%EB%B2%95%EB%A5%A0_%EC%A0%9C23%EC%A1%B0%EC%9D%986)에서 읽음. [국가법령정보센터](https://www.law.go.kr/법령/정보통신망이용촉진및정보보호등에관한법률)는 본문이 열리지 않아 원문을 직접 보지 못함. 쓰기 전에 지금 조문을 다시 확인하세요
> - [카카오 로그인 활용하기](https://developers.kakao.com/docs/latest/kakaologin/utilize), [PASS 앱 소개(본인확인과 PASS 인증서를 따로 적음)](https://apps.apple.com/kr/app/pass-by-u/id1147394645)
> - 실행한 것: `models/34_identity`. **증거의 수준**: 지어낸 값으로 한 계산. 실제 본인확인 연동은 **하지 않았고** 연동 규격 문서도 보지 못했어요. 법 조문은 사본으로 확인했으니 원문을 다시 보세요. 확인한 날 2026-12-25
>
> **[[AS-9부_OIDC_본인확인_계정_연결#^as-35|35장]]**
>
> - [카카오 로그인 이해하기](https://developers.kakao.com/docs/ko/kakaologin/common), [구글 OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect), [애플 로그인(WWDC22)](https://developer.apple.com/videos/play/wwdc2022/10122/)
> - [Spring OAuth 2.0 로그인 설정](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/core.html)
> - 실행한 것: `ch35.Adapters`. **증거의 수준**: 공개 문서의 칸 이름을 본떠 지어낸 답으로 실행. 실제 제공자에는 연결하지 않았어요. 네이버 문서는 보지 못했어요. 확인한 날 2026-12-25

> [!note]- 10부. 토큰 형식과 검증 정책
>
> **[[AS-10부_토큰_형식과_검증_정책#^as-36|36장]]**
>
> - [RFC 7519 JWT](https://www.rfc-editor.org/rfc/rfc7519.html), [RFC 7515 JWS](https://www.rfc-editor.org/rfc/rfc7515.html), [RFC 7516 JWE](https://www.rfc-editor.org/rfc/rfc7516.html), [RFC 8725 JWT 모범 사례](https://www.rfc-editor.org/rfc/rfc8725.html)
> - 실행한 것: `ch36.ReadIt`. **증거의 수준**: Nimbus JOSE JWT 10.9.1과 스프링의 확인으로 실행. "토큰이 시키는 대로" 확인하는 함수는 잘못을 보이려고 직접 쓴 것이고, 라이브러리의 동작이 아니에요. 확인한 날 2026-12-25
>
> **[[AS-10부_토큰_형식과_검증_정책#^as-37|37장]]**
>
> - [RFC 9068 JWT 액세스 토큰](https://www.rfc-editor.org/rfc/rfc9068.html), [RFC 7519 4.1.3절](https://www.rfc-editor.org/rfc/rfc7519.html), [RFC 8725 3.11절 종류 적기](https://www.rfc-editor.org/rfc/rfc8725.html)
> - [Spring 자원 서버 JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html), 소스 `JwtValidators`
> - 실행한 것: `ch37.OneByOne`, 과제 `cards.Tokens`. **증거의 수준**: 우리 키로 서명한 시험 토큰으로 실행. YAML 설정은 문서에서 옮겼고 이 장에서 돌리지는 않았어요. 확인한 날 2026-12-25
>
> **[[AS-10부_토큰_형식과_검증_정책#^as-38|38장]]**
>
> - [RFC 7517 JWK](https://www.rfc-editor.org/rfc/rfc7517.html), [OIDC Core 10.1.1절](https://openid.net/specs/openid-connect-core-1_0.html#RotateSigKeys)
> - Spring Security 7.1.3 소스 `NimbusJwtDecoder`(기억과 횟수 제한의 처음 값), [Nimbus JWKSourceBuilder](https://connect2id.com/products/nimbus-jose-jwt/examples/enhanced-jwk-retrieval)
> - 실행한 것: `ch38.Rotation`. **증거의 수준**: 로컬 키 게시판과 스프링 API로 실행. 기억하는 시간은 1초로 줄였어요. 5분은 라이브러리의 처음 값을 소스와 문서로 확인한 것이고 5분을 기다려 보지는 않았어요. 확인한 날 2026-12-25
>
> **[[AS-10부_토큰_형식과_검증_정책#^as-39|39장]]**
>
> - [RFC 7662 토큰 상태 조회](https://www.rfc-editor.org/rfc/rfc7662.html), [RFC 7009 토큰 끊기](https://www.rfc-editor.org/rfc/rfc7009.html)
> - [Spring 불투명 토큰](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/opaque-token.html), 소스 `SpringOpaqueTokenIntrospector`, `ClientSecretAuthenticationProvider`
> - 실행한 것: `ch39.LocalOrAsk`. **증거의 수준**: 인가 서버와 API를 따로 켜고 실행. 시간은 이 컴퓨터(CPU 4개) 하나에서 잰 값이라 여러분의 숫자는 달라요. 확인한 날 2026-12-25

> [!note]- 11부. Spring 인가 서버와 자원 서버
>
> **[[AS-11부_Spring_인가_서버와_자원_서버#^as-40|40장]]**
>
> - [Spring Authorization Server 핵심 부품](https://docs.spring.io/spring-security/reference/servlet/oauth2/authorization-server/core-model-components.html): 메모리 저장은 개발과 시험에서만
> - [RFC 9700 OAuth 보안 권고](https://www.rfc-editor.org/rfc/rfc9700.html)
> - 실행한 것: `40_cost.py`, `ch40.Restart`. **증거의 수준**: 비용은 지어낸 가정으로 셈한 것. 다시 켜기는 서버를 실제로 껐다 켜며 실행했고, DB는 같은 프로그램 안의 H2, 키 보관소는 메모리에 남겨 둔 키로 흉내 냈어요. 관리형 서비스는 써 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-11부_Spring_인가_서버와_자원_서버#^as-41|41장]]**
>
> - [RFC 8414 인가 서버 메타데이터](https://www.rfc-editor.org/rfc/rfc8414.html), [OIDC Discovery](https://openid.net/specs/openid-connect-discovery-1_0.html)
> - [RFC 9700 2.1 돌아올 주소](https://www.rfc-editor.org/rfc/rfc9700.html), [RFC 8252 7.3 루프백](https://www.rfc-editor.org/rfc/rfc8252.html)
> - [Spring 자원 서버: 켜질 때의 동작](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
> - 실행한 것: `ch41.FullTrip`, 기준 코드 `CodeFlowTest`. **증거의 수준**: 이 컴퓨터 안의 인가 서버로 실행. 바깥 제공자마다 주소를 견주는 법이 조금씩 달라요. 확인한 날 2026-12-25
>
> **[[AS-11부_Spring_인가_서버와_자원_서버#^as-42|42장]]**
>
> - [Spring 자원 서버: JWT가 처리되는 방법](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html), [발급자가 여럿일 때](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/multitenancy.html)
> - [RFC 6750 Bearer 토큰](https://www.rfc-editor.org/rfc/rfc6750.html)
> - 실행한 것: `ch42.InsideFilter`, 기준 코드 `TokenTest`. **증거의 수준**: 스프링 시큐리티 7.1.3으로 실행. 멈춘 자리는 자리마다 표시를 남기는 코드를 끼워 넣어 봤어요. 확인한 날 2026-12-25
>
> **[[AS-11부_Spring_인가_서버와_자원_서버#^as-43|43장]]**
>
> - [Spring OAuth 2.0 시험](https://docs.spring.io/spring-security/reference/servlet/test/mockmvc/oauth2.html): `jwt()`가 넣는 것
> - [OWASP WSTG](https://owasp.org/www-project-web-security-testing-guide/), [OWASP ASVS](https://owasp.org/www-project-application-security-verification-standard/)
> - 실행한 것: `ch43.WhatMocksSkip`, `browser/43-real`, 기준 코드의 시험 30개. **증거의 수준**: 결함 여섯 개를 심어 실행. 알아챈 결과는 각 시험에 무엇을 적었는지에 달려 있어요. 브라우저는 Chromium 하나예요. 확인한 날 2026-12-25

> [!note]- 12부. 갱신, 회수, 로그아웃
>
> **[[AS-12부_갱신_회수_로그아웃#^as-44|44장]]**
>
> - [OWASP ASVS 5.0 V7 세션, V10 OAuth](https://github.com/OWASP/ASVS/tree/v5.0.0/5.0/en), [NIST SP 800-63B-4](https://pages.nist.gov/800-63-4/sp800-63b.html)
> - 소스 `TokenSettings`, `OAuth2RefreshTokenGenerator`, `JwtTimestampValidator`(스프링 시큐리티 7.1.3)
> - 실행한 것: `44_lifetime.py`, `ch44.Skew`. **증거의 수준**: 갱신 횟수와 다시 로그인 횟수는 지어낸 이용 기록으로 셈했어요. 시계의 차이는 검증기의 시계를 바꿔 넣어 실행했고, 컴퓨터의 시계를 실제로 틀지는 않았어요. 확인한 날 2026-12-25
>
> **[[AS-12부_갱신_회수_로그아웃#^as-45|45장]]**
>
> - [RFC 9700 2.2.2, 4.14 갱신 토큰](https://www.rfc-editor.org/rfc/rfc9700.html), [OWASP ASVS 5.0 V10](https://github.com/OWASP/ASVS/tree/v5.0.0/5.0/en)
> - 소스 `OAuth2RefreshTokenAuthenticationProvider`, `OAuth2RefreshTokenGenerator`(스프링 시큐리티 7.1.3)
> - 실행한 것: `ch45.RealRefresh`, `ch45.Family`, `ch45.OneRefresh`, 기준 코드 `rotation.py`. **증거의 수준**: 동시에 바꾸기는 PostgreSQL 연결 둘로 50번 실행. 화면 다섯은 한 프로그램 안의 스레드 다섯이고 진짜 전화기가 아니에요. 확인한 날 2026-12-25
>
> **[[AS-12부_갱신_회수_로그아웃#^as-46|46장]]**
>
> - [OIDC RP-Initiated Logout](https://openid.net/specs/openid-connect-rpinitiated-1_0.html), [Back-Channel Logout](https://openid.net/specs/openid-connect-backchannel-1_0.html)
> - [RFC 7009 토큰 끊기](https://www.rfc-editor.org/rfc/rfc7009.html), [Spring OIDC 로그아웃](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/logout.html), [OWASP 세션 관리](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)
> - 실행한 것: `ch46.WhatEnds`, `cards.Oidc`의 E05. **증거의 수준**: 인가 서버와 웹 앱을 따로 켜고 기기 두 대 몫의 쿠키와 토큰으로 실행. 카카오와 구글의 로그아웃은 돌려 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-12부_갱신_회수_로그아웃#^as-47|47장]]**
>
> - [OWASP ASVS 5.0 V7.4 세션 끝내기](https://github.com/OWASP/ASVS/tree/v5.0.0/5.0/en), [RFC 7662 토큰 상태 조회](https://www.rfc-editor.org/rfc/rfc7662.html)
> - 실행한 것: `ch47.FiveWays`. **증거의 수준**: 장부는 같은 프로그램 안의 메모리로 흉내 냈고, 멈추는 것도 표시 하나로 만들었어요. 진짜 Redis의 복제 지연이나 네트워크 끊김은 재지 않았어요. 확인한 날 2026-12-25

> [!note]- 13부. 브라우저, 모바일, 실시간 연결
>
> **[[AS-13부_브라우저_모바일_실시간_연결#^as-48|48장]]**
>
> - [RFC 10017 브라우저 앱의 OAuth](https://www.rfc-editor.org/rfc/rfc10017.html), [Spring OAuth2 Client](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/index.html), [Spring CSRF와 SPA](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)
> - [MDN Web Locks API](https://developer.mozilla.org/en-US/docs/Web/API/Web_Locks_API), [MDN BroadcastChannel](https://developer.mozilla.org/en-US/docs/Web/API/BroadcastChannel)
> - 소스 `OAuth2ClientConfigurerUtils`, `InMemoryOAuth2AuthorizedClientService`(스프링 시큐리티 7.1.3)
> - 실행한 것: `browser/48-homes`, `48-strict`, `48-tabs`, `ch48.SameName`. **증거의 수준**: 인가 서버와 BFF를 따로 켜고 진짜 Chromium으로 실행. 탭 실험의 인가 서버는 45장의 규칙을 흉내 낸 작은 서버예요. 확인한 날 2026-12-25
>
> **[[AS-13부_브라우저_모바일_실시간_연결#^as-49|49장]]**
>
> - [RFC 8252 설치형 앱의 OAuth](https://www.rfc-editor.org/rfc/rfc8252.html), [RFC 9449 DPoP](https://www.rfc-editor.org/rfc/rfc9449.html)
> - [안드로이드 Auth Tab](https://developer.chrome.com/docs/android/custom-tabs/guide-auth-tab), [안드로이드 Keystore](https://developer.android.com/privacy-and-security/keystore)
> - [애플 ASWebAuthenticationSession](https://developer.apple.com/documentation/authenticationservices/aswebauthenticationsession), [애플 키체인 접근 조건](https://developer.apple.com/documentation/security/ksecattraccessiblewhenunlockedthisdeviceonly)
> - 소스 `DPoPAuthenticationProvider`, `DPoPProofReplayValidator`, `OAuth2ResourceServerConfigurer`(스프링 시큐리티 7.1.3)
> - 실행한 것: `ch49.Native`, `ch49.BoundKey`. **증거의 수준**: 루프백과 DPoP는 이 컴퓨터에서 실행. 휴대전화의 브라우저 기능, 앱 링크, 보관소는 문서로만 확인했어요. 확인한 날 2026-12-25
>
> **[[AS-13부_브라우저_모바일_실시간_연결#^as-50|50장]]**
>
> - [Spring Security WebSocket](https://docs.spring.io/spring-security/reference/servlet/integrations/websocket.html), [OWASP WebSocket 보안](https://cheatsheetseries.owasp.org/cheatsheets/WebSocket_Security_Cheat_Sheet.html)
> - [RFC 6455 WebSocket](https://www.rfc-editor.org/rfc/rfc6455.html), [STOMP 1.2](https://stomp.github.io/stomp-specification-1.2.html)
> - 실행한 것: `ch50.Live`(I01~I06). **증거의 수준**: 진짜 WebSocket 연결을 스프링 서버 하나와 자바 클라이언트로 실행. 브라우저와 여러 서버, 메시지 중개 서버(RabbitMQ 등)는 돌려 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-13부_브라우저_모바일_실시간_연결#^as-51|51장]]**
>
> - [HTML 표준 SSE](https://html.spec.whatwg.org/multipage/server-sent-events.html), [RFC 6750 베어러 토큰](https://www.rfc-editor.org/rfc/rfc6750.html), [RFC 9700 OAuth 보안](https://www.rfc-editor.org/rfc/rfc9700.html)
> - [FCM 등록 관리](https://firebase.google.com/docs/cloud-messaging/manage-tokens), [FCM 등록 토큰에서 FID로](https://firebase.google.com/docs/cloud-messaging/migrate/tokens-to-fids)
> - 실행한 것: `ch51.Feed`, `ch51.Push`. **증거의 수준**: SSE는 진짜 HTTP 연결로, 등록 표는 H2로 실행. 푸시 서비스와 메일은 목록으로 흉내 냈고 실제로 보내지 않았어요. 확인한 날 2026-12-25

> [!note]- 14부. MSA, 게이트웨이, 장치 신뢰
>
> **[[AS-14부_MSA_게이트웨이_장치_신뢰#^as-52|52장]]**
>
> - [nginx auth_request](https://nginx.org/en/docs/http/ngx_http_auth_request_module.html), [nginx proxy 모듈](https://nginx.org/en/docs/http/ngx_http_proxy_module.html)
> - [RFC 9700 2.3절 접근 토큰의 권한 제한](https://www.rfc-editor.org/rfc/rfc9700.html#section-2.3), [OWASP ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 4.1.3
> - OWASP [마이크로서비스 보안](https://cheatsheetseries.owasp.org/cheatsheets/Microservices_Security_Cheat_Sheet.html), [신원 전달 방식](https://cheatsheetseries.owasp.org/cheatsheets/Identity_Propagation_Patterns_Cheat_Sheet.html)
> - [스프링 시큐리티 X.509 인증](https://docs.spring.io/spring-security/reference/servlet/authentication/x509.html)
> - 실행한 것: `ch52.Gateway`(nginx 1.29, 스프링 앱 여섯). **증거의 수준**: 다섯 방식과 네 공격은 이 컴퓨터에서 실행. 방화벽이나 네트워크 정책으로 직접 접근을 막는 것은 돌려 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53|53장]]**
>
> - [RFC 8693 토큰 교환](https://www.rfc-editor.org/rfc/rfc8693.html) 1.1절, 4.1절, 5절, [RFC 8705 상호 TLS](https://www.rfc-editor.org/rfc/rfc8705.html) 3절
> - [RFC 9700 4.15절 주인 행세를 하는 클라이언트](https://www.rfc-editor.org/rfc/rfc9700.html#section-4.15), [OWASP ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.3.3
> - [OWASP 신원 전달 방식](https://cheatsheetseries.owasp.org/cheatsheets/Identity_Propagation_Patterns_Cheat_Sheet.html)
> - 소스 `OAuth2TokenExchangeAuthenticationProvider`, `DefaultOAuth2TokenCustomizers`, `JwtValidators`(스프링 시큐리티 7.1.3)
> - 실행한 것: `ch53.FourCalls`(인가 서버와 정산 서비스를 상호 TLS로). **증거의 수준**: 네 방법, 범위 넓어짐, 묶인 인증서는 이 컴퓨터에서 실행. 서비스 메시와 상용 인가 서버는 돌려 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-14부_MSA_게이트웨이_장치_신뢰#^as-54|54장]]**
>
> - [Redis Pub/Sub의 전달 보장](https://redis.io/docs/latest/develop/pubsub/), [Redis Streams](https://redis.io/docs/latest/develop/data-types/streams/)
> - [OWASP ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.3.2
> - 실행한 것: `models/54_window.py`(1초 단위 흉내), `ch54.StaleWindow`(Redis 8.2). **증거의 수준**: 50초와 109초, 225초는 계산, 놓친 알림은 이 컴퓨터의 진짜 Redis 한 대로 확인. 여러 컴퓨터와 긴 장애는 돌려 보지 않았어요. 확인한 날 2026-12-25
>
> **[[AS-14부_MSA_게이트웨이_장치_신뢰#^as-55|55장]]**
>
> - [AWS IoT Core의 X.509 클라이언트 인증서](https://docs.aws.amazon.com/iot/latest/developerguide/x509-client-certs.html), [AWS IoT Core 보안 권고](https://docs.aws.amazon.com/iot/latest/developerguide/security-best-practices.html)
> - [RFC 8446 TLS 1.3](https://www.rfc-editor.org/rfc/rfc8446.html) 4.4.2절, [RFC 8725 JWT 보안 권고](https://www.rfc-editor.org/rfc/rfc8725.html) 3.11절
> - [스프링 시큐리티 X.509 인증](https://docs.spring.io/spring-security/reference/servlet/authentication/x509.html)
> - 실행한 것: `ch55.MockLock`. **증거의 수준**: 서버, 상호 TLS, 서명과 중복 확인은 이 컴퓨터에서 실행. 자물쇠는 프로그램이고, 진짜 장치, 무선 통신, 보안 칩은 돌려 보지 않았어요. 확인한 날 2026-12-25

> [!note]- 15부. 애플리케이션과 데이터 보호
>
> **[[AS-15부_애플리케이션과_데이터_보호#^as-56|56장]]**
>
> - OWASP, [Authorization Decisions and Output Handling](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Decisions_And_Output_Handling_Cheat_Sheet.html), [Mass Assignment](https://cheatsheetseries.owasp.org/cheatsheets/Mass_Assignment_Cheat_Sheet.html)
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.2.3, 14.2.6, 15.3.1, 15.3.3
> - 실행한 것: `ch56.Fields`, `./lab G01`. **증거의 수준**: 진짜 HTTP와 H2로 확인. 지역이 여럿인 관리자와 아주 많은 줄은 돌리지 않음. 확인한 날 2026-12-25
>
> **[[AS-15부_애플리케이션과_데이터_보호#^as-57|57장]]**
>
> - OWASP, [SQL Injection Prevention](https://cheatsheetseries.owasp.org/cheatsheets/SQL_Injection_Prevention_Cheat_Sheet.html), [File Upload](https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html), [Server Side Request Forgery Prevention](https://cheatsheetseries.owasp.org/cheatsheets/Server_Side_Request_Forgery_Prevention_Cheat_Sheet.html), [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 1.2.4, 1.3.6, 2.2.1, 2.2.2, 5.2.1, 5.2.2, 5.2.6, 5.3.2, 15.3.2
> - Spring Boot, [MultipartProperties](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/servlet/autoconfigure/MultipartProperties.html). AWS, [IMDSv2와 SSRF](https://aws.amazon.com/blogs/security/defense-in-depth-open-firewalls-reverse-proxies-ssrf-vulnerabilities-ec2-instance-metadata-service/)
> - 실행한 것: `ch57.Inputs`. **증거의 수준**: H2, 진짜 HTTP 업로드, 이 컴퓨터 안의 가짜 안쪽 서버로 확인. 진짜 클라우드의 자격 주소, DNS 바꿔치기, 악성 파일 검사 도구는 돌리지 않음. 확인한 날 2026-12-25
>
> **[[AS-15부_애플리케이션과_데이터_보호#^as-58|58장]]**
>
> - OWASP, [Cryptographic Storage](https://cheatsheetseries.owasp.org/cheatsheets/Cryptographic_Storage_Cheat_Sheet.html), [Key Management](https://cheatsheetseries.owasp.org/cheatsheets/Key_Management_Cheat_Sheet.html), [Secrets Management](https://cheatsheetseries.owasp.org/cheatsheets/Secrets_Management_Cheat_Sheet.html), [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 11.1.1, 11.1.2, 13.3.1, 13.3.2
> - NIST, [SP 800-88 Rev. 2](https://csrc.nist.gov/pubs/sp/800/88/r2/final)와 [자주 묻는 질문](https://csrc.nist.gov/files/pubs/sp/800/88/r2/final/docs/sp800-88r2-faq.pdf)의 암호학적 삭제
> - 실행한 것: `ch58.KeyCare`. **증거의 수준**: JDK의 암호 기능으로 진짜 잠그고 풀었음. 키 보관소와 보험사는 프로그램 안에서 흉내 냈고, 클라우드 KMS와 하드웨어 장치는 쓰지 않음. 확인한 날 2026-12-25
>
> **[[AS-15부_애플리케이션과_데이터_보호#^as-59|59장]]**
>
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 7.4.2, 14.2.7
> - 카카오, [카카오 로그인 이해하기](https://developers.kakao.com/docs/latest/ko/kakaologin)의 연결 해제
> - 개인정보 보호법 제21조: 조문을 옮긴 [네플라 법률위키](https://www.nepla.ai/wiki/it-정보-방송통신/개인정보-위치정보-신용정보/-유권해석-개인정보-보호법-제21조-개인정보의-파기-zxk9e6w71n7m)(2025-03-13 시행판)에서 읽음. [국가법령정보센터](https://www.law.go.kr/LSW/lsInfoP.do?efYd=0&lsId=011357)는 본문이 열리지 않아 원문을 직접 대조하지 못했고, 2026년 3월 개정 뒤에도 같은지는 **확인 필요**
> - 실행한 것: `ch59.Leave`. **증거의 수준**: H2와 메모리 캐시로 한 프로그램 안에서 확인. 진짜 제공자, 여러 서비스의 이벤트, 진짜 백업 도구는 쓰지 않음. 확인한 날 2026-12-25

> [!note]- 16부. 보안 운영과 장애 대응
>
> **[[AS-16부_보안_운영과_장애_대응#^as-60|60장]]**
>
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 16.1~16.5, [Logging Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html)의 "Data to exclude"
> - Google, [SRE Workbook: Alerting on SLOs](https://sre.google/workbook/alerting-on-slos/)
> - W3C, [Trace Context](https://www.w3.org/TR/trace-context/)
> - IETF, [RFC 6750](https://www.rfc-editor.org/rfc/rfc6750) 3절
> - 실행한 것: `ch60.Events`, `lab10-one#audit`. **증거의 수준**: 진짜 톰캣과 nginx 1.29의 로그, H2의 감사 표로 확인. 세기의 여섯 상황은 지어낸 요청이고, 오류 수집 도구는 흉내 낸 것. 확인한 날 2026-12-25
>
> **[[AS-16부_보안_운영과_장애_대응#^as-61|61장]]**
>
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 13.1.2, 13.1.3, 16.5.2, 16.5.3
> - Spring Security, [OAuth 2.0 Resource Server JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)의 시간 제한과 기억
> - AWS, [Exponential Backoff And Jitter](https://aws.amazon.com/blogs/architecture/exponential-backoff-and-jitter/), [Timeouts, retries, and backoff with jitter](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter)
> - Redis, [CLIENT PAUSE](https://redis.io/docs/latest/commands/client-pause/)
> - IETF, [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110) 10.2.3절(Retry-After), 15.3.3절(202), 15.6.4절(503)
> - 실행한 것: `ch61.Outage`(진짜 Redis 8.2를 `CLIENT PAUSE`로 멈춤), `61_herd.py`(계산). **증거의 수준**: 한 컴퓨터에서 확인. 여러 서버, 진짜 네트워크 끊김, Redis가 데이터를 잃는 경우는 돌리지 않음. 초 단위 시간은 돌릴 때마다 조금 달라요. 확인한 날 2026-12-25
>
> **[[AS-16부_보안_운영과_장애_대응#^as-62|62장]]**
>
> - NIST, [SP 800-61r3](https://nvlpubs.nist.gov/nistpubs/specialpublications/nist.sp.800-61r3.pdf) RS.AN-06, RS.AN-07, RS.MI-01, RC.RP-04, ID.IM
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 7.4.3
> - 실행한 것: `ch62.Drill`. **증거의 수준**: H2와 이 자리에서 만든 키로 한 프로그램 안에서 확인. 여러 서버의 공개키 기억을 한꺼번에 비우는 일, 진짜 조사 도구, 법이 정한 신고는 해 보지 않음. 확인한 날 2026-12-25
>
> **[[AS-16부_보안_운영과_장애_대응#^as-63|63장]]**
>
> - GitHub, [Secure use reference](https://docs.github.com/en/actions/reference/security/secure-use), [Workflow dependency lockfiles](https://docs.github.com/en/actions/concepts/security/workflow-dependency-lockfiles)(잠금 파일, 2026-11-28에 저장된 판으로 읽음)
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 13.4.1, 13.4.2, 15.1.1, 15.1.2, 15.2.1
> - 지원 기간: [Spring 지원 정책](https://spring.io/blog/2025/02/13/support-policy-updates), [PostgreSQL 버전 정책](https://www.postgresql.org/support/versioning/), Spring Boot, Redis, nginx의 날짜는 [endoflife.date](https://endoflife.date/)에서 읽음
> - 실행한 것: `scripts/63-evidence`. **증거의 수준**: 실습 폴더의 진짜 jar 109개로 목록을 만들고, 바뀐 배포와 지난 커밋과 CI 파일은 임시 폴더에 지어내 검사. 진짜 CI와 배포는 돌리지 않음. 확인한 날 2026-12-25

> [!note]- 17부. 검증과 설계 검토
>
> **[[AS-17부_검증과_설계_검토#^as-64|64장]]**
>
> - OWASP, [Authorization Testing Automation Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Testing_Automation_Cheat_Sheet.html), [Authorization Regression Testing Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Regression_Testing_Cheat_Sheet.html)
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.1.1, 8.1.3, 8.2.2
> - 실행한 것: `ch64.MatrixTests`. **증거의 수준**: 진짜 HTTP와 진짜 서명, H2에 지어낸 사람 아홉 명으로 확인. 결함 여덟 개는 손으로 골라 심음. 브라우저와 앱의 칸은 이 실험에 없고 각각 [[AS-5부_세션과_브라우저_보안#^as-17|17장]]과 [[AS-12부_갱신_회수_로그아웃#^as-45|45장]]의 실험을 가리킴. 확인한 날 2026-12-25
>
> **[[AS-17부_검증과_설계_검토#^as-65|65장]]**
>
> - Spring Framework, [시험의 트랜잭션](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html), [트랜잭션에 묶인 이벤트](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html)
> - Spring Boot, [스프링 부트 시험하기](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html)
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 2.3.3, 16.3.2
> - 실행한 것: `ch65.SideEffects`. **증거의 수준**: 진짜 HTTP와 H2, 자물쇠와 알림을 받는 쪽은 이 컴퓨터의 가짜 서버. "되돌리는 시험"은 스프링 시험 도구 대신 같은 모양의 트랜잭션으로 재현. 확인한 날 2026-12-25
>
> **[[AS-17부_검증과_설계_검토#^as-66|66장]]**
>
> - Spring Security, [처음 시작하기(서블릿)](https://docs.spring.io/spring-security/reference/servlet/getting-started.html), [메서드 보안](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html), [메서드 보안(리액티브)](https://docs.spring.io/spring-security/reference/reactive/authorization/method.html), [보안 머리글](https://docs.spring.io/spring-security/reference/features/exploits/headers.html)
> - IETF, [RFC 6797](https://www.rfc-editor.org/rfc/rfc6797) 7.2절
> - 실행한 것: `ch66.Defaults`. **증거의 수준**: 서버를 진짜로 켜서 확인. 모두 http이고 로그인은 HTTP Basic. "기억" 칸은 지어낸 흔한 착각이고 설문이 아님. 확인한 날 2026-12-25
>
> **[[AS-17부_검증과_설계_검토#^as-67|67장]]**
>
> - OWASP, [Threat Modeling Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Threat_Modeling_Cheat_Sheet.html), [Threat Modeling Manifesto](https://www.threatmodelingmanifesto.org/)
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.1.1, 8.1.2
> - 실행한 것: `models/67_handover`. **증거의 수준**: 통합 프로젝트의 문서와 코드를 진짜로 견줌. "그림만 넘긴 인수"는 지어낸 반례. 진짜 다른 팀에 넘겨 보지는 않음. 확인한 날 2026-12-25

> [!note]- 18부. 돌멩이 서비스 종합 프로젝트와 면접
>
> **[[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-68|68장]]**
>
> - IETF, [RFC 9068](https://www.rfc-editor.org/rfc/rfc9068) 2.2.3절, 4절, [RFC 9700](https://www.rfc-editor.org/rfc/rfc9700) 2.1.1절, 2.2.2절
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.3.1, [Authorization Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
> - 실행한 것: `cap/L01`, `cap/L02`, `cap/boundary`. **증거의 수준**: 프로세스 넷을 이 컴퓨터에 따로 켜고 https로 부름. 인증서는 켤 때 만든 시험용. 한 계정과 한 컴퓨터라 운영의 격리는 확인하지 않음. 확인한 날 2026-12-25
>
> **[[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-69|69장]]**
>
> - IETF, [RFC 9110](https://www.rfc-editor.org/rfc/rfc9110) 15.3.3절, 15.5.10절
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 2.3.3
> - H2, [DATEDIFF 함수](https://www.h2database.com/html/functions.html#datediff)
> - 실행한 것: `cap/L03`, `cap/L05`, `cap/table`의 9와 11. **증거의 수준**: 겹침은 한 컴퓨터에서 서른 번. 자물쇠는 번호를 기억하는 가짜. 부하와 진짜 장치는 확인하지 않음. 확인한 날 2026-12-25
>
> **[[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-70|70장]]**
>
> - IETF, [RFC 7662](https://www.rfc-editor.org/rfc/rfc7662), [RFC 7009](https://www.rfc-editor.org/rfc/rfc7009)
> - OpenID, [백채널 로그아웃 1.0](https://openid.net/specs/openid-connect-backchannel-1_0.html), [RP 시작 로그아웃 1.0](https://openid.net/specs/openid-connect-rpinitiated-1_0.html)
> - OWASP, [ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 7.4.1, 7.5.2
> - 실행한 것: `cap/L04`, `cap/L04-before`, `cap/L05`, `cap/table`의 7, 8, 12. **증거의 수준**: 한 컴퓨터에서 잰 한 번의 값. 요청 사이의 간격(5ms쯤)과 컴퓨터의 바쁜 정도만큼 어긋남. 진짜 전화, 푸시 회사, 외부 제공자는 확인하지 않음. 확인한 날 2026-12-25
>
> **[[AS-18부_돌멩이_서비스_종합_프로젝트와_면접#^as-71|71장]]**
>
> - 마이클 나이가드, [Documenting Architecture Decisions](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions)
> - IETF, [RFC 9700](https://www.rfc-editor.org/rfc/rfc9700) 2.2.2절, 4.14절
> - 실행한 것: `cap/table`(인수 시험 14가지), `cap/L05`, `cap/browser`, `cap/contract`. **증거의 수준**: 프로세스 넷과 진짜 브라우저로 이 컴퓨터에서 확인. 시연 시간은 한 번 잰 값. 면접과 발표의 조언은 시험으로 확인할 수 없는 의견이에요. 확인한 날 2026-12-25
