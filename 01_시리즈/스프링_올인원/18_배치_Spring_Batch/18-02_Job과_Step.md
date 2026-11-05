---
id: "18-02"
title: "Job · Step · JobParameters · 실행 컨텍스트"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/messaging]
---

# 18-02. Job · Step · JobParameters · 실행 컨텍스트

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 같은 Job을 두 번 실행하면 무슨 일이 생길까?

## 📋 다룰 내용

- JobInstance · JobExecution · StepExecution
- JobParameters와 Job 식별
- ExecutionContext와 상태 저장
- Batch 6: JobRepository가 JobExplorer를, JobOperator가 JobLauncher를 흡수
- Resourceless 기본값과 @EnableJdbcJobRepository

---

⬅️ 이전: [[18-01_배치_처리와_Spring_Batch|18-01 배치 처리란]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-03_Chunk_지향_처리|18-03 Chunk 지향 처리]]
