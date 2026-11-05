---
id: "16-02"
title: "Health 체크와 Kubernetes 프로브"
part: "16 Spring Boot 운영 · 관측성 · 배포"
track: "부트"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/boot]
---

# 16-02. Health 체크와 Kubernetes 프로브

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> '서버가 살아 있음'과 '요청을 받을 준비가 됨'은 어떻게 다를까?

## 📋 다룰 내용

- HealthIndicator와 상태 집계
- 헬스 그룹
- liveness vs readiness (AvailabilityState)
- 외부 의존성을 liveness에 넣으면 안 되는 이유
- SSL 인증서 만료 체크
- 커스텀 HealthIndicator

---

⬅️ 이전: [[16-01_Actuator|16-01 Actuator]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-03_메트릭과_Micrometer|16-03 관측성 1]]
