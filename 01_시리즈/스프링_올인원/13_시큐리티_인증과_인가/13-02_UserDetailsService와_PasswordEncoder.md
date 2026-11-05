---
id: "13-02"
title: "UserDetailsService와 PasswordEncoder"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 없음
star: true
tags: [spring, spring/security]
---

# 13-02. UserDetailsService와 PasswordEncoder

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출)

## 🎯 이 장이 답하는 질문

> 사용자 정보는 어디서 오고, 비밀번호는 어떻게 저장해야 할까?

## 📋 다룰 내용

- UserDetails와 UserDetailsService
- DB 사용자 연동 (JdbcUserDetailsManager, JPA 커스텀 구현)
- PasswordEncoder: BCrypt, Argon2, SCrypt, PBKDF2
- DelegatingPasswordEncoder와 {id} 접두사
- 7.0 Password4j 기반 인코더
- 해시 업그레이드 (UserDetailsPasswordService)
- 유출 비밀번호 검사 (CompromisedPasswordChecker)

---

⬅️ 이전: [[13-01_인증_아키텍처|13-01 인증 아키텍처]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-03_폼_로그인과_로그아웃|13-03 폼 로그인 · HTTP Basic · 로그아웃 동작 원리]]
