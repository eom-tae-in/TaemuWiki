---
id: "15-04"
title: "Reactor 연산자 핵심"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 예정
animation: 계획
star: false
tags: [spring, spring/reactive]
---

# 15-04. Reactor 연산자 핵심

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 비동기 데이터 흐름을 어떻게 변환하고 조합할까?

## 📋 다룰 내용

- 마블 다이어그램 읽는 법
- 변환: map vs flatMap vs concatMap vs flatMapSequential
- 필터링 · 축소
- 조합: zip, merge, concat, combineLatest
- 부수 효과: doOn*
- buffer · window
- 흔한 실수: subscribe 안에서 subscribe

## 🎬 애니메이션 계획

- flatMap(순서 뒤섞임)과 concatMap(순서 유지)의 차이를 마블 구슬로 보여주는 장면

---

⬅️ 이전: [[15-03_Mono와_Flux|15-03 Project Reactor]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-05_스케줄러와_스레드|15-05 스케줄러와 스레드]]
