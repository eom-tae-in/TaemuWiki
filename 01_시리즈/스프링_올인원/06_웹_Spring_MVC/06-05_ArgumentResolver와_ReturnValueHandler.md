---
id: "06-05"
title: "ArgumentResolver와 ReturnValueHandler — 마법의 정체"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 심화
status: 예정
animation: 계획
star: false
tags: [spring, spring/web]
---

# 06-05. ArgumentResolver와 ReturnValueHandler — 마법의 정체

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 컨트롤러 파라미터에 무엇을 선언해도 값이 들어오는 원리는?

## 📋 다룰 내용

- RequestMappingHandlerAdapter 구조
- HandlerMethodArgumentResolver 목록과 순서
- HandlerMethodReturnValueHandler
- 커스텀 ArgumentResolver 만들기 (@LoginMember)
- 메시지 컨버터와 연결되는 지점

## 🎬 애니메이션 계획

- 컨트롤러 메서드 시그니처의 파라미터마다 리졸버들이 '이건 내가 처리할게' 하고 손드는 장면

---

⬅️ 이전: [[06-04_요청_데이터_받기|06-04 요청 데이터 받기]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-06_HttpMessageConverter|06-06 HttpMessageConverter와 콘텐츠 협상]]
