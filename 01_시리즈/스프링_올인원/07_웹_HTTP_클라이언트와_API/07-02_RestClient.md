---
id: "07-02"
title: "RestClient 완전 정복"
part: "07 HTTP 클라이언트와 다양한 API 스타일"
track: "웹"
type: chapter
level: 실무
status: 예정
animation: 없음
star: false
tags: [spring, spring/web]
---

# 07-02. RestClient 완전 정복

> [!todo] 📝 작성 예정 — 설계 메모
> 아직 뼈대만 있는 장이에요. 작성할 때는 [[_작성가이드|작성 가이드]]의 챕터 템플릿으로 이 메모를 대체해요.
> 난이도 🟡 실무

## 🎯 이 장이 답하는 질문

> 동기 HTTP 호출을 깔끔하게 하려면?

## 📋 다룰 내용

- 생성: RestClient.builder, Boot 자동 구성 RestClient.Builder
- 요청 구성과 응답 처리: retrieve, body, toEntity, exchange
- 상태 코드별 에러 처리 (onStatus)
- 인터셉터와 요청 초기화
- 메시지 컨버터, API 버전 삽입
- 테스트: MockRestServiceServer

---

⬅️ 이전: [[07-01_HTTP_클라이언트_지도|07-01 HTTP 클라이언트 지도]] · 🗺 [[07-00_HTTP_클라이언트와_API_개요|파트 지도]] · ➡️ 다음: [[07-03_HTTP_인터페이스_클라이언트|07-03 HTTP 인터페이스 클라이언트]]
