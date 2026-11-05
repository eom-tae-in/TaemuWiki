---
id: "16-01"
title: "Actuator: 운영을 위한 엔드포인트"
part: "16 Spring Boot 운영 · 관측성 · 배포"
track: "부트"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/boot]
---

# 16-01. Actuator: 운영을 위한 엔드포인트

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 실행 중인 애플리케이션의 상태를 어떻게 들여다볼까?

## 📋 다룰 내용

- 엔드포인트 목록: health, info, metrics, env, loggers, beans, conditions, mappings, threaddump, heapdump …
- 노출(exposure)과 활성화
- 관리 포트 분리
- 보안과 민감 정보 마스킹(Sanitize)
- 커스텀 엔드포인트
- 4.1 info의 프로세스 · 인증서 정보

---

⬅️ 이전: [[15-16_가상_스레드_vs_리액티브|15-16 가상 스레드 vs 리액티브]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-02_Health와_프로브|16-02 Health 체크와 Kubernetes 프로브]]
