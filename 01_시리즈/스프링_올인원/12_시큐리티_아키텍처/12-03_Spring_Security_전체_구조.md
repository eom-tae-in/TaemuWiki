---
id: "12-03"
title: "Spring Security 전체 구조: DelegatingFilterProxy · FilterChainProxy · SecurityFilterChain"
part: "12 Spring Security ① 아키텍처"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/security]
---

# 12-03. Spring Security 전체 구조: DelegatingFilterProxy · FilterChainProxy · SecurityFilterChain

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 스프링 시큐리티는 요청 흐름의 어디에 끼어들까?

## 📋 다룰 내용

- 서블릿 필터 기반으로 설계된 이유
- DelegatingFilterProxy: 서블릿 컨테이너와 스프링 빈을 잇는 다리
- FilterChainProxy와 여러 SecurityFilterChain 중 하나 고르기
- 디버깅: logging.level, @EnableWebSecurity(debug = true)
- 전체 구조도

## 🎬 애니메이션 계획

- 요청이 톰캣 필터 → DelegatingFilterProxy → FilterChainProxy → 매칭된 SecurityFilterChain의 보안 필터들 → DispatcherServlet으로 이동하는 장면

---

⬅️ 이전: [[12-02_웹_공격의_이해|12-02 웹 공격의 이해]] · 🗺 [[12-00_시큐리티_아키텍처_개요|파트 지도]] · ➡️ 다음: [[12-04_보안_필터_체인_해부|12-04 보안 필터 체인 해부]]
