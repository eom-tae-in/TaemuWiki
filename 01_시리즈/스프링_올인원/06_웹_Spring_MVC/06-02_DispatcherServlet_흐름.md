---
id: "06-02"
title: "DispatcherServlet 요청 처리 흐름 완전 해부"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/web]
---

# 06-02. DispatcherServlet 요청 처리 흐름 완전 해부

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 요청 하나가 컨트롤러에 닿고 응답이 되기까지 정확히 어떤 경로를 지날까?

## 📋 다룰 내용

- DispatcherServlet 등록 (Boot 자동 구성)
- doDispatch 흐름: HandlerMapping → HandlerExecutionChain(인터셉터) → HandlerAdapter → 핸들러 실행
- → ReturnValueHandler / ViewResolver → 예외 처리(HandlerExceptionResolver)
- DispatcherServlet의 특수 빈 목록
- 각 단계의 확장 포인트

## 🎬 애니메이션 계획

- 요청 봉투가 DispatcherServlet을 중심으로 매핑 → 어댑터 → 컨트롤러 → 변환기 부서를 돌고 응답 봉투가 되어 나가는 장면

---

⬅️ 이전: [[06-01_웹_애플리케이션의_진화|06-01 웹 애플리케이션의 진화]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-03_핸들러_매핑과_RequestMapping|06-03 핸들러 매핑과 @RequestMapping]]
