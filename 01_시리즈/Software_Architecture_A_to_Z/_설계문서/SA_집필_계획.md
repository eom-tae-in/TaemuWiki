# 소프트웨어 아키텍처 교재 집필 계획 (64장 설계표)

장마다: 답 / 실험 / 깨 볼 것 / 관련 과제 / 연습문제의 다른 업무.

## 1부 처음 만나는 아키텍처와 변경 비용
00 보상이 바뀌면 왜 반납 코드도 고쳐야 할까? — 금액을 반납이 정하고 있어서. quick/FirstChange, ch00.FiveBalances(1000~1600의 까닭), ch00.Midnight(시간대). 깨기: 서버의 오늘 날짜로 정책 고르기. A01 A02 A03. ex: 영화관 조조할인.
01 파일을 폴더로 나누면 설계가 좋아질까? — 아니요. 규칙이 한곳에 모였는지가 문제. scripts/01-count(lab09의 파일·꾸러미·jar·프로세스 수), scripts/01-spread(엉킨 판과 모은 판에 같은 변경). 깨기: 클래스 넷에 흩어진 200. A05. ex: 배송비.
02 결합도와 응집도는 무엇을 보면? — 같이 바뀌는 이유. models/02_cochange, ch02.Arrows(ArchUnit 지표), ch02.SharedTable. 깨기: 남의 표 칸 이름. 네 결합: 공통 코드·공유 데이터·동시 배포·시간. A05. ex: 쿠폰.
03 좋은 구조는 어떻게 비교? — 같은 조건, 품질 시나리오. ch03.ThreeVersions(보상 장애 때 반납), models/03. 깨기: 시각 버그 고친 효과를 구조 덕으로. A04 A06. ex: 급식 알레르기.

## 2부 책임과 의존성을 코드에서 읽는 법
04 책임이 하나인지? — 바꿔 달라는 사람이 하나인지. scripts/04-conflict(실제 git 충돌), ch04. 깨기: 줄마다 클래스. A05. ex: 급여.
05 SOLID — 바뀌는 지점이 있을 때. ch05.Substitute(계약 시험), ch05.Principles. 깨기: 잠그지 않는 저장소로 대체. D02. ex: 알림 발송기.
06 DI와 DIP — 다른 말. ch06.Directions(컴파일·실행 방향). 깨기: 인터페이스가 어댑터 쪽에. C01 G03. ex: 환율.
07 두 번 보이면 공통화? — 바뀌는 이유가 같을 때만. ch07.CommonId, scripts/07-ripple(jdeps). 깨기: 공통 ID 규칙. B02?→C03. ex: 주소 형식.

## 3부 전략적 DDD와 도메인 탐색
08 '이용 가능' — ch08.Available(세 뜻, 까닭을 잃는 boolean). B01 B05. ex: 병원 '예약됨'.
09 이벤트 스토밍 — models/09_board(보드 검사기), 회의 대본. B02. ex: 도서 대출.
10 핵심 도메인과 컨텍스트 — ch10.OneBike(칸을 누가 쓰나). B06. ex: 온라인 서점.
11 컨텍스트 맵 — ch11.CityCodes(지자체 코드 번역, 미확인). B03. ex: 택배사 연동.

## 4부 전술적 DDD와 일관성 경계
12 식별자 — ch12.SameOrNot. C03. ex: 좌석과 좌석 등급.
13 한 객체로 묶어야? — ch13.OneBig(PG에서 경합). B04. ex: 장바구니와 재고.
14 언제 끝나고 무엇을 잠글까 — ch14.Transitions, ch14.HalfWay(PG). D01. ex: 세탁 주문.
15 규칙의 자리 — ch15.WhereRules(setter 우회), 단순 CRUD. ex: 회원 등급.

## 5부 계층형·헥사고날·클린
16 계층형 — ch16.*(세 구현, 규칙을 더할 때). ex: 사내 공지.
17 포트와 어댑터 — ch17.FourWays(HTTP·시험 × 메모리·JDBC). D02. ex: 프린터 큐.
18 클린·어니언 — ch18.Rings(ArchUnit onion, 호출 기록). 깨기: 유스케이스가 HTTP 응답을 앎. C01. ex: 주차 요금 정산기.
19 패키지 — ch19.Count(세 배치). G05. ex: 블로그.

## 6부 모듈형 모놀리스와 Spring Modulith
20 공개 API — ch20.Doors. C01 C02. ex: 결제 모듈.
21 빌드 모듈 — multi-maven/, multi-gradle/. C06. ex: 공용 라이브러리.
22 Modulith — ch22.*(내부·명명된 인터페이스·허용 의존·열린 모듈). G01 G02. ex: 주문·재고.
23 순환 — ch23.*(다섯 해법). G02. ex: 회원·주문.

## 7부 영속성과 트랜잭션
24 데이터 소유 — sql/24, ch24. B06 H01. ex: CRM.
25 JPA 노출 — ch25.*(JSON, 지연 로딩, 변경 감지). C05. ex: 상품 API.
26 트랜잭션 — ch26.*(자기 호출, 롤백, 전파, 연결 점유, 두 커밋). D03 D05 D06. ex: 이체 기록.
27 동시 요청 — ch27.FourWays(PG), ch27.Retry. D04 E05. ex: 좌석 예매.

## 8부 계약
28 명령·질의·이벤트 — contracts/, ch28. C02 C04. ex: 배달 주문.
29 조회의 유효기간 — ch29.StillOpen(네 정책). B05. ex: 항공 좌석.
30 경계의 번역 — ch30.CityFeed(계약 시험). B03 C03. ex: 날씨 API.
31 계약 변경 — ch31.FourPairs, openapi, asyncapi. J03 C04. ex: 주소 필드.

## 9부 이벤트 기반
32 무엇이 느슨해지나 — ch32.ThinOrFat. ex: 상품 가격 변경.
33 커밋 직후 — ch33.*(리스너, 발행 기록, 진짜로 죽이기). D06. ex: 회원 가입 메일.
34 두 번 전달 — ch34.*(중단, 여러 전달기, 독성, 청소, CDC). E06 F04. ex: 정산 파일.
35 한 번만 지급 — ch35.FiveArrivals, ch35.Race. E01~E05. ex: 지시서 16.2(본문의 질문), 별도로 환불.

## 10부 조회 모델
36 CQRS — ch36.ListCost. ex: 매출 화면.
37 최신 버전만? — projection.py, models/37. I01~I05. ex: 온도 센서/재고 증감.
38 이벤트 소싱 — ch38.WalletStream. I05. ex: 바둑 기보.
39 다시 만들기 — ch39.Rebuild. I06. ex: 검색 색인.

## 11부 마이크로서비스
40 증거 — models/40_evidence, ch40.NetworkOnly. J04. ex: 쇼핑몰.
41 지역별·업무별 — ch41.Placement. H04. ex: 학원 SaaS.
42 HTTP·gRPC·메시지 — ch42.*, models/42. J01 J02. ex: 환율 호출.
43 통합 조회 — ch43.Compose. J01. ex: 마이페이지.

## 12부 여러 서비스에 걸친 업무
44 지역 정지 — ch44.StopRace(순서를 모두). B05. ex: 상점 폐점.
45 사가 — ch45.Unlock. ex: 여행 예약/3D 프린터.
46 오케스트레이션 — ch46.TwoWays. ex: 이사 예약.
47 장애 전파 — ch47.*. J04 E06. ex: 문자 발송.

## 13부 검증과 운영
48 자동화 — lab09/check_changes, ch48.BlindSpots. G01~G06. ex: 규칙 고르기.
49 테스트 배분 — scripts/49-matrix. F01~F06. ex: 결제 연동.
50 지자체 권한 — run_pg, H06 RLS. H01~H06. ex: 학교 성적.
51 늦은 지급 — scripts/51-trail. F04. ex: 송금 지연.

## 14부 레거시
52 규칙 발견 — legacy/. ex: 요금 계산기.
53 새 경계 — ch53.*. ex: 결제 모듈 교체.
54 데이터 이전 — ch54.*. J05 J06. ex: 회원 주소.
55 재통합 — ch55. J06. ex: 추천 서비스.

## 15부 의사결정
56 C4와 4+1 — Documenter. ex: 그림 고치기.
57 ADR — tools/adr_check. ex: DB 선택.
58 팀 — models/58. ex: 공용 디자인 시스템.
59 평가 — models/59. ex: 분기 점검.

## 16부 종합
60 첫 출시 — capstone. F01~F04. 61 정책 변경. G04 G05 A04. 62 분리의 비용 J01~J06. 63 면접과 시연.
