---
id: "13-05"
title: "Spring Session: 분산 세션"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 예정
animation: 계획
star: false
tags: [spring, spring/security]
---

# 13-05. Spring Session: 분산 세션

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 서버가 여러 대일 때 로그인이 풀리지 않게 하려면?

## 📋 다룰 내용

- 스티키 세션의 한계
- Spring Session 원리: SessionRepositoryFilter가 HttpSession을 바꿔치기
- Redis · JDBC 저장소
- 세션 직렬화
- 인덱싱과 사용자별 세션 조회
- WebSession (리액티브)

## 🎬 애니메이션 계획

- 로드밸런서가 요청을 다른 서버로 보내도, 두 서버가 같은 Redis 세션을 조회해 로그인이 유지되는 장면

---

⬅️ 이전: [[13-04_세션_관리와_RememberMe|13-04 세션 관리와 Remember-Me]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-06_인가_아키텍처|13-06 인가 아키텍처]]
