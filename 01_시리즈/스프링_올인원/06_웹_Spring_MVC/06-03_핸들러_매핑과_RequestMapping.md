---
id: "06-03"
title: "핸들러 매핑과 @RequestMapping"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/web]
---

# 06-03. 핸들러 매핑과 @RequestMapping

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> URL과 메서드는 어떻게 연결될까?

## 📋 다룰 내용

- @RequestMapping과 축약 애노테이션 (@GetMapping …)
- 매칭 조건: method, params, headers, consumes, produces
- PathPattern 문법, AntPathMatcher deprecated(7.0)
- 매핑 충돌과 우선순위
- 후행 슬래시 매칭: 6.0에서 기본 해제 → 7.0에서 옵션 자체 삭제
- RequestMappingHandlerMapping 내부 레지스트리
- 7.1: HTTP QUERY 메서드

---

⬅️ 이전: [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet 요청 처리 흐름 완전 해부]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-04_요청_데이터_받기|06-04 요청 데이터 받기]]
