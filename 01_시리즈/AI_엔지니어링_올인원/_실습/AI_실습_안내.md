---
tags: [ai]
---
# 실습 안내

> [!abstract] 이 노트의 쓰임
> 실습 코드를 받는 곳, 실행하는 법, 장마다 쓰는 명령을 모았어요. **네트워크, GPU, API 키, 설치할 패키지가 없어도** 첫 실행의 명령은 모두 돌아가요. Docker와 실제 모델이 필요한 것은 "선택"으로 표시했어요.

## 1. 5분 안에 첫 실행

![[AI_실습_세_경로.svg]]

필요한 것은 **파이썬 3.11 이상** 하나예요.

**명령: 이 노트가 있는 `_실습` 폴더에서 실행해요.**

```bash
python3 --version                                   # 3.11 이상인지 확인해요
python3 -m garam.app baseline                       # 모델 없이 답하는 경로
python3 -m garam.app agent                          # 모의 모델이 도구를 제안하는 경로
python3 -m garam.app workflow                       # 모의 모델이 조건만 뽑고 순서는 코드가 정하는 경로
python3 -m unittest discover -s tests -t .          # 전체 시험, 10초쯤 걸려요
```

**결과: 세 경로가 모두 이 문장으로 끝나면 준비가 된 거예요.**

```text title="출력: garam.app_agent"
가장 가까운 곳은 도서관 대여소(S03)예요. 도보 180m이고, 08:59:20 기준으로 2대를 빌릴 수 있었어요. 60분권으로 75분을 타면 예상 초과요금은 1인당 400원이에요(요금 정책 A-v2). 도착했을 때도 자전거가 남아 있다고 보장할 수는 없어요.
```

시험은 `OK (skipped=1)`로 끝나요. 건너뛴 하나는 Docker 격리 시험이에요.

> [!note] Windows에서
> `python3` 대신 `py`를 쓰세요. `sh`로 시작하는 명령은 WSL이나 Git Bash에서 돌려요. 자원 한도를 거는 11장의 일부 시험은 Linux와 macOS에서만 돌고 나머지는 건너뛰어요. 이 책은 Linux에서만 확인했어요.

> [!warning] 코드를 고쳤는데 결과가 그대로라면
> 파이썬이 저장해 둔 옛 번역본을 쓰는 경우가 드물게 있어요. `_실습` 폴더 안의 `__pycache__` 폴더들을 지우거나, 명령 앞에 `PYTHONDONTWRITEBYTECODE=1`을 붙여요.
> `ModuleNotFoundError: No module named 'garam'`이 나오면 폴더가 틀린 거예요. `_실습`으로 옮기고, 파일 경로가 아니라 `-m 모듈이름`으로 실행했는지 봐요.

## 2. 폴더

| 폴더 | 무엇이 있나 |
|---|---|
| `garam/` | 공통 프로젝트. 규칙(`domain.py`), 도구(`tools.py`), 에이전트(`agent.py`), 워크플로(`workflow.py`)부터 시작해요 |
| `steps/` | 장마다 하나씩 돌려 보는 짧은 프로그램. 이름의 숫자가 장 번호예요 |
| `tests/` | 시험. 이름의 숫자가 관련된 장이에요 |
| `evals/` | 회귀 평가의 사례(`cases.json`), 채점, 배포 관문, 저장한 기준 |
| `data/` | 만든 데이터. 대여소, 요금 정책, 약관 세 편, 이용 기록 |
| `deploy/` | Dockerfile, Kubernetes 설정, 확인용 셸 파일 |
| `optional/` | 설치가 필요한 선택 실습. FastAPI, MCP SDK, Java, pgvector |
| `기록/` | 실제 모델과 도구로 **실측한** 원본 |
| `기록/출력/` | 본문에 인용한 출력의 원본. 다시 돌려 비교할 수 있어요 |

자바 개발자라면 이렇게 짝지어 읽어요.

| 실습 코드 | 자바와 스프링에서 |
|---|---|
| `ToolCall` | 요청 DTO |
| `tools.py`의 검사 | Bean Validation |
| `services.py` | Repository |
| `domain.py` | 순수한 도메인 서비스 |
| `ctx` | `SecurityContext`와 `Clock`을 합친 것 |
| `ScriptedModel` | Mockito로 만든 가짜 객체 |


**명령: 핵심 규칙을 자바로 옮긴 파일을 돌려요.**

```bash
java optional/java/OverageFee.java                  # 선택: JDK 21에서 확인했어요
```

## 3. 장마다 돌리는 명령

모두 `_실습` 폴더에서, 설치 없이 돌아가요.

| 장 | 명령 | 볼 것 |
|---|---|---|
| [[AI-00_질문을_보내면_뒤에서_누가_무엇을_할까\|00]] | `python3 -m garam.app agent` | 요청 한 건의 이벤트 열두 줄 |
| [[AI-01_여기서_AI가_꼭_필요한_일은_무엇일까\|01]] | `python3 -m steps.step01_forecast` | 조회와 예측의 차이 |
| [[AI-02_글자가_어떻게_다음_토큰의_확률이_될까\|02]] | `python3 -m steps.step02_attention` | 토큰 네 개의 어텐션 |
| [[AI-03_같은_질문에_왜_다른_답이_나올까\|03]] | `python3 -m steps.step03_sampling` | 온도와 top-p |
| [[AI-04_Core_API와_Agent_API를_왜_나눌까\|04]] | `python3 -m steps.step04_split` | 서버 둘로 나눈 요청과 오류 |
| [[AI-05_모델_서버에는_실제로_무엇을_보내나\|05]] | `python3 -m steps.step05_stream` | 실제로 오가는 바이트 |
| [[AI-06_프롬프트만으로_어디까지_통제할_수_있을까\|06]] | `python3 -m steps.step06_prompts` | 저장한 실제 응답을 다시 채점 |
| [[AI-07_모델의_도구_요청이_어떻게_실제_실행이_될까\|07]] | `python3 -m unittest tests.test_07_core -v` | 규칙과 거절 |
| [[AI-08_고정_순서와_에이전트_중_언제_무엇을_택할까\|08]] | `python3 -m steps.step08_compare` | 여섯 가지 흐름의 호출 수 |
| [[AI-09_대화가_길어지거나_서버가_재시작되면_무엇이_남나\|09]] | `python3 -m steps.step09_memory` | 이어지는 질문, 재시작 |
| [[AI-10_도구가_늘어나면_MCP가_왜_필요할까\|10]] | `python3 -m steps.step10_mcp` | MCP 메시지 |
| [[AI-11_코드_실행과_외부_변경은_어떻게_통제할까\|11]] | `python3 -m steps.step11_approval`, `python3 -m steps.step11_sandbox` | 변경 0건, 자원 한도 |
| [[AI-12_약관을_검색_가능한_지식으로_어떻게_바꿀까\|12]] | `python3 -m steps.step12_search_math` | 키워드 점수와 유사도 |
| [[AI-13_검색한_문서가_맞는데_왜_답이_틀릴까\|13]] | `python3 -m steps.step13_rag` | 거르기, 인용, 보류 |
| [[AI-14_모델을_바꿀까_검색을_고칠까_학습할까\|14]] | `python3 -m steps.step14_train` | 손실과 과적합 |
| [[AI-15_모델이나_에이전트를_더_늘리면_좋아질까\|15]] | `python3 -m steps.step15_scale` | 라우팅과 나누기의 비용 |
| [[AI-16_vLLM과_모델_파일과_OpenAI_호환_API는_어떻게_연결될까\|16]] | `python3 -m steps.mock_openai_server --port 9000` | OpenAI 모양의 모의 서버. 끝낼 때는 Ctrl+C |
| [[AI-17_GPU_메모리는_무엇이_차지할까\|17]] | `python3 -m steps.step17_kv_memory`, `python3 -m steps.step17_blocks` | KV 크기, 블록 |
| [[AI-18_첫_글자는_빠른데_전체_답변은_왜_느릴까\|18]] | `python3 -m steps.step18_batching`, `python3 -m steps.load_test` | 묶기, 부하 시험 |
| [[AI-19_Kubernetes에서_API와_모델_서버를_어떻게_배치할까\|19]] | `python3 -m steps.step19_capacity` | 서버 수, 늦게 켜지는 서버 |
| [[AI-20_도구가_처리했는데_응답만_사라지면_어떻게_할까\|20]] | `python3 -m steps.step20_failures` | 재시도, 응답 유실 |
| [[AI-21_사용자와_외부_문서의_말을_어디까지_신뢰할까\|21]] | `python3 -m steps.step21_boundaries` | 속은 모델이 막히는 곳 |
| [[AI-22_답변이_그럴듯한_것과_정확한_것을_어떻게_구분할까\|22]] | `python3 -m evals.run_eval`, `python3 -m steps.step22_measure`, `python3 -m steps.step22_judge` | 평가와 채점 |
| [[AI-23_느림과_비용_증가와_오답의_원인을_어떻게_추적할까\|23]] | `python3 -m steps.step23_trace` | 추적, 비용 |
| [[AI-24_프롬프트나_모델을_바꿔도_안전하게_배포할_수_있을까\|24]] | `python3 -m evals.ci`, `python3 -m steps.step24_release` | 관문, 카나리 |
| [[AI-25_같은_문제를_처음부터_다시_설계할_수_있을까\|25]] | `python3 -m steps.step25_drills`, `python3 -m steps.step25_drills 재고` | 고장 열한 가지 |

**명령: 서버 두 개를 직접 띄워 `curl`로 불러요.**

```bash
# 창 1: Agent. 두 창에 같은 내부 토큰을 줘요. 값은 연습용이에요
GARAM_INTERNAL_TOKEN=local-demo-only python3 -m garam.http_api agent --port 8081
# 창 2: Core
GARAM_INTERNAL_TOKEN=local-demo-only python3 -m garam.http_api core --port 8080 --agent-url http://127.0.0.1:8081
# 창 3: 질문. demo-a는 CITY_A 사용자로 정해 둔 연습용 토큰이에요
curl -s http://127.0.0.1:8080/questions -H 'Authorization: Bearer demo-a' \
  -H 'Content-Type: application/json' \
  -d '{"question": "가람역 2번 출구에서 걸어서 500m 안에 지금 자전거 두 대를 빌릴 수 있는 가장 가까운 대여소가 어디야? 각자 60분권으로 75분씩 타면 한 사람당 초과요금은 얼마야?"}'
```

## 4. 선택: Docker로 확인하기

| 명령 | 하는 일 |
|---|---|
| `sh deploy/fresh_check.sh 3.11` | 네트워크를 끊은 새 컨테이너에서 전체 시험. 끝의 숫자는 파이썬 버전 |
| `sh deploy/docker_demo.sh` | 컨테이너 셋으로 준비 확인과 정상 종료를 봄. 자기가 만든 `garam-demo-*`만 지움 |
| `python3 -m steps.step11_sandbox docker` | 격리한 컨테이너에서 위험한 코드 다섯 가지 실행 |
| `docker build -f deploy/Dockerfile -t garam-lab:1 .` | 실습 이미지 만들기 |

`deploy/garam.yaml`은 Kubernetes 1.38의 제어 평면에서 형식을 확인했고, `deploy/vllm-gpu.yaml`과 `deploy/vllm-hpa.yaml`은 GPU가 없어 **미실행**이에요. 그대로 운영에 쓰지 마세요.

## 5. 선택: 실제 모델에 연결하기

OpenAI 호환 서버라면 무엇이든 돼요. 이 책은 vLLM의 CPU 이미지로 확인했어요. 이미지와 모델을 받으려면 네트워크와 디스크 20GB쯤, 메모리 12GB쯤이 필요하고 켜지는 데 2~3분이 걸려요.

**명령: 모델 서버를 띄워요.**

```bash
# /내/모델/폴더: config.json과 safetensors 파일이 든 Qwen3-1.7B 폴더의 절대 경로로 바꿔요
docker run --rm --name garam-vllm -p 127.0.0.1:8000:8000 --shm-size 1g \
  -v /내/모델/폴더:/models/Qwen3-1.7B:ro -e VLLM_CPU_KVCACHE_SPACE=2 -e HF_HUB_OFFLINE=1 \
  vllm/vllm-openai-cpu:v0.35.0-x86_64 \
  --model /models/Qwen3-1.7B --served-model-name Qwen/Qwen3-1.7B --dtype bfloat16 \
  --max-model-len 8192 --max-num-seqs 8 \
  --enable-auto-tool-choice --tool-call-parser hermes --reasoning-parser qwen3
```

`127.0.0.1`을 붙인 이유는 내 컴퓨터에서만 부르게 하려는 거예요. 인증 없이 바깥에 열지 마세요.

**명령: 다른 창에서 `curl`이 `200`을 낼 때까지 기다렸다가 평가를 돌려요.**

```bash
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8000/health
python3 -m evals.run_eval --url http://127.0.0.1:8000/v1 --model Qwen/Qwen3-1.7B --repeats 2 \
  --extra '{"temperature": 0.7, "chat_template_kwargs": {"enable_thinking": false}}'
python3 -m steps.step25_paths --url http://127.0.0.1:8000/v1 --model Qwen/Qwen3-1.7B \
  --extra '{"temperature": 0.7, "chat_template_kwargs": {"enable_thinking": false}}'
```

`--extra`는 서버마다 달라요. `enable_thinking`은 Qwen3의 채팅 템플릿이 읽는 값이라 다른 모델에서는 빼요. 키가 필요한 서버라면 명령에 적지 말고 환경 변수 `MODEL_API_KEY`로 넣어요. 유료 API는 사례 32개에 호출이 60번 넘게 나가니 비용을 먼저 확인하세요. 결과의 숫자는 기계와 모델에 따라 달라요.

## 6. 선택: 다른 도구로 같은 일을

| 파일 | 준비 | 볼 것 |
|---|---|---|
| `optional/fastapi_agent.py` | `python3 -m venv .venv && .venv/bin/pip install "fastapi==0.168.4" uvicorn` | 4장의 Agent API를 FastAPI로 |
| `optional/mcp_sdk_client.py` | `.venv/bin/pip install mcp==2.4.1` | 10장의 서버에 공식 SDK로 접속 |
| `optional/pgvector/make_sql.py` | PostgreSQL과 pgvector | 12장의 검색을 SQL로 |

가상 환경(`venv`)은 이 실습의 패키지를 다른 프로젝트와 섞지 않으려고 만들어요. 지우려면 `.venv` 폴더를 지우면 돼요.

## 7. 무엇을 확인했나

| 확인 | 결과 | 원본 |
|---|---|---|
| 파이썬 3.11, 3.14, 네트워크 끊음 | 시험 123개 중 122개 통과, 1개 건너뜀 | `기록/출력/deploy.fresh_check.txt` |
| 배포 관문 | 통과, 일부러 망가뜨리면 막음 | `기록/출력/evals.ci.txt` |
| 실제 모델의 에이전트 | 30/32 | `기록/평가_qwen3-1.7b.txt` |
| 실제 모델의 워크플로 | 30/32 | `기록/평가_qwen3-1.7b_워크플로.txt` |
| 컨테이너의 준비와 종료 | 네 상황 모두 응답, 종료 코드 0 | `기록/출력/deploy.docker_demo.txt` |

실행하지 않은 것은 [[AI-94_미확인_항목과_한계]]에 있어요.

---

[[AI_엔지니어링_올인원_홈|홈]] · 시작: [[AI-00_질문을_보내면_뒤에서_누가_무엇을_할까|00장]]
