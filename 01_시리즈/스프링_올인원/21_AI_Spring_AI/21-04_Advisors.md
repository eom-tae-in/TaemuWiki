---
id: "21-04"
title: "Advisors: AI 요청 파이프라인"
part: "21 Spring AI"
track: "AI"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/ai]
---

# 21-04. Advisors: AI 요청 파이프라인

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 로깅·메모리·RAG·검증을 ChatClient에 어떻게 끼워 넣을까?

## 📋 다룰 내용

- Advisor 체인 구조 — 서블릿 필터 · AOP와 비교
- 내장 어드바이저: 메모리, QuestionAnswer/RAG, SafeGuard, Logger
- 2.0 루프백 어드바이저: 도구 호출 · 재시도 · 평가 루프
- 커스텀 어드바이저
- 순서 지정

## 🎬 애니메이션 계획

- 요청이 어드바이저들을 차례로 통과하며 대화 기록 · 검색 문서가 덧붙고, 응답이 역순으로 되돌아오는 장면

---

⬅️ 이전: [[21-03_프롬프트와_구조화_출력|21-03 프롬프트 템플릿과 구조화 출력]] · 🗺 [[21-00_Spring_AI_개요|파트 지도]] · ➡️ 다음: [[21-05_Tool_Calling|21-05 Tool Calling]]
