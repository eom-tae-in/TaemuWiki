---
id: "12-06"
title: "HttpSecurity DSL로 설정하기"
part: "12 Spring Security ① 아키텍처"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/security]
---

# 12-06. HttpSecurity DSL로 설정하기

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 보안 설정은 어떻게 작성할까?

## 📋 다룰 내용

- SecurityFilterChain 빈 방식 (WebSecurityConfigurerAdapter가 사라진 역사)
- Lambda DSL (7.0에서 and() 제거)
- 여러 체인 나누기: securityMatcher, @Order
- WebSecurityCustomizer와 ignoring()의 위험
- 7.0 모듈형 설정
- 실전 템플릿: API 서버용, 웹 앱용

---

⬅️ 이전: [[12-05_SecurityContext|12-05 SecurityContext와 SecurityContextHolder]] · 🗺 [[12-00_시큐리티_아키텍처_개요|파트 지도]] · ➡️ 다음: [[12-07_보안_예외_처리|12-07 보안 예외 처리]]
