---
id: "17-04"
title: "Spring for Apache Kafka 1: 프로듀서 · 컨슈머 · 컨슈머 그룹"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/messaging]
---

# 17-04. Spring for Apache Kafka 1: 프로듀서 · 컨슈머 · 컨슈머 그룹

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 카프카는 왜 빠르고, 메시지를 어떻게 나눠 처리할까?

## 📋 다룰 내용

- 카프카 구조: 브로커, 토픽, 파티션, 오프셋, 복제, KRaft
- 컨슈머 그룹과 파티션 할당 · 리밸런싱
- KafkaTemplate과 @KafkaListener
- 직렬화
- 오프셋 커밋 전략
- 순서 보장과 메시지 키 설계
- Kafka 4.x 큐 — Share Consumer

## 🎬 애니메이션 계획

- 파티션들이 컨슈머 그룹 멤버에게 배분되고, 컨슈머가 추가되면 리밸런싱으로 다시 나눠지는 장면

---

⬅️ 이전: [[17-03_Spring_AMQP_RabbitMQ|17-03 Spring AMQP와 RabbitMQ]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-05_Kafka_심화|17-05 Spring for Apache Kafka 2]]
