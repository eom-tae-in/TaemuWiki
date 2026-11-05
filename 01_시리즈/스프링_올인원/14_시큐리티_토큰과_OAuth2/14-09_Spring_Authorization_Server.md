---
id: "14-09"
title: "Spring Authorization Server: 인가 서버 직접 구축"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
track: "시큐리티"
type: chapter
level: 심화
status: 예정
animation: 없음
star: false
tags: [spring, spring/security]
---

# 14-09. Spring Authorization Server: 인가 서버 직접 구축

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화

## 🎯 이 장이 답하는 질문

> 우리 회사만의 OAuth2·OIDC 서버를 만들려면?

## 📋 다룰 내용

- Spring Security 7에 통합된 Authorization Server
- 엔드포인트: authorize, token, jwks, introspect, revoke, userinfo
- RegisteredClient와 저장소(JDBC)
- 토큰 커스터마이징
- PKCE 기본 활성화, 동적 클라이언트 등록
- Keycloak 등 외부 IdP와 비교

---

⬅️ 이전: [[14-08_OAuth2_Resource_Server|14-08 OAuth2 Resource Server]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-10_패스워드리스_인증|14-10 패스워드리스]]
