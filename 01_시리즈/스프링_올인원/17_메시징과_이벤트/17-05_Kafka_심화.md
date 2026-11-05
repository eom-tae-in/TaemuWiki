---
id: "17-05"
title: "Spring for Apache Kafka 2: 에러 처리 · 재시도 · DLT · 트랜잭션"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 심화
status: 예정
animation: 없음
star: false
tags: [spring, spring/messaging]
---

# 17-05. Spring for Apache Kafka 2: 에러 처리 · 재시도 · DLT · 트랜잭션

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🔴 심화

## 🎯 이 장이 답하는 질문

> 메시지 처리에 실패하면 어떻게 할까?

## 📋 다룰 내용

- DefaultErrorHandler와 백오프
- 논블로킹 재시도 (@RetryableTopic)
- Dead Letter Topic
- 카프카 트랜잭션과 exactly-once
- DB 트랜잭션과의 조율 문제
- 관측성 (4.1 Observation 규약)
- 테스트: EmbeddedKafka, Testcontainers

---

⬅️ 이전: [[17-04_Kafka_기초|17-04 Spring for Apache Kafka 1]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-06_Spring_for_Apache_Pulsar|17-06 Spring for Apache Pulsar]]
