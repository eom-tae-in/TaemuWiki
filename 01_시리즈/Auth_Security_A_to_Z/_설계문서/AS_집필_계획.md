# 인증·인가 & 보안 A to Z 집필 계획

장 질문은 `AS_집필_지시서.md` 3절 그대로예요. 여기에는 장마다 무엇으로 증명할지만 적어요. 형식: **실험** / 일부러 깨 보기 / 연결한 과제 / 연습문제의 다른 업무.

## 부마다 할 일

| 부 | 장 | 실험 | 깨 보기 | 과제 | 연습문제의 업무 |
|---|---|---|---|---|---|
| 1 | 00 | quick.py, `ch00.SevenCalls`(1.1절 일곱 호출을 진짜 포트로) | 로그인 여부만 보는 판 | A01~A06 | 도서관 앱 |
| 1 | 01 | `ch01.FiveSubjects`(익명·세션·사용자 토큰·서비스·장치) | 서비스 계정의 행동을 사용자로 기록 | | 병원 접수 키오스크 |
| 1 | 02 | `ch02.FourRefusals`(브라우저와 API, WWW-Authenticate, 캐시) | 403에 무한 재시도, fetch가 로그인 HTML을 JSON으로 읽음 | | 배달 앱 |
| 1 | 03 | `ch03.Journey`(단계마다 믿은 것과 다시 본 것) | 본문의 userId 믿기 | | 항공 체크인 |
| 2 | 04 | `ch04.ThreeLosses`(원장 불일치 발견) | 가용성만 챙긴 판 | | 학원 출결 |
| 2 | 05 | `ch05.WhoSaysSo`, `ch05.ForwardedFor` | X-User-Id 믿기 | | 쇼핑몰 가격 |
| 2 | 06 | `ch06.StepUp`(FactorGrantedAuthority 시각, RFC 9470) | 토큰 재발급을 최근 인증으로 오해 | | 은행 조회와 이체 |
| 2 | 07 | `ch07.Canary`(표식 추적), `07_inventory.py` | userinfo JSON 통째 저장 | | 병원 문진 |
| 3 | 08 | `scripts/08-tls`(로컬 CA), `ch08.Wire`(중계기로 바이트 비교) | 검증을 끈 클라이언트 | | 회사 와이파이 |
| 3 | 09 | `ch09.FourTools`(해시·HMAC·서명·AES-GCM, 시간) | SHA-256 비밀번호 | | 전자 영수증 |
| 3 | 10 | `browser/10-cookies`(속성별 전송표) | 포트가 다르면 쿠키도 다르다고 믿기 | D06 | 하위 도메인 블로그 |
| 3 | 11 | `ch11.SharedCache`, 열린 리다이렉트, 뒤로 가기 | 개인 응답을 공유 캐시에 | | 이벤트 당첨 결과 |
| 4 | 12 | `ch12.Encoders`, `ch12.Upgrade` | bcrypt 72바이트 | K03 | 동호회 사이트 |
| 4 | 13 | `ch13.Throttle`, `ch13.SameAnswer` | 잠금 악용 | | 콘서트 예매 |
| 4 | 14 | `ch14.Totp`(RFC 6238 벡터), `browser/14-passkey`(가상 인증기) | 코드는 어느 사이트에 적었는지 모름 | | 회사 VPN |
| 4 | 15 | `ch15.Reset`(일회용, 동시 완료 하나, 세션 정리) | 읽고 나서 쓰는 완료 처리 | K04 | 게임 계정 |
| 5 | 16 | `ch16.SessionLife` | 고정된 세션 ID | D01 | 공용 PC |
| 5 | 17 | `browser/17-csrf` | 쿠키에 JWT 넣고 CSRF 끄기 | D03 D04 | 메일 전달 설정 |
| 5 | 18 | `browser/18-cors` | 모든 출처와 credentials | D05 | 파트너 위젯 |
| 5 | 19 | `browser/19-xss`(무해한 표식) | HttpOnly면 안전하다고 믿기 | | 게시판 |
| 6 | 20 | `ch20.WhichChain` | 순서가 뒤집힌 체인 | C05 D02 | 관리자 체인 |
| 6 | 21 | `ch21.Walkthrough`, `ch21.OtherThread` | 스레드 재사용 누수 | | 배치 업로드 |
| 6 | 22 | `ch22.SelfCall`, 세 문 | 자기 호출 | | 급여 명세 |
| 6 | 23 | `ch23.WhoAnswers` | Exception 핸들러가 삼킴 | F04 C06 | 파트너 API 오류 |
| 7 | 24 | `ch24.RoleScopeOwner` | 역할 하나로 다 정하기 | A05 G03 | 사내 위키 |
| 7 | 25 | 세 모델에 같은 요청 | 역할 폭발 | | 병원 차트 |
| 7 | 26 | `ch26.SameR1`(단건·목록·집계·내보내기·캐시 키) | 캐시 키에 지역이 없음 | A04 G02 | 프랜차이즈 주문번호 |
| 7 | 27 | `ch27.CheckThenAct`(PostgreSQL 경합) | 조회 뒤 변경 | G04 G05 G06 | 쿠폰 |
| 8 | 28 | `ch28.FourRoles`(동의 화면) | 범위를 다 요구하기 | | 사진 인화 |
| 8 | 29 | `ch29.CodeOnce`(재사용·만료·redirect) | 앞부분만 비교 | | 택배 위탁 |
| 8 | 30 | `ch30.ThreeValues` | 하나로 셋을 대신하기 | E02 E03 | 은행 번호표 |
| 8 | 31 | `ch31.Grants` | 비밀번호 직접 전달 | J01 | TV 앱 |
| 9 | 32 | `ch32.OidcClient` | 액세스 토큰을 로그인 증거로 | E01 E04 E06 | 대학 SSO |
| 9 | 33 | identity.py, `ch33.Linking` | 이메일 자동 병합 | B02~B06 | 쇼핑몰 통합 |
| 9 | 34 | `34_identity.py`(CI·DI 범위 모형) | CI를 기본 키로 | B01 | 축제 티켓 1인 1매 |
| 9 | 35 | `ch35.Adapters` | 제공자 차이를 if로 | | 애플 로그인 추가 |
| 10 | 36 | `ch36.ReadIt` | 디코드만 하는 인증 | F01 | 모바일 쿠폰 |
| 10 | 37 | `ch37.OneByOne` | aud를 안 보는 기본값 | F02 F03 | 회의실 예약 |
| 10 | 38 | `ch38.Rotation` | 새 키를 바로 쓰기 | F06 | 신분증 QR |
| 10 | 39 | `ch39.LocalOrAsk` | active만 보기 | F06 | 사내 게이트 |
| 11 | 40 | `40_cost.py`, 메모리 저장 뒤 재시작 | 재시작하면 모두 로그아웃 | | 사내 시스템 10개 |
| 11 | 41 | `ch41.FullTrip`, CodeFlowTest | 리다이렉트 불일치 | E01~E05 | |
| 11 | 42 | `ch42.InsideFilter` | 권한 접두어 | F05 | 파트너 권한 변환 |
| 11 | 43 | `ch43.WhatMocksSkip` | 모의 사용자만 있는 시험 | C02 C04 | 결제 웹훅 |
| 12 | 44 | `44_lifetime.py`, `ch44.Skew` | 30일짜리 액세스 토큰 | | 콜센터 |
| 12 | 45 | rotation.py, `ch45.RealRefresh` | 동시 갱신 두 번 | H02~H05 | 가족 공유 계정 |
| 12 | 46 | `ch46.WhatEnds` | 쿠키만 지우기 | H01 H06 E05 | 도서관 PC |
| 12 | 47 | `ch47.FiveWays` | 캐시가 늦게 아는 회수 | | 퇴사자 |
| 13 | 48 | `browser/48-homes`(SPA·SSR·BFF) | localStorage | J01 | 부동산 지도 |
| 13 | 49 | `ch49.Loopback` | 앱에 비밀값 넣기 | | 데스크톱 메모 앱 |
| 13 | 50 | channel.py, `ch50.Stomp` | 접속할 때만 검사 | I01~I06 | 시세방 |
| 13 | 51 | `ch51.Sse`, 푸시 | 알림에 내용 다 담기 | | 택배 알림 |
| 14 | 52 | `ch52.Gateway` | 게이트웨이만 믿기 | J02 | 사내 포털 |
| 14 | 53 | `ch53.FourCalls` | 만능 서비스 계정 | J03 | 보고서 배치 |
| 14 | 54 | `54_window.py`, `ch54.StaleWindow` | 유실된 무효화 이벤트 | J04 J05 | 회원 등급 할인 |
| 14 | 55 | `ch55.MockLock` | 사용자 토큰을 장치에 주기 | J06 L05 | 스마트 도어 |
| 15 | 56 | `ch56.Fields` | 엔티티를 그대로 받고 주기 | G01 | 인사 시스템 |
| 15 | 57 | `ch57.Inputs` | 이어 붙인 SQL, 내부 주소로 가는 요청 | | 프로필 사진 |
| 15 | 58 | `ch58.KeyCare` | 키 하나로 둘 다 | | 문자 발송 키 |
| 15 | 59 | `ch59.Leave` | 회원 행만 지우기 | | 구독 서비스 |
| 16 | 60 | audit.py, `ch60.Events` | 토큰을 로그에 | K01 K02 K05 | 학사 시스템 |
| 16 | 61 | `ch61.Outage` | 장애 때 검사 건너뛰기 | K06 | 병원 |
| 16 | 62 | `scripts/62-drill` | 증거부터 지우기 | K06 | 노트북 분실 |
| 16 | 63 | `scripts/63-evidence` | 버전을 안 적은 배포 | | 외주 인수 |
| 17 | 64 | `ch64.MatrixTests` | 거절 사례 없는 시험 | | |
| 17 | 65 | `ch65.SideEffects` | 상태 코드만 보기 | | |
| 17 | 66 | `ch66.Defaults`(MVC와 WebFlux) | 기억에 기댄 기본값 | | |
| 17 | 67 | `67_handover.py`, 위협 모델 | 그림만 넘기기 | | |
| 18 | 68~71 | `_실습/capstone` | | L01~L06 | |

## 통합 프로젝트

- `_실습/capstone`: 별도 프로세스 auth-server(`https://auth.example.test`), rental-api, web-bff(OIDC 클라이언트와 세션), 모의 자물쇠.
- 호스트 이름은 JDK `-Djdk.net.hosts.file`과 Chromium `--host-resolver-rules="MAP *.example.test 127.0.0.1"`. TLS는 로컬 CA. DB는 H2.
- 인수 시험 14가지(지시서 15.4), 10분 시연, L01~L06, OpenAPI.
- 71장 45분 설계 면접: 요구 5분, 신뢰 경계 7분, 토큰 흐름 10분, 인가와 데이터 8분, 회수와 장애 10분, 선택과 검증 5분.

## 부록

`AS_학습_로드맵`(증상 색인 포함), `AS_실습_안내`, `AS_연습문제`, `AS_연습문제_해설`, `AS_면접_질문`, `AS_45분_설계_면접`, `AS_설계_문서`, `AS_권한_행렬`, `AS_설계_결정문`(ADR-010 형식), `AS_API_계약`, `AS_운영_안내서`, `AS_용어_사전`, `AS_실습_과제와_기록`, `AS_검증_기록과_참고자료`, `AS_기준_코드`(19개), 합본 `Auth_Security_All_in_One`.
