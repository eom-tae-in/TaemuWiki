---
id: "15-10"
title: "WebFlux 애노테이션 컨트롤러 vs 함수형 엔드포인트"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/reactive]
---

# 15-10. WebFlux 애노테이션 컨트롤러 vs 함수형 엔드포인트

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> WebFlux로 API를 만들 땐 어떻게 작성할까?

## 📋 다룰 내용

- Mono/Flux를 반환하는 컨트롤러
- RouterFunction · HandlerFunction
- 요청 검증과 예외 처리 (WebExceptionHandler)
- 스트리밍 응답: NDJSON, SSE
- API 버저닝 지원

---

⬅️ 이전: [[15-09_WebFlux_아키텍처|15-09 WebFlux 아키텍처]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-11_WebClient_심화|15-11 WebClient 심화]]
