---
id: "16-04"
title: "관측성 2: Observation API · 분산 추적 · OpenTelemetry"
part: "16 Spring Boot 운영 · 관측성 · 배포"
track: "부트"
type: chapter
level: 심화
status: 예정
animation: 계획
star: true
tags: [spring, spring/boot]
---

# 16-04. 관측성 2: Observation API · 분산 추적 · OpenTelemetry

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 요청 하나가 여러 서비스를 거칠 때 전체 경로를 어떻게 추적할까?

## 📋 다룰 내용

- Observation API — 한 번 계측하면 메트릭 + 트레이스
- Trace · Span · 컨텍스트 전파 (W3C traceparent)
- Micrometer Tracing (Brave, OpenTelemetry 브리지)
- spring-boot-starter-opentelemetry와 OTLP 내보내기
- 로그 상관관계 (로그에 traceId)
- 4.2 관측 규약(conventions) 선택
- 백엔드: Tempo, Zipkin, Jaeger

## 🎬 애니메이션 계획

- 요청이 서비스 A → B → DB로 이동하며 같은 traceId 아래 span이 하나씩 쌓여 폭포 그래프가 되는 장면

---

⬅️ 이전: [[16-03_메트릭과_Micrometer|16-03 관측성 1]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-05_실행_가능한_JAR_구조|16-05 실행 가능한 JAR의 구조]]
