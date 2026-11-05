---
id: "21-05"
title: "Tool Calling: LLM이 내 코드를 호출하는 원리"
part: "21 Spring AI"
track: "AI"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/ai]
---

# 21-05. Tool Calling: LLM이 내 코드를 호출하는 원리

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> '오늘 주문 몇 건이야?'에 LLM은 어떻게 DB를 조회해서 답할까?

## 📋 다룰 내용

- 도구 호출 프로토콜: 모델은 '호출 요청'만, 실행은 애플리케이션이
- @Tool 메서드와 ToolCallback
- ToolCallingAdvisor 자동 루프
- 도구가 많을 때: ToolSearchToolCallingAdvisor
- 보안: 권한, 입력 검증, 부작용 있는 도구
- 사람 승인 단계

## 🎬 애니메이션 계획

- LLM → '이 도구를 이 인자로 불러 줘' → 앱이 메서드 실행 → 결과 전달 → 최종 답변으로 이어지는 왕복 장면

---

⬅️ 이전: [[21-04_Advisors|21-04 Advisors]] · 🗺 [[21-00_Spring_AI_개요|파트 지도]] · ➡️ 다음: [[21-06_RAG_기초|21-06 RAG 1]]
