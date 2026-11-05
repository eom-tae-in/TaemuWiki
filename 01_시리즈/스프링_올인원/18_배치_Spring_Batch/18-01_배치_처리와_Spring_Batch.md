---
id: "18-01"
title: "배치 처리란: Spring Batch 구조"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 입문
status: 예정
animation: 계획
star: false
tags: [spring, spring/messaging]
---

# 18-01. 배치 처리란: Spring Batch 구조

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟢 입문 · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 매일 밤 수백만 건을 처리하는 프로그램은 어떻게 만들까?

## 📋 다룰 내용

- 배치 vs 온라인 처리
- 배치의 요구사항: 대용량, 재시작, 모니터링
- 아키텍처: Job, Step, JobRepository, JobOperator
- 메타데이터 테이블
- Boot에서 배치 실행하기

## 🎬 애니메이션 계획

- Job 안의 Step들이 차례로 실행되고, 진행 상태가 JobRepository에 기록되는 장면

---

⬅️ 이전: [[17-09_신뢰성_패턴_아웃박스|17-09 신뢰성 패턴]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-02_Job과_Step|18-02 Job · Step · JobParameters · 실행 컨텍스트]]
