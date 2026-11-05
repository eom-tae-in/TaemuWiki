---
id: "10-10"
title: "Spring Data JDBC: 애그리거트 중심 영속성"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/data]
---

# 10-10. Spring Data JDBC: 애그리거트 중심 영속성

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> JPA 없이 단순하게 객체를 저장하는 방식은?

## 📋 다룰 내용

- 설계 철학: 지연 로딩 · 캐시 · 변경 감지가 없다
- 애그리거트 루트와 참조 (AggregateReference)
- 매핑과 커스텀 쿼리
- JPA와 비교 · 선택 기준
- DDD와의 궁합 ([[19-02_DDD와_스프링|19-02 도메인 주도 설계(DDD)와 스프링]])

---

⬅️ 이전: [[10-09_AOT_리포지토리|10-09 AOT 리포지토리]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-11_Spring_Data_Redis|10-11 Spring Data Redis]]
