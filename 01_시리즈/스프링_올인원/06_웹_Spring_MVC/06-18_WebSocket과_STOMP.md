---
id: "06-18"
title: "WebSocket과 STOMP"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 예정
animation: 계획
star: false
tags: [spring, spring/web]
---

# 06-18. WebSocket과 STOMP

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 실시간 양방향 통신(채팅·주문 알림)을 스프링으로 만들려면?

## 📋 다룰 내용

- 폴링 · 롱폴링 · SSE · WebSocket 비교
- 순수 WebSocket 핸들러
- STOMP와 메시지 브로커: @MessageMapping, SimpMessagingTemplate
- 외부 브로커 릴레이(RabbitMQ)
- 인증과 세션
- 서버를 여러 대로 늘릴 때의 문제

## 🎬 애니메이션 계획

- 클라이언트들이 브로커의 토픽을 구독하고, 한 메시지가 구독자 모두에게 퍼지는 장면

---

⬅️ 이전: [[06-17_함수형_엔드포인트|06-17 함수형 엔드포인트]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-19_REST_API_설계_실전|06-19 REST API 설계 실전과 HATEOAS]]
