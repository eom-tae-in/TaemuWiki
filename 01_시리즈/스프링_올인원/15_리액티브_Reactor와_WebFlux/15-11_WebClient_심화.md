---
id: "15-11"
title: "WebClient 심화"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/reactive]
---

# 15-11. WebClient 심화

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 논블로킹 HTTP 호출을 제대로 하려면?

## 📋 다룰 내용

- 생성과 설정: 커넥터, 코덱 메모리 제한
- retrieve vs exchangeToMono
- 병렬 호출 조합 (zip)
- 타임아웃: connect, response, read
- 필터와 인증
- MVC 앱에서 WebClient를 쓰는 의미 (RestClient와 비교)

---

⬅️ 이전: [[15-10_WebFlux_컨트롤러와_함수형|15-10 WebFlux 애노테이션 컨트롤러 vs 함수형 엔드포인트]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-12_R2DBC와_리액티브_데이터|15-12 R2DBC와 리액티브 트랜잭션]]
