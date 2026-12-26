---
tags: [infra, java, spring]
---
# 11부. GitOps와 Argo CD ^part-11

이전: [[IF-10부_CI와_소프트웨어_공급망|10부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-12부_중단을_줄이는_배포와_복구|12부]]

> [!abstract] 11부에서 할 수 있게 되는 일
> 병합한 설정이 언제 클러스터에 도착하는지 시간으로 말해요. 환경마다 다른 것만 적고, 조용히 빗나가는 덧쓰기를 잡아요. `Synced`와 이용자의 성공을 따로 확인해요. 손으로 고친 값이 되돌아가는 까닭을 알고, 급할 때도 안전하게 고쳐요.

![[if-p11_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-11부_GitOps와_Argo_CD#^if-40\|40장]] | Git에 병합됐는데 언제 클러스터에 반영될까? | 늦어지는 자리를 짚고 웹훅으로 줄여요 |
| [[IF-11부_GitOps와_Argo_CD#^if-41\|41장]] | 환경별 YAML 복사본을 줄이려면? | 공통과 차이를 나누고 완성본을 검사해요 |
| [[IF-11부_GitOps와_Argo_CD#^if-42\|42장]] | Synced인데도 사용자가 오류를 만나는 이유는? | 다섯 신호를 따로 확인하고 Argo CD의 범위를 좁혀요 |
| [[IF-11부_GitOps와_Argo_CD#^if-43\|43장]] | 운영 중 급하게 수정한 값이 왜 원래대로 돌아갔을까? | 되돌리기, 지우기, 차례, 개수의 주인을 정해요 |

> [!note] 이번 부의 실험
> 진짜 Argo CD 3.2.0을 실습용 쿠버네티스에 얹었어요. 설정 저장소는 클러스터 옆에 켠 작은 git 서버(`if-git`)예요. GitHub에는 아무것도 올리지 않았어요. 공식 이미지를 받을 수 없는 환경이라 공식 실행 파일로 이미지를 만들어 썼어요. 그래서 웹 화면은 없고 명령으로만 봐요.

---

## 40장. Git에 병합됐는데 언제 클러스터에 반영될까? ^if-40

**먼저 알면 좋은 것**: [[IF-6부_클라우드_자원을_코드로_관리한다#^if-23|23장]]의 자원의 주인, [[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]의 이미지 digest · 이전 [[IF-10부_CI와_소프트웨어_공급망#^if-39|39장]] · 다음 [[IF-11부_GitOps와_Argo_CD#^if-41|41장]]

### 먼저 답부터

**Argo CD가 다음에 물어볼 때예요. 기본은 2분에서 3분마다 물어요. 웹훅으로 알려 주면 몇 초로 줄고, 그 뒤로도 앱이 켜지는 시간은 그대로 걸려요.**

![[if-40-1_커밋이_흘러가는_길.svg]]

- CI는 이미지를 만들고 **git에 적기까지만** 해요. 클러스터는 건드리지 않아요.
- 클러스터 **안의** Argo CD가 git을 읽어 가요. 밖에서 밀어 넣지 않아요.
- Argo CD나 git이 멈춰도 돌던 앱은 그대로예요. 새 배포만 안 돼요.

### 먼저 예상해 보세요

> 설정 저장소에 병합한 지 1분이 지났는데 운영은 옛 버전이에요. 고장일까요?

### 저장소를 둘로 나눠요

앱의 소스와 배포 설정은 **다른 저장소**에 둬요.

| | 앱 저장소 | 설정 저장소 |
|---|---|---|
| 든 것 | 자바 코드, 시험, Dockerfile | 쿠버네티스 YAML, 환경마다의 값 |
| 바뀌는 때 | 기능을 고칠 때 | 배포, 개수나 설정을 바꿀 때 |
| 고치는 이 | 개발자 | 승격하는 job, 운영하는 사람 |
| 이력이 답하는 것 | 왜 이렇게 짰나 | **언제 무엇이 운영에 나갔나** |

배포는 **설정 저장소에 올린 PR**을 사람이 보고 병합하는 일이에요. 한 저장소에 두면 이미지 번호를 적은 커밋이 다시 CI를 켜요. 설정만 바꿔도 앱을 새로 빌드해요. 권한도 못 나눠요([[IF-10부_CI와_소프트웨어_공급망#^if-38|38장]]).

**GitOps**는 "운영이 어떤 모습이어야 하는지"를 git에 적어 두고, 안에서 도는 프로그램이 그 모습으로 맞추게 하는 방법이에요. [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-24|24장]]의 컨트롤러가 하던 일을 git까지 넓힌 것이에요.

### Argo CD에 적는 것은 셋이에요

**Application**은 "어느 저장소의 어디를, 어느 클러스터에, 어떻게"를 적는 자원이에요.

```yaml src=lab08/application.yaml lines=6-21
spec:
  project: infra08
  source:
    repoURL: https://example.invalid/infra08/ride-config.git
    targetRevision: main
    path: deploy/overlays/lab
  destination:
    server: https://kubernetes.default.svc
    namespace: infra08-lab
  syncPolicy:
    automated:
      prune: false
      selfHeal: true
      allowEmpty: false
    syncOptions:
      - PruneLast=true
```

`source`는 읽을 곳, `destination`은 적을 곳, `syncPolicy`는 스스로 할 일이에요. 안에서는 셋이 나눠서 일해요.

```mermaid
flowchart TD
    G["설정 저장소"] -->|"받아 와요"| R["repo-server<br/>Kustomize로 완성본을 만들어요"]
    R --> C["application-controller<br/>완성본과 클러스터를 견줘요"]
    K["클러스터의 지금 모습"] --> C
    C -->|"다르면 적어요"| K
```

견준 결과가 같으면 `Synced`, 다르면 `OutOfSync`예요. 스스로 맞추라고 적었으면(`automated`) 바로 적용해요. 이 적용이 **동기화**(sync)예요.

**정확히 말하면** Argo CD는 완성본에 **적힌 필드만** 견줘요. 클러스터가 채워 넣은 기본값이나 상태는 다르다고 보지 않아요.

### 늦어지는 자리는 앞쪽이에요

설정을 올린 순간부터 쟀어요. 한 번은 그냥 기다리고, 한 번은 웹훅을 보냈어요.

```text out=scripts/40-when
올린 뒤 일어난 일             물어볼 때까지 기다림  웹훅으로 알림
Argo CD가 새 커밋을 앎        179초                 1초
클러스터에 적음               182초                 3초
이용자가 새 버전을 처음 받음  200초                 20초
새 Pod로 모두 바뀜            216초                 39초
```

![[if-40-2_물어보기와_알려_주기.svg]]

예상 문제의 답은 **고장이 아니에요.** 기본 설정은 120초마다 묻고, 앱마다 0초에서 60초를 더 섞어요. 앱이 수백 개일 때 한꺼번에 묻지 않으려고요. 문서가 말하는 최대는 3분이에요.

그런데 같은 실험을 다른 때 했더니 **218초**가 나왔어요. 소스를 보면, 때가 되어 물을 때는 "`main`은 이 커밋"이라는 앞의 답을 잠시 기억해 두고 써요. 3분을 조금 넘겼다고 고장은 아니에요.

웹훅은 git 서버가 "방금 바뀌었어요"라고 먼저 알려 주는 요청이에요.

```bash src=40-when.sh#hook
hook() {      # GitHub이 보내는 것과 같은 모양의 알림을 Argo CD에 보내요
  curl -sk --noproxy '*' "https://127.0.0.1:$PORT/api/webhook" \
    -H 'X-GitHub-Event: push' -H 'Content-Type: application/json' -d @- <<EOF
{ "ref": "refs/heads/main", "after": "$REV",
  "repository": { "html_url": "http://if-git/$NAME", "default_branch": "main" },
  "commits": [ { "modified": [ "deploy/overlays/lab/kustomization.yaml" ] } ] }
EOF
}
```

앞의 기다림만 사라졌어요. 아래 세 줄 사이의 시간은 두 경우가 비슷해요. 자바가 켜지고 준비 검사를 통과하는 시간이니까요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31|31장]]).

### 일부러 깨 봐요: 배포하는 쪽을 꺼요

"git이 멈추면 서비스도 멈추나요?"라는 걱정을 많이 해요. 하나씩 껐어요.

```text out=scripts/40-down
멈춘 것   이용자                     Argo CD가 보여 주는 것    새 커밋을 올리면
없음      200 r1 A:B17 AVAILABLE v7  Synced / Healthy          반영돼요
git 서버  200 r1 A:B17 AVAILABLE v7  Unknown / Healthy         올릴 곳이 없어요
컨트롤러  200 r1 A:B17 AVAILABLE v7  Synced / Healthy (옛 답)  15초 뒤에도 그대로
다시 켬   200 r2 A:B17 AVAILABLE v7  Synced / Healthy          밀린 것을 34초 만에 따라잡아요
```

이용자는 내내 200이에요. 앱을 지키는 것은 쿠버네티스이고, Argo CD는 **바꿀 때만** 필요해요.

셋째 줄을 조심하세요. 컨트롤러가 꺼졌는데 화면은 여전히 `Synced / Healthy`예요. **마지막으로 본 답**이 남아 있을 뿐이에요. 새 커밋은 반영되지 않았어요.

**고친 뒤**: 상태의 글자만 보지 않고 **어느 커밋을 보고 한 말인지**(`status.sync.revision`)를 설정 저장소의 최신 커밋과 견줘요. 컨트롤러가 도는지는 따로 감시해요([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-48|48장]]).

**그래도 남는 위험**: git이 멈춘 동안 급히 고쳐야 할 수 있어요. 그때는 손으로 고치고, git이 돌아오면 같은 내용을 커밋해요. 차례는 [[IF-11부_GitOps와_Argo_CD#^if-43|43장]]에서 봐요.

### 무엇을 고를까요

| 방법 | 맞는 때 | 대가 |
|---|---|---|
| **Argo CD, Flux** | 앱과 환경이 여럿, 누가 언제 바꿨는지 남겨야 할 때 | 도구 하나를 더 운영해요 |
| CI가 `kubectl apply` | 앱 하나, 클러스터 하나 | CI가 클러스터의 열쇠를 가져요. 손으로 바꾼 것을 몰라요 |
| 사람이 손으로 | 배우는 중, 버릴 실험 | 이력이 없어요 |

바로 반영돼야 하면 웹훅을 더해요. 묻는 간격을 10초로 줄이는 것은 앱이 많을 때 저장소와 repo-server를 괴롭혀요. 웹훅을 놓칠 수 있으니 물어보기도 **함께** 둬요.

> [!example] 실무에서 만나면
> "왜 아직 안 바뀌지?"의 차례예요. `APP`을 바꿔요.
> ```bash
> # 어느 커밋을 언제 봤나
> kubectl -n argocd get application APP \
>   -o jsonpath='{.status.sync.revision}{"  "}{.status.reconciledAt}{"\n"}'
> # 저장소의 지금 커밋
> git ls-remote CONFIG_REPO main
> # 지금 다시 보라고 시켜요
> argocd app get APP --refresh
> # 적용은 됐고 켜지는 중인가
> kubectl rollout status deploy/ride-api
> ```
> 커밋이 다르면 아직 안 본 것이고, 같으면 앱이 켜지는 중이거나 못 켜진 것이에요.

### 일곱 질문으로 정리하면

| 질문 | GitOps와 Argo CD |
|---|---|
| **왜 필요한가** | 운영의 모습이 사람의 손과 기억에 흩어져 있어서 |
| **푸는 문제** | 누가 언제 무엇을 바꿨나, 같은 모습으로 다시 만들 수 있나 |
| **안에서 하는 일** | git의 완성본과 클러스터를 견줘 다른 것을 적어요 |
| **없으면 생기는 일** | CI가 운영의 열쇠를 갖고, 손으로 바꾼 것이 쌓여요 |
| **쓸 때와 안 쓸 때** | 쿠버네티스에 앱이 여럿이면 써요. 서버 한 대에 앱 하나면 과해요 |
| **대안과 대가** | CI에서 바로 적용하기. 간단하지만 어긋남을 못 봐요 |
| **고장 나면** | 본 커밋 → 완성본을 만들었나 → 적용됐나 → 켜졌나 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. Argo CD는 2분에서 3분마다 git에 묻고, 웹훅은 그 기다림을 없애요.
2. Argo CD가 멈춰도 앱은 돌아요. 새 배포만 멈춰요.
3. 상태의 글자는 어느 커밋을 보고 한 말인지와 함께 읽어요.

**직접 풀어 보기**: 웹훅을 달았는데도 가끔 3분이 걸려요. 왜 그럴 수 있고, 무엇을 확인할까요? 이어서 [[IF_연습문제#^ex-40|연습문제 40]]. 해설은 [[IF_연습문제_해설#^sol-40|해설 40]].

**면접 질문**: "GitOps 방식의 배포 흐름을 커밋부터 사용자 요청까지 설명해 주십시오." [[IF_면접_질문#^iv-40|면접 질문 40]]

- 꼬리 질문: CI에서 직접 배포하는 방식과 비교해 장단점은 무엇입니까?

**다음 장으로**: 환경이 셋이면 YAML도 세 벌일까요?

### 출처

- 묻는 간격과 섞는 시간: [Automated Sync Policy](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/auto_sync/), 웹훅: [Git Webhook Configuration](https://argo-cd.readthedocs.io/en/release-3.2/operator-manual/webhook/)
- 앞의 답을 기억해 두는 것: 소스의 [appcontroller.go](https://github.com/argoproj/argo-cd/blob/v3.2.0/controller/appcontroller.go)와 [reposerver/cache](https://github.com/argoproj/argo-cd/blob/v3.2.0/reposerver/cache/cache.go) (`revision-cache-expiration`)
- 안의 구성: [Architecture](https://argo-cd.readthedocs.io/en/release-3.2/operator-manual/architecture/), 저장소 나누기: [Best Practices](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/best_practices/)
- 실행한 것: `scripts/40-when`, `scripts/40-down`. 관련 실습 [[IF_검증_기록과_참고자료#^h01|H01]], [[IF_검증_기록과_참고자료#^h05|H05]]. **증거의 수준**: 진짜 Argo CD 3.2.0과 쿠버네티스 1.35.0(kind)이에요. 웹훅은 GitHub이 보내는 모양을 흉내 내 직접 보냈어요. GitHub과 비공개 저장소의 로그인은 **미실행**이에요. 확인한 날 2026-12-25.

---


## 41장. 환경별 YAML 복사본을 줄이려면? ^if-41

**먼저 알면 좋은 것**: [[IF-11부_GitOps와_Argo_CD#^if-40|40장]]의 배포 설정 저장소 · 이전 [[IF-11부_GitOps와_Argo_CD#^if-40|40장]] · 다음 [[IF-11부_GitOps와_Argo_CD#^if-42|42장]]

### 먼저 답부터

**공통은 한 벌만 두고, 환경마다 다른 것만 덧써요. 배포하는 것은 덧쓴 결과이니 검사도 그 완성본으로 해요.**

![[if-41-1_공통에_차이만_얹어요.svg]]

- 복사본 셋은 하나만 고치고 둘을 잊는 순간부터 달라져요.
- 덧쓰기의 실수는 **조용해요.** 이름이 틀리면 오류 없이 아무 일도 안 일어나요.
- 설정이 바뀌면 ConfigMap의 이름도 바뀌어 새 Pod가 떠요.

### 먼저 예상해 보세요

> 이미지 번호를 `build-002`로 바꾸는 덧쓰기를 적었어요. 오류 없이 배포됐는데 앱은 `build-001`이에요. 무엇이 틀렸을까요?

### 복사하지 말고 얹어요

**Kustomize**는 YAML에 YAML을 얹는 도구예요. `kubectl`에 들어 있어요. 공통을 `base`, 환경마다의 차이를 `overlay`라고 불러요.

```yaml src=lab08/deploy/overlays/lab/kustomization.yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
namespace: infra08-lab
resources:
  - ../../base
configMapGenerator:
  - name: ride-options
    literals:
      - RELEASE_ID=r1
      - MAP_ENABLED=true
```

이 열 줄 남짓이 환경 하나의 전부예요. 완성본은 도구가 만들어요.

```text out=scripts/41-render lines=1-4
파일               손으로 쓴 줄  완성본의 줄
공통(base)         97
lab에만 있는 것    10            105
scale에만 있는 것  34            127
```

환경이 하나 늘 때 손으로 쓰는 것은 차이뿐이에요. 투명한 종이를 겹치는 것과 비슷해요. **실제와 다른 점**은, 겹친 종이가 자리를 잘못 찾아도 티가 안 난다는 것이에요.

**정확히 말하면** 덧쓰기에는 두 방법이 있어요.

| 방법 | 자리를 찾는 법 | 맞는 때 |
|---|---|---|
| 모양으로 덧쓰기 (strategic merge) | 종류와 이름, 목록 안에서는 `name` | 값을 더하거나 바꿀 때 |
| 길로 덧쓰기 (JSON 6902) | `/spec/replicas` 같은 길 | 지울 때, 딱 한 곳만 바꿀 때 |

`scale`에서 `replicas`를 지운 것이 둘째 방법이에요([[IF-9부_용량_오토스케일링과_EKS#^if-33|33장]]).

### 설정이 바뀌면 이름도 바뀌어요

`RELEASE_ID`와 `MAP_ENABLED`를 바꾸고 완성본을 견줬어요.

```text out=scripts/41-render lines=6-14
[RELEASE_ID와 MAP_ENABLED를 바꾼 뒤 완성본의 차이]
  <   MAP_ENABLED: "true"
  <   RELEASE_ID: r1
  >   MAP_ENABLED: "false"
  >   RELEASE_ID: r2
  <   name: ride-options-8mtmch4g2c
  >   name: ride-options-6975hgbmgh
  <             name: ride-options-8mtmch4g2c
  >             name: ride-options-6975hgbmgh
```

![[if-41-2_이름이_바뀌어_새로_떠요.svg]]

ConfigMap의 이름 끝에 내용의 지문(해시)이 붙어요. 내용이 바뀌면 이름이 바뀌고, 그 이름을 적은 Pod의 틀도 바뀌어요. 그래서 **새 Pod가 저절로 떠요.** 이름이 같았다면 돌던 Pod는 옛 값을 계속 써요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30|30장]]).

되돌리기도 쉬워요. 옛 내용으로 돌리면 **옛 이름**이 나와요. 완성본의 지문도 처음과 같아요.

```text out=scripts/41-render lines=16-20
[git에 되돌림 커밋을 만들고 검사까지]
  lab and scale pass
  blocked selector
  blocked map disabled
  commits=3 render_restored=true
```

셋째 줄의 `blocked map disabled`는 검사가 막은 것이에요. 이 검사는 완성본에서 라벨, 포트, 설정의 이름이 서로 맞는지 봐요.

### 일부러 깨 봐요: 조용히 빗나간 덧쓰기

덧쓰기를 여섯 가지로 적었어요. 하나만 맞아요.

```text out=scripts/41-silent
적은 것                        도구의 답                완성본
이미지 이름이 맞음             오류 없음                lab/ride-api:build-002
이미지 이름이 틀림 (ride-api)  오류 없음                lab/ride-api:build-001
컨테이너 이름이 틀림 (app)     오류 없음                컨테이너 2개: app (이미지 없음), ride
없는 앱에 덧쓰기 (ride)        멈춤: no matches for Id  완성본이 안 나와요
고를 것이 없는 target          오류 없음                컨테이너 1개: ride
없는 길을 지우기               멈춤: nonexistent key    완성본이 안 나와요
```

![[if-41-3_오류가_안_나는_실수.svg]]

예상 문제의 답은 둘째 줄이에요. `images`의 `name`은 컨테이너의 이름이 아니라 **YAML에 적힌 이미지의 이름** 전체예요. `ride-api`라고 적으면 맞는 것이 없고, 도구는 아무 말도 안 해요.

셋째 줄은 더 위험해요. 컨테이너의 이름이 틀리자 **컨테이너가 하나 더** 생겼어요. 이미지가 없으니 API 서버가 거절해서 겨우 알아요.

**고친 뒤**: 완성본을 만들어 **기대한 것이 있는지** 물어요. 이미지의 digest가 새것인가, 컨테이너가 몇 개인가, 바뀐 줄이 예상한 만큼인가. 설정 저장소의 PR에 바뀐 완성본을 붙이면 사람도 봐요.

**그래도 남는 위험**: 완성본이 맞아도 그 조합이 도는지는 몰라요. 켜 보는 검사를 함께 둬요([[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]).

### Helm은 틀에 값을 넣어요

**Helm**은 빈칸이 있는 틀(차트)에 값을 끼워 넣어요. 남에게 나눠 줄 때 좋아요.

```yaml src=k8s/chart/templates/config.yaml
{{- /* quote를 빼면 글자가 아니라 참거짓이 돼요. ConfigMap은 글자만 받아요 */}}
apiVersion: v1
kind: ConfigMap
metadata:
  name: {{ .Release.Name }}-options
data:
  RELEASE_ID: {{ .Values.releaseId | quote }}
  MAP_ENABLED: {{ .Values.mapEnabled | quote }}
```

같은 앱을 Helm으로 적고 실수 셋을 넣었어요.

```text out=scripts/41-helm lines=8-12
[실수 셋]
실수                          Helm의 답  그다음
값의 이름을 틀림 (mapEnable)  오류 없음  MAP_ENABLED는 true 그대로
따옴표를 빼먹음 (quote)       오류 없음  검사기: got boolean, want null or string
image를 비움 (required)       멈춤       image를 적으세요
```

값의 이름을 틀리면 역시 조용해요. 따옴표를 빼먹으면 `true`가 글자가 아니라 참거짓이 돼요. ConfigMap은 글자만 받으니 배포할 때 거절당해요. **어느 도구를 써도 완성본을 검사해야 해요.**

### 무엇을 고를까요

```mermaid
flowchart TD
    A{"남이 만든 것을<br/>설치하나요?"} -->|"네"| H["Helm 차트를 받아 값만 적어요"]
    A -->|"아니요, 우리 앱"| B{"환경마다 다른 것이<br/>값 몇 개인가요?"}
    B -->|"네"| K["Kustomize"]
    B -->|"앱 수십 개가 같은 모양"| C["우리 Helm 차트 하나를 나눠 써요"]
```

| | Kustomize | Helm |
|---|---|---|
| 읽기 | 보통의 YAML이라 쉬워요 | 틀 문법이 섞여 어려워요 |
| 조건과 반복 | 거의 못 해요 | 돼요. 지나치면 아무도 못 읽어요 |
| 나눠 주기 | 폴더를 가리켜요 | 버전이 붙은 묶음으로 창고에 올려요 |
| 되돌리기 | git으로 | 자체 이력이 있어요. **Argo CD로 쓰면 그 이력은 안 생겨요** |

Argo CD는 Helm을 설치 도구로 쓰지 않아요. `helm template`으로 완성본만 만들고 적용은 스스로 해요. 그래서 `helm ls`에 아무것도 안 나와요.

> [!example] 실무에서 만나면
> 병합하기 전에 무엇이 바뀌는지 완성본으로 봐요. 경로를 바꿔요.
> ```bash
> kubectl kustomize deploy/overlays/lab > new.yaml
> git stash -q && kubectl kustomize deploy/overlays/lab > old.yaml
> git stash pop -q
> diff old.yaml new.yaml                 # 예상한 줄만 바뀌었나
> kubeconform -strict -summary new.yaml  # 모르는 필드, 틀린 형식
> kubectl diff -k deploy/overlays/lab    # 지금 클러스터와 견주기 (읽기만 해요)
> ```

### 일곱 질문으로 정리하면

| 질문 | Kustomize와 Helm |
|---|---|
| **왜 필요한가** | 환경마다 거의 같은 YAML을 여러 벌 고쳐야 해서 |
| **푸는 문제** | 한 벌만 고치고 다른 벌을 잊기 |
| **안에서 하는 일** | 공통에 차이를 얹거나 틀에 값을 넣어 완성본을 만들어요 |
| **없으면 생기는 일** | 검증과 운영이 조금씩 달라져 검증이 뜻을 잃어요 |
| **쓸 때와 안 쓸 때** | 환경이 둘 이상이면. 하나뿐이면 그냥 YAML이 나아요 |
| **대안과 대가** | 프로그램으로 YAML 만들기(cdk8s). 힘이 세지만 읽을 사람이 줄어요 |
| **고장 나면** | 완성본을 뽑아 기대한 값이 있는지 찾고, 이름이 맞는지 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 공통은 한 벌, 환경은 차이만 적어요.
2. 이름이 틀린 덧쓰기는 오류 없이 빗나가니 완성본을 검사해요.
3. 설정의 이름에 지문을 붙이면 바뀔 때 새 Pod가 떠요.

**직접 풀어 보기**: `overlays/prod`에 `replicas: 6`을 덧썼는데 운영은 2개예요. 완성본에는 6이 있어요. 어디를 볼까요? 이어서 [[IF_연습문제#^ex-41|연습문제 41]]. 해설은 [[IF_연습문제_해설#^sol-41|해설 41]].

**면접 질문**: "개발, 검증, 운영 환경의 쿠버네티스 설정을 어떻게 관리하시겠습니까?" [[IF_면접_질문#^iv-41|면접 질문 41]]

- 꼬리 질문: Kustomize와 Helm 중 무엇을 선택하시겠습니까?

**다음 장으로**: 완성본도 맞고 `Synced`인데 이용자는 503을 받아요.

### 출처

- 덧쓰기와 이미지 바꾸기, 이름의 지문: [Kustomize](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/), [Kustomize reference](https://github.com/kubernetes-sigs/kustomize/tree/master/examples)
- Helm의 틀: [Chart Template Guide](https://helm.sh/docs/chart_template_guide/getting_started/), Argo CD가 Helm을 쓰는 법: [Helm in Argo CD](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/helm/)
- 실행한 것: `scripts/41-render`, `scripts/41-silent`, `scripts/41-helm`. 관련 실습 [[IF_검증_기록과_참고자료#^h02|H02]], [[IF_검증_기록과_참고자료#^h03|H03]], [[IF_검증_기록과_참고자료#^h04|H04]]. **증거의 수준**: 완성본은 kubectl 1.35.0에 든 Kustomize 5.7.1과 Helm 3.19로 진짜 만들었어요. 셋 이상의 환경과 큰 차트는 다루지 않았어요. 확인한 날 2026-12-25.

---


## 42장. Synced인데도 사용자가 오류를 만나는 이유는? ^if-42

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]의 준비와 이용자의 일, [[IF-11부_GitOps와_Argo_CD#^if-40|40장]]의 비교와 동기화 · 이전 [[IF-11부_GitOps와_Argo_CD#^if-41|41장]] · 다음 [[IF-11부_GitOps와_Argo_CD#^if-43|43장]]

### 먼저 답부터

**`Synced`는 "git과 같다"일 뿐이에요. git에 적은 것이 틀렸으면 틀린 채로 같아요. 이용자의 성공은 이용자처럼 물어봐야만 알아요.**

![[if-42-1_다섯_가지_완료.svg]]

- `Synced`는 git과 견준 답, `Healthy`는 자원이 켜졌는지의 답이에요.
- 둘 다 초록이어도 지도는 503일 수 있어요.
- Argo CD가 읽을 저장소와 적을 곳을 **프로젝트**로 좁혀요.

### 먼저 예상해 보세요

> Service의 라벨을 틀리게 적어 병합했어요. 아무도 앱에 닿지 못해요. Argo CD의 화면은 무슨 색일까요?

### 같은 배포를 다섯 군데에서 물었어요

[[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]의 사고를 Argo CD로 다시 만들었어요. r2는 이미지가 같고 `MAP_ENABLED`만 `false`예요.

```text out=scripts/42-synced lines=1-4
한 일            설정의 커밋  Argo CD (같은가 / 건강한가)  준비된 Pod  이용자가 지도를 열면
r1 배포          cb592d5      Synced / Healthy             2/2         200 r1 A:B17 AVAILABLE v7
r2: 설정만 바꿈  f69e81a      Synced / Healthy             2/2         503 r2 MAP_UNAVAILABLE
되돌림 커밋      3263556      Synced / Healthy             2/2         200 r1 A:B17 AVAILABLE v7
```

둘째 줄에서 이용자만 503이에요. 나머지 넷은 모두 정상이라고 말해요. **거짓말이 아니에요.** 저마다 자기가 맡은 것만 답했어요.

되돌릴 때도 Argo CD의 단추를 누르지 않았어요. 설정 저장소에 **되돌리는 커밋**을 올렸어요.

```text out=scripts/42-synced lines=6-9
[설정 저장소의 이력]
  3263556 Revert "r2: 지도 끔"
  f69e81a r2: 지도 끔
  cb592d5 r1 배포
```

이력에 세 커밋이 모두 남아요. 스스로 맞추게 켜 두면(`automated`) Argo CD의 되돌리기 기능은 아예 못 써요. git이 여전히 r2라고 말하고 있으니까요.

### 잘못마다 켜지는 불이 달라요

네 가지 잘못을 하나씩 병합했어요.

```text out=scripts/42-signals
넣은 잘못              같은가 / 건강한가    이용자                     어디서 알 수 있나
없는 이미지            Synced / Degraded    200 r1 A:B17 AVAILABLE v7  Health. 옛 Pod가 버텨요
Service의 라벨이 틀림  Synced / Healthy     답이 없음                  이용자만 알아요
파일 이름이 틀림       Unknown / Healthy    200 r1 A:B17 AVAILABLE v7  Sync. 완성본을 못 만들어요
개수에 글자            OutOfSync / Healthy  200 r1 A:B17 AVAILABLE v7  Sync. API 서버가 거절해요
```

![[if-42-2_어느_불이_켜지나.svg]]

예상 문제의 답은 **초록**이에요. Service의 라벨이 틀려도 `Synced / Healthy`예요. Argo CD는 보통의 Service를 "있으면 건강하다"고 봐요. 뒤에 Pod가 있는지는 안 봐요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28|28장]]).

없는 이미지를 적은 줄은 반대예요. 불은 빨간데 **이용자는 멀쩡해요.** 새 Pod가 준비되지 않으니 옛 Pod가 계속 받아요([[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25|25장]]).

**정확히 말하면** `Healthy`는 자원의 종류마다 정한 규칙의 답이에요. Deployment는 새 Pod가 원하는 수만큼 준비됐는지 봐요. 규칙이 없는 자원은 셈에 들어가지 않아요. 우리만의 자원에는 규칙을 직접 적을 수 있어요.

### 적을 수 있는 곳을 좁혀요

Argo CD는 클러스터에 무엇이든 적을 수 있는 큰 힘을 가져요. 설정 저장소를 고칠 수 있는 사람은 **그 힘을 빌리는 셈**이에요. **AppProject**가 울타리예요.

```yaml src=42-project.sh#project lines=5-8
sourceRepos: [ "http://if-git/$NAME.git" ]     # 이 저장소에서만 읽고
destinations:                                  # 이 이름공간에만 적어요
  - { server: https://kubernetes.default.svc, namespace: $ns }
clusterResourceWhitelist: []                   # 이름공간 밖의 자원은 못 만들어요
```

```text out=scripts/42-project lines=6-11
[프로젝트가 허락한 것과 막은 것]
Application이 하려는 일         Argo CD의 답
허락한 저장소, 허락한 이름공간  successfully synced
다른 저장소에서 읽기            not permitted in project
kube-system에 적기              do not match any of the allowed destinations
모든 권한을 가진 역할 만들기    not permitted in project
```

![[if-42-3_프로젝트의_울타리.svg]]

마지막 줄이 중요해요. 설정 저장소에 "모든 권한을 가진 역할"을 슬쩍 넣어도 울타리가 막아요. 처음부터 있는 `default` 프로젝트는 **모두 허락**해요. 그대로 쓰지 말고 팀마다 만들어요.

형식이 맞는 것과 허락되는 것도 달라요.

```text out=scripts/42-project lines=2-4
[지시서의 application.yaml을 그대로]
형식 검사 (server dry-run): created (server dry run)
진짜로 올리면: which does not exist
```

### 일부러 깨 봐요: 초록만 보고 퇴근하기

r2를 병합하고 `Synced`와 `Healthy`를 확인한 뒤 배포를 끝냈다고 해요. 지도가 꺼진 것은 **이용자의 신고로** 알게 돼요.

**고친 뒤**: 배포의 끝을 "초록"이 아니라 **이용자의 답**으로 정해요. 두 자리에 물음을 넣어요.

```mermaid
flowchart TD
    A["설정 PR"] --> B["완성본 검사<br/>+ 후보 켜 보기"]
    B --> C["병합, 동기화"]
    C --> D["Synced, Healthy"]
    D --> E["PostSync로 지도를 물어요"]
    E -->|"200, 맞는 글자"| F["끝"]
    E -->|"아니면"| G["실패로 남기고 알려요"]
```

`PostSync`는 앱이 건강해진 뒤 한 번 도는 일이에요. [[IF-11부_GitOps와_Argo_CD#^if-43|43장]]에서 써요.

**그래도 남는 위험**: 한 번 물어 성공했다고 모두 괜찮은 것은 아니에요. 다른 지역, 느려진 응답, 쌓인 지급은 안 보여요. 지표로 몇 분 더 지켜봐요([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-48|48장]]).

### 무엇을 고를까요

"배포가 끝났다"를 무엇으로 정할까요?

| 끝의 기준 | 아는 것 | 놓치는 것 |
|---|---|---|
| CI가 초록 | 이미지가 만들어짐 | 배포됐는지 |
| `Synced` | git과 같음 | git이 틀린 것 |
| `Healthy` | 새 Pod가 준비됨 | 라벨이 틀린 Service, 꺼진 기능 |
| **시험 요청의 성공** | 그 기능이 답함 | 다른 기능, 느려짐 |
| 지표를 10분 지켜봄 | 진짜 이용자의 실패율과 지연 | 이용자가 적은 시간대 |

아래로 갈수록 확실하고 오래 걸려요. 이 책은 **시험 요청까지를 배포의 끝**, 지표 10분을 **다음 배포를 허락하는 조건**으로 둬요.

> [!example] 실무에서 만나면
> "초록인데 안 돼요"라는 말을 들으면 바깥에서 안으로 와요. `APP`, `HOST`를 바꿔요.
> ```bash
> curl -sS -o /dev/null -w '%{http_code}\n' https://HOST/api/bikes/B17
> # 받을 Pod가 있나
> kubectl get endpointslice -l kubernetes.io/service-name=ride-api
> # 어느 커밋, 어느 자원
> argocd app get APP
> # git과 다른 것
> argocd app diff APP
> # 방금 무엇이 바뀌었나
> git -C ride-config log --oneline -5
> ```

### 일곱 질문으로 정리하면

| 질문 | 다섯 가지 완료의 신호 |
|---|---|
| **왜 필요한가** | 한 도구의 초록이 다른 것의 정상을 뜻하지 않아서 |
| **푸는 문제** | "배포 성공"과 이용자의 실패가 함께 있는 것 |
| **안에서 하는 일** | 커밋, git과의 같음, 자원의 건강, 준비, 이용자의 답을 따로 물어요 |
| **없으면 생기는 일** | 신고가 와야 알고, 어디가 틀렸는지 몰라요 |
| **쓸 때와 안 쓸 때** | 늘. 이용자가 없는 배치 작업은 결과의 수로 물어요 |
| **대안과 대가** | 사람이 눌러 보기. 쉽지만 밤에는 못 해요 |
| **고장 나면** | 이용자의 답에서 시작해 명단, 건강, 같음, 커밋으로 거슬러 가요 |

### 스스로 확인하기

**핵심 세 문장**

1. `Synced`는 git과 같다는 뜻이지 git이 맞다는 뜻이 아니에요.
2. `Healthy`는 자원의 종류마다 정한 규칙의 답이고, 보통의 Service는 늘 건강해요.
3. 설정 저장소의 힘은 AppProject로 좁혀요.

**직접 풀어 보기**: 상태가 `OutOfSync / Healthy`이고 이용자는 200을 받아요. 있을 수 있는 까닭 셋을 적으세요. 이어서 [[IF_연습문제#^ex-42|연습문제 42]]. 해설은 [[IF_연습문제_해설#^sol-42|해설 42]].

**면접 질문**: "Argo CD가 Synced, Healthy인데 장애 신고가 들어왔습니다. 어떻게 접근하시겠습니까?" [[IF_면접_질문#^iv-42|면접 질문 42]]

- 꼬리 질문: Sync 상태와 Health 상태는 각각 무엇을 의미합니까?

**다음 장으로**: 급해서 운영에서 바로 고쳤어요. 1초 뒤에 원래대로 돌아갔어요.

### 출처

- 상태의 뜻: [Core Concepts](https://argo-cd.readthedocs.io/en/release-3.2/core_concepts/), 자원마다의 규칙: [Resource Health](https://argo-cd.readthedocs.io/en/release-3.2/operator-manual/health/)
- 울타리: [Projects](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/projects/), 자동일 때 되돌리기: [Automated Sync Semantics](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/auto_sync/)
- 실행한 것: `scripts/42-synced`, `scripts/42-signals`, `scripts/42-project`. 관련 실습 [[IF_검증_기록과_참고자료#^h01|H01]], [[IF_검증_기록과_참고자료#^h03|H03]], [[IF_검증_기록과_참고자료#^h04|H04]]. **증거의 수준**: 진짜 Argo CD 3.2.0과 쿠버네티스 1.35.0(kind)이에요. 여러 클러스터에 배포하기와 SSO 로그인은 **미실행**이에요. 확인한 날 2026-12-25.

---


## 43장. 운영 중 급하게 수정한 값이 왜 원래대로 돌아갔을까? ^if-43

**먼저 알면 좋은 것**: [[IF-6부_클라우드_자원을_코드로_관리한다#^if-23|23장]]의 필드 다툼, [[IF-11부_GitOps와_Argo_CD#^if-40|40장]]의 비교와 동기화 · 이전 [[IF-11부_GitOps와_Argo_CD#^if-42|42장]] · 다음 [[IF-12부_중단을_줄이는_배포와_복구#^if-44|44장]]

### 먼저 답부터

**`selfHeal`이 켜져 있으면 Argo CD가 git과 다른 것을 곧바로 되돌려요. 고장이 아니라 약속이에요. 급한 고침도 git에 적어야 남아요.**

![[if-43-1_세_단추는_저마다_달라요.svg]]

- `automated`는 git이 바뀌면, `selfHeal`은 **클러스터가** 바뀌면 움직여요.
- `prune`은 git에서 사라진 것을 지울지 정해요. 기본은 안 지워요.
- 같은 값을 둘이 고치면 끝없이 다퉈요. 개수는 HPA에게만 줘요.

### 먼저 예상해 보세요

> 밤에 `kubectl edit`으로 이미지를 급한 고침으로 바꿨어요. 장애가 멎는 듯하더니 금세 다시 났어요. 누가 되돌렸을까요?

### 손으로 바꾼 것은 1초 만에 되돌아와요

네 가지를 손으로 바꿔 봤어요.

```text out=scripts/43-heal
손으로 바꾼 것          selfHeal 끔                     selfHeal 켬
개수 2 → 3              20초 뒤에도 그대로 (OutOfSync)  1.8초 만에 되돌아감
이미지를 급한 고침으로  20초 뒤에도 그대로 (OutOfSync)  1.5초 만에 되돌아감
git에 없는 라벨을 더함  20초 뒤에도 그대로 (Synced)     20초 뒤에도 그대로 (Synced)
Service를 지움          20초 뒤에도 그대로 (OutOfSync)  0.5초 만에 되돌아감
```

![[if-43-2_손으로_바꾼_것의_운명.svg]]

예상 문제의 범인은 **Argo CD**예요. 클러스터의 변화를 지켜보다가 git과 다르면 바로 다시 적어요. 이용자에게는 잠깐 나아졌다가 도로 나빠진 것으로 보여요.

끄면 그대로 남지만 `OutOfSync`가 떠요. 그리고 **다음 배포 때** 사라져요. 급한 고침을 잊은 채로요.

git에 없는 라벨은 어느 쪽이든 남아요. Argo CD는 git에 적힌 필드만 자기 것으로 봐요([[IF-11부_GitOps와_Argo_CD#^if-40|40장]]).

### 지우는 단추는 따로 있어요

설정 저장소에서 파일을 지워도 클러스터의 자원은 **남아요.** 지우려면 `prune`을 켜요. 이름에 지문이 붙는 ConfigMap으로 봤어요([[IF-11부_GitOps와_Argo_CD#^if-41|41장]]).

```text out=scripts/43-prune
prune  설정을 두 번 바꾼 뒤 남은 ConfigMap  Argo CD              kubectl rollout undo를 하면
끔     3개                                  OutOfSync / Healthy  켜지는 중이거나 켜짐
켬     1개                                  Synced / Healthy     CreateContainerConfigError
```

끄면 옛 ConfigMap이 쌓이고, 앱은 늘 `OutOfSync`예요. 진짜로 어긋난 날에도 모르고 지나쳐요.

켜면 깨끗해요. 그런데 `kubectl rollout undo`가 **안 돼요.** 옛 Pod의 틀이 가리키는 ConfigMap이 이미 없으니까요. 그래서 되돌리기는 git으로 해요. git이 옛 ConfigMap도 함께 만들어 줘요.

**정확히 말하면** `PruneLast`는 지우는 일을 맨 뒤로 미뤄요. 새 Pod가 건강해진 다음에 옛 것을 지우니, 바뀌는 도중에 옛 Pod가 다시 켜져도 설정을 찾아요. 단추를 켜는 것은 아니에요. `prune`과 함께 적어야 뜻이 있어요.

> [!warning] 지우면 안 되는 것
> DB의 볼륨이나 이름공간에는 `argocd.argoproj.io/sync-options: Prune=false,Delete=false`를 적어 둬요. 파일 하나를 실수로 지운 PR이 자료까지 지우는 일을 막아요.

### 차례가 필요하면 단계로 나눠요

DB의 모양을 먼저 바꾸고 앱을 올려야 할 때가 있어요([[IF-12부_중단을_줄이는_배포와_복구#^if-46|46장]]). 자원에 적은 표시로 앞뒤를 정해요.

```yaml src=43-hook.sh#hook lines=1-7
apiVersion: batch/v1
kind: Job
metadata:
  name: migrate
  annotations:
    argocd.argoproj.io/hook: PreSync                    # 앱을 바꾸기 전에
    argocd.argoproj.io/hook-delete-policy: BeforeHookCreation
```

```text out=scripts/43-hook lines=1-6
동기화를 시작한 뒤  일어난 일
1초                 이행(PreSync)을 켬
6초                 이행이 끝남
7초                 앱을 만듦
25초                앱이 건강해져서 확인(PostSync)을 켬
28초                확인이 끝남
```

`PreSync`가 끝나야 앱을 바꾸고, 앱이 건강해져야 `PostSync`가 돌아요. 여기에 "지도를 물어보기"를 두면 [[IF-11부_GitOps와_Argo_CD#^if-42|42장]]의 다섯째 신호가 배포의 일부가 돼요.

이행이 실패하면 이렇게 돼요.

```text out=scripts/43-hook lines=8-10
[이행이 실패하는 r2를 올리면]
이행을 다시 해 본 횟수 1번 (안 적으면 5번), 동기화 Failed
Argo CD OutOfSync / Missing, 이용자 200 r1 A:B17 AVAILABLE v7
```

앱은 하나도 안 바뀌었어요. 이용자는 옛 버전을 그대로 써요. 자동일 때는 실패하면 **안 적어도 다섯 번** 더 해 봐요. 그래서 이행은 여러 번 돌아도 괜찮게 만들어야 해요([[IF-12부_중단을_줄이는_배포와_복구#^if-46|46장]]).

### 일부러 깨 봐요: 개수의 주인이 둘

git에는 `replicas: 2`, HPA는 적어도 3개를 원해요. `selfHeal`을 켰어요.

```text out=scripts/43-hpa
개수를 적은 곳        60초 동안 바뀐 횟수  마지막 개수  Argo CD
git에 2, HPA에 3부터  7번                  2개          Synced / Healthy
HPA에만               0번                  3개          Synced / Healthy

git에서 그 줄을 지운 순간의 개수: 3 → 1 → 3
```

![[if-43-3_둘이_다투면.svg]]

HPA가 3으로 올리면 Argo CD가 2로 내려요. 그래서 마지막 개수와 상태는 **본 순간에 따라** 달라요. 다시 돌렸을 때는 `3개`, `OutOfSync`였어요. 그때마다 Pod 하나가 켜졌다 꺼져요. 자바는 켜지는 데 CPU를 많이 써서 도리어 더 바빠져요.

**고친 뒤**: git에서 그 줄을 지워 HPA만 주인으로 둬요. 지울 수 없는 차트라면 "이 필드는 견주지 마세요"라고 적어요.

```yaml
spec:
  ignoreDifferences:
    - { group: apps, kind: Deployment, jsonPointers: [ /spec/replicas ] }
  syncPolicy:
    syncOptions: [ RespectIgnoreDifferences=true ]   # 없으면 견줄 때만 빼고, 적을 때는 덮어써요
```

**그래도 남는 위험**: 무시하는 목록이 길어지면 진짜 어긋남도 못 봐요. 필드 하나씩, 왜 무시하는지 적어 둬요.

### 급할 때는 이 차례로 해요

```mermaid
flowchart TD
    A["지금 이용자가 아파요"] --> B{"git으로 고치면<br/>몇 분 걸리나요?"}
    B -->|"기다릴 수 있어요"| C["되돌림 커밋 → 병합 → 확인"]
    B -->|"못 기다려요"| D["자동 맞추기를 끄고<br/>누가 왜 껐는지 적어요"]
    D --> E["손으로 고치고 이용자의 답을 확인"]
    E --> F["같은 내용을 git에 커밋"]
    F --> G["차이가 0인지 보고 다시 켜요"]
```

마지막 두 걸음을 빼먹으면 다음 배포가 고침을 지워요. 끄는 것도 git에 적는 것이 좋아요. Application까지 git이 관리한다면 손으로 끈 것도 되돌아오니까요.

### 무엇을 고를까요

| 환경 | automated | selfHeal | prune | 까닭 |
|---|---|---|---|---|
| 개발 | 켬 | 끔 | 켬 | 손으로 만져 보는 곳이에요 |
| 검증 | 켬 | 켬 | 켬 | 운영과 같은 방식을 미리 겪어요 |
| 운영, 익숙해진 뒤 | 켬 | 켬 | 켬 + 지키는 표시 | git만 보면 운영을 알 수 있어요 |
| 운영, 처음 | 끔 | 끔 | 끔 | 차이를 보고 사람이 눌러요 |

> [!example] 실무에서 만나면
> 값이 자꾸 되돌아가면 **누가 적었는지**부터 봐요. `managedFields`에 이름과 때가 있어요.
> ```bash
> kubectl get deploy ride-api --show-managed-fields -o json \
>   | jq -r '.metadata.managedFields[] | "\(.time) \(.manager) \(.operation)"'
> # git과 다른 것
> argocd app diff APP
> # 언제 어느 커밋을 적었나
> argocd app history APP
> # 급할 때 자동을 끄기. 적어 두고, 다시 켜기
> argocd app set APP --sync-policy none
> ```

### 일곱 질문으로 정리하면

| 질문 | selfHeal, prune, 단계 |
|---|---|
| **왜 필요한가** | 손으로 바꾼 것과 지운 파일이 쌓이면 git이 거짓말이 돼서 |
| **푸는 문제** | 어긋남, 남은 찌꺼기, 순서가 틀린 배포 |
| **안에서 하는 일** | 클러스터의 변화를 듣고 git과 견줘 다시 적거나 지워요 |
| **없으면 생기는 일** | 운영이 어떤 모습인지 아무도 몰라요 |
| **쓸 때와 안 쓸 때** | 운영에는 켜요. 자료를 담은 자원의 `prune`은 막아요 |
| **대안과 대가** | 사람이 확인하고 누르기. 안전해 보이지만 어긋남이 쌓여요 |
| **고장 나면** | 누가 적었나 → 그 필드의 주인은 누구여야 하나 → git에 적혔나 |

### 스스로 확인하기

**핵심 세 문장**

1. `selfHeal`이 켜지면 손으로 바꾼 것은 곧바로 되돌아가요.
2. `prune`을 켜면 되돌리기는 git으로만 해요.
3. 필드 하나의 주인은 하나예요. 개수는 HPA에게 줘요.

**직접 풀어 보기**: `selfHeal`은 켜고 `prune`은 껐어요. 누군가 Service 파일을 git에서 지웠고, 다른 누군가 운영의 Service를 손으로 지웠어요. 각각 어떻게 될까요? 이어서 [[IF_연습문제#^ex-43|연습문제 43]]. 해설은 [[IF_연습문제_해설#^sol-43|해설 43]].

**면접 질문**: "GitOps 환경에서 긴급 핫픽스를 어떻게 처리하시겠습니까?" [[IF_면접_질문#^iv-43|면접 질문 43]]

- 꼬리 질문: HPA와 Argo CD가 replicas를 두고 충돌하면 어떻게 해결합니까?

**다음 장으로**: 새 버전이 적용됐어요. 옛 Pod와 새 Pod는 몇 개씩, 얼마 동안 함께 돌까요?

### 출처

- 되돌리기와 지우기: [Automated Sync Policy](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/auto_sync/), [Sync Options](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/sync-options/), 차례: [Sync Phases and Waves](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/sync-waves/), 무시하기: [Diff Customization](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/diffing/)
- 필드의 주인: [Server-Side Apply](https://kubernetes.io/docs/reference/using-api/server-side-apply/)
- 실행한 것: `scripts/43-heal`, `scripts/43-prune`, `scripts/43-hook`, `scripts/43-hpa`. 관련 실습 [[IF_검증_기록과_참고자료#^h05|H05]]. **증거의 수준**: 진짜 Argo CD 3.2.0과 쿠버네티스 1.35.0(kind)이에요. HPA는 CPU가 아니라 최소 개수로 3개를 원하게 했어요. ApplicationSet과 알림은 **미실행**이에요. 확인한 날 2026-12-25.

---

