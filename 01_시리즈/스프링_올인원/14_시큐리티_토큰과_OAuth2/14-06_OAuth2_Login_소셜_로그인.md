---
id: "14-06"
title: "OAuth2 Login: 소셜 로그인 구현 (Google · Kakao · Naver)"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/security]
---

# 14-06. OAuth2 Login: 소셜 로그인 구현 (Google · Kakao · Naver)

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 소셜 로그인을 스프링으로 붙이려면?

## 📋 다룰 내용

- oauth2Login 흐름과 필터 (OAuth2AuthorizationRequestRedirectFilter, OAuth2LoginAuthenticationFilter)
- ClientRegistration 설정 — CommonOAuth2Provider, 카카오·네이버 커스텀 프로바이더
- OAuth2UserService로 회원 가입 · 계정 연동
- SPA · 모바일과 함께 쓸 때 우리 서비스 토큰 발급 전략
- 자주 나는 오류와 해결

---

⬅️ 이전: [[14-05_OpenID_Connect|14-05 OpenID Connect (OIDC)]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-07_OAuth2_Client|14-07 OAuth2 Client]]
