---
id: "15-03"
title: "Project Reactor: Mono · Flux · 조립과 구독"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 예정
animation: 계획
star: false
tags: [spring, spring/reactive]
---

# 15-03. Project Reactor: Mono · Flux · 조립과 구독

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> '구독하기 전엔 아무 일도 일어나지 않는다'는 건 무슨 뜻일까?

## 📋 다룰 내용

- Mono(0..1) vs Flux(0..N)
- 생성 연산자: just, fromCallable, defer, create
- 조립 시점 vs 구독 시점
- Cold vs Hot 퍼블리셔 (share, replay, Sinks)
- block()의 위험

## 🎬 애니메이션 계획

- 연산자 파이프라인을 조립해 두고, subscribe 하는 순간 데이터가 흐르기 시작하는 장면

---

⬅️ 이전: [[15-02_Reactive_Streams와_배압|15-02 Reactive Streams 명세와 배압(Backpressure)]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-04_Reactor_연산자|15-04 Reactor 연산자 핵심]]
