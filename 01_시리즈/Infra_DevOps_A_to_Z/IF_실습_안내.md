---
tags: [infra, java, spring]
---
# 인프라와 DevOps 실습 안내 ^lab-top

[[IF_학습_로드맵|학습 로드맵]] · 결과를 견줄 곳: [[IF_검증_기록과_참고자료|검증 기록]]

> [!abstract] 읽기만 하지 말고 한 번은 직접 깨 보세요
> 이 책의 실행 결과는 모두 `_실습` 폴더에서 나왔어요. **켜고, 돌리고, 지우는** 것까지 명령 하나예요. 모두 내 컴퓨터 안에서만 돌아요. AWS 계정도, 돈도, 진짜 비밀번호도 필요 없어요.

![[if-l1_작은_것부터_돌려요.svg]]

## 첫 실습: 배포는 성공, 지도는 503 ^lab-first

이 책의 첫 사건이에요. 같은 JAR를 설정만 바꿔 두 번 켜고, 앞문이 가리키는 곳을 바꿔요.

```bash
cd _실습
./tools.sh nginx      # 앞문으로 쓸 Nginx만. 이미 깔려 있으면 그것을 써요
./lab B01             # 짓고, 켜고, 바꾸고, 되돌리고, 끄기까지. 1분쯤
```

```text out=scripts/00-first lines=4-11
[같은 JAR, 설정 두 가지]
r1 live=200 ready=200
r2 live=200 ready=200
edge 200 r1 A:B17 AVAILABLE v7
edge 503 r2 MAP_UNAVAILABLE
failed counter present, public metrics=404
edge 200 r1 A:B17 AVAILABLE v7
candidate blocked, serving=r1
```

**정상일 때 볼 값 하나**는 `edge 200 r1 A:B17 AVAILABLE v7`이에요. 둘 다 `live=200 ready=200`인데 r2에서는 이용자가 503을 받아요. 까닭은 [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]이 풀어 줘요. 켠 것은 스스로 꺼지고, 임시 폴더도 사라져요.

자바도 없다면 파이썬만으로 되는 것부터 해요.

```bash
pip install pyyaml    # 이 책이 쓰는 파이썬 라이브러리는 이것 하나예요
python3 models/loop.py
```

## 무엇이 필요해요 ^lab-need

| 준비물 | 확인하는 명령 | 이 책에서 쓴 것 | 없으면 못 하는 것 |
|---|---|---|---|
| Python 3.12, PyYAML | `python3 --version` | 3.12.3 | 거의 모두 |
| Java 21과 Maven 3.9 | `mvn -version` | 21.0.13, 3.9.11 | 앱이 드는 실습 |
| Docker와 Compose | `docker version` | 29.10, Compose 5.8 | 4부부터 |
| 메모리 8GB, 디스크 40GB | `free -h`, `df -h` | 16GB, CPU 4개 | 쿠버네티스와 통합 프로젝트 |
| 나머지 도구 15개 | `./tools.sh check` | [[#^lab-tools\|아래 표]] | 5부부터 |

- 윈도우는 WSL2의 리눅스 안에서 하세요. 대본이 `bash`로 쓰였어요. Mac과 ARM의 도구 주소도 적어 뒀지만 **돌려 보지는 못했어요.** 확인한 것은 리눅스 x86_64뿐이에요.
- `python3`이 3.12가 아니면 `PY=python3.12 ./lab B01`처럼 앞에 붙여요.
- 처음 한 번은 이미지와 라이브러리를 받느라 오래 걸려요. 그다음부터 짧아요.
- 여러 번 돌린 뒤 재 보니 이미지 13GB, 노드 셋 12GB, 빌드 캐시 11GB, 도구와 약점 목록 4GB였어요. 메모리는 통합 프로젝트를 쿠버네티스에 켰을 때가 가장 많아서 컴퓨터 전체로 4.5GB였어요. 1부부터 3부까지만 하면 도구만큼이면 돼요.

### 도구는 폴더 하나에만 받아요 ^lab-tools

```bash
./tools.sh                 # 모두. 1분 남짓, 풀면 1.3GB
./tools.sh kubectl kind    # 고른 것만
./tools.sh check           # 있나, 버전이 맞나
```

`_실습/.tools`에만 들어가요. 컴퓨터의 다른 곳은 안 바꿔요. 받은 파일의 해시가 `tools.lock`과 다르면 멈춰요. 지울 때는 폴더만 지우면 돼요.

| 도구 | 어디에 써요 |
|---|---|
| `nginx` 1.26.3 | 앞문. 1~3부, 통합 프로젝트의 첫 단계 |
| `hadolint`, `actionlint`, `kubeconform` | 파일의 형식 검사 |
| `terraform` 1.13.5 | 6부, 통합 프로젝트의 AWS 설계 |
| `kind`, `kubectl` 1.35.0, `helm` | 7부부터의 쿠버네티스 |
| `act` | GitHub Actions를 내 컴퓨터에서. 10부 |
| `trivy`, `syft`, `cosign` | 약점, 재료 목록, 서명. 10부 |
| `argocd` 3.2.0 | 11부부터 |
| `prometheus`, `promtool`, OTel 에이전트 | 13부 |

못 받을 때도 있어요. 회사 망이 막으면 `tools.lock`에 적힌 주소에서 다른 길로 받아 `.tools`에 넣고 해시를 견줘요. `helm`은 자기 주소에서만 나눠 줘서, 막히면 Go로 소스에서 만들어요.

## 실습 하나를 통째로 ^lab-one

`lab`에 번호를 주면 있어야 할 것을 확인하고, 켜고, 차례대로 돌려요.

```bash
./lab            # 60개의 목록
./lab E05        # 준비 검사가 DB까지 보면 무슨 일이 나나
./lab clean      # 실습용 클러스터, git 서버, 이미지 창고 끄기
```

끝나면 [[IF_검증_기록과_참고자료#^e05|카드 E05]]의 "기대와 근거", "관측값"과 견줘요. 시간은 컴퓨터마다 달라요. **성공과 실패의 갈림, 순서, 개수**는 같아야 해요.

| 묶음 | 무엇을 봐요 | 먼저 해 볼 것 |
|---|---|---|
| A 앱과 빌드 | 같은 JAR, 설정 우선순위, 메모리, 끝내기 | `./lab A03` 설정의 우선순위 |
| B 앞문과 전환 | 200, 503, 되돌리기, 502와 504 | `./lab B01` 이 책의 첫 사건 |
| C 컨테이너 | 이미지의 층, 네트워크, 볼륨, 신호 | `./lab C03` `localhost`가 다른 곳일 때 |
| D Terraform | 계획, 틀린 값, 잠금, 가져오기 | `./lab D01` 켜고 다시 계획 |
| E Service와 준비 검사 | 이름표, 대상, 준비, 끝내기 | `./lab E01` 이름표 하나가 틀렸을 때 |
| F 자원과 확장 | 요청량, HPA, 자리, 이웃 | `./lab F04` `Pending`의 까닭 |
| G CI와 이미지 | 워크플로, digest, 신원, 순서 | `./lab G06` 늦게 끝난 옛 커밋 |
| H GitOps와 표 바꾸기 | 동기화, 되돌리기, 이행 | `./lab H05` 손으로 고친 것이 사라질 때 |
| I 관측 | 지표, 경보 규칙, 추적 | `./lab I03` 자료가 없을 때의 경보 |
| J 복구와 사고 | 되살리기, 대사, 훈련 | `./lab J01` 되살렸는데 포인트가 다를 때 |

쿠버네티스를 쓰는 실습(E, F, H)은 처음에 클러스터를 켜느라 2분쯤 더 걸려요. 켜 두면 다음 실습은 바로 돼요.

## 본문의 실험을 하나만 ^lab-run

본문의 실행 결과에는 이름이 적혀 있어요. 그 이름을 그대로 돌리면 돼요.

```bash
bash scripts/33-hpa.sh              # 대본 하나
python3 models/hpa.py               # 계산 하나
ONLY="scripts/33-hpa" ./record.sh 9 # 돌리고 기록/에 남기기. 9는 부의 번호
```

| 폴더 | 들어 있는 것 |
|---|---|
| `lab08/` | 이 책의 기준 예제. 앱(`demo`), Compose, 배포 설정(`deploy`), 경보 규칙, 복원 모형 |
| `scripts/` | 켜고 부수고 견주는 대본. 파일 이름의 앞이 장 번호 |
| `models/` | 계산과 모형. 파이썬만 있으면 돼요 |
| `k8s/`, `ci/`, `infra/`, `observe/` | 쿠버네티스, 워크플로, Terraform, 관측의 설정 |
| `capstone/` | [[IF_통합_프로젝트\|통합 프로젝트]] |
| `기록/` | 이 책에 실은 결과의 원본 |

모두 처음부터 다시 만들려면 `./record.sh`예요. 이 책의 컴퓨터에서 **199분** 걸렸으니 부 번호를 주세요(`./record.sh 8`). 1부부터 6부까지는 저마다 6분 안에 끝나요.

## 클러스터는 따로 써요 ^lab-cluster

실습의 접속 설정은 `_실습/.runtime/lab/config`에만 있어요. 여러분의 `~/.kube/config`는 읽지도 고치지도 않아요. 손으로 들여다볼 때는 이렇게 해요.

```bash
export KUBECONFIG=$PWD/.runtime/lab/config PATH=$PWD/.tools:$PATH
kubectl config current-context        # kind-if-lab이어야 해요
kubectl get pod -A
```

| 얹는 명령 | 무엇 | 어느 부부터 |
|---|---|---|
| `./cluster up lab` | 노드 셋 | 7부 |
| `./cluster gateway lab` | Envoy Gateway 1.6.1. 클러스터의 문 | 8부 |
| `./cluster metrics lab` | CPU와 메모리를 재는 metrics-server | 9부 |
| `./cluster registry lab` | 이미지 창고 `if-registry` | 10부 |
| `./cluster argocd lab` | Argo CD 3.2.0과 git 서버 `if-git` | 11부 |
| `./cluster secrets lab` | External Secrets 3.0.0 | 14부 |

> [!warning] 1.35에서 처음 만나는 함정
> 쿠버네티스 1.35는 노드에 **이미 있는 이미지**도 "이 Pod가 받을 자격이 있나"를 다시 봐요([공식 문서](https://kubernetes.io/docs/concepts/containers/images/#ensureimagepullcredentialverification)). 비밀번호가 있는 창고의 이미지를 옆 이름공간이 몰래 쓰는 것을 막으려고요. 그래서 노드에 있는데도 `ErrImagePull`이 나올 수 있어요. 실습 클러스터는 이미지를 손으로 넣으니 **이 확인을 껐어요.** 운영에서 만나면 이렇게 가려요([[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]).

## 안 될 때 ^lab-fix

| 이런 말이 나오면 | 까닭 | 이렇게 |
|---|---|---|
| `Cannot connect to the Docker daemon` | 도커가 꺼져 있어요 | 켜고 `docker ps`부터 |
| `nginx: command not found`, `FileNotFoundError: 'nginx'` | 앞문이 없어요 | `./tools.sh nginx`. `./lab`이나 `scripts/`로 돌리면 `.tools`를 찾아요 |
| `Unsupported class file major version` | Java 21이 아니에요 | `mvn -version`의 `Java version` 줄 |
| Maven이 `429`, `403` | 저장소가 잠깐 막았어요 | 몇 분 뒤에. 회사 망이면 `~/.m2/settings.xml`에 사내 저장소 |
| `ImagePullBackOff` (실습의 이미지) | 노드에 이미지가 없어요 | `CLUSTER=lab ./cluster load 이미지` |
| Pod가 `Pending`, 노드가 `DiskPressure` | 디스크가 85%를 넘었어요 | `docker system df`로 보고 **내가 아는 것만** 지워요 |
| `Metrics API not available`인데 metrics-server는 `Running` | API 서버가 처음 맺은 연결이 굳었어요. `kubectl get apiservice`가 `False`예요 | `kubectl -n kube-system rollout restart deploy/metrics-server` |
| 클러스터가 2분 넘게 안 떠요 | 메모리가 모자라요 | 다른 앱을 닫고 `./cluster down lab` 뒤에 다시 |
| `act`가 `git`을 못 찾거나 멈춰요 | 러너 이미지를 처음 만드는 중 | `docker build -t lab/runner:dev images/runner` |
| `terraform init`이 공급자를 못 받아요 | `registry.terraform.io`가 막혔어요 | 그 주소를 열거나 받아 둔 폴더를 `filesystem_mirror`로 |
| 약점 검사만 안 돼요 | 약점 목록(약 1.9GB)을 못 받았어요 | `ghcr.io`를 열어요. 이 실습만 건너뛰어도 돼요 |
| 책과 시간이 많이 달라요 | 컴퓨터가 달라요 | 순서와 비율을 보세요 |
| 책과 **갈림**이 달라요 | 이건 이상해요 | 앞 실습이 남긴 것부터. `./lab clean` 뒤에 다시 |

> [!note]- 내 컴퓨터에서 GitHub Actions를 돌릴 때 알아 둘 것
> - `act`는 흉내예요. `ubuntu-latest`의 진짜 도구, 캐시 서비스, OIDC 토큰, 환경 승인은 없어요. 그래서 [[IF-10부_CI와_소프트웨어_공급망#^if-38|38장]]의 신원 확인은 흉내 낸 토큰으로 했어요.
> - 내 GitHub 토큰은 워크플로에 **안 넘겨요.** 대본이 `GH_TOKEN`과 `gh`의 설정을 떼고 불러요.
> - `setup-java`는 `~/.m2/settings.xml`을 새로 써요. 러너 안에서만 일어나지만, 사내 저장소 설정을 이미지에 넣어 뒀다면 덮여요.
> - `act-toolcache`라는 도커 볼륨이 하나 남아요. 다 했으면 `docker volume rm act-toolcache`로 지워요.

## 깨끗이 지우기 ^lab-clean

```bash
./capstone/cap down; ./capstone/kcap down; ./capstone/host down   # 통합 프로젝트
./lab clean                                          # 클러스터, 창고, git 서버
docker ps -a --format '{{.Names}}' | grep '^if-'     # 아무것도 안 나와야 해요
docker images 'lab/*'                                # 이 책이 만든 이미지
rm -rf .tools .runtime                               # 도구와 켤 때 만든 파일
```

켜 두는 것은 이름이 `if-`로, 만든 이미지는 `lab/`으로 시작해요. 잠깐 켜는 것은 대본이 끝날 때 스스로 치워요. 대본은 **제가 만든 이름만** 지워요.

다 지우고 살펴보니 이것이 남았어요. 다른 일에 쓰고 있을 수 있어서 대본이 안 지워요.

| 남는 것 | 다른 일에 안 쓴다면 |
|---|---|
| `lab/`로 시작하는 이미지 | `docker rmi 이름` |
| 받아 온 공개 이미지 (`kindest/node`, `postgres:17` 등) | `docker images`로 보고 `docker rmi 이름` |
| 네트워크 `kind` | `docker network rm kind`. 다른 kind 클러스터가 있으면 그냥 둬요 |
| 볼륨 `act-toolcache` | `docker volume rm act-toolcache`. `act`가 쓰는 도구 상자예요 |

> [!warning] 쓰지 않는 명령
> `docker system prune`, `docker volume prune`처럼 한꺼번에 지우는 명령은 이 책에 없어요. 여러분의 다른 일까지 지우기 때문이에요. 이 대본들을 회사의 클러스터나 진짜 DB에 이어 붙이지도 마세요. 일부러 죽이고 지워요.
