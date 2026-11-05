---
id: "05-06"
title: "SpringApplication.run() 시작 과정 해부"
part: "05 Spring Boot 핵심"
track: "부트"
type: chapter
level: 심화
status: 예정
animation: 계획
star: false
tags: [spring, spring/boot]
---

# 05-06. SpringApplication.run() 시작 과정 해부

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> main()에서 서버가 뜨기까지 무슨 일이 순서대로 일어날까?

## 📋 다룰 내용

- SpringApplication 생성: 웹 타입 추론, 초기화자·리스너 로딩
- run() 단계: 부트스트랩 컨텍스트 → Environment 준비 → 배너 → 컨텍스트 생성 → refresh → Runner 실행
- 시작 이벤트 순서: Starting → EnvironmentPrepared → ContextPrepared → Started → Ready (실패 시 Failed)
- ApplicationRunner · CommandLineRunner
- FailureAnalyzer — 친절한 시작 실패 메시지
- 시작 시간 측정 (ApplicationStartup)

## 🎬 애니메이션 계획

- 시작 타임라인 위로 이벤트가 하나씩 발행되고, 중간에 refresh()가 펼쳐지는 장면

---

⬅️ 이전: [[05-05_자동_구성의_원리|05-05 자동 구성의 원리]] · 🗺 [[05-00_부트_핵심_개요|파트 지도]] · ➡️ 다음: [[05-07_외부_설정과_우선순위|05-07 외부 설정]]
