---
id: "10-01"
title: "Spring Data 철학과 Repository 추상화"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/data]
---

# 10-01. Spring Data 철학과 Repository 추상화

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 인터페이스만 선언했는데 구현체는 누가 만들까?

## 📋 다룰 내용

- Repository 계층: Repository, CrudRepository, ListCrudRepository, PagingAndSortingRepository
- 리포지토리 프록시 생성 원리: RepositoryFactoryBean, RepositoryFactorySupport
- 모듈 구조: Commons + 저장소별 모듈
- 릴리스 트레인 (2026.0)
- 저장소가 달라도 같은 프로그래밍 모델

## 🎬 애니메이션 계획

- 인터페이스 선언 → 팩토리가 프록시 생성 → 메서드 호출이 기본 구현·쿼리 메서드·커스텀 조각으로 라우팅되는 장면

---

⬅️ 이전: [[09-20_Hibernate_7과_JPA_변화|09-20 Hibernate 7과 JPA 3.2 · 4.0 변화]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-02_쿼리_메서드|10-02 쿼리 메서드]]
