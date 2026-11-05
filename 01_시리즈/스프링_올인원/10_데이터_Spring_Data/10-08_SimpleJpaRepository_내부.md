---
id: "10-08"
title: "Spring Data JPA 내부: SimpleJpaRepository"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 심화
status: 예정
animation: 없음
star: false
tags: [spring, spring/data]
---

# 10-08. Spring Data JPA 내부: SimpleJpaRepository

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화

## 🎯 이 장이 답하는 질문

> save·findById·deleteById는 내부에서 무엇을 할까?

## 📋 다룰 내용

- save의 isNew 판단과 merge가 일어나는 조건 (Persistable)
- 클래스 레벨 @Transactional(readOnly=true)
- deleteById는 조회 후 삭제
- findAll 페이징과 count 쿼리
- 성능 함정: 식별자를 직접 넣으면 SELECT + merge

---

⬅️ 이전: [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리와 Fragment]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-09_AOT_리포지토리|10-09 AOT 리포지토리]]
