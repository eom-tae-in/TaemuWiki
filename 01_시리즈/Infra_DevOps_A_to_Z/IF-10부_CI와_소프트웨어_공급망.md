---
tags: [infra, java, spring]
---
# 10부. CI와 소프트웨어 공급망 ^part-10

이전: [[IF-9부_용량_오토스케일링과_EKS|9부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-11부_GitOps와_Argo_CD|11부]]

> [!abstract] 10부에서 할 수 있게 되는 일
> PR에 어떤 검사를 붙이고 무엇을 병합의 조건으로 삼을지 정해요. 커밋에서 도는 Pod까지 같은 것임을 숫자로 증명해요. 비밀번호를 저장하지 않고 이미지를 올려요. 남이 보낸 코드와 운영을 만지는 권한 사이에 벽을 세워요.

![[if-p10_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-10부_CI와_소프트웨어_공급망#^if-36\|36장]] | PR이 올라왔을 때 어떤 검사를 돌릴까? | 워크플로를 쓰고, 빠지는 검사와 멈추는 검사를 가려요 |
| [[IF-10부_CI와_소프트웨어_공급망#^if-37\|37장]] | 빌드한 것을 그대로 배포했음을 어떻게 확인할까? | 커밋, JAR, 이미지, Pod의 표식을 이어요 |
| [[IF-10부_CI와_소프트웨어_공급망#^if-38\|38장]] | CI가 클라우드 비밀번호 없이 이미지를 올릴 수 있을까? | 신뢰 조건을 좁게 쓰고 역할을 나눠요 |
| [[IF-10부_CI와_소프트웨어_공급망#^if-39\|39장]] | 외부 기여자의 PR과 운영 배포는 어떤 경계가 필요할까? | 남의 글자, 남의 액션, 늦은 배포를 막아요 |

> [!note] 이번 부의 실험
> GitHub의 진짜 러너는 쓰지 않았어요. 워크플로는 [act](https://github.com/nektos/act) 0.2.99로 **내 컴퓨터에서** 돌렸어요. 올리는 곳은 실습용 창고(`registry:2`)이고, AWS와 GitHub의 로그인은 규칙을 옮긴 모델이에요. 저장소에 올리거나 PR을 만들지 않았어요.

---

## 36장. PR이 올라왔을 때 어떤 검사를 돌릴까? ^if-36

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-02|02장]]의 종료 코드, [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-11|11장]]의 네 가지 테스트 · 이전 [[IF-9부_용량_오토스케일링과_EKS#^if-35|35장]] · 다음 [[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]

### 먼저 답부터

**빠르고 확실한 것부터 돌려요. 앞이 깨지면 뒤는 시작도 안 하게 잇고, 병합을 막을 검사는 "늘 답하는 것" 하나로 모아요.**

![[if-36-1_사건에서_단계까지.svg]]

- job마다 **새 컴퓨터**예요. 앞 job의 파일은 건네야 받아요.
- 검사를 건너뛴 것과 통과한 것은 달라요. 건너뛰면 병합이 멈추거나 그냥 지나가요.
- PR 검사는 읽기만 해요. 올리고 배포하는 일은 여기 없어요.

### 먼저 예상해 보세요

> 문서만 고친 PR이에요. 워크플로에는 `paths: ["demo/**"]`가 있고, 그 검사는 병합의 필수 조건이에요. 이 PR은 바로 병합될까요?

### 사건 하나가 새 컴퓨터를 켜요

**CI**(지속적 통합)는 바뀐 것마다 기계가 같은 검사를 하는 일이에요. GitHub Actions에서는 네 겹으로 적어요.

| 겹 | 뜻 | 이 책의 값 |
|---|---|---|
| 이벤트 | 무슨 일이 생기면 도나 | PR, `main`에 올림 |
| 워크플로 | 파일 하나에 적은 일 묶음 | `ci.yml` |
| job | 컴퓨터 한 대에서 할 일 | `verify` |
| step | 그 안에서 차례로 하는 일 | 시험, 이미지, 확인 |

```yaml src=lab08/.github/workflows/ci.yml lines=2-12
on:
  pull_request:
    paths: ["demo/**", ".github/workflows/ci.yml"]
  push:
    branches: [main]
    paths: ["demo/**", ".github/workflows/ci.yml"]
permissions:
  contents: read
concurrency:
  group: verify-ride-${{ github.workflow }}-${{ github.ref }}
  cancel-in-progress: true
```

**러너**(runner)는 job을 돌리는 컴퓨터예요. 새로 켜지고, 끝나면 사라져요. 그래서 "내 컴퓨터에서는 되는데"가 여기서 드러나요([[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-09|09장]]).

```yaml src=lab08/.github/workflows/ci.yml lines=28-46
- name: Build the local candidate
  run: docker build -t "lab/ride-api:$GITHUB_SHA" demo
- name: Check the default configuration
  shell: bash
  run: |
    set -euo pipefail
    id=$(docker run -d --read-only --tmpfs /tmp:rw,size=64m,mode=1777 \
      -p 127.0.0.1::8080 "lab/ride-api:$GITHUB_SHA")
    trap 'docker rm -f "$id" >/dev/null' EXIT
    url="http://$(docker port "$id" 8080/tcp)"
    for i in {1..45}; do
      if curl -fsS --max-time 2 "$url/readyz" >/dev/null 2>&1; then
        body=$(curl -fsS --max-time 3 "$url/api/bikes/B17")
        test "$body" = 'r1 A:B17 AVAILABLE v7'
        exit 0
      fi
      sleep 2
    done
    exit 1
```

끝부분을 보세요. 이미지를 만들고 끝내지 않아요. **켜서** 준비 검사를 기다리고, 지도 API가 정한 글자를 돌려주는지 봐요. 200만 보면 다른 지역의 자전거가 나와도 통과하니까요([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]).

**정확히 말하면** `uses`의 긴 숫자는 그 액션의 커밋이에요. 왜 버전 이름 대신 이것을 적는지는 [[IF-10부_CI와_소프트웨어_공급망#^if-39|39장]]에서 봐요.

### 앞이 깨지면 뒤는 안 돌아요

이 워크플로를 내 컴퓨터에서 끝까지 돌렸어요. 그다음 앱의 글자를 바꾸고 시험은 안 고친 커밋으로 한 번 더 돌렸어요.

```text out=scripts/36-local lines=3-12
[같은 워크플로를 커밋 둘에]
job     step                              첫 커밋      시험을 깬 커밋
verify  actions/checkout@3d3c42e5aac5…    통과 0초     통과 0초
verify  actions/setup-java@d1374f8ac744…  통과 0초     통과 0초
verify  Test and package                  통과 5초     실패 4초
verify  Build the local candidate         통과 2초     안 돌았어요
verify  Check the default configuration   통과 5초     안 돌았어요
        모두                              끝낸 코드 0  끝낸 코드 1

깨진 시험의 말: expected: <r1 A:B17 AVAILABLE v7> but was: <r1 A:B17 AVAILABLE v8>
```

시험이 깨지자 이미지를 만들지 않았어요. 깨진 코드의 이미지는 **세상에 없어요.** 그래서 실수로 배포할 수도 없어요.

job이 여럿이면 `needs`로 앞뒤를 이어요. 이은 것이 없으면 한꺼번에 시작해요.

```mermaid
flowchart TD
    T["test"] --> I["image<br/>needs: test, lint"]
    L["lint"] --> I
    I --> P["promote<br/>main에 올릴 때만"]
    T --> G["gate<br/>if: always()"]
    L --> G
    I --> G
```

같은 파일이 사건마다 다르게 흘러요.

```text out=scripts/36-jobs lines=1-6
job      정상 PR  lint가 깨진 PR  main에 올림
test     통과     통과            통과
lint     통과     실패            통과
image    통과     건너뜀          통과
promote  건너뜀   건너뜀          통과
gate     통과     실패            통과
```

`promote`는 PR에서 건너뛰어요. `if`에 "main에 올릴 때만"이라고 적었어요.

### 필수 검사는 늘 답해야 해요

병합 버튼을 막으려면 저장소 설정에서 검사의 **이름**을 필수로 지정해요. GitHub는 그 이름의 결과를 기다려요. 여기에 함정이 셋 있어요.

| 왜 안 돌았나 | GitHub가 보는 것 | 생기는 일 |
|---|---|---|
| 경로 필터로 워크플로가 안 켜짐 | 아직 답이 없음 | **영영 기다려요.** 병합 못 함 |
| job의 `if`가 거짓 | 성공 | 검사 없이 병합돼요 |
| 앞 job이 깨져 뒤가 건너뜀 | 뒤의 것은 막지 않을 수 있음 | 뒤만 필수로 두면 깨진 채 병합돼요 |

우리 `paths`에 파일을 하나씩 넣어 셈했어요.

```text out=models/paths lines=1-8
ci.yml의 paths: demo/**, .github/workflows/ci.yml

바뀐 파일                            워크플로   필수가 이 워크플로면  job만 건너뛰면
demo/src/main/java/lab/RideApp.java  돌아요     성공                  성공
demo/README.md                       돌아요     성공                  성공
README.md                            안 돌아요  기다림: 병합 못 함    건너뜀 = 성공
build-common/versions.xml            안 돌아요  기다림: 병합 못 함    건너뜀 = 성공
.github/workflows/ci.yml             돌아요     성공                  성공
```

예상 문제의 답이에요. 문서만 고친 PR은 **기다리다 멈춰요.** 그리고 더 무서운 줄이 있어요. 공유 빌드 파일(`build-common/versions.xml`)을 고쳤는데 검사가 아예 안 돌아요. 필수가 아니었다면 그대로 병합돼요.

![[if-36-2_건너뛴_검사는_세_가지로_읽혀요.svg]]

그래서 워크플로는 늘 켜고, 안에서 가르고, 끝에 `gate` 하나를 둬요. 필수로 지정할 것은 이것뿐이에요.

```yaml src=ci/jobs.yml#gate
gate:                               # 필수 검사로 지정할 것은 이것 하나
  needs: [test, lint, image]
  if: always()                      # 앞이 실패해도 꼭 돌아요
  runs-on: ubuntu-latest
  steps:
    - env:
        RESULTS: ${{ join(needs.*.result, ' ') }}
      run: test "$RESULTS" = 'success success success'
```

`always()`가 핵심이에요. 앞이 깨져도 돌아서 **실패라고 답해요.** 위의 표에서 lint가 깨진 PR의 `gate`가 실패예요.

### 일부러 깨 봐요: 셋이 한꺼번에 몰리면

커밋을 1분마다 셋 올렸어요. 검사 하나에 5분이 걸려요.

```text out=models/paths lines=10-14
[1분마다 셋이 와요. 하나에 5분 걸려요]
정책                       A           B                          C
cancel-in-progress: true   1분에 취소  2분에 취소                 7분에 끝
적지 않음 (queue: single)  5분에 끝    2분에 취소 (시작도 못 함)  10분에 끝
queue: max                 5분에 끝    10분에 끝                  15분에 끝
```

![[if-36-3_동시에_몰린_셋.svg]]

PR에서는 `cancel-in-progress: true`가 좋아요. 옛 커밋의 답은 필요 없고, 러너의 시간도 돈이에요.

**배포에는 쓰면 안 돼요.** 이미지를 올리고 설정을 고치던 중에 끊기면 반만 된 채 남아요. 이미 올라간 이미지나 만든 PR은 취소해도 안 사라져요.

**고친 뒤**: 워크플로를 둘로 나눠요. PR 검사는 앞 것을 끊고, 배포는 끊지 않고 줄을 세워요.

**그래도 남는 위험**: 아무것도 안 적은 줄 세우기는 **하나만** 기다려요. 가운데 것은 시작도 못 하고 취소돼요. 모두 돌려야 하면 `queue: max`를 적어요. 그래도 기다린 순서가 커밋 순서와 같다는 보장은 없어요. 늦게 끝난 옛 커밋이 새것을 덮는 문제는 [[IF-10부_CI와_소프트웨어_공급망#^if-39|39장]]에서 막아요.

### 무엇을 고를까요

검사를 많이 넣을수록 PR이 느려져요. 어디에 둘지 정해요.

| 검사 | 걸리는 시간 | 두는 곳 |
|---|---|---|
| 형식, 정적 검사, 단위 시험 | 몇 초에서 몇 분 | 모든 PR. 가장 앞 |
| 이미지를 만들고 켜 보기 | 몇 분 | 모든 PR |
| DB까지 붙인 통합 시험 | 몇 분 | 관련 파일이 바뀐 PR과 `main` |
| 부하 시험, 오래된 브라우저 | 수십 분 | 밤마다. 병합을 막지 않고 알려요 |
| 진짜 결제, 진짜 자물쇠 열기 | | **안 해요.** 모의 장치로 해요 |

GitHub Actions 말고도 길이 있어요.

| | 맞는 때 | 대가 |
|---|---|---|
| **GitHub가 주는 러너** | 대부분 | 분마다 돈. 사내 망에 못 들어가요 |
| 우리가 돌리는 러너 | 사내 망, 큰 기계, GPU | 우리가 고치고 지켜요. 공개 저장소에는 쓰지 않아요 |
| Jenkins, GitLab CI | 이미 쓰고 있을 때 | 서버와 플러그인을 우리가 관리해요 |

> [!example] 실무에서 만나면
> 올리기 전에 내 컴퓨터에서 먼저 봐요. 첫 줄은 글자만 봐서 몇 초면 끝나요.
> ```bash
> actionlint .github/workflows/*.yml
> act pull_request -W .github/workflows/ci.yml -l   # 무엇이 도는지 보기만
> gh run list --workflow ci.yml --limit 5
> gh run view RUN_ID --log-failed                   # 실패한 단계의 말만
> ```
> `act`의 러너는 GitHub의 것과 달라요. 여기서 통과해도 진짜 러너에서 다를 수 있어요. 토큰을 넘기지 말고 쓰세요.

### 일곱 질문으로 정리하면

| 질문 | CI |
|---|---|
| **왜 필요한가** | 사람은 검사를 잊고, 컴퓨터마다 결과가 달라서 |
| **푸는 문제** | 깨진 코드가 합쳐지기 전에 같은 방법으로 찾기 |
| **안에서 하는 일** | 사건이 오면 새 컴퓨터에서 job을 돌리고 결과를 커밋에 붙여요 |
| **없으면 생기는 일** | 합친 뒤에 깨진 것을 찾고, 누구 때문인지 몰라요 |
| **쓸 때와 안 쓸 때** | 둘 이상이 고치는 저장소는 늘. 혼자 쓰는 실험에는 과해요 |
| **대안과 대가** | 커밋 전에 내 컴퓨터에서 돌리기. 빠르지만 건너뛸 수 있어요 |
| **고장 나면** | 안 켜졌나(이벤트, 경로), 기다리나(필수 이름), 깨졌나(단계의 로그) 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. job은 저마다 새 컴퓨터이고, `needs`가 앞뒤를 이어요.
2. 필터로 안 켜진 필수 검사는 기다리고, `if`로 건너뛴 것은 성공이에요.
3. PR 검사는 앞 것을 끊고, 배포는 끊지 않아요.

**직접 풀어 보기**: `deploy` job 하나만 필수 검사로 지정했어요. `deploy`는 `needs: test`예요. 시험이 깨진 PR은 막힐까요? 이어서 [[IF_연습문제#^ex-36|연습문제 36]]. 해설은 [[IF_연습문제_해설#^sol-36|해설 36]].

**면접 질문**: "PR 단계의 CI에 어떤 검사를 넣고, 무엇을 병합 조건으로 삼으시겠습니까?" [[IF_면접_질문#^iv-36|면접 질문 36]]

- 꼬리 질문: 경로 필터와 필수 검사를 함께 쓰면 어떤 문제가 생깁니까?

**다음 장으로**: 검사를 통과했어요. 그런데 운영에서 도는 것이 검사한 그것이 맞을까요?

### 출처

- 문법: [Workflow syntax](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax), 동시 실행과 `queue`: [Concurrency](https://docs.github.com/en/actions/concepts/workflows-and-actions/concurrency)
- 건너뛴 필수 검사: [Troubleshooting required status checks](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/troubleshooting-required-status-checks)
- 실행한 것: `scripts/36-local`, `scripts/36-jobs`, `models/paths`. 관련 실습 [[IF_검증_기록과_참고자료#^g01|G01]], [[IF_검증_기록과_참고자료#^g02|G02]], [[IF_검증_기록과_참고자료#^g03|G03]]. **증거의 수준**: 워크플로는 act로 내 컴퓨터에서 돌렸어요. 필수 검사와 동시 실행은 문서의 규칙을 옮긴 셈이에요. 진짜 GitHub 러너와 병합 화면은 **미실행**이에요. 확인한 날 2026-12-25.

---

## 37장. 빌드한 것을 그대로 배포했음을 어떻게 확인할까? ^if-37

**먼저 알면 좋은 것**: [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]의 해시, [[IF-4부_Docker와_실행_환경#^if-13|13장]]의 digest · 이전 [[IF-10부_CI와_소프트웨어_공급망#^if-36|36장]] · 다음 [[IF-10부_CI와_소프트웨어_공급망#^if-38|38장]]

### 먼저 답부터

**이름표(태그)가 아니라 내용의 지문(digest)으로 이어요. 커밋, JAR, 이미지, 배포 파일, 도는 Pod가 저마다 다른 지문을 갖고, 앞의 것이 뒤의 것을 가리켜요.**

![[if-37-1_커밋에서_Pod까지.svg]]

- 한 번만 빌드해서 **그것을** 개발, 검증, 운영에 차례로 올려요.
- 지문은 단계마다 다른 값이에요. 같기를 바라지 말고 **무엇을 가리키는지** 적어요.
- 이미지가 맞아도 설정이 틀리면 깨져요. 확인은 배포할 조합 그대로 해요.

### 먼저 예상해 보세요

> 두 노드에 `ride-api:stable`을 하나씩 켰어요. 태그가 같으니 두 Pod는 같은 앱일까요?

### 태그는 옮겨 붙일 수 있어요

`stable`이라는 태그로 이미지를 올리고 한 노드에 켰어요. 그다음 **같은 태그로** 다른 이미지를 올리고 두 노드에 켰어요.

```text out=scripts/37-tag
배포에 적은 것         노드     앱의 말         진짜 이미지
stable (처음)          worker   사진 있는 지도  14955cf85421
stable (다시 올린 뒤)  worker   사진 있는 지도  14955cf85421
stable (다시 올린 뒤)  worker2  사진 없는 지도  2f4b1a87c00b
@sha256:2f4b1a…        worker   사진 없는 지도  2f4b1a87c00b
@sha256:2f4b1a…        worker2  사진 없는 지도  2f4b1a87c00b
```

![[if-37-2_같은_태그_다른_앱.svg]]

예상 문제의 답이에요. 둘째 줄과 셋째 줄은 배포 파일이 똑같은데 **앱이 달라요.** 첫 노드는 전에 받은 것을 가지고 있어서 다시 묻지 않았어요. 새 노드만 새것을 받았어요.

`latest`로 배포하면 이런 일이 노드가 늘어날 때마다 생겨요. 되돌리기도 안 돼요. "이전 `latest`"는 없으니까요. digest로 적은 아래 둘은 어디서나 같아요.

**정확히 말하면** digest는 그 이미지의 설명서(매니페스트)를 SHA-256으로 셈한 값이에요([[IF-4부_Docker와_실행_환경#^if-13|13장]]). 내용이 한 글자만 달라도 값이 달라져요. 그래서 옮겨 붙일 수 없어요. 창고에 따라 태그를 못 바꾸게 잠그는 설정도 있어요. ECR에서는 tag immutability예요.

### 표식을 끝까지 이어 봐요

커밋 하나를 빌드해 올리고, 쿠버네티스에서 켠 뒤 표식을 모두 모았어요.

```bash src=37-chain.sh#build
docker buildx build -q --push --provenance=mode=max \
  --label org.opencontainers.image.revision="$C" \
  -t "$REG/ride-api:$C" . > /dev/null
```

```text out=scripts/37-chain
표식                값                  무엇을 가리키나
커밋                9845914496bd        소스
테스트 보고서       2개 통과, 0개 실패  이 커밋의 시험 결과
JAR의 SHA-256       9197630d7f70        빌드한 파일
  이미지 안의 JAR   9197630d7f70        위와 같아요
이미지 인덱스       e9e329d01fdf        CPU마다 다른 이미지의 목록
amd64 이미지        bf5448d9b519        이 CPU에서 켤 층과 설정
이미지 설정         4d4d397a3da5        환경 변수, 명령, 라벨(커밋)
배포에 적은 것      e9e329d01fdf        Pod의 image
도는 Pod의 imageID  e9e329d01fdf        노드가 진짜로 받은 것

거꾸로 찾기: 도는 이미지의 라벨에 적힌 커밋 = 9845914496bd
```

위에서 아래로 앞의 것이 뒤에 들어가요. 셋을 눈여겨보세요.

- **JAR의 SHA-256**: 빌드한 파일과 이미지 안의 파일이 같아요. 시험한 그 JAR예요.
- **이미지 인덱스와 imageID**: 배포 파일에 적은 것과 도는 것이 같아요.
- **라벨의 커밋**: 도는 이미지에서 거꾸로 소스를 찾아요.

digest 셋의 값이 다르다고 놀라지 마세요. 저마다 **다른 종이**의 지문이에요.

```mermaid
flowchart TD
    T["태그 → 옮길 수 있음"] -.-> I["인덱스<br/>CPU 종류의 목록"]
    I --> A["amd64 매니페스트"]
    I --> R["arm64 매니페스트"]
    A --> C["설정<br/>명령, 환경 변수, 라벨"]
    A --> L["층들<br/>JRE, JAR"]
```

맥(arm64)과 서버(amd64)에서 다 쓰려면 둘을 함께 만들어 올려요.

```bash src=37-arch.sh#arch
docker buildx build -q --push --platform linux/amd64,linux/arm64 \
  --provenance=mode=max -t "$REG/ride-api:two-$$" "$TMP/a" > /dev/null
```

```text out=scripts/37-arch
태그가 가리키는 목록(인덱스): 370e10a4a81b

CPU    digest        무엇
amd64  512107f17f4f  켤 수 있는 이미지
arm64  769943d9e2dc  켤 수 있는 이미지
-      66853ae2b29a  어떻게 만들었는지 적은 기록 (→ 512107f17f4f)
-      93ef3883d5e1  어떻게 만들었는지 적은 기록 (→ 769943d9e2dc)
```

배포에는 **인덱스의** digest를 적어요. 노드가 자기 CPU에 맞는 것을 골라요. 한 플랫폼(amd64)의 digest를 적으면 arm64 노드에서 못 켜요.

### 걸음마다 남길 것이 달라요

변경 하나가 이용자에게 닿기까지 여섯 걸음이에요. 걸음마다 **맡은 이, 남길 기록, 실패했을 때**를 정해 둬요.

| 걸음 | 맡은 이 | 남길 기록 | 실패하면 |
|---|---|---|---|
| 변경 검토 | PR의 CI | 커밋, 시험 결과 | 병합도 게시도 멈춰요 |
| 릴리스 빌드 | 믿는 커밋의 빌드 작업 | 도구 버전, JAR의 지문, 부품 목록 | 입력과 까닭을 남겨요 |
| 이미지 게시 | 올리기만 하는 역할 | 저장소, digest, CPU 종류 | 올라갔는지 **먼저 물어봐요** |
| 설정 변경 | 따로 권한이 있는 작업이나 사람 | 환경, 앞뒤 digest, 바뀐 설정, PR | 늦은 작업이 못 덮게 순서를 봐요([[IF-10부_CI와_소프트웨어_공급망#^if-39\|39장]]) |
| 반영 | Argo CD | 설정 저장소의 커밋, 대상, 결과 | 다음 환경으로 넘기지 않아요([[IF-11부_GitOps와_Argo_CD#^if-42\|42장]]) |
| 운영 확인 | 검사 작업과 운영자 | 도는 imageID, 설정, 지도의 성공률 | 직전의 좋은 조합으로 돌려요([[IF-12부_중단을_줄이는_배포와_복구#^if-47\|47장]]) |

표식은 서로 **같은 글자일 필요가 없어요.** 무엇이 무엇을 가리키는지만 적어 두면 거꾸로 따라갈 수 있어요.

### 못 받으면 말이 저마다 달라요

[[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-27|27장]]에서 `ImagePullBackOff`를 만났어요. 상태는 모두 같아도 이벤트의 말이 까닭을 가려 줘요.

```text out=scripts/37-pull
무엇이 틀렸나           이벤트의 말                        뜻
태그가 틀림             not found                          그런 이름표가 없어요
저장소 이름이 틀림      not found                          그런 이름표가 없어요
주소가 틀림             no such host                       주소를 못 찾아요
이름과 비밀번호가 없음  authorization failed               들어올 수 없어요
이 CPU의 이미지가 없음  no match for platform in manifest  맞는 CPU가 없어요

다섯 모두 상태는: ErrImagePull 5개
```

창고가 비공개면 "없다"와 "권한이 없다"를 **일부러 안 가려 주는** 곳도 있어요. 이름을 확인한 뒤 권한도 봐요.

**노드에 있는데도 받으러 가서 못 받는 일**도 있어요. 1.35부터 kubelet은 받은 이미지마다 **어느 이름과 자격으로 받았는지**를 적어 둬요. 처음 보는 이름이나 자격이면 노드에 있어도 창고에 다시 물어요. 남의 비공개 이미지를 슬쩍 쓰지 못하게 하려는 거예요.

| 노드의 이미지 | Pod가 적은 이름 | 1.35의 기본값 |
|---|---|---|
| 손으로 넣은 것 | 그 이름 | 그대로 켜요 |
| 창고에서 받은 것 | 받을 때와 같은 이름과 자격 | 그대로 켜요 |
| 손으로 넣은 것. **같은 내용을 창고의 다른 이름으로도 받음** | 손으로 넣은 이름 | 창고에 물어요. 없는 이름이면 `ErrImagePull` |

마지막 줄은 이 책의 실습에서 겪었어요. 그래서 실습 클러스터는 kubelet의 `imagePullCredentialsVerificationPolicy`를 `NeverVerify`로 켜요. 운영에서는 기본값을 두고, 모든 Pod가 **창고의 이름**으로 받게 해요.

### 일부러 깨 봐요: 이미지는 맞는데 설정이 틀려요

앱의 CI는 이미지를 기본값으로 켜서 통과했어요. 그런데 배포 저장소에 `MAP_ENABLED=false`가 들어갔어요.

```text out=scripts/37-candidate lines=1-4
무엇으로 켰나              준비 검사  지도 API
이미지의 기본값 (앱의 CI)  200        r1 A:B17 AVAILABLE v7 200
지금 운영의 설정           200        r1 A:B17 AVAILABLE v7 200
배포하려는 설정            200        r2 MAP_UNAVAILABLE 503
```

![[if-37-3_검사한_것과_배포할_것.svg]]

같은 이미지예요. **준비 검사도 200**이에요. 그래도 이용자는 503을 받아요. [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]에서 본 바로 그 사고예요.

**고친 뒤**: 배포할 환경의 **최종 설정을 꺼내** 그것으로 켜 봐요. 이 검사는 앱 저장소가 아니라 설정 저장소의 PR에서 돌아요.

```bash src=37-candidate.sh#candidate
settings() {                       # 그 환경의 최종 설정을 꺼내요
  kubectl kustomize "$1/overlays/lab" |
    $PY -c "import sys, yaml
for r in yaml.safe_load_all(sys.stdin):
    if r['kind'] == 'ConfigMap':
        for k, v in r['data'].items(): print(f'{k}={v}')"
}
settings "$TMP/good" > "$TMP/good.env"; settings "$TMP/bad" > "$TMP/bad.env"
```

켜 보기 전에 글자로 거르는 검사도 함께 둬요. 라벨이 어긋난 것과 지도를 끈 것을 1초 만에 막아요.

**그래도 남는 위험**: 운영의 DB와 진짜 비밀 값은 여기 없어요. 그래서 배포한 뒤에도 적은 이용자에게 먼저 보내 확인해요([[IF-12부_중단을_줄이는_배포와_복구#^if-45|45장]]).

### 무엇을 고를까요

| 배포에 적는 것 | 바뀌면 알 수 있나 | 되돌리기 | 맞는 때 |
|---|---|---|---|
| `latest`, `stable` | 몰라요 | 못 해요 | 혼자 하는 실험 |
| 커밋 번호 태그 | 읽기 쉬워요. 옮길 수는 있어요 | 돼요 | 태그를 못 바꾸게 잠근 창고 |
| **digest** | 옮길 수 없어요 | 돼요 | 운영 |
| 태그와 digest 함께 | 사람은 태그, 기계는 digest를 봐요 | 돼요 | 읽기 쉬움도 필요할 때 |

환경마다 다시 빌드하면 안 돼요. [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-08|08장]]에서 같은 커밋도 빌드할 때마다 JAR의 지문이 달라지는 것을 봤어요. 다시 만들었다면 **새것**이니 시험도 다시 해요.

> [!example] 실무에서 만나면
> "이 버전이 정말 떠 있나?"는 도는 Pod에 물어요. `ride-api`와 `IMAGE@DIGEST`를 바꿔요.
> ```bash
> kubectl get pod -l app.kubernetes.io/name=ride-api -o custom-columns=\
> 'POD:.metadata.name,IMAGE:.status.containerStatuses[0].imageID'
> # 태그가 지금 가리키는 digest
> docker buildx imagetools inspect IMAGE:TAG
> # 라벨의 커밋
> docker buildx imagetools inspect IMAGE@DIGEST --format '{{json .Image}}'
> ```
> Pod마다 `imageID`가 다르면 배포가 덜 끝났거나 태그가 옮겨진 것이에요.

### 일곱 질문으로 정리하면

| 질문 | digest와 이어진 표식 |
|---|---|
| **왜 필요한가** | 시험한 것과 도는 것이 같은지 이름으로는 알 수 없어서 |
| **푸는 문제** | 바꿔치기, 노드마다 다른 앱, 되돌릴 곳을 모름 |
| **안에서 하는 일** | 내용을 셈한 지문이 층, 매니페스트, 인덱스로 겹쳐 올라가요 |
| **없으면 생기는 일** | 같은 태그로 다른 앱이 돌고 사고 때 소스를 못 찾아요 |
| **쓸 때와 안 쓸 때** | 운영은 늘 digest. 손으로 만지는 실험은 태그로 충분해요 |
| **대안과 대가** | 태그 잠그기. 읽기 쉽지만 창고의 설정을 믿어야 해요 |
| **고장 나면** | 이벤트의 말 → imageID → 인덱스 → 라벨의 커밋 차례로 거슬러 가요 |

### 스스로 확인하기

**핵심 세 문장**

1. 태그는 옮겨지고 digest는 안 옮겨져요.
2. 커밋, JAR, 인덱스, 매니페스트, imageID는 다른 값이고 서로를 가리켜요.
3. 이미지와 설정을 배포할 조합 그대로 켜 봐야 해요.

**직접 풀어 보기**: 창고의 화면에는 digest가 `sha256:aaa…`인데 `docker images`에는 `sha256:bbb…`가 보여요. 잘못 올라간 걸까요? 이어서 [[IF_연습문제#^ex-37|연습문제 37]]. 해설은 [[IF_연습문제_해설#^sol-37|해설 37]].

**면접 질문**: "테스트를 통과한 산출물이 운영에 그대로 배포됐음을 어떻게 보장하시겠습니까?" [[IF_면접_질문#^iv-37|면접 질문 37]]

- 꼬리 질문: 이미지 태그 대신 digest로 배포하는 이유는 무엇입니까?

**다음 장으로**: 창고에 올리려면 로그인이 필요해요. CI에 비밀번호를 넣어도 될까요?

### 출처

- 이미지의 구조: [OCI Image Index](https://github.com/opencontainers/image-spec/blob/main/image-index.md), 여러 CPU: [Multi-platform builds](https://docs.docker.com/build/building/multi-platform/)
- 노드가 이미지를 받는 규칙: [Images](https://kubernetes.io/docs/concepts/containers/images/), 태그 잠그기: [ECR tag immutability](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-tag-mutability.html)
- 실행한 것: `scripts/37-tag`, `scripts/37-chain`, `scripts/37-arch`, `scripts/37-pull`, `scripts/37-candidate`. 관련 실습 [[IF_검증_기록과_참고자료#^g03|G03]], [[IF_검증_기록과_참고자료#^g04|G04]]. **증거의 수준**: 실습용 창고와 진짜 쿠버네티스 1.35.0(kind)이에요. ECR은 **미실행**이에요. arm64 이미지는 만들어 올리기만 했고 arm64 컴퓨터에서 켜 보지 않았어요. 확인한 날 2026-12-25.

---

## 38장. CI가 클라우드 비밀번호 없이 이미지를 올릴 수 있을까? ^if-38

**먼저 알면 좋은 것**: [[IF-10부_CI와_소프트웨어_공급망#^if-36|36장]]의 작업과 토큰, [[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]의 게시한 digest · 이전 [[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]] · 다음 [[IF-10부_CI와_소프트웨어_공급망#^if-39|39장]]

### 먼저 답부터

**네. GitHub가 job마다 서명한 짧은 신분증을 주고, AWS가 그것을 확인해 몇십 분짜리 임시 권한을 빌려줘요. 대신 "누구의 신분증을 받을지"를 좁게 적어야 해요.**

![[if-38-1_신분증을_권한으로.svg]]

- 저장해 둔 키가 없으니 **새어 나갈 키도** 없어요.
- 신뢰 조건에 `sub`를 빼먹으면 남의 저장소도 우리 역할을 빌려요.
- 올리는 역할, 받는 역할, 배포를 고치는 역할은 저마다 달라요.

### 먼저 예상해 보세요

> 역할의 신뢰 조건에 "GitHub가 서명한 신분증이면 된다"고만 적었어요. 이 역할을 빌릴 수 있는 저장소는 몇 개일까요?

### 저장한 키는 오래 남아요

전에는 AWS의 액세스 키를 GitHub의 비밀 값에 넣었어요. 키는 **바꿀 때까지** 살아 있어요. 로그에 찍히거나, 액션 하나가 훔치거나, 퇴사한 사람이 가지고 있어도 몰라요.

**OIDC**(OpenID Connect)는 "이 사람이 맞다"를 서명한 글로 알려 주는 규격이에요. 비밀번호를 건네는 대신 신분증을 보여 줘요.

```mermaid
sequenceDiagram
    participant J as job
    participant G as GitHub
    participant S as AWS STS
    participant E as ECR
    J->>G: 신분증 주세요
    G-->>J: 서명한 토큰 (저장소, 브랜치)
    J->>S: 이 역할을 빌려주세요 + 토큰
    S->>S: 서명, 기한, 조건을 확인
    S-->>J: 15분짜리 열쇠
    J->>E: 그 열쇠로 이미지 올리기
```

회사 방문증과 비슷해요. 신분증을 보여 주면 하루짜리 출입증을 줘요. **실제와 다른 점**은, 경비원이 얼굴이 아니라 **적힌 글자**만 본다는 것이에요. 조건을 헐겁게 적으면 다른 회사 사람도 들어와요.

워크플로에는 비밀번호 대신 역할의 이름이 있어요.

```yaml src=lab08/.github/workflows/release.yml#aws
- uses: aws-actions/configure-aws-credentials@789683517d297d8e6dae7a179e3ab5483a61a739 # v6.3.3
  with:
    role-to-assume: ${{ vars.PUSH_ROLE_ARN }}     # 비밀번호가 아니라 역할의 이름
    aws-region: ${{ env.REGION }}
    role-duration-seconds: 900
- id: ecr
  uses: aws-actions/amazon-ecr-login@4e2d8e39d7a39068ab482ed3757ebcfbe06f5e47 # v2.2.1
```

**정확히 말하면** `id-token: write`는 "신분증을 **받을** 권한"이에요. AWS에 무엇을 할 수 있는지는 전혀 정하지 않아요. 그것은 역할의 정책이 정해요([[IF-5부_AWS_네트워크와_클라우드_자원#^if-16|16장]]).

### 조건 한 줄이 문을 좁혀요

역할의 신뢰 정책에 받을 신분증의 `aud`(누구에게 보여 줄 것)와 `sub`(누구의 것)를 적어요. 네 가지로 적고 여러 신분증을 넣어 봤어요. 서명은 진짜로 만들고 확인했어요.

```text out=models/trust lines=1-9
[신뢰 조건마다 누가 역할을 빌리나]
누가                   aud만        저장소까지 (…:*)  main만       환경 production만
main에 올림            빌려줌       빌려줌            빌려줌       sub 다름
main, 환경 production  빌려줌       빌려줌            sub 다름     빌려줌
기능 브랜치            빌려줌       빌려줌            sub 다름     sub 다름
PR                     빌려줌       빌려줌            sub 다름     sub 다름
남의 저장소의 main     빌려줌       sub 다름          sub 다름     sub 다름
10분 전에 받은 신분증  기한이 지남  기한이 지남       기한이 지남  기한이 지남
다른 열쇠로 서명       서명이 다름  서명이 다름       서명이 다름  서명이 다름
```

![[if-38-2_조건마다_빌리는_사람.svg]]

예상 문제의 답이에요. `aud`만 적으면 **GitHub의 모든 저장소**가 빌려요. `sts.amazonaws.com`은 누구나 적는 값이라 아무것도 안 가려요.

`저장소:*`도 넓어요. 기능 브랜치와 **PR의 코드까지** 운영 창고에 올릴 수 있어요. 가장 좁은 것은 환경이에요.

```json
{
  "Effect": "Allow",
  "Principal": { "Federated": "arn:aws:iam::ACCOUNT_ID:oidc-provider/token.actions.githubusercontent.com" },
  "Action": "sts:AssumeRoleWithWebIdentity",
  "Condition": { "StringEquals": {
    "token.actions.githubusercontent.com:aud": "sts.amazonaws.com",
    "token.actions.githubusercontent.com:sub": "repo:moduta-lab/ride-api:environment:production"
  } }
}
```

환경을 쓰면 `sub`에 브랜치가 **안 들어가요.** 그래서 어느 브랜치가 그 환경을 쓸 수 있는지는 GitHub의 환경 설정에서 막아야 해요. 두 곳을 함께 적어야 문이 닫혀요.

> [!note] 저장소를 만든 날에 따라 달라요
> 2026년 7월 15일 뒤에 만들거나 이름을 바꾼 저장소의 `sub`에는 번호가 붙어요. `repo:이름@번호/이름@번호:…` 모양이에요. 누가 그 이름을 다시 차지해도 다른 사람으로 보여요. 옛 저장소는 옛 모양이고, 원하면 바꿀 수 있어요. 조건은 **내 저장소의 모양**에 맞춰요.

### 일부러 깨 봐요: 옛 조건에 새 신분증

저장소를 새로 만들고 옛 예제를 베껴 조건을 적었어요.

```text out=models/trust lines=11-15
[2026-07-15 뒤에 만든 저장소의 신분증]
sub                         이름만 적은 조건  번호까지 적은 조건
옛 모양: 이름만             빌려줌            sub 다름
새 모양: 이름@번호          sub 다름          빌려줌
같은 이름을 다시 차지한 남  sub 다름          sub 다름
```

조건이 다르니 역할을 못 빌려요. GitHub의 로그에는 `Not authorized to perform sts:AssumeRoleWithWebIdentity` 같은 말만 나와요. 무엇이 다른지는 안 알려 줘요.

**고친 뒤**: job에서 신분증의 `sub`를 찍어 보고 그 글자를 조건에 그대로 옮겨요. 토큰 **전체**를 찍으면 안 돼요. 기한이 남은 동안 누구나 쓸 수 있어요.

**그래도 남는 위험**: 신분증이 맞아도 그 job 안에서 도는 코드는 못 믿을 수 있어요. 액션 하나가 나쁘면 15분짜리 열쇠를 그 자리에서 써요. 그래서 열쇠를 받는 job에는 **꼭 필요한 단계만** 둬요([[IF-10부_CI와_소프트웨어_공급망#^if-39|39장]]).

### 올리는 이와 받는 이를 나눠요

CI는 올리고, 클러스터는 받기만 해요. 한 열쇠로 둘 다 하면 클러스터의 Pod 하나가 뚫렸을 때 이미지를 바꿔치기할 수 있어요. 창고 앞의 문에 두 역할을 만들었어요.

```nginx src=38-push.sh#push
limit_except GET HEAD {                                      # 올리는 것은 ci만
  auth_basic "lab"; auth_basic_user_file /etc/nginx/push;
}
```

```text out=scripts/38-push
누가                  올리기                      받기
CI의 올리는 역할      됨                          됨
클러스터의 받는 역할  막힘: 401 Unauthorized      됨
신분증 없음           막힘: authorization failed  막힘: authorization failed
```

![[if-38-3_역할_넷은_저마다_다른_일을.svg]]

AWS에서는 이렇게 나눠요. ECR에 올리는 데 필요한 것은 몇 가지뿐이에요.

| 누가 | 무엇으로 | 할 수 있는 일 | 못 하는 일 |
|---|---|---|---|
| PR의 CI | 읽기만 하는 `GITHUB_TOKEN` | 소스 읽기 | 올리기, 배포 |
| 릴리스의 CI | 빌린 역할, 15분 | 그 저장소 하나에 올리기 | 지우기, 다른 저장소, 클러스터 |
| 승격하는 job | GitHub App의 짧은 토큰 | 설정 저장소에 PR | 앱 소스 고치기 |
| Argo CD | 설정 저장소의 읽기 키 | 클러스터의 자원 맞추기([[IF-11부_GitOps와_Argo_CD#^if-40\|40장]]) | 이미지 올리기 |
| 노드 | 노드의 역할 | 이미지 받기 | 올리기 |

job마다 권한을 따로 적어요. 위에서 `permissions: {}`로 모두 닫고 필요한 것만 열어요.

```yaml src=lab08/.github/workflows/release.yml#publish
publish:
  needs: verify
  runs-on: ubuntu-latest
  environment: production              # main만 쓸 수 있게 설정에서 막아 둔 환경
  permissions:
    contents: read
    id-token: write                    # AWS에 보여 줄 신분증을 받아요
    attestations: write                # 어디서 만들었는지 적은 증명을 남겨요
  outputs:
    digest: ${{ steps.build.outputs.digest }}
```

### 무엇을 고를까요

| 방법 | 맞는 때 | 대가 |
|---|---|---|
| **OIDC로 빌리기** | AWS, GCP, Azure에 올릴 때 | 신뢰 조건을 잘못 적으면 넓게 열려요 |
| 저장한 액세스 키 | OIDC를 모르는 곳뿐일 때 | 바꾸는 날을 정하고, 새면 바로 꺼야 해요 |
| 러너를 AWS 안에서 돌리기 | 사내 망에만 닿는 곳 | 서버를 우리가 지켜요. 그 역할을 모든 job이 나눠 가져요 |
| `GITHUB_TOKEN` | GitHub의 창고(GHCR)에 올릴 때 | GitHub 밖에서는 못 써요 |

> [!example] 실무에서 만나면
> 역할을 못 빌리면 신분증과 조건을 나란히 놓고 글자를 견줘요. `ROLE_NAME`을 바꿔요.
> ```bash
> aws iam get-role --role-name ROLE_NAME --query 'Role.AssumeRolePolicyDocument'
> aws sts get-caller-identity  # 빌린 뒤 내가 누구인지. 비밀은 안 나와요
> aws ecr describe-images --repository-name ride-api \
>   --image-ids imageTag=TAG --query 'imageDetails[0].imageDigest'
> ```
> 차례는 이래요. `id-token: write`가 있나, `sub`의 글자가 같나, `aud`가 같나, OIDC 공급자를 그 계정에 등록했나.

### 일곱 질문으로 정리하면

| 질문 | OIDC로 권한 빌리기 |
|---|---|
| **왜 필요한가** | 저장한 키는 새기 쉽고 오래 살아서 |
| **푸는 문제** | 비밀번호 없이 "어느 저장소의 어느 job"인지 증명하기 |
| **안에서 하는 일** | GitHub가 서명하고, AWS가 공개 키와 조건으로 확인해 짧은 열쇠를 줘요 |
| **없으면 생기는 일** | 키 하나가 새면 바꿀 때까지 누구나 올려요 |
| **쓸 때와 안 쓸 때** | CI에서 클라우드로 갈 때는 늘. 사람은 SSO로 들어가요([[IF-5부_AWS_네트워크와_클라우드_자원#^if-16\|16장]]) |
| **대안과 대가** | 저장한 키, 안에서 도는 러너. 쉽지만 넓고 오래가요 |
| **고장 나면** | `id-token` → `sub`와 `aud` → 공급자 등록 → 역할의 정책 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 신분증은 GitHub가 서명하고, 권한은 AWS의 역할이 정해요.
2. `sub`를 저장소와 환경까지 적지 않으면 남이 빌려요.
3. 올리기, 받기, 승격, 맞추기는 저마다 다른 역할이에요.

**직접 풀어 보기**: `main`에 올릴 때는 잘 되는데, job에 `environment: production`을 더하자 역할을 못 빌려요. 왜일까요? 이어서 [[IF_연습문제#^ex-38|연습문제 38]]. 해설은 [[IF_연습문제_해설#^sol-38|해설 38]].

**면접 질문**: "CI/CD에서 클라우드 자격 증명을 어떻게 관리하시겠습니까?" [[IF_면접_질문#^iv-38|면접 질문 38]]

- 꼬리 질문: OIDC 신뢰 정책에서 반드시 제한해야 하는 조건은 무엇입니까?

**다음 장으로**: 권한은 좁혔어요. 그런데 남이 보낸 PR의 코드가 그 권한 옆에서 돌면 어떻게 될까요?

### 출처

- 신분증의 내용과 새 모양: [OpenID Connect reference](https://docs.github.com/en/actions/reference/security/oidc), AWS에 잇기: [OIDC in AWS](https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws)
- 역할 만들기: [Create a role for OIDC federation](https://docs.aws.amazon.com/IAM/latest/UserGuide/id_roles_create_for-idp_oidc.html), 올리는 데 필요한 권한: [Pushing an image to ECR](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-push-iam.html)
- 실행한 것: `models/trust`, `scripts/38-push`. 관련 실습 [[IF_검증_기록과_참고자료#^g05|G05]]. **증거의 수준**: 토큰의 서명과 확인은 진짜 RSA 키로 했고, 조건은 IAM의 규칙을 옮긴 모델이에요. GitHub의 발급과 AWS의 확인은 **미실행**이에요. `release.yml`은 actionlint만 통과했고 돌리지 않았어요. 확인한 날 2026-12-25.

---

## 39장. 외부 기여자의 PR과 운영 배포는 어떤 경계가 필요할까? ^if-39

**먼저 알면 좋은 것**: [[IF-10부_CI와_소프트웨어_공급망#^if-36|36장]]의 이벤트, [[IF-10부_CI와_소프트웨어_공급망#^if-38|38장]]의 임시 권한 · 이전 [[IF-10부_CI와_소프트웨어_공급망#^if-38|38장]] · 다음 [[IF-11부_GitOps와_Argo_CD#^if-40|40장]]

### 먼저 답부터

**PR의 코드는 "모르는 사람이 보낸 프로그램"으로 다뤄요. 권한도 비밀도 없는 곳에서 돌리고, 올리고 배포하는 일은 병합된 뒤의 다른 job에서만 해요.**

![[if-39-1_두_세계_사이의_벽.svg]]

- 코드만 남의 것이 아니에요. **PR의 제목, 브랜치 이름, 액션, 캐시**도 남이 적은 것이에요.
- 액션과 이미지는 옮겨 붙일 수 없는 번호로 적어요.
- 순서도 경계예요. 늦게 끝난 옛 배포가 새것을 덮지 못하게 해요.

### 먼저 예상해 보세요

> 워크플로에 `echo "제목: ${{ github.event.pull_request.title }}"` 한 줄이 있어요. 누군가 PR의 제목을 이상하게 적으면 무슨 일이 생길까요?

### 남이 적은 글자가 명령이 돼요

PR의 제목을 이렇게 적고 워크플로를 돌렸어요.

```text out=scripts/39-inject
PR 제목: 오타 고침"; echo "남이 적은 명령이 돌았어요: $(id -un)

[제목을 글자 그대로 끼워 넣기]
  제목: 오타 고침
  남이 적은 명령이 돌았어요: root
[환경 변수로 건네기]
  제목: 오타 고침"; echo "남이 적은 명령이 돌았어요: $(id -un)

actionlint의 말: "github.event.pull_request.title" is potentially untrusted
```

예상 문제의 답이에요. 제목에 적은 **명령이 돌았어요.** GitHub는 스크립트를 셸에 넘기기 **전에** `${{ }}`를 글자로 바꿔 넣어요. 셸은 어디까지가 제목인지 몰라요.

환경 변수로 건네면 셸은 그것을 값으로만 봐요.

```yaml src=ci/inject.yml#good
- name: 환경 변수로 건네기
  env:
    TITLE: ${{ github.event.pull_request.title }}
  run: |
    echo "제목: $TITLE"
```

이런 글자는 제목 말고도 많아요. 브랜치 이름, 커밋 메시지, 이슈와 댓글의 본문이에요. `actionlint`가 위험한 자리를 찾아 줘요.

### 두 이벤트는 가진 것이 달라요

| | `pull_request` | `pull_request_target` |
|---|---|---|
| 돌리는 워크플로 파일 | PR이 고친 것 | 기본 브랜치의 것 |
| 외부에서 온 PR의 토큰 | 읽기만 | **쓰기까지 가능** |
| 저장소의 비밀 값 | 안 줘요 | **줘요** |
| 맞는 일 | 빌드와 시험 | 라벨 붙이기, 댓글. **PR의 코드를 받지 않는 일** |

사고는 둘을 섞을 때 나요. `pull_request_target`에서 PR의 코드를 받아 빌드하면, 모르는 사람의 빌드 스크립트가 우리 비밀 옆에서 돌아요. `actions/checkout` 7은 이것을 **기본으로 거절해요.** 그래도 다른 방법으로 받으면 막지 못하니, 규칙으로 정해 둬요.

```mermaid
flowchart TD
    P["외부의 PR"] --> V["verify<br/>읽기만, 비밀 없음"]
    V --> R["사람이 보고 병합"]
    R --> M["main의 커밋"]
    M --> B["publish<br/>신분증, 창고에 올리기"]
    B --> C["promote<br/>설정 저장소에 PR"]
```

병합 전과 뒤의 job은 **파일도 나눠요.** 토큰의 범위(`permissions`)도 파일마다 따로 적어요. 앞의 것은 [[IF-10부_CI와_소프트웨어_공급망#^if-36|36장]]의 `ci.yml`, 뒤의 것은 [[IF-10부_CI와_소프트웨어_공급망#^if-38|38장]]의 `release.yml`이에요.

**정확히 말하면** 캐시도 경계예요. PR이 만든 캐시는 그 PR만 읽어요. `pull_request_target`처럼 남이 일으킬 수 있는 이벤트는 기본 브랜치의 캐시를 **읽기만** 해요. `cache-mode`로 쓰기를 다시 열면 오염된 캐시를 릴리스가 읽을 수 있어요. 릴리스 빌드는 캐시 없이 하는 편이 안전해요. job이 넘겨주는 파일(**아티팩트**)도 같아요. PR의 job이 올린 JAR를 배포에 쓰지 말고, 병합된 커밋에서 새로 만들어요.

### 액션은 커밋 번호(SHA)로 적어요

`uses`는 남의 프로그램을 받아 우리 job 안에서 돌리는 줄이에요. 진짜 저장소에 꼬리표가 무엇을 가리키는지 물었어요.

```text out=scripts/39-pin
uses에 적은 것           지금 가리키는 커밋
actions/checkout@v7.0.0  9c091bb21b7c
actions/checkout@v7.0.1  3d3c42e5aac5
actions/checkout@v7      3d3c42e5aac5

우리 워크플로에 적은 것: actions/checkout@3d3c42e5aac5…
커밋 번호가 아닌 uses: 0개
```

`v7`은 새 판이 나올 때마다 **옮겨져요.** 편하지만, 그 저장소를 훔친 사람도 옮길 수 있어요. 실제로 2025년 3월에 널리 쓰던 액션(`tj-actions/changed-files`)의 꼬리표들이 나쁜 커밋으로 옮겨져 비밀이 로그에 찍혔어요.

커밋 번호는 옮길 수 없어요. 대신 고친 판도 저절로 안 와요. 그래서 Dependabot 같은 봇이 번호를 올리는 PR을 만들게 하고, 사람이 보고 합쳐요.

### 무엇이 들었는지, 누가 만들었는지

이미지에 관해 물을 것은 셋이고, 답하는 도구도 저마다 달라요.

| 물음 | 도구 | 답하지 못하는 것 |
|---|---|---|
| 무엇이 들었나 | SBOM(부품 목록) | 안전한가 |
| 알려진 약점이 있나 | 취약점 검사 | 우리가 그 기능을 쓰는가, 아직 모르는 약점 |
| 우리가 만든 것이 맞나 | 서명, 출처 증명 | 만든 코드가 착한가 |

이 책의 앱을 진짜로 검사했어요.

```text out=scripts/39-sbom lines=2-7
[부품 목록 (SBOM)]
  deb 140개, java-archive 51개, go-module 11개, binary 1개
  spring-boot 4.1.3
  tomcat-embed-core 11.0.27
  jackson-databind 3.1.8
  log4j-core 없음
```

```text out=scripts/39-sbom lines=9-16
[알려진 약점]
무엇을 봤나                                운영체제의 꾸러미                   자바 부품
부품 목록(SPDX)만 보고                     0개                                 1개 (CRITICAL 1)
이미지를 직접 열어서                       232개 (HIGH 6, MEDIUM 214, LOW 12)  -
Tomcat만 11.0.29로 올린 뒤, 부품 목록으로  0개                                 0개

자바에서 나온 것: CVE-2026-118028 tomcat-embed-core 11.0.27 → 11.0.29
약점 목록의 날짜: 2026-12-25
```

**우리 앱에서도 하나 나왔어요.** 스프링 부트가 데려온 톰캣이에요. 톰캣만 고친 판으로 올리자 사라졌어요. 이렇게 급한 부품 하나만 먼저 올릴 수 있어요. 부트가 새 판을 내면 그때 되돌려요.

첫 줄과 둘째 줄을 견줘 보세요. 부품 목록만 보고는 운영체제의 약점이 **0개**였는데 이미지를 직접 열자 232개예요. 목록의 형식에 운영체제의 이름이 안 들어가 견주지 못했어요. **"0개"는 안전하다는 말이 아니라 못 봤다는 말일 수 있어요.**

232개를 모두 고칠 수는 없어요. 배포를 막는 기준을 정해요. 이 책은 "심각(CRITICAL)이고 **고친 판이 나온 것**"만 막고 나머지는 매주 봐요.

서명은 바꿔치기를 막아요. 같은 태그로 다른 이미지를 올려 봤어요.

```text out=scripts/39-sbom lines=18-21
[서명]
무엇                           digest        서명 확인
CI가 올린 이미지               512107f17f4f  맞음
같은 태그로 바꿔치기한 이미지  1588d8345a03  막음: no signatures found
```

### 일부러 깨 봐요: 늦게 끝난 옛 커밋

커밋 1의 CI가 오래 걸리는 사이에 커밋 2가 먼저 끝나 배포됐어요. 그다음 커밋 1이 끝나요.

```text out=scripts/39-late lines=1-6
때   일어난 일                                 그냥 적기      순서를 확인하고 적기
1분  커밋 1(1264900)의 CI가 시작. 오래 걸려요
2분  커밋 2(e716aa3)의 CI가 시작
5분  커밋 2의 CI가 먼저 끝남                   올림           올림
9분  커밋 1의 CI가 늦게 끝남                   올림           막음: 이미 더 새것(e716aa3)이 있어요
끝   운영에 적힌 것                            커밋 1 (옛것)  커밋 2
```

![[if-39-2_늦게_온_옛것을_막아요.svg]]

그냥 적으면 운영이 **옛 버전으로** 돌아가요. 아무도 되돌리지 않았는데요. 로그에는 "배포 성공"만 남아요.

**고친 뒤**: 적기 전에 "지금 운영에 적힌 커밋이 나보다 새것인가"를 물어요. git이 조상 관계로 답해 줘요.

```bash src=39-late.sh#guard
guarded() {                                    # $1: 올리려는 앱의 커밋
  local now; now=$(sed 's/commit: //' deploy.yaml)
  if [ "$now" != "$1" ] && git -C ../app merge-base --is-ancestor "$1" "$now"; then
    echo "막음: 이미 더 새것($(s "$now"))이 있어요"; return
  fi
  echo "commit: $1" > deploy.yaml; lgit commit -qam "배포 $(s "$1")"; echo "올림"
}
```

일부러 되돌릴 때는 이 길로 안 가요. 설정 저장소의 커밋을 **되돌리는 커밋**을 만들어요. 이력에 누가 왜 되돌렸는지 남아요.

**그래도 남는 위험**: 두 작업이 한꺼번에 확인하고 한꺼번에 적을 수 있어요. 설정 저장소가 나중 것의 push를 거절하니(`rejected`) 다시 받아 **확인부터** 해요. 거절됐다고 강제로 밀면 안 돼요.

### 무엇을 고를까요

어디에 막는 검사를 둘지 정해요. 뒤로 갈수록 늦게 알지만 확실해요.

| 자리 | 막는 것 | 대가 |
|---|---|---|
| PR | 약점이 있는 새 부품, 위험한 워크플로 | 빨라요. 우회할 수 있어요 |
| 올리기 직전 | 심각한 약점, 빠진 시험 | 기준이 넓으면 배포가 늘 막혀요 |
| 설정 저장소의 PR | 태그로 적은 이미지, 옛 버전, 틀린 설정 | 검사하는 규칙을 우리가 지켜요 |
| 클러스터의 문(admission) | 서명 없는 이미지 | 가장 확실해요. 검사기가 멈추면 배포도 멈춰요 |

처음에는 PR과 올리기 직전 둘로 시작해요. 서명을 확인하는 문은 이미지가 여러 곳에서 올 때 더해요.

> [!example] 실무에서 만나면
> 새 약점의 소식을 들으면 "우리에게 있나"부터 답해요. `IMAGE@DIGEST`를 바꿔요.
> ```bash
> # 부품 목록 남기기
> syft IMAGE@DIGEST -o cyclonedx-json=sbom.json
> # 그 부품이 있나
> grep -c log4j-core sbom.json
> trivy image --severity CRITICAL --ignore-unfixed --exit-code 1 IMAGE@DIGEST
> # 우리 CI가 만들었나
> gh attestation verify oci://IMAGE@DIGEST --repo OWNER/REPO
> ```
> 부품 목록을 배포할 때마다 모아 두면, 소식을 들은 날 이미지를 다시 안 받아도 찾을 수 있어요.

### 일곱 질문으로 정리하면

| 질문 | 공급망의 경계 |
|---|---|
| **왜 필요한가** | 우리 앱의 대부분은 남이 만든 것이고, CI는 그것을 권한 옆에서 돌려서 |
| **푸는 문제** | 비밀이 새기, 부품과 이미지의 바꿔치기, 옛 버전의 뒤늦은 배포 |
| **안에서 하는 일** | 권한을 job마다 나누고, 번호로 고정하고, 목록과 서명으로 확인해요 |
| **없으면 생기는 일** | PR 하나가 비밀을 훔치거나, 약점이 우리에게 있는지도 몰라요 |
| **쓸 때와 안 쓸 때** | 권한 나누기와 고정은 늘. 서명 확인 문은 팀과 출처가 늘 때 |
| **대안과 대가** | 액션을 우리 저장소로 옮겨 두기. 안전하지만 직접 고쳐야 해요 |
| **고장 나면** | 새었을 수 있는 키를 **먼저 끄고**, 그 job이 무엇을 만졌는지 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. PR의 코드와 글자는 권한과 비밀이 없는 곳에서만 다뤄요.
2. 액션은 커밋 번호로, 이미지는 digest로 적어요.
3. 늦게 끝난 옛 배포는 순서를 확인해 막고, 되돌리기는 커밋으로 해요.

**직접 풀어 보기**: 약점 검사가 "0개"라고 해요. 배포해도 되는지 판단하려면 무엇을 더 볼까요? 이어서 [[IF_연습문제#^ex-39|연습문제 39]]. 해설은 [[IF_연습문제_해설#^sol-39|해설 39]].

**면접 질문**: "오픈소스 저장소의 CI/CD를 설계하신다면 외부 기여자의 PR을 어떻게 다루시겠습니까?" [[IF_면접_질문#^iv-39|면접 질문 39]]

- 꼬리 질문: 서드파티 액션을 커밋 해시로 고정하는 이유와 단점은 무엇입니까?

**다음 장으로**: 설정 저장소에 새 digest가 적혔어요. 이것을 클러스터에 옮기는 이는 누구일까요?

### 출처

- 안전하게 쓰기: [Secure use reference](https://docs.github.com/en/actions/reference/security/secure-use), 이벤트의 차이: [Events that trigger workflows](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows)
- 액션이 바뀐 사고: [CVE-2025-30066](https://github.com/advisories/GHSA-mrrh-fwg8-r2c3), 캐시의 울타리: [Dependency caching](https://docs.github.com/en/actions/reference/workflows-and-actions/dependency-caching), 외부 PR을 거절하는 [checkout 7](https://github.com/actions/checkout/blob/v7.0.1/README.md)
- 도구: [Syft](https://github.com/anchore/syft) 1.58.0, [Trivy](https://github.com/aquasecurity/trivy) 0.77.0, [Cosign](https://github.com/sigstore/cosign) 3.1.7, 출처 증명: [Artifact attestations](https://docs.github.com/en/actions/concepts/security/artifact-attestations)
- 실행한 것: `scripts/39-inject`, `scripts/39-pin`, `scripts/39-sbom`, `scripts/39-late`. 관련 실습 [[IF_검증_기록과_참고자료#^g05|G05]], [[IF_검증_기록과_참고자료#^g06|G06]]. **증거의 수준**: 끼워 넣기는 act로, 서명은 실습용 키와 창고로 확인했어요. 약점의 수는 2026-12-25의 목록이라 날마다 달라져요. 외부 PR의 토큰과 비밀 값, 출처 증명은 문서로만 봤고 **미실행**이에요. 확인한 날 2026-12-25.

---
