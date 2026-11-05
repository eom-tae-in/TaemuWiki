---
id: "08-02"
title: "JdbcTemplate · NamedParameterJdbcTemplate · JdbcClient"
part: "08 JDBC와 트랜잭션"
track: "데이터"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/data]
---

# 08-02. JdbcTemplate · NamedParameterJdbcTemplate · JdbcClient

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 반복적인 JDBC 코드를 어떻게 없앨까?

## 📋 다룰 내용

- 템플릿 콜백 패턴 복습
- JdbcTemplate 조회·갱신·배치
- RowMapper, DataClassRowMapper(record 매핑)
- NamedParameterJdbcTemplate
- JdbcClient 플루언트 API (6.1, 7.0 fetch size·timeout 설정)
- SimpleJdbcInsert, batchUpdate로 대량 처리

---

⬅️ 이전: [[08-01_JDBC와_커넥션_풀|08-01 JDBC 기초와 DataSource · 커넥션 풀(HikariCP)]] · 🗺 [[08-00_JDBC와_트랜잭션_개요|파트 지도]] · ➡️ 다음: [[08-03_예외_추상화|08-03 예외 추상화]]
