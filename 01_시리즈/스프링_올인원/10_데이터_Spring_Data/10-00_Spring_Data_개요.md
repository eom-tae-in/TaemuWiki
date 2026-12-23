---
id: "10-00"
title: "Spring Data"
part: "10 Spring Data"
track: "데이터"
type: part
tags: [spring, spring/data, moc]
---

# 10. Spring Data

> [!abstract] 인터페이스만 선언하면 구현이 생기는 마법, 그리고 여러 저장소
> Spring Data는 RDB·Redis·MongoDB·Elasticsearch를 같은 프로그래밍 모델로 다루게 해 줘요. 리포지토리 프록시의 원리를 알면 '이 메서드가 실제로 어떤 쿼리를 내는지' 예측할 수 있어요.
>
> 📚 16개 장 · ⭐ 핵심 2개 · 🎬 애니메이션 1개 · 🗺 [[00-00_스프링_올인원_지도|전체 지도로]]

## 이 파트를 마치면

- [ ] 리포지토리 프록시가 만들어지는 원리를 설명할 수 있다
- [ ] 쿼리 메서드·페이징·프로젝션·동적 쿼리를 상황에 맞게 쓴다
- [ ] save의 isNew 판단 같은 내부 동작으로 인한 성능 함정을 피한다
- [ ] Redis·MongoDB·Elasticsearch·R2DBC 등 저장소별 모듈의 쓰임새를 안다

## 파트 지도

```mermaid
flowchart LR
    subgraph S0["Spring Data 공통"]
        direction TB
        C10_01["10-01 ⭐ 🎬<br>Spring Data<br>철학과 Repository<br>추상화"]
        C10_02["10-02 ⭐<br>쿼리 메서드"]
        C10_01 --> C10_02
        C10_03["10-03<br>페이징과 정렬"]
        C10_02 --> C10_03
        C10_04["10-04<br>프로젝션"]
        C10_03 --> C10_04
        C10_05["10-05<br>동적 쿼리"]
        C10_04 --> C10_05
        C10_06["10-06<br>Auditing과 도메인<br>이벤트"]
        C10_05 --> C10_06
        C10_07["10-07<br>커스텀 리포지토리와<br>Fragment"]
        C10_06 --> C10_07
        C10_08["10-08<br>Spring Data<br>JPA 내부"]
        C10_07 --> C10_08
        C10_09["10-09<br>AOT 리포지토리"]
        C10_08 --> C10_09
    end
    subgraph S1["저장소별 모듈"]
        direction TB
        C10_10["10-10<br>Spring Data<br>JDBC"]
        C10_11["10-11<br>Spring Data<br>Redis"]
        C10_10 --> C10_11
        C10_12["10-12<br>Spring Data<br>MongoDB"]
        C10_11 --> C10_12
        C10_13["10-13<br>Spring Data<br>Elasticsearch"]
        C10_12 --> C10_13
        C10_14["10-14<br>Spring Data<br>R2DBC (리액티브<br>관계형)"]
        C10_13 --> C10_14
        C10_15["10-15<br>그 밖의 저장소"]
        C10_14 --> C10_15
        C10_16["10-16<br>Spring Data<br>REST"]
        C10_15 --> C10_16
    end
    S0 --> S1
    classDef l1 fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    classDef l2 fill:#FFF9DB,stroke:#F08C00,color:#1F2328
    classDef l3 fill:#FFF5F5,stroke:#E03131,color:#1F2328
    class C10_15,C10_16 l1
    class C10_01,C10_02,C10_03,C10_04,C10_05,C10_06,C10_07,C10_10,C10_11,C10_12,C10_13 l2
    class C10_08,C10_09,C10_14 l3
```

> 🟢 입문 · 🟡 실무 · 🔴 심화 — 색은 난이도, ⭐는 면접·실무 빈출, 🎬는 애니메이션이 들어가는 장이에요.

## Spring Data 공통

| | 장 | 이 장이 답하는 질문 | 난이도 | ⭐ | 🎬 |
|:-:|---|---|:-:|:-:|:-:|
| ✅ | [[10-01_Spring_Data_철학과_리포지토리\|10-01 Spring Data 철학과 Repository 추상화]] | 인터페이스만 선언했는데 구현체는 누가 만들까? | 🟡 | ⭐ | 🎬 |
| ✅ | [[10-02_쿼리_메서드\|10-02 쿼리 메서드]] | findByNameAndAgeGreaterThan은 어떻게 SQL이 될까? | 🟡 | ⭐ |  |
| ✅ | [[10-03_페이징과_정렬\|10-03 페이징과 정렬]] | 대용량 목록을 어떻게 잘라서 줄까? | 🟡 |  |  |
| ✅ | [[10-04_프로젝션\|10-04 프로젝션]] | 엔티티 전체 대신 필요한 컬럼만 가져오려면? | 🟡 |  |  |
| ✅ | [[10-05_동적_쿼리_Specification\|10-05 동적 쿼리]] | 조건이 매번 다른 검색을 Spring Data로 구현하려면? | 🟡 |  |  |
| ✅ | [[10-06_Auditing과_도메인_이벤트\|10-06 Auditing과 도메인 이벤트]] | 생성일·수정자를 자동으로 채우고, 저장할 때 이벤트를 발행하려면? | 🟡 |  |  |
| ✅ | [[10-07_커스텀_리포지토리\|10-07 커스텀 리포지토리와 Fragment]] | 자동 생성으로 안 되는 쿼리는 어떻게 추가할까? | 🟡 |  |  |
| ⬜ | [[10-08_SimpleJpaRepository_내부\|10-08 Spring Data JPA 내부]] | save·findById·deleteById는 내부에서 무엇을 할까? | 🔴 |  |  |
| ⬜ | [[10-09_AOT_리포지토리\|10-09 AOT 리포지토리]] | 실행 시점의 리플렉션·쿼리 파싱을 빌드 타임으로 옮기면 무엇이 좋아질까? | 🔴 |  |  |

## 저장소별 모듈

| | 장 | 이 장이 답하는 질문 | 난이도 | ⭐ | 🎬 |
|:-:|---|---|:-:|:-:|:-:|
| ⬜ | [[10-10_Spring_Data_JDBC\|10-10 Spring Data JDBC]] | JPA 없이 단순하게 객체를 저장하는 방식은? | 🟡 |  |  |
| ⬜ | [[10-11_Spring_Data_Redis\|10-11 Spring Data Redis]] | 캐시·세션·랭킹·분산 락에 Redis를 어떻게 쓸까? | 🟡 |  |  |
| ⬜ | [[10-12_Spring_Data_MongoDB\|10-12 Spring Data MongoDB]] | 문서 DB를 스프링으로 다루려면? | 🟡 |  |  |
| ⬜ | [[10-13_Spring_Data_Elasticsearch\|10-13 Spring Data Elasticsearch]] | 검색 엔진을 스프링과 연동하려면? | 🟡 |  |  |
| ⬜ | [[10-14_Spring_Data_R2DBC\|10-14 Spring Data R2DBC (리액티브 관계형)]] | 논블로킹으로 RDB를 쓰려면? | 🔴 |  |  |
| ⬜ | [[10-15_기타_저장소_지도\|10-15 그 밖의 저장소]] | 그 밖의 Spring Data 모듈은 언제 쓸까? | 🟢 |  |  |
| ⬜ | [[10-16_Spring_Data_REST\|10-16 Spring Data REST]] | 리포지토리를 그대로 REST API로 노출하면? | 🟢 |  |  |

## 관련 스프링 프로젝트 · 기술

- Spring Data (Commons, JPA, JDBC, R2DBC, Redis, MongoDB, Elasticsearch, Cassandra, Neo4j, REST …)

---

⬅️ 이전 파트: [[09-00_JPA와_Hibernate_개요|09 JPA와 Hibernate]] · 🗺 [[00-00_스프링_올인원_지도|전체 지도]] · ➡️ 다음 파트: [[11-00_테스트_개요|11 테스트]]
