---
id: "16-03"
title: "관측성 1: Micrometer 메트릭"
part: "16 Spring Boot 운영 · 관측성 · 배포"
track: "부트"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/boot]
---

# 16-03. 관측성 1: Micrometer 메트릭

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 요청 수·응답 시간·에러율은 어떻게 수집할까?

## 📋 다룰 내용

- 관측성 3요소: 메트릭 · 로그 · 트레이스
- Micrometer 퍼사드와 MeterRegistry
- 계측 타입: Counter, Gauge, Timer, DistributionSummary
- 태그와 카디널리티 폭발 주의
- 기본 제공 메트릭: JVM, HTTP, DB 풀
- Prometheus + Grafana 연동
- @Timed · @Counted, @MeterTag

---

⬅️ 이전: [[16-02_Health와_프로브|16-02 Health 체크와 Kubernetes 프로브]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-04_Observation과_분산_추적|16-04 관측성 2]]
