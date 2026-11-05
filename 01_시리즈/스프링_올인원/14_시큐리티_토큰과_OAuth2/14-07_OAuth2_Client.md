---
id: "14-07"
title: "OAuth2 Client: 외부 API 호출 시 토큰 관리"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
track: "시큐리티"
type: chapter
level: 심화
status: 예정
animation: 없음
star: false
tags: [spring, spring/security]
---

# 14-07. OAuth2 Client: 외부 API 호출 시 토큰 관리

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화

## 🎯 이 장이 답하는 질문

> 내 서버가 다른 API를 호출할 때 토큰은 어떻게 얻고 갱신할까?

## 📋 다룰 내용

- OAuth2AuthorizedClient · Manager · Provider
- Client Credentials로 서버 간 호출
- RestClient · WebClient 연동
- 7.0 HTTP 서비스 클라이언트 OAuth2 지원과 @ClientRegistrationId
- 토큰 저장소

---

⬅️ 이전: [[14-06_OAuth2_Login_소셜_로그인|14-06 OAuth2 Login]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-08_OAuth2_Resource_Server|14-08 OAuth2 Resource Server]]
