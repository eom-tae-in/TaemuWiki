---
id: "15-07"
title: "Reactor Context와 컨텍스트 전파"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 심화
status: 예정
animation: 없음
star: false
tags: [spring, spring/reactive]
---

# 15-07. Reactor Context와 컨텍스트 전파

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화

## 🎯 이 장이 답하는 질문

> ThreadLocal을 못 쓰는데 추적 ID와 인증 정보는 어떻게 전달할까?

## 📋 다룰 내용

- ThreadLocal이 리액티브에서 깨지는 이유
- Reactor Context: contextWrite, deferContextual
- Micrometer context-propagation 라이브러리
- Hooks.enableAutomaticContextPropagation
- MDC 로깅 · 트레이싱 연동
- 코루틴 PropagationContextElement (7.0)

---

⬅️ 이전: [[15-06_에러_처리와_재시도|15-06 에러 처리 · 재시도 · 타임아웃]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-08_리액티브_테스트와_디버깅|15-08 리액티브 테스트와 디버깅]]
