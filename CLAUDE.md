# TaemuWiki

개인 개발 위키예요. 저장소 루트가 곧 Obsidian 볼트이고, 노트는 모두 Markdown이에요.

## 구조

```text
TaemuWiki/
├── 00_TaemuWiki_홈.md    대시보드 (시리즈 · 분야별 보기 · 경험 표)
├── 01_시리즈/             처음부터 끝까지 쓴 책: 자바_올인원 · 스프링_올인원 · 프론트엔드_기초 · 코틀린_올인원 · 네트워크_올인원 · Concurrency_Data_Consistency_A_to_Z · Testing_Engineering_A_to_Z · Redis_A_to_Z · Kafka_A_to_Z · Software_Architecture_A_to_Z · Auth_Security_A_to_Z · Infra_DevOps_A_to_Z · AI_엔지니어링_올인원 · CS_A_to_Z · JPA_ORM_A_to_Z · Database_SQL_A_to_Z · System_Design_A_to_Z
├── 02_지식/               한 편짜리 개념·사용법, 분야 폴더별: 웹/ · 데이터베이스/ …
├── 03_경험/               직접 겪은 일: 프로젝트/ · 트러블슈팅/ · 면접/
└── 99_가이드/             사용법 · 작성 규칙 · 템플릿 · 보기 설정
```

## 어디에 쓸까

| 내용 | 위치 | 파일명 |
|---|---|---|
| 시리즈의 장 | `01_시리즈/<시리즈>/` | 시리즈 규칙대로 |
| 한 편짜리 개념·사용법 | `02_지식/<분야>/` | `제목.md` |
| 프로젝트 | `03_경험/프로젝트/` | `YYYY-MM_프로젝트명.md` |
| 트러블슈팅·면접 | `03_경험/트러블슈팅/`, `03_경험/면접/` | `YYYY-MM-DD_제목.md` |

## 작업 전에 읽을 것

1. `99_가이드/위키_작성_규칙.md`: 분야 폴더·태그 목록, 이름·속성·링크 규칙
   - 개념이나 흐름을 설명하는 글(시리즈의 장 포함)은 `99_가이드/설명_구조_규칙.md`도 읽고 따라요. 그림과 검사 도구는 `99_가이드/도구/`에 있어요
2. 시리즈를 고칠 때는 그 시리즈의 규칙
   - 자바 올인원: `01_시리즈/자바_올인원/_설계문서/작성_규칙.md`, `구조_설계서.md`, `tools/도구_사용법.md`
   - 스프링 올인원: `01_시리즈/스프링_올인원/_작성가이드.md`, `_templates/챕터_템플릿.md`
   - 프론트엔드 기초: 따로 없음, 기존 장의 형식을 따름
   - 코틀린 올인원: `01_시리즈/코틀린_올인원/_설계문서/코틀린_작성_규칙.md`, `코틀린_집필_절차.md`, `코틀린_도구_사용법.md`
   - 네트워크 올인원: `01_시리즈/네트워크_올인원/_설계문서/네트워크_작성_규칙.md`, `네트워크_확정_목차.md`, `네트워크_진행_기록.md`
   - 동시성 & 데이터 정합성 A to Z: `01_시리즈/Concurrency_Data_Consistency_A_to_Z/_설계문서/CC_작성_규칙.md`, `CC_집필_인계.md`
   - 테스트 엔지니어링 A to Z: `01_시리즈/Testing_Engineering_A_to_Z/_설계문서/TE_작성_규칙.md`, `TE_집필_인계.md`
   - Redis A to Z: `01_시리즈/Redis_A_to_Z/_설계문서/RD_작성_규칙.md`, `RD_집필_인계.md`
   - Kafka A to Z: `01_시리즈/Kafka_A_to_Z/_설계문서/KF_작성_규칙.md`, `KF_집필_인계.md`
   - 소프트웨어 아키텍처 A to Z: `01_시리즈/Software_Architecture_A_to_Z/_설계문서/SA_작성_규칙.md`, `PROGRESS.md`(시리즈 폴더 바로 아래)
   - 인증·인가 & 보안 A to Z: `01_시리즈/Auth_Security_A_to_Z/_설계문서/AS_작성_규칙.md`, `AS_PROGRESS.md`(시리즈 폴더 바로 아래)
   - 인프라 & DevOps A to Z: `01_시리즈/Infra_DevOps_A_to_Z/_설계문서/IF_작성_규칙.md`, `IF_집필_인계.md`
   - AI 엔지니어링 올인원: `01_시리즈/AI_엔지니어링_올인원/_설계문서/AI_작성_규칙.md`, `AI_진행_기록.md`
   - CS A to Z: `01_시리즈/CS_A_to_Z/tools/CS_작성_규칙.md`
   - JPA & ORM A to Z: `01_시리즈/JPA_ORM_A_to_Z/_설계문서/JPA_작성_규칙.md`, `JPA_집필_인계.md`
   - Database & SQL A to Z: `01_시리즈/Database_SQL_A_to_Z/_설계문서/DB_작성_규칙.md`, `DB_집필_인계.md`
   - 시스템 설계 A to Z: `01_시리즈/System_Design_A_to_Z/_설계문서/SD_작성_규칙.md`, `SD_집필_인계.md`
3. 새 노트는 `99_가이드/템플릿/`의 템플릿으로 시작해요

## 꼭 지킬 것

- 파일명은 위키 전체에서 하나뿐이어야 해요. 새 파일 전에 `find . -name '<이름>*' -not -path './.git/*'`로 확인해요
- 링크는 경로 없이 `[[파일명]]`. 노트 본문에 위키 폴더 경로를 적지 말고 링크를 걸어요
- 경험 노트에는 분야 태그를 하나 이상 달아요
- 자바 예제 경로는 `자바_올인원` 폴더 기준 `_examples/NN-MM/`
- 자바 홈(`00-00_자바_올인원_홈.md`)과 파트 지도(`NN-00_..._지도.md`)는 `build_maps.py`가 덮어써요. 직접 고치지 말고 노트를 쓴 뒤 스크립트를 실행해요
- 스프링 전체 지도의 완료 수, 파트 개요의 ✅, 부록 `99-01`~`99-03`은 `python3 .tools/sync.py`(시리즈의 `.tools/`)가 덮어써요. 장을 쓴 뒤 `check.py`와 `sync.py`를 실행해요
- 코틀린 홈(`00-00_코틀린_올인원_홈.md`)과 파트 지도는 `npm run maps`(시리즈의 `.tools/`)가 덮어써요. 노트를 고친 뒤 `npm run sync && npm run check`를 실행해요. 도구와 `node_modules`는 숨김 폴더 `.tools/`에 있어요
- 네트워크 올인원의 파트 지도, 홈의 파트 표, 참고 자료와 실습 목록, `통합본/`은 `network_tools.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 _설계문서/도구/network_tools.py`에 `sync`, `book`, `check`를 차례로 붙여 실행해요
- 동시성 & 데이터 정합성 A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/cc_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/cc_book.py all`을 실행해요
- 테스트 엔지니어링 A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/te_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/te_book.py all`을 실행해요
- Redis A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/rd_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/rd_book.py all`을 실행해요
- Kafka A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/kf_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/kf_book.py all`을 실행해요
- 소프트웨어 아키텍처 A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/sa_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/sa_book.py all`을 실행해요
- 인증·인가 & 보안 A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/as_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `bash _설계문서/도구/chk.sh`를 실행해요
- 인프라 & DevOps A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/if_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/if_book.py all`을 실행해요
- AI 엔지니어링 올인원의 통합본은 `_설계문서/ai_tools.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 _설계문서/ai_tools.py build`와 `python3 _설계문서/ai_tools.py check ../..`를 실행해요
- CS A to Z의 목차, 본문 코드, 용어 사전, 통합본은 `tools/book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 tools/book.py all`을 실행해요
- JPA & ORM A to Z의 본문 코드와 실행 결과, 통합본은 `_설계문서/jpa_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/jpa_book.py all`을 실행해요
- Database & SQL A to Z의 `[NN-MM]` 라벨이 붙은 SQL의 결과와 통합본은 `_설계문서/db_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `sync`, `check`, `build`를 차례로 실행해요
- 시스템 설계 A to Z의 본문 코드와 실행 결과, 올인원 합본은 `_설계문서/sd_book.py`가 덮어써요. 노트를 고친 뒤 시리즈 폴더에서 `python3 -I _설계문서/sd_book.py all`을 실행해요
- 폴더 이름을 바꾸면 `위키_작성_규칙.md` 6절의 목록도 같이 고쳐요
- 문체는 한국어 해요체

## 클라우드 세션 작업 원칙

- 세션 하나는 시리즈 하나(또는 폴더 하나)만 고쳐요. 여러 세션을 동시에 돌려도 서로 충돌하지 않게 하려는 거예요
- 끝나면 바뀐 노트 목록과 남은 일을 요약해요
