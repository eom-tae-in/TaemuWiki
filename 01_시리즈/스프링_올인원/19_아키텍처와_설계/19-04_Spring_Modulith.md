---
id: "19-04"
title: "Spring Modulith: 모듈러 모놀리스"
part: "19 아키텍처와 설계"
track: "아키텍처"
type: chapter
level: 심화
status: 예정
animation: 계획
star: false
tags: [spring, spring/architecture]
---

# 19-04. Spring Modulith: 모듈러 모놀리스

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> MSA로 가기 전, 하나의 앱 안에서 모듈 경계를 지키려면?

## 📋 다룰 내용

- 모듈러 모놀리스 개념
- 애플리케이션 모듈과 패키지 규칙
- 모듈 의존성 검증 (verify)
- 모듈 간 이벤트 (@ApplicationModuleListener)
- 이벤트 퍼블리케이션 레지스트리
- 모듈 통합 테스트 (@ApplicationModuleTest, Scenario)
- 문서화 (C4, Application Module Canvas), Modulith 2.x

## 🎬 애니메이션 계획

- 모듈 경계를 넘는 직접 호출은 막히고, 이벤트로만 다른 모듈에 소식이 전해지는 장면

---

⬅️ 이전: [[19-03_헥사고날_클린_아키텍처|19-03 헥사고날 · 클린 아키텍처를 스프링으로]] · 🗺 [[19-00_아키텍처와_설계_개요|파트 지도]] · ➡️ 다음: [[19-05_CQRS|19-05 CQRS와 읽기 모델]]
