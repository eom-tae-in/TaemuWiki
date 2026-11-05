---
id: "17-03"
title: "Spring AMQP와 RabbitMQ"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 실무
status: 예정
animation: 계획
star: false
tags: [spring, spring/messaging]
---

# 17-03. Spring AMQP와 RabbitMQ

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> RabbitMQ로 작업 큐와 이벤트 분배를 구현하려면?

## 📋 다룰 내용

- AMQP 모델: Exchange, Queue, Binding, Routing Key
- 익스체인지 타입: direct, topic, fanout, headers
- RabbitTemplate과 @RabbitListener
- 확인(ack) · 재전달 · DLX
- 발행자 확인(publisher confirm)
- 동시성과 프리페치
- RabbitMQ Streams

## 🎬 애니메이션 계획

- 메시지가 익스체인지에서 라우팅 키에 따라 여러 큐로 갈라져 들어가는 장면

---

⬅️ 이전: [[17-02_JMS와_메시징_추상화|17-02 Spring Messaging 추상화와 JMS]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-04_Kafka_기초|17-04 Spring for Apache Kafka 1]]
