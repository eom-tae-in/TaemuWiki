---
id: "09-19"
title: "Querydsl과 동적 쿼리"
part: "09 JPA와 Hibernate"
track: "데이터"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/data]
---

# 09-19. Querydsl과 동적 쿼리

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 검색 조건이 매번 바뀌는 쿼리를 타입 안전하게 만들려면?

## 📋 다룰 내용

- Querydsl 개념과 Q타입 생성
- 원 프로젝트 유지보수 정체와 OpenFeign 포크(io.github.openfeign.querydsl)
- JPAQueryFactory 기본
- 동적 쿼리: BooleanBuilder, where 다중 파라미터
- DTO 프로젝션
- 페이징 최적화 (count 쿼리 분리)
- 대안 비교: Specification, jOOQ, Criteria

---

⬅️ 이전: [[09-18_대량_처리_성능|09-18 대량 처리 성능]] · 🗺 [[09-00_JPA와_Hibernate_개요|파트 지도]] · ➡️ 다음: [[09-20_Hibernate_7과_JPA_변화|09-20 Hibernate 7과 JPA 3.2 · 4.0 변화]]
