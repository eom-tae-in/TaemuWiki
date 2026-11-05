---
id: "12-05"
title: "SecurityContext와 SecurityContextHolder"
part: "12 Spring Security ① 아키텍처"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/security]
---

# 12-05. SecurityContext와 SecurityContextHolder

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 로그인한 사용자 정보는 어디에 보관되고, 어떻게 꺼낼까?

## 📋 다룰 내용

- SecurityContextHolder 전략: ThreadLocal, InheritableThreadLocal, Global
- Authentication 객체 구조: principal, credentials, authorities
- 요청 사이 유지: SecurityContextRepository(세션)
- 명시적 저장(6.0+)
- @AuthenticationPrincipal
- 다른 스레드로 전파: DelegatingSecurityContextExecutor
- 7.0 Authentication.Builder

## 🎬 애니메이션 계획

- 요청 시작 시 세션에서 SecurityContext를 꺼내 ThreadLocal에 넣고, 응답 후 깨끗이 비우는 장면

---

⬅️ 이전: [[12-04_보안_필터_체인_해부|12-04 보안 필터 체인 해부]] · 🗺 [[12-00_시큐리티_아키텍처_개요|파트 지도]] · ➡️ 다음: [[12-06_HttpSecurity_설정|12-06 HttpSecurity DSL로 설정하기]]
