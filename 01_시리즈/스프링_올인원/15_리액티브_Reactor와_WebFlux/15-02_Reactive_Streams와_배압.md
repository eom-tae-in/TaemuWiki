---
id: "15-02"
title: "Reactive Streams 명세와 배압(Backpressure)"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/reactive]
---

# 15-02. Reactive Streams 명세와 배압(Backpressure)

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 생산자가 너무 빠르면 소비자는 어떻게 버틸까?

## 📋 다룰 내용

- Publisher · Subscriber · Subscription · Processor
- 프로토콜: onSubscribe → request(n) → onNext → onComplete / onError
- 배압(Backpressure)의 의미
- java.util.concurrent.Flow
- 구현체: Reactor, RxJava

## 🎬 애니메이션 계획

- 구독자가 request(3)으로 3개만 요청하고, 발행자가 정확히 그만큼만 흘려보내는 장면

---

⬅️ 이전: [[15-01_왜_리액티브인가|15-01 왜 리액티브인가]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-03_Mono와_Flux|15-03 Project Reactor]]
