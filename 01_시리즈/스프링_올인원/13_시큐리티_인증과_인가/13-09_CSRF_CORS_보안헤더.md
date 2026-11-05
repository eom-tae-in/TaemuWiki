---
id: "13-09"
title: "CSRF · CORS · 보안 헤더 설정"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/security]
---

# 13-09. CSRF · CORS · 보안 헤더 설정

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 시큐리티의 기본 방어 기능은 어떻게 설정하고, 언제 끌까?

## 📋 다룰 내용

- CSRF 토큰 동작: Synchronizer Token, 쿠키 기반
- 7.0 SPA를 위한 csrf.spa()
- STATELESS API에서 CSRF를 끄는 근거
- CORS 설정과 프리플라이트 (7.1 PreFlightRequestFilter)
- 보안 헤더: HSTS, CSP, X-Frame-Options, X-Content-Type-Options
- HttpFirewall (StrictHttpFirewall)

---

⬅️ 이전: [[13-08_메서드_보안|13-08 메서드 보안]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-10_다중_인증_MFA|13-10 다중 인증(MFA)]]
