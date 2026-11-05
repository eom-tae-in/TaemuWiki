---
id: "06-07"
title: "JSON 다루기: Jackson 3 완전 정복"
part: "06 Spring Web MVC"
track: "웹"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/web]
---

# 06-07. JSON 다루기: Jackson 3 완전 정복

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 날짜 포맷·null 처리·다형 타입은 어떻게 제어할까?

## 📋 다룰 내용

- Jackson 3 변화: tools.jackson 패키지, JsonMapper, 불변 매퍼
- 기본값 변화: 날짜는 ISO-8601 문자열, 속성 알파벳 정렬
- Jackson 2와의 공존(deprecated)
- 애노테이션: @JsonProperty, @JsonIgnore, @JsonFormat, @JsonInclude, @JsonView
- 커스텀 Serializer/Deserializer와 모듈
- 다형성(@JsonTypeInfo)과 보안
- Boot 4.1 spring.jackson.read.* / write.*
- 엔티티를 그대로 반환하면 안 되는 이유

---

⬅️ 이전: [[06-06_HttpMessageConverter|06-06 HttpMessageConverter와 콘텐츠 협상]] · 🗺 [[06-00_Spring_MVC_개요|파트 지도]] · ➡️ 다음: [[06-08_응답_만들기와_ProblemDetail|06-08 응답 만들기]]
