---
id: "14-08"
title: "OAuth2 Resource Server: JWT · Opaque 토큰 검증"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/security]
---

# 14-08. OAuth2 Resource Server: JWT · Opaque 토큰 검증

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> API 서버는 들어온 토큰을 어떻게 검증할까?

## 📋 다룰 내용

- BearerTokenAuthenticationFilter
- JWT 검증: issuer-uri, jwk-set-uri, 서명 · 만료 · audience
- Opaque 토큰 인트로스펙션 (7.1 RestClient 기반)
- 권한 매핑
- 멀티 테넌시 (여러 발급자)
- 에러 응답 (WWW-Authenticate)

---

⬅️ 이전: [[14-07_OAuth2_Client|14-07 OAuth2 Client]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-09_Spring_Authorization_Server|14-09 Spring Authorization Server]]
