---
id: "21-00"
title: "Spring AI"
part: "21 Spring AI"
track: "AI"
type: part
tags: [spring, spring/ai, moc]
---

# 21. Spring AI

> [!abstract] LLM을 스프링답게 — ChatClient, RAG, Tool Calling, MCP
> AI 기능은 이제 백엔드의 기본 요구사항이 되고 있어요. Spring AI 2.0은 LLM 호출을 RestClient처럼, 도구 호출을 빈 메서드처럼, AI 파이프라인을 필터 체인처럼 다루게 해 줘요.
>
> 📚 10개 장 · ⭐ 핵심 4개 · 🎬 애니메이션 3개 · 🗺 [[00-00_스프링_올인원_지도|전체 지도로]]

## 이 파트를 마치면

- [ ] LLM 애플리케이션의 핵심 개념(토큰·임베딩·환각)을 설명할 수 있다
- [ ] ChatClient·Advisor·구조화 출력으로 안정적인 AI 기능을 만든다
- [ ] RAG와 Tool Calling으로 우리 데이터와 기능을 LLM에 연결한다
- [ ] MCP 서버를 만들고 평가·관측성으로 품질을 관리한다

## 파트 지도

```mermaid
flowchart LR
    subgraph S0["기초"]
        direction TB
        C21_01["21-01<br>LLM 애플리케이션 기초"]
        C21_02["21-02 ⭐<br>Spring AI 구조와<br>ChatClient"]
        C21_01 --> C21_02
        C21_03["21-03<br>프롬프트 템플릿과 구조화<br>출력"]
        C21_02 --> C21_03
        C21_04["21-04 ⭐ 🎬<br>Advisors"]
        C21_03 --> C21_04
    end
    subgraph S1["데이터와 도구 연결"]
        direction TB
        C21_05["21-05 ⭐ 🎬<br>Tool Calling"]
        C21_06["21-06 ⭐ 🎬<br>RAG 1"]
        C21_05 --> C21_06
        C21_07["21-07<br>RAG 2"]
        C21_06 --> C21_07
        C21_08["21-08<br>대화 메모리"]
        C21_07 --> C21_08
    end
    subgraph S2["에이전트와 운영"]
        direction TB
        C21_09["21-09<br>MCP(Model<br>Context<br>Protocol)"]
        C21_10["21-10<br>에이전트 패턴 · 평가 ·<br>관측성"]
        C21_09 --> C21_10
    end
    S0 --> S1
    S1 --> S2
    classDef l1 fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    classDef l2 fill:#FFF9DB,stroke:#F08C00,color:#1F2328
    classDef l3 fill:#FFF5F5,stroke:#E03131,color:#1F2328
    class C21_01 l1
    class C21_02,C21_03,C21_04,C21_05,C21_06,C21_08 l2
    class C21_07,C21_09,C21_10 l3
```

> 🟢 입문 · 🟡 실무 · 🔴 심화 — 색은 난이도, ⭐는 면접·실무 빈출, 🎬는 애니메이션이 들어가는 장이에요.

## 기초

| | 장 | 이 장이 답하는 질문 | 난이도 | ⭐ | 🎬 |
|:-:|---|---|:-:|:-:|:-:|
| ⬜ | [[21-01_LLM_애플리케이션_기초\|21-01 LLM 애플리케이션 기초]] | LLM을 서비스에 붙이기 전에 꼭 알아야 할 개념은? | 🟢 |  |  |
| ⬜ | [[21-02_Spring_AI_구조와_ChatClient\|21-02 Spring AI 구조와 ChatClient]] | 스프링 방식으로 LLM을 호출하려면? | 🟡 | ⭐ |  |
| ⬜ | [[21-03_프롬프트와_구조화_출력\|21-03 프롬프트 템플릿과 구조화 출력]] | LLM 응답을 자바 객체로 안정적으로 받으려면? | 🟡 |  |  |
| ⬜ | [[21-04_Advisors\|21-04 Advisors]] | 로깅·메모리·RAG·검증을 ChatClient에 어떻게 끼워 넣을까? | 🟡 | ⭐ | 🎬 |

## 데이터와 도구 연결

| | 장 | 이 장이 답하는 질문 | 난이도 | ⭐ | 🎬 |
|:-:|---|---|:-:|:-:|:-:|
| ⬜ | [[21-05_Tool_Calling\|21-05 Tool Calling]] | '오늘 주문 몇 건이야?'에 LLM은 어떻게 DB를 조회해서 답할까? | 🟡 | ⭐ | 🎬 |
| ⬜ | [[21-06_RAG_기초\|21-06 RAG 1]] | LLM이 우리 회사 문서를 근거로 답하게 하려면? | 🟡 | ⭐ | 🎬 |
| ⬜ | [[21-07_RAG_심화\|21-07 RAG 2]] | RAG 답변이 엉뚱할 때 무엇을 고칠까? | 🔴 |  |  |
| ⬜ | [[21-08_대화_메모리\|21-08 대화 메모리]] | 이전 대화를 기억하는 챗봇은 어떻게 만들까? | 🟡 |  |  |

## 에이전트와 운영

| | 장 | 이 장이 답하는 질문 | 난이도 | ⭐ | 🎬 |
|:-:|---|---|:-:|:-:|:-:|
| ⬜ | [[21-09_MCP\|21-09 MCP(Model Context Protocol)]] | 내 스프링 서비스를 AI 에이전트들이 쓰는 '도구 서버'로 만들려면? | 🔴 |  |  |
| ⬜ | [[21-10_에이전트_평가_관측성\|21-10 에이전트 패턴 · 평가 · 관측성]] | AI 기능을 운영 가능한 품질로 만들려면? | 🔴 |  |  |

## 관련 스프링 프로젝트 · 기술

- Spring AI
- MCP Java SDK

---

⬅️ 이전 파트: [[20-00_Spring_Cloud_개요|20 Spring Cloud와 마이크로서비스]] · 🗺 [[00-00_스프링_올인원_지도|전체 지도]] · ➡️ 다음 파트: [[22-00_운영과_트러블슈팅_개요|22 운영 · 성능 · 트러블슈팅]]
