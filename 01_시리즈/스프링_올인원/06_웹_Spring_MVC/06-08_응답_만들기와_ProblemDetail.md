---
id: "06-08"
title: "응답 만들기: ResponseEntity · 상태 코드 · ProblemDetail"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/web]
---

# 06-08. 응답 만들기: ResponseEntity · 상태 코드 · ProblemDetail

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 일관된 성공·실패 응답을 어떻게 설계할까?

## 📋 다룰 내용

- @ResponseBody vs ResponseEntity
- 상태 코드 선택 기준과 Location 헤더
- RFC 9457 Problem Details와 ProblemDetail
- 공통 응답 래퍼 논쟁: 래핑 vs HTTP 그대로
- 7.1: 처리되지 않은 예외도 Problem Details로

---

⬅️ 이전: [[06-07_JSON과_Jackson_3|06-07 JSON 다루기]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-09_요청_검증|06-09 요청 검증]]
