---
id: "11-03"
title: "Spring TestContext 프레임워크와 컨텍스트 캐싱"
part: "11 테스트"
track: "테스트"
type: chapter
level: 심화
status: 예정
animation: 계획
star: false
tags: [spring, spring/test]
---

# 11-03. Spring TestContext 프레임워크와 컨텍스트 캐싱

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 테스트마다 스프링을 띄우면 느린데, 스프링은 이를 어떻게 줄일까?

## 📋 다룰 내용

- SpringExtension과 TestContextManager
- 컨텍스트 캐시 키의 구성
- 캐시를 깨는 요인: @MockitoBean 조합, 프로파일, 프로퍼티
- @DirtiesContext의 비용
- 7.0 컨텍스트 일시정지(pausing)
- 7.0 테스트 메서드 범위 ExtensionContext

## 🎬 애니메이션 계획

- 테스트 클래스들이 같은 컨텍스트를 재사용하다가, 설정이 다른 클래스에서 새 컨텍스트가 하나 더 뜨는 장면

---

⬅️ 이전: [[11-02_JUnit_AssertJ_Mockito|11-02 JUnit 6 · AssertJ · Mockito 핵심]] · 🗺 [[11-00_테스트_개요|파트 지도]] · ➡️ 다음: [[11-04_SpringBootTest와_슬라이스_테스트|11-04 @SpringBootTest와 슬라이스 테스트]]
