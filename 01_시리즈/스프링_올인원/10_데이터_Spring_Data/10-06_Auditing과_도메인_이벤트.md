---
id: "10-06"
title: "Auditing과 도메인 이벤트"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/data]
---

# 10-06. Auditing과 도메인 이벤트

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 생성일·수정자를 자동으로 채우고, 저장할 때 이벤트를 발행하려면?

## 📋 다룰 내용

- @EnableJpaAuditing, @CreatedDate · @LastModifiedDate · @CreatedBy
- AuditorAware와 시큐리티 연동
- @DomainEvents와 AbstractAggregateRoot
- 이벤트 발행 시점(save 호출 시) 주의

---

⬅️ 이전: [[10-05_동적_쿼리_Specification|10-05 동적 쿼리]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리와 Fragment]]
