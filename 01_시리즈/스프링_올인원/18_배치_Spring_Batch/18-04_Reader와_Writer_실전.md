---
id: "18-04"
title: "ItemReader · ItemWriter 실전"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/messaging]
---

# 18-04. ItemReader · ItemWriter 실전

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> DB·파일·API에서 데이터를 효율적으로 읽고 쓰려면?

## 📋 다룰 내용

- JdbcCursorItemReader vs JdbcPagingItemReader
- JPA 리더의 함정
- FlatFile · JSON 리더/라이터
- Composite · Classifier 라이터
- 커스텀 리더
- 페이징 리더에서 데이터가 바뀌면 생기는 누락

---

⬅️ 이전: [[18-03_Chunk_지향_처리|18-03 Chunk 지향 처리]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-05_실패_처리와_재시작|18-05 실패 처리]]
