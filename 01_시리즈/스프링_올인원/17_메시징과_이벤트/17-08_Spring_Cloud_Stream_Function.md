---
id: "17-08"
title: "Spring Cloud Stream과 Spring Cloud Function"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/messaging]
---

# 17-08. Spring Cloud Stream과 Spring Cloud Function

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 브로커 종류와 상관없이 메시지 처리 코드를 작성할 수 있을까?

## 📋 다룰 내용

- 함수형 프로그래밍 모델: Supplier · Function · Consumer 빈
- 바인더 추상화 (Kafka, RabbitMQ)
- 바인딩 설정 · 컨슈머 그룹 · 파티셔닝
- 에러 처리와 DLQ
- Spring Cloud Function과 서버리스 어댑터

---

⬅️ 이전: [[17-07_Spring_Integration_EIP|17-07 Spring Integration]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-09_신뢰성_패턴_아웃박스|17-09 신뢰성 패턴]]
