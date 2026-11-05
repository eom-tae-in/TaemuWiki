---
id: "15-09"
title: "WebFlux 아키텍처: Netty · HttpHandler · DispatcherHandler"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 심화
status: 예정
animation: 계획
star: true
tags: [spring, spring/reactive]
---

# 15-09. WebFlux 아키텍처: Netty · HttpHandler · DispatcherHandler

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> WebFlux는 Spring MVC와 무엇이 같고 무엇이 다를까?

## 📋 다룰 내용

- 서버 추상화 HttpHandler (Netty, Tomcat, Jetty)
- WebHandler와 WebFilter 체인
- DispatcherHandler 흐름 — MVC와 1:1 비교
- Netty 이벤트 루프 그룹
- 코덱(Encoder/Decoder) vs 메시지 컨버터

## 🎬 애니메이션 계획

- Netty 이벤트 루프 스레드 하나가 여러 연결의 이벤트를 번갈아 처리하는 장면

---

⬅️ 이전: [[15-08_리액티브_테스트와_디버깅|15-08 리액티브 테스트와 디버깅]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-10_WebFlux_컨트롤러와_함수형|15-10 WebFlux 애노테이션 컨트롤러 vs 함수형 엔드포인트]]
