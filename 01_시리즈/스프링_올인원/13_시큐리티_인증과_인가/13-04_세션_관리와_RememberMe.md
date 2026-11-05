---
id: "13-04"
title: "세션 관리와 Remember-Me"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/security]
---

# 13-04. 세션 관리와 Remember-Me

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 로그인 상태를 안전하게 유지하려면?

## 📋 다룰 내용

- 세션 생성 정책 (ALWAYS, IF_REQUIRED, NEVER, STATELESS)
- 세션 고정 보호 (changeSessionId)
- 동시 세션 제어
- 세션 만료와 타임아웃
- Remember-Me: 해시 토큰 vs 영구 토큰
- 쿠키 보안 속성: HttpOnly, Secure, SameSite

---

⬅️ 이전: [[13-03_폼_로그인과_로그아웃|13-03 폼 로그인 · HTTP Basic · 로그아웃 동작 원리]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-05_Spring_Session|13-05 Spring Session]]
