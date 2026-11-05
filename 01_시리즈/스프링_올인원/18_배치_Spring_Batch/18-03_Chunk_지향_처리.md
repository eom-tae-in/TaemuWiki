---
id: "18-03"
title: "Chunk 지향 처리: Reader · Processor · Writer"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 실무
status: 예정
animation: 계획
star: true
tags: [spring, spring/messaging]
---

# 18-03. Chunk 지향 처리: Reader · Processor · Writer

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무 · ⭐ 핵심(면접·실무 빈출) · 🎬 애니메이션 예정

## 🎯 이 장이 답하는 질문

> 수백만 건을 메모리에 다 올리지 않고 처리하는 방법은?

## 📋 다룰 내용

- Tasklet vs Chunk
- 청크 처리 흐름과 트랜잭션 경계
- ChunkOrientedStep (6.0 정식)
- 청크 크기 고르기
- 처리 중 상태 저장

## 🎬 애니메이션 계획

- Reader가 아이템을 하나씩 읽어 청크 바구니를 채우고, 가득 차면 Writer가 한 번에 쓰고 커밋하는 반복 장면

---

⬅️ 이전: [[18-02_Job과_Step|18-02 Job · Step · JobParameters · 실행 컨텍스트]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-04_Reader와_Writer_실전|18-04 ItemReader · ItemWriter 실전]]
