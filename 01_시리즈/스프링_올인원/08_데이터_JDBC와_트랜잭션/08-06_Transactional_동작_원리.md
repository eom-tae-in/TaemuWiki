---
id: "08-06"
title: "@Transactional 동작 원리"
part: "08 JDBC와 트랜잭션"
track: "데이터"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/data]
---

# 08-06. @Transactional 동작 원리

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 애노테이션 하나로 begin·commit·rollback이 어떻게 자동으로 될까?

## 📋 다룰 내용

- 트랜잭션 AOP 구성: BeanFactoryTransactionAttributeSourceAdvisor, TransactionInterceptor
- 속성 조회 우선순위: 메서드 > 클래스 > 인터페이스
- 호출 흐름: 프록시 → TransactionInterceptor → TransactionManager → 커넥션
- 어디에 붙일까: 클래스 vs 메서드, 인터페이스
- 6.0+ protected·package-private 메서드 지원(CGLIB)
- 로그로 트랜잭션 시작·종료 확인하기

## 🎬 애니메이션 계획

- 호출이 트랜잭션 프록시로 들어가 begin → 실제 메서드 → commit(또는 예외 시 rollback)으로 빠져나오는 장면

---

⬅️ 이전: [[08-05_스프링_트랜잭션_추상화|08-05 스프링 트랜잭션 추상화]] · 🗺 [[08-00_JDBC와_트랜잭션_개요|파트 지도]] · ➡️ 다음: [[08-07_트랜잭션_전파|08-07 트랜잭션 전파 완전 정복]]
