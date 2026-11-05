---
id: "20-03"
title: "Spring Cloud Config: 중앙 설정 관리"
part: "20 Spring Cloud와 마이크로서비스"
track: "클라우드"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/cloud]
---

# 20-03. Spring Cloud Config: 중앙 설정 관리

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 수십 개 서비스의 설정을 한곳에서 관리하려면?

## 📋 다룰 내용

- Config Server (Git, Vault, JDBC 백엔드)
- 클라이언트 연결: spring.config.import=configserver:
- 암호화
- 런타임 갱신: @RefreshScope, Spring Cloud Bus
- Kubernetes ConfigMap과 비교

---

⬅️ 이전: [[20-02_Spring_Cloud_지도|20-02 Spring Cloud 지도와 릴리스 트레인]] · 🗺 [[20-00_Spring_Cloud_개요|파트 지도]] · ➡️ 다음: [[20-04_서비스_디스커버리|20-04 서비스 디스커버리]]
