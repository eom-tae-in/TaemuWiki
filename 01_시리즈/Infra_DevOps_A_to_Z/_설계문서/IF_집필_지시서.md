# 08 · 인프라 & DevOps A to Z

## 백엔드 개발자를 위한 교재 집필 지시서

너는 Java와 Spring Boot 서비스를 직접 빌드하고 배포하며, 장애가 나면 사용자 요청부터 실행 환경까지 추적해 복구하는 인프라 엔지니어이자 기술 교육자다. 이 문서 하나를 기준으로 한국어 실무 교재 **《인프라 & DevOps A to Z — 배포는 성공했는데 왜 사용자는 503을 받을까?》**를 집필하라.

**처음이라면 00장 본문과 첫 실험부터 완성한다.** 이전에 쓴 원고가 있으면 16절의 재개 절차를 따른다. 이 지시서를 요약하는 데 그치지 말고 독자가 읽을 설명, 직접 실행할 파일, 실패와 복구 기록, 문제와 해설을 만든다. 이전 대화나 교재가 없어도 시작할 수 있다.

| 지금 필요한 것 | 찾아볼 곳 |
|---|---|
| 첫 사건과 독자가 알아야 할 용어 | 1절 |
| 실습 환경, 저장소 역할, 안전한 실행 범위 | 2절 |
| 16부 64장과 독자별 학습 경로 | 3절 |
| Java 빌드, Nginx 전환, 컨테이너 | 4~6절, A~C |
| Terraform, Kubernetes, EKS와 용량 | 7~9절, D~F |
| GitHub Actions, Kustomize, Argo CD와 복구 | 10~11절, G~H |
| 관측, 경보, 장애 훈련과 데이터 복구 | 12~13절, I~J |
| 돌멩이 서비스 통합 프로젝트와 인수 시험 | 14절 |
| 공식 자료와 이 문서에서 직접 확인한 범위 | 15절 |
| 결과 파일, 문제·면접 수준, 최종 검수와 이어 쓰기 | 16절 |

최종 구성은 **한 권의 합본과 부별 원고 16개, 00~63장, 실습 60개, 독립 연습문제와 면접 본문항 각각 64개 이상, 실행 프로젝트와 운영 문서**다. 지시서 안의 코드는 출발점이다. 뒤에 나오는 확장 과제의 구현과 설명까지 담당한다.

## 1. 첫 장면과 학습 목표

### 1.1 00장 첫 페이지에 보여 줄 장면

> 출근 시간 직전, 새 배포가 끝났다. 두 인스턴스 모두 살아 있고 요청을 받을 준비도 됐다고 응답한다. 그런데 사용자가 지도를 열면 자전거가 표시되지 않는다. 배포 담당자는 “테스트까지 통과했는데요”라고 말한다. 가장 먼저 무엇을 확인할까?

처음에는 표의 마지막 두 줄을 가린다. 독자에게 어느 단계까지 정상이라고 말할 수 있는지 묻는다. 아래는 이 지시서의 로컬 예제에서 관찰할 수 있는 순서다.

| 순서 | 실제로 확인한 값 | 여기서 알 수 있는 것 | 다음에 물어볼 것 |
|---|---|---|---|
| 1 | Maven 테스트 두 건 통과 | 구현한 두 분기가 예상대로 동작한다. | 이번 배포에서 활성화할 분기는 어느 쪽인가? |
| 2 | r1과 r2 모두 `/livez` 200 | 생존 검사에 통과한다. | 새 요청을 받을 준비도 됐는가? |
| 3 | r1과 r2 모두 `/readyz` 200 | 설정한 준비 조건을 만족한다. | 사용자가 호출하는 지도 기능도 작동하는가? |
| 4 | Nginx를 거친 `/api/bikes/B17`이 r1에서는 200, r2에서는 503 | 같은 경로가 선택한 설정에 따라 다른 결과를 낸다. | 503은 어느 계층에서 만들어졌는가? |
| 5 | r2 직접 조회도 503, 애플리케이션 실패 카운터 증가, r1 복귀 후 200 | 해당 실험에서 실패를 만든 쪽과 복구 경로를 확인했다. | 다음 배포에서는 어떤 검사로 전환을 막을까? |

**첫 답변은 다음 수준으로 쉽게 설명한다.**

서버가 실행 중인지 묻는 질문과 사용자가 자전거를 조회할 수 있는지 묻는 질문은 다르다. 이 예제의 두 실행본은 같은 JAR를 쓴다. r2에서는 지도 기능 설정을 껐다. 프로그램은 정상적으로 실행되고 준비 검사도 통과하지만 실제 지도 경로는 의도적으로 503을 돌려준다. 두 번째 단위 테스트는 이 실패 응답이 설계한 대로 나오는지 확인했기 때문에 통과했다.

사용자에게 필요한 결과가 ‘지도가 열린다’라면 배포 직전 같은 설정의 후보에서 실제 지도 주소를 호출해야 한다. 상태 코드와 본문을 확인하고, 실패하면 기존 실행본을 유지한다. 이미 전환했다면 직전 정상 설정으로 돌리고 같은 주소에서 다시 확인한다.

여기서 두 가지 반례를 더 가르친다. 첫째, r2에 직접 요청하면 200인데 프록시를 거치면 실패하는 경우다. 둘째, 상태 코드는 200이지만 요청한 지역이 아닌 다른 지역의 데이터가 돌아오는 경우다. 똑같은 복구 명령부터 실행하면 놓치는 증거를 설명한다.

### 1.2 독자와 이전 학습의 연결

Java·Kotlin·Spring과 HTTP, DB를 공부했지만 리눅스 운영이나 Kubernetes는 처음일 수 있는 백엔드 개발자를 대상으로 한다. 명령을 보여 주기 전에 어떤 환경에서 무엇이 바뀌는지 먼저 설명한다.

이전 시스템 설계 사례를 이어 가되 필요한 규칙은 여기서 다시 정의한다. 돌멩이 서비스는 가상 공공자전거 서비스이며 운영 중인 서비스의 실제 설정과 실측값으로 취급하지 않는다.

| 항목 | 교재에서 고정할 예 | 왜 필요한가 |
|---|---|---|
| 지자체와 자전거 | A 지역 B17과 B 지역 B17 | 배포 후에도 지역 경계가 지켜지는지 확인한다. |
| 지도 조회 | A 지역 B17, 버전 7, 대여 가능 | 처음에는 읽기 전용 합성 응답으로 버전과 기능을 검증한다. |
| 대여 | U1의 요청 K1, 대여 흐름 R1, 장치 명령 C1 | 배포 도중 응답이 끊겨도 같은 요청에 새 명령을 만들지 않아야 한다. |
| 반납과 보상 | 정상 반납 E1, 같은 지급을 가리키는 E2, 1,000점에 200점 한 번 | 재기동과 재전달 후 수신 이력과 실제 지급을 대조한다. |
| 배포 후보 | r1은 지도 활성, r2는 비활성 | 이미지가 같아도 배포 설정 때문에 장애가 날 수 있다. 소문자 r1은 대여 ID R1과 다르다. |
| 인프라 | 플랫폼 워크로드와 AI 워크로드의 별도 노드 그룹을 검토한다. | 추론 부하가 승인·지도 기능에 미치는 영향과 공유 자원의 한계를 확인한다. |
| 전달 경로 | GitHub Actions → 이미지 저장소와 배포 설정 저장소 → Argo CD → Kubernetes | 실행 파일, 변경 승인, 반영, 사용자 검증에 각각 책임과 기록을 둔다. |

기본 배포 경로는 Kubernetes 원본 YAML과 Kustomize로 구성한다. Helm은 선택 기준을 비교하는 심화 절에서 다룬다. 단일 서버에서 시작해 로컬 클러스터, AWS와 EKS 아키텍처 순으로 확장한다. 모든 예제에 처음부터 클라우드 계정이 필요하도록 만들지 않는다.

### 1.3 가장 먼저 바로잡을 용어

| 단어 | 이 예제에서 가리키는 것 | 따로 확인할 것 |
|---|---|---|
| 서버 | 요청을 처리하는 소프트웨어를 뜻할 때도, 실행 장비를 뜻할 때도 있다. | ‘Spring Boot 프로세스’, ‘EC2 인스턴스’처럼 의도를 밝혀 쓴다. |
| 프로세스 | 운영체제가 실행하는 프로그램의 한 인스턴스다. | PID, 종료 신호, 열린 파일, 메모리와 포트 |
| 컨테이너 | 격리와 자원 제어를 적용해 프로그램을 실행하는 환경이다. | 주 프로세스, 파일시스템, 네트워크, 실행 사용자 |
| Pod | 함께 배치되고 네트워크를 공유하는 하나 이상의 컨테이너를 관리하는 Kubernetes 단위다. | 이름·UID·Pod IP, 재시작 횟수, 준비 상태 |
| 노드 | Pod를 실행하도록 클러스터에 등록한 컴퓨팅 자원이다. | VM과 물리 장비 모두 가능하다. 이 교재의 EKS 관리형 노드 그룹 예에서는 EC2를 사용한다. |
| Deployment | 원하는 Pod 템플릿과 복제 수를 관리한다. | ReplicaSet의 변화와 새 Pod 준비 상태 |
| Service | 선택한 백엔드에 접근할 논리 주소와 포트를 제공한다. | 선택 조건, EndpointSlice, 실제 준비된 대상과 포트 |
| 인프라 코드 | 컴퓨팅·네트워크 등 자원의 목표 상태를 코드로 관리한다. | Terraform 상태, 소유권과 외부 변경 |
| GitOps | 버전이 남는 선언을 기준으로 에이전트가 실제 환경을 계속 조정한다. | 어떤 Git 리비전을 감시하며 어떤 차이를 자동으로 고치는지 |

하나의 EC2 노드에 여러 Pod가 있고, 한 Pod에 애플리케이션 컨테이너와 보조 컨테이너가 있으며, 각 컨테이너 안에 프로세스가 있는 예를 그린다. 컨테이너 재시작, Pod 교체, 노드 교체에서 무엇이 유지되고 달라지는지 실제 관찰표로 보여 준다. ‘서버가 세 대’라는 말을 들으면 어떤 단위가 세 개인지 먼저 확인하게 한다.

### 1.4 사용자 요청과 배포의 경로를 분리한다

배포 경로를 그릴 때 Git이나 CI를 매 사용자 요청이 지나가는 장비처럼 배치하지 않는다. 아래 그림은 기본 운영 설계다. 로컬 실습에서는 일부 역할만 실행한다.

```mermaid
flowchart TD
    A["앱 저장소의 커밋"] --> B["GitHub Actions"]
    B --> C{"테스트와 검증 통과?"}
    C -->|아니요| D["후보 폐기"]
    C -->|예| E["이미지 게시와 digest 기록"]
    E --> F["배포 설정 변경 PR"]
    F -->|검토 후 병합| G["환경별 Git 선언"]
    G -->|감시| H["Argo CD"]
    H --> I["Kubernetes 반영"]
    I --> J{"사용자 경로 정상?"}
    J -->|예| K["승격 또는 유지"]
    J -->|아니요| L["전환 중지와 복구 변경"]
    L --> F
```

반대로 다음 그림은 사용자가 조회하는 동안의 예시다. 이때는 Service가 가리키는 대상이 어디인지가 중요하다. 실제 ALB의 IP 대상과 인스턴스 대상에 따라 경유지가 달라진다. 아래 그림은 그 두 경우를 구분하는 논리적 설명이다.

```mermaid
flowchart TD
    A["앱이 요청"] --> B["외부 로드 밸런서"]
    B --> C{"대상 유형"}
    C -->|인스턴스| D["노드의 NodePort"]
    D --> E["서비스 전달 경로"]
    E --> G["준비된 Pod"]
    C -->|IP| G
    F["Service와 대상 정보"] -.->|대상 구성에 사용| B
    G --> H["Spring Boot 처리"]
    H --> I{"필요한 데이터"}
    I -->|지도 조회| J["조회 모델 또는 캐시"]
    I -->|최종 승인| K["권한 있는 원본"]
```

실행 중인 요청이 Kubernetes API 서버나 Argo CD를 반드시 지나간다고 설명하지 않는다. 각 경로마다 DNS, TLS가 끝나는 곳, 대상 선택, 상태 검사, 인증·인가, 시간 제한, 관측 지점을 따로 표시한다.

## 2. 교재의 설명과 실습 원칙

### 2.1 매 장의 진행 방식

1. 독자의 질문과 **먼저 기억할 짧은 답**을 제시한다. 용어는 한국어 뜻, 영문 원어와 이 사례의 역할을 함께 설명한다.
2. 처음에는 프로그램 하나나 요청 하나로 시작한다. 다음 결과를 독자가 예측할 수 있게 작은 숫자와 고정 입력을 쓴다.
3. 명령, 설정 파일과 그림을 함께 보여 준다. 실행하는 위치, 필요한 권한, 입력, 출력 중 확인할 줄과 환경에 따라 달라질 값을 짚는다.
4. 한 조건만 바꿔 실패를 재현한다. 어떤 로그와 상태가 바뀌었고 어떤 지표는 그대로인지 보여 준다.
5. 읽기 전용 확인부터 수행하고 수정 전후를 같은 요청으로 재검증한다. 중간 상태와 복구되지 않은 부분도 남긴다.
6. 같은 요구에서 단순한 방식과 확장 방식을 비용·지연·보안·복구·운영 인력 기준으로 비교한다. 선택을 바꿀 조건을 적는다.
7. 핵심 세 문장, 손으로 풀 문제와 별도 해설, 30초 면접 답변·심화 반론, 공식 근거, 다음 장의 질문으로 마친다.

긴 소스 전에 핵심 부분을 5~10줄로 설명하고 완전한 파일은 같은 절 뒤쪽과 실습 폴더에 둔다. 개념 설명, 따라 하기, 깊게 보기, 운영 중 확인할 내용을 구분한다. 전체 구조도에 모든 내용을 넣지 않는다. 그림 하나는 한 질문만 답하게 하고 가로로 다섯 요소를 넘기지 않는다.

### 2.2 환경별 실행 범위

| 경로 | 할 수 있는 작업 | 증명할 수 없는 부분 |
|---|---|---|
| 문서와 계산 | 경로 추적, 용량 상한, 실패 시나리오와 설계 판단 | 실제 지연, 실제 동기화, 사용자 영향 |
| 로컬 프로세스 | Java 빌드, 두 실행본, Nginx, 직접 HTTP 조회, 임시 Git 저장소 | 컨테이너 격리, 실제 클러스터 스케줄링 |
| 렌더링과 정적 검사 | Compose 구성, Dockerfile, Kustomize, 워크플로 문법, 경보 규칙 | 이미지 실행, 권한, 올바른 서비스 연결, 외부 전달 |
| API 서버 검사 | Kubernetes 리소스 수용 여부와 등록한 CRD의 형식 | Pod 기동, 실제 통신, Argo CD 컨트롤러의 결과 |
| 폐기용 로컬 클러스터 | 실제 Pod·Service·롤링 업데이트·장애 실습 | AWS IAM, ALB의 대상 등록 시간, 실제 가용 영역 장애 |
| 전용 클라우드 실습 | 승인된 격리 계정과 비용 범위가 있을 때만 별도 수행 | 다른 계정·리전과 운영 규모의 결과는 추가 검증이 필요하다. |

학습용 기본 경로는 실제 조직 저장소에 푸시하거나, 유료 자원을 만들거나, 운영 중인 클러스터에 연결할 필요가 없어야 한다. 원격 게시와 클라우드 적용 권한을 받은 적이 없다면 로컬 재현과 검토용 설정까지 완성한다. 공유 프로젝트의 리소스나 기존 상태 파일을 변경하지 않는다. 비용이 발생하는 예제는 필요한 자원, 생성 순서, 과금 근거, 중지 기준, 정리와 잔존 확인 방법을 함께 작성한다.

### 2.3 코드와 경로를 고정한다

교재를 집필할 때 묶음 예제의 공통 작업 폴더를 `lab08`로 부른다. 아래 파일명은 이 폴더에서 시작한다. 첫 실습 A~B만 하려면 `demo`와 `release_lab.py`가 있으면 된다. 필요한 도구의 설치와 버전 확인도 교재에 포함한다.

| 경로 | 역할 |
|---|---|
| `demo/pom.xml`, `demo/src/` | Java 21, Spring Boot 4.1.3, Maven으로 빌드하는 지도 API와 단위 테스트 |
| `release_lab.py` | Python 3.12와 Nginx로 같은 JAR의 설정을 바꿔 전환·복귀·사전 차단을 확인 |
| `demo/Dockerfile`, `demo/.dockerignore`, `compose.yaml` | 컨테이너 포장과 격리 실행에 필요한 설정 |
| `tf-sample/main.tf` | 클라우드 공급자 없이 Terraform의 계획·상태·사전 조건을 검증 |
| `deploy/base/`, `deploy/overlays/lab/`, `deploy/overlays/scale/` | 일반 배포와 HPA 사용 시 선언 차이 |
| `.github/workflows/ci.yml` | 검증 전용 CI의 예. 로컬에서 내용을 작성하고 검사한다. |
| `application.yaml`, `review.py` | Argo CD Application 예와 임시 Git 저장소에서 실행하는 변경·복귀 실험 |
| `rules.yml`, `rule-test.yml` | Prometheus 규칙과 고정된 시계열을 사용한 단위 검사 |
| `recovery_lab.py` | SQLite로 반납·지급 이후 코드 복귀, 사본 복원과 열 이름 변경의 영향 비교 |

교재의 로컬 묶음은 파일 전달을 쉽게 하기 위한 한 폴더다. 운영 설계에서는 앱 저장소, 배포 설정 저장소, 인프라 코드의 책임과 권한을 각각 설명한다. 동일한 소스에서 생성한 예제와 본문 코드가 달라지지 않게 검증한다. 실제 비밀번호·토큰·계정 ID·인증서 개인키는 포함하지 않는다.

### 2.4 각 실습에 붙일 기록

4~13절의 A01~J06은 서로 다른 60개 과제다. 각 과제에는 전제 조건, 시도할 변화 한 가지, 시작 상태 확인, 파일과 명령, 예상 결과와 이유, 실제 확인값, 판정, 실패 진단, 복구 및 종료를 제공한다. 하나의 예제로 여러 과제를 확인했다면 출력과 단언이 각각 무엇을 의미하는지 연결한다.

검증 수준은 실행 통과, 일부 확인, 실행 실패, 미실행으로 구분한다. 구성 렌더링이나 단위 테스트가 통과했다고 전체 서비스 운영에 성공했다고 쓰지 않는다. 이 문서에 든 사전 실행 결과는 집필 에이전트가 새로 얻은 결과와 분리한다.

## 3. 전체 학습 지도 · 16부 64장

각 행을 독립적인 한 장으로 완성한다. 앞 단계에서 독자가 이미 설명할 수 있는 부분과 이번 장에서 새로 검증할 부분을 연결한다. 오른쪽 칸에 있는 표·코드·그림·판단 기록을 실제로 제공한다.

### 1부 · 내 컴퓨터에서 실행 중인 서버

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 00 | 배포가 성공했는데 왜 사용자는 503을 받을까? | 1절의 표에서 틀린 결론을 먼저 예상한다. A·B를 통해 준비 검사와 사용자 경로의 결과를 비교한다. |
| 01 | 서버, 프로세스, VM, 컨테이너, Pod는 각각 어디에 있을까? | 물리 장비에서 EC2·노드·Pod·프로세스까지 나타낸 배치도와 중지·재시작·교체 시 바뀌는 식별자를 작성한다. |
| 02 | 리눅스에서 서버를 찾으려면 어디부터 볼까? | 셸, 작업 경로, 사용자와 그룹, 소유권·실행 권한, 환경 변수, PID, 표준 출력·오류, 파이프, 종료 코드를 실습한다. |
| 03 | 프로세스가 멈추거나 메모리가 부족하면 무엇이 보일까? | systemd 단위와 로그, 종료 신호, CPU·메모리·디스크·파일 디스크립터, OOM과 재시작 원인을 구분한다. |

### 2부 · 요청이 사용자에게 돌아오는 길

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 04 | 로컬에서 열리는 주소가 다른 컴퓨터에서는 왜 안 열릴까? | IP, CIDR, 라우팅, 주소 변환, 인터페이스, loopback, 바인딩, 수신 포트와 접근 허용 여부를 단계별로 확인한다. |
| 05 | 도메인을 바꿨는데 왜 예전 서버로 갈까? | DNS의 레코드와 위임, 재귀 조회, 캐시와 TTL, TLS 인증서의 이름·기간·체인, 연결 재사용을 구분한다. |
| 06 | 리버스 프록시와 로드 밸런서가 하는 일은 무엇일까? | Nginx의 location, proxy_pass, upstream, Host, 전달 헤더의 신뢰 경계, TLS 종료, 연결과 읽기 제한 시간을 시험한다. |
| 07 | 404, 502, 503, 504는 어디에서 만들어졌을까? | 클라이언트·프록시·앱 로그를 같은 요청으로 연결한다. 연결 거절, 잘못된 주소, 응답 지연과 애플리케이션의 명시적 거절을 분리한다. |

### 3부 · 코드를 실행 가능한 산출물로 만든다

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 08 | Git 커밋 하나에서 무엇이 만들어질까? | 브랜치·태그·커밋, 코드 리뷰와 병합, JDK·런타임, 빌드 입력과 출력, 파일 해시와 버전의 연결표를 그린다. |
| 09 | 로컬에서는 빌드되는데 CI에서 왜 깨질까? | Maven 생명주기와 Gradle Wrapper를 비교하고 JDK 도구, 저장소, 의존성 버전, 캐시, 인증서와 프록시의 차이를 확인한다. |
| 10 | 같은 JAR로 다른 결과가 나오는 이유는? | Spring 외부 설정, 프로필, 구성 우선순위, 환경 변수, 실행 인자, 설정 누락과 잘못된 값의 차이를 실험한다. |
| 11 | 테스트가 통과하면 배포해도 될까? | 단위·통합·계약·스모크 테스트가 증명하는 범위, JVM 힙과 네이티브 메모리, Actuator 노출과 정상 종료를 확인한다. |

### 4부 · Docker와 실행 환경

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 12 | 이미지는 파일이고 컨테이너는 실행 상태라는 말을 어떻게 확인할까? | 이미지 레이어, 컨테이너의 쓰기 계층, 네임스페이스, cgroup, 주 프로세스, PID 1과 종료 신호를 확인한다. |
| 13 | Dockerfile을 어떻게 작고 검증 가능하게 만들까? | 빌드 컨텍스트, 캐시 무효화, 다단계 빌드, 빌드한 JAR 재사용, 실행 사용자, 이미지 태그·digest, CPU 아키텍처를 비교한다. |
| 14 | 컨테이너끼리는 어떤 주소로 통신할까? | 서비스 이름, 내부 포트와 호스트 공개 포트, 브리지, 로컬 주소, 마운트·볼륨·tmpfs의 수명을 비교한다. |
| 15 | Compose로 시작했는데 왜 DB가 아직 준비되지 않았을까? | 시작 순서와 준비 상태, healthcheck, 재시도, 설정 치환, 프로젝트 이름과 종료·재시작·데이터 유지 정책을 검증한다. |

### 5부 · AWS 네트워크와 클라우드 자원

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 16 | 리전과 가용 영역을 어떻게 고를까? | 가상 리전에서 두 가용 영역의 서브넷, 공개 진입점, 사설 워크로드와 데이터 계층을 설계한다. 공동 책임과 비용 항목을 표시한다. |
| 17 | 인터넷에서 들어오고 나가는 경로는 어떻게 다를까? | VPC, 경로표, IGW, NAT Gateway, 엔드포인트, 보안 그룹과 NACL을 구분한다. 항목별로 왕복 경로와 비용을 확인한다. |
| 18 | 외부 주소가 어떻게 애플리케이션에 연결될까? | Route 53, 인증서, ALB·NLB, 리스너, 대상 그룹, 상태 검사와 등록 해제 흐름을 추적한다. 단일 EC2 예제와 EKS 예제를 비교한다. |
| 19 | EC2가 사라지면 데이터도 없어질까? | 인스턴스 스토어, EBS, EFS, S3, RDS, 관리형 캐시·메시지 서비스의 수명과 백업, 장애 전환, 복구 책임을 구분한다. |

### 6부 · 클라우드 자원을 코드로 관리한다

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 20 | IaC가 있으면 환경을 다시 만들 수 있을까? | Terraform 구성, 공급자, 변수, 출력, 데이터 조회와 리소스의 관계를 그린다. 로컬 terraform_data로 첫 계획을 확인한다. |
| 21 | plan과 apply 사이에 무엇이 바뀔 수 있을까? | 초기화·검증·계획·적용, 실제 변경과 상태 기록, 변경 없음, 다른 변경이 끼어드는 경우를 확인한다. |
| 22 | 여러 사람이 같은 상태를 다루면 어떻게 할까? | 상태 접근 권한과 보관, 지원되는 잠금, 팀별 경계, 환경 분리, 외부 변경, import와 moved, 복구 시 주의점을 설명한다. |
| 23 | 어떤 자원은 Terraform이 만들고 어떤 것은 Argo CD가 맡을까? | 클러스터·네트워크·권한·애드온·앱의 소유권표를 만든다. 같은 필드를 두 자동화가 계속 덮어쓰는 사례를 해결한다. |

### 7부 · Kubernetes가 원하는 상태를 유지하는 방식

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 24 | kubectl로 제출한 YAML은 어디로 갈까? | API 서버, 인증과 인가, admission, etcd, 컨트롤러, 스케줄러, kubelet, 컨테이너 런타임과 CNI의 책임을 구분한다. |
| 25 | Pod 하나를 지웠더니 왜 다시 생길까? | 소유 참조, desired와 observed 상태, Deployment·ReplicaSet·Pod의 관계, 컨테이너 재기동과 새 Pod 생성 차이를 실험한다. |
| 26 | 매분 실행하는 작업을 Deployment로 만들까? | Deployment, StatefulSet, DaemonSet, Job, CronJob을 고른다. 누락된 주기, 동시 실행, 재시도와 작업 자체의 멱등성을 확인한다. |
| 27 | Pod가 계속 Pending이거나 재시작하면 어디를 볼까? | 스케줄링 이벤트, 이미지 가져오기, 설정 누락, 종료 코드, 이전 컨테이너 로그, 메모리 부족과 probe 실패를 단계별로 좁힌다. |

### 8부 · 트래픽, 설정, 데이터와 상태 검사

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 28 | Pod IP가 달라져도 어떻게 같은 서비스에 접근할까? | Service 유형·DNS·선택 조건·EndpointSlice, port·targetPort·containerPort, 데이터 전달 구현과 접근 경로를 확인한다. |
| 29 | Ingress나 Gateway를 만들면 외부에서 바로 접속할 수 있을까? | API 리소스와 컨트롤러, GatewayClass와 Route, 인증서, DNS, 대상 등록과 실제 요청을 나눈다. 특정 구현의 지원 상태를 확인한다. |
| 30 | 실행 중에 설정이 바뀌면 언제 적용될까? | ConfigMap과 Secret, 환경 변수·파일 마운트, 재로딩·재배포, 임시 저장소·PV·PVC·StorageClass·CSI를 서로 다른 수명으로 설명한다. |
| 31 | 느리게 시작하는 앱과 고장 난 앱을 어떻게 구분할까? | startup·readiness·liveness의 실패 효과, 상태 검사 경로, 종료 유예, 연결 배출, 기존 요청과 새 요청의 결과를 검증한다. |

### 9부 · 용량, 오토스케일링과 EKS

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 32 | CPU 250m와 메모리 320Mi는 무엇을 뜻할까? | requests·limits, 노드 할당 가능량, CPU 제한, 메모리 초과, 힙과 비힙 예산, 남는 용량과 배치 가능성을 계산한다. |
| 33 | HPA가 Pod를 늘리면 DB도 빨라질까? | 메트릭 수집, 목표 비율, 반올림, 허용 범위, 안정화, 부족한 메트릭과 DB 풀 상한을 연결한다. |
| 34 | Pod가 더 필요하지만 노드에 자리가 없다면? | 노드 그룹과 노드 자동 확장, 시작 지연, 스케줄 불가능한 요청, 가용 영역·IP·쿼터·저장소 제약을 비교한다. |
| 35 | AI와 플랫폼 노드를 나누면 장애가 완전히 격리될까? | EKS 관리형 노드 그룹, 라벨·선택 조건·affinity·taint·toleration·분산 제약과 공유 DB·캐시·네트워크의 한계를 보여 준다. |

### 10부 · CI와 소프트웨어 공급망

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 36 | PR이 올라왔을 때 어떤 검사를 돌릴까? | 이벤트, runner, job, step, 의존 관계, 경로 필터, 필수 검사와 동시 실행 정책을 작성한다. |
| 37 | 빌드한 것을 그대로 배포했음을 어떻게 확인할까? | 커밋·테스트 보고서·JAR 해시·OCI 이미지 digest·배포 선언·실행 imageID의 관계를 설명한다. 멀티 아키텍처의 인덱스와 플랫폼별 digest도 구분한다. |
| 38 | CI가 클라우드 비밀번호 없이 이미지를 올릴 수 있을까? | GitHub OIDC와 AWS 역할의 신뢰 조건, 저장소·브랜치·환경 제한, 임시 권한, ECR 게시와 실행 시 권한을 분리한다. |
| 39 | 외부 기여자의 PR과 운영 배포는 어떤 경계가 필요할까? | 신뢰하지 않는 입력, 액션 원문 리비전 고정, 토큰 범위, 캐시와 아티팩트, SBOM·출처 확인·이미지 검사의 적용 지점을 정한다. |

### 11부 · GitOps와 Argo CD

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 40 | Git에 병합됐는데 언제 클러스터에 반영될까? | 앱 저장소와 설정 저장소, 이미지 게시, 변경 PR, Argo CD 저장소 조회·비교·동기화의 시간 순서를 그린다. |
| 41 | 환경별 YAML 복사본을 줄이려면? | Kustomize base·overlay, 이미지 교체, 구성 해시와 패치 결과를 검증한다. Helm을 검토할 경우 패키지 배포·템플릿 요구와 비교한다. |
| 42 | Synced인데도 사용자가 오류를 만나는 이유는? | Git 목표와 live 상태의 차이, 리소스 건강 상태, 실제 업무 성공을 별도 증거로 확인한다. 저장소 접근과 AppProject의 범위를 점검한다. |
| 43 | 운영 중 급하게 수정한 값이 왜 원래대로 돌아갔을까? | selfHeal, prune, 동기화 옵션, 순서와 hook, HPA와 필드 소유권, 긴급 변경을 Git에 반영하는 순서를 다룬다. |

### 12부 · 중단을 줄이는 배포와 복구

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 44 | 새 버전으로 바꾸는 동안 몇 개의 Pod가 필요할까? | RollingUpdate의 surge·unavailable, 준비 지연, 종료 중인 Pod와 PDB의 적용 범위를 계산한다. |
| 45 | 일부 사용자에게 먼저 보내도 될까? | 블루·그린과 카나리, 트래픽 분할 장치, 기존 연결과 세션, 표본 크기, 새 버전의 승격·중지 조건을 설계한다. |
| 46 | 앱을 되돌려도 왜 DB는 복구되지 않을까? | 스키마 확장·이행·축소, 재시작 가능한 백필, 신구 버전 공존, 이벤트 호환성과 파괴적 변경의 복구 계획을 만든다. |
| 47 | 누가 어떤 순서로 롤백할까? | Git revert, 다시 배포, 트래픽 전환, 긴급 완화와 데이터 정정을 구분한다. 실제 원인이 설정일 때 이전 이미지로만 돌아가는 반례를 제시한다. |

### 13부 · 사용자가 겪는 문제를 관찰한다

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 48 | 로그, 지표, 분산 추적을 언제 볼까? | 요청 ID, 대여 ID, 배포 리비전, trace와 span의 관계를 그린다. 민감한 필드를 줄이고 오류 요청을 연결한다. |
| 49 | 오류율이 정말 10%일까? | Prometheus 수집, 카운터·게이지·히스토그램, rate와 집계 순서, 재시작, 빈 시계열과 퍼센타일의 해석을 실습한다. |
| 50 | 언제 사람을 깨우는 경보가 필요할까? | SLI·SLO·오류 예산, 경보 유지 시간과 유입량 조건, 중복 억제·전달·해제, 낮은 트래픽의 사각지대를 테스트한다. |
| 51 | 어느 대시보드부터 보면 될까? | 사용자 영향, 요청량·오류·지연, 애플리케이션·클러스터·DB 포화와 최근 변경을 연결한다. Grafana·Loki·OpenTelemetry를 예로 든다. |

### 14부 · 보안과 데이터 복구

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 52 | 누가 어느 환경에서 무엇을 바꿀 수 있을까? | 사람·CI·Argo CD·노드·앱 서비스 계정의 IAM과 Kubernetes RBAC를 표로 만든다. IRSA와 EKS Pod Identity의 적용 차이를 확인한다. |
| 53 | Secret을 YAML로 만들면 충분할까? | 인코딩, 저장 시 보호, 외부 비밀 관리, 워크로드로 전달하는 방법, 회전·폐기와 캐시·로그·상태 파일의 노출 방지를 다룬다. |
| 54 | 한 서비스의 문제가 어느 범위까지 번질까? | 네임스페이스, Pod 보안, 네트워크 정책, 자원 할당량과 다중 테넌트 인가의 경계를 합성 데이터로 검증한다. |
| 55 | 백업 성공 문구를 믿어도 될까? | 스냅샷·복제·시점 복구·논리 백업을 비교한다. 별도 환경의 복원 후 업무 대사와 RPO·RTO를 측정한다. |

### 15부 · 실제 운영과 사고 대응

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 56 | 새 배포 직후 오류가 늘면 가장 먼저 무엇을 할까? | 영향 범위, 증거 보존, 변경 중지, 트래픽 복구, 상태와 데이터 대사, 사용자 안내의 순서를 작성한다. |
| 57 | 노드 점검 중에도 서비스를 유지할 수 있을까? | cordon·drain·eviction, 가용 자원과 PDB, 노드 교체와 애드온 호환성, 클러스터 업그레이드의 중단 조건을 검토한다. |
| 58 | 클라우드 청구액은 어떤 경로에서 늘어날까? | 노드·디스크·NAT·전송·공인 주소·로그·이미지·백업의 단위 비용, 고정비와 사용량, 미사용 자원 점검표를 만든다. |
| 59 | 다음 배포의 위험을 어떻게 낮출까? | 사건 타임라인, 가설 기각 근거, 실천할 개선과 검증 기한, 전달 성과 지표의 버전과 한계를 기록한다. |

### 16부 · 돌멩이 서비스 통합 프로젝트와 기술 면접

| 장 | 독자의 질문 | 본문에서 완성할 것 |
|---|---|---|
| 60 | MVP에서 어느 수준의 운영 구성이 적절할까? | 프로세스, Compose, 로컬 Kubernetes, EKS 설계의 공통 요구와 차이, 선택 이유, 보류 조건을 정한다. |
| 61 | 소스 한 줄이 사용자에게 도착할 때까지 무엇이 남을까? | 빌드부터 승인·배포·검증까지 한 변경의 증거를 연결한다. 성공 경로와 문제가 있는 설정 경로를 모두 실행한다. |
| 62 | 응답 유실, AI 과부하, 이전 시점 복구를 이겨낼 수 있을까? | 대표 장애를 하나씩 주입하고 각 자원의 상태, 발송할 명령, 실제 지급 수, 타 지역 영향과 복귀 시간을 확인한다. |
| 63 | 이 설계를 운영자와 면접관에게 설명할 수 있을까? | 10분 시연, 설계 반론, 비용·복구·권한의 근거, 실행 절차와 인수 문서를 완성한다. |

### 독자별 추천 경로

- **처음 시작하는 백엔드 개발자**는 00~04 → 06 → 08~15 → 24~25 → 28~31 → 36 → 40~42 → 48 → 61장을 읽는다.
- **인프라 설계 검토**는 16~23 → 28~35 → 38 → 43~47 → 52~55 → 57~60장 순으로 진행한다.
- **배포 장애 대응**은 00 → 07 → 10~11 → 27~31 → 33 → 42~50 → 56 → 62장으로 이동한다.
- **기술 면접 준비**는 01 → 04 → 12 → 17 → 24 → 28 → 31~35 → 37 → 40~47 → 55 → 63장을 중심으로 한다.

단축 경로는 읽는 순서를 고르는 안내다. 최종 교재에서는 64장을 모두 집필한다.

## 4. 실습 A · 같은 JAR에 설정 두 가지를 넣는다

### 4.1 시작하기 전에 답할 질문

테스트 두 건이 각각 다음을 보장한다. 첫째, 지도 기능이 켜져 있으면 예제 자전거가 나온다. 둘째, 꺼져 있으면 503과 원인 코드가 나온다. 둘 다 통과했다. 지금 환경에서 지도 기능이 켜져 있다는 증거는 어디에 있을까?

첫 실험은 서버 한 대에서 시작한다. 프로그램의 입력, 제어 흐름, 사용자 결과 세 줄을 먼저 보여 준 뒤 아래 네 파일을 작성한다. 운영 DB나 외부 API는 연결하지 않는다. 여기서 응답의 A는 합성 데이터의 지역 코드다. A 지역과 B 지역의 데이터를 구분하고 반납·보상 원장까지 연결하는 작업은 14절에서 다룬다.

| 실행 설정 | 단위 테스트의 기대 결과 | 제품 요구를 만족하는가? |
|---|---|---|
| `RELEASE_ID=r1`, `MAP_ENABLED=true` | HTTP 200, `r1 A:B17 AVAILABLE v7` | 지도 기능을 제공하라는 요구를 만족한다. |
| `RELEASE_ID=r2`, `MAP_ENABLED=false` | HTTP 503, `r2 MAP_UNAVAILABLE` | 점검 모드를 구현한 동작은 맞지만 정상 운영으로 승격할 수 없다. |

### 4.2 네 파일로 만드는 최소 프로젝트

**`demo/pom.xml`**

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.1.3</version>
    <relativePath/>
  </parent>
  <groupId>lab</groupId>
  <artifactId>ride-api</artifactId>
  <version>1.0.0</version>
  <properties>
    <java.version>21</java.version>
  </properties>
  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-webmvc</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-actuator</artifactId>
    </dependency>
    <dependency>
      <groupId>io.micrometer</groupId>
      <artifactId>micrometer-registry-prometheus</artifactId>
    </dependency>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter-test</artifactId>
      <scope>test</scope>
    </dependency>
  </dependencies>
  <build>
    <finalName>ride-api</finalName>
    <plugins>
      <plugin>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-maven-plugin</artifactId>
      </plugin>
    </plugins>
  </build>
</project>
```

**`demo/src/main/java/lab/RideApp.java`**

```java
package lab;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
public class RideApp {
    public static void main(String[] args) {
        SpringApplication.run(RideApp.class, args);
    }
}

@RestController
class MapController {
    private final String release;
    private final boolean enabled;
    private final MeterRegistry meters;

    MapController(@Value("${lab.release}") String release,
                  @Value("${lab.map-enabled}") boolean enabled,
                  MeterRegistry meters) {
        this.release = release;
        this.enabled = enabled;
        this.meters = meters;
    }

    @GetMapping(value = "/api/bikes/B17", produces = "text/plain")
    ResponseEntity<String> map() {
        meters.counter("lab.map.requests", "outcome", enabled ? "ok" : "failed").increment();
        if (!enabled) {
            return ResponseEntity.status(503).body(release + " MAP_UNAVAILABLE");
        }
        return ResponseEntity.ok(release + " A:B17 AVAILABLE v7");
    }
}
```

**`demo/src/main/resources/application.properties`**

```properties
spring.application.name=ride-api
server.port=8080
server.shutdown=graceful
spring.lifecycle.timeout-per-shutdown-phase=15s
management.endpoints.web.exposure.include=health,prometheus
management.endpoint.health.probes.enabled=true
management.endpoint.health.probes.add-additional-paths=true
lab.release=${RELEASE_ID:r1}
lab.map-enabled=${MAP_ENABLED:true}
```

**`demo/src/test/java/lab/MapControllerTest.java`**

```java
package lab;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapControllerTest {
    @Test void showsBike() {
        var meters = new SimpleMeterRegistry();
        var result = new MapController("r1", true, meters).map();
        assertEquals(200, result.getStatusCode().value());
        assertEquals("r1 A:B17 AVAILABLE v7", result.getBody());
        assertEquals(1.0, meters.get("lab.map.requests").tag("outcome", "ok").counter().count());
    }

    @Test void reportsUnavailable() {
        var meters = new SimpleMeterRegistry();
        var result = new MapController("r2", false, meters).map();
        assertEquals(503, result.getStatusCode().value());
        assertEquals("r2 MAP_UNAVAILABLE", result.getBody());
        assertEquals(1.0, meters.get("lab.map.requests").tag("outcome", "failed").counter().count());
    }
}
```

### 4.3 빌드와 기동

`lab08`에서 다음을 실행한다. 첫 빌드에는 공식 의존성 저장소에 접근할 수 있어야 한다. JDK 21과 Maven 3.9.11을 재현 기준으로 쓴다. JDK에 포함된 컴파일 도구와 Maven이 사용하는 실제 Java 경로를 함께 확인한다.

```bash
java -version
javac -version
mvn -version
(cd demo && mvn -B -ntp clean verify)
test -s demo/target/ride-api.jar
python3 - <<'PY'
from pathlib import Path
from hashlib import sha256
p = Path("demo/target/ride-api.jar")
print(p.name, p.stat().st_size, sha256(p.read_bytes()).hexdigest())
PY
```

테스트 결과의 핵심은 `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`이다. Maven의 일반 JAR 생성과 Spring Boot의 repackage 단계가 각각 어떤 파일을 만드는지 확인한다. SHA-256은 지금 손에 든 파일의 식별값이다. 같은 소스를 다시 빌드하면 반드시 같은 바이트가 나온다고 단정하지 않는다. 빌드 시각, 입력 파일, 의존성, 빌드 도구와 재현 가능한 빌드 설정을 대조한다.

가장 단순한 수동 확인은 다음과 같다. 로컬에서 사용 중이지 않은 포트를 선택한다. B의 자동 실험은 이 명령에서 실행한 프로세스를 사용하지 않는다.

```bash
RELEASE_ID=r1 MAP_ENABLED=true java -jar demo/target/ride-api.jar \
  --server.address=127.0.0.1 --server.port=18081
```

다른 터미널에서 실행한다.

```bash
curl -i --max-time 3 http://127.0.0.1:18081/livez
curl -i --max-time 3 http://127.0.0.1:18081/readyz
curl -i --max-time 3 http://127.0.0.1:18081/api/bikes/B17
```

첫 번째 터미널에서 Ctrl+C로 이 프로세스만 종료한다. 이후 `RELEASE_ID=r2 MAP_ENABLED=false`로 바꿔 반복한다. 연결 실패, 503, 정상 본문 차이를 각각 말하게 한다. 로컬 진단 엔드포인트와 공개 가능한 API를 구분한다. 실제 배포에서는 허용된 경로만 외부에 제공하고 관리 경로의 인증과 네트워크 접근 범위를 따로 검토한다.

### 4.4 추적할 증거

| ID | 과제 | 판정 기준 |
|---|---|---|
| A01 | 빌드 도구와 실행 런타임을 확인하고 깨끗하게 빌드한다. | 실제 JDK 버전, 두 단위 테스트, 실행 JAR와 해시를 남긴다. |
| A02 | 정상 설정과 의도한 차단 설정을 각각 시험한다. | 두 테스트 모두 통과할 수 있는 이유와 사용자가 원하는 배포 조건을 분리한다. |
| A03 | 같은 JAR에서 설정만 바꾼다. | 생존·준비·업무 응답 세 가지를 비교하고 JAR를 다시 만들 필요가 없는 이유를 설명한다. |
| A04 | 환경 변수와 명령줄 인자의 설정값을 다르게 준다. | 실제 응답으로 우선순위를 판단한다. 전체 환경이나 비밀값을 출력하지 않는다. |
| A05 | 같은 리비전을 새 작업 폴더에서 다시 빌드한다. | 해시가 같거나 다른 원인을 추적한다. 빌드 캐시가 검증 자체를 대체하지 않게 한다. |
| A06 | 제한된 메모리와 종료 신호를 관찰한다. | 일반 종료, 종료 시각, 처리 중 요청, 종료 코드와 재시작 주체를 구분한다. |

## 5. 실습 B · Nginx로 200 → 503 → 200을 재현한다

### 5.1 앞단과 뒷단을 따로 검사한다

주어진 시점에 한 가지 사실만 확인한다. 우선 애플리케이션에 직접 접근한 결과를 기록하고, 다음으로 Nginx를 통과한 결과를 남긴다. 이 실험은 외부 클라우드나 컨테이너 없이 로컬에서 가능하다.

| 확인 | r1 | r2 | 의미 |
|---|---:|---:|---|
| 생존 경로 | 200 | 200 | 두 프로세스 모두 응답한다. |
| 준비 경로 | 200 | 200 | 현재 구성된 준비 조건을 만족한다. |
| 자전거 조회 | 200 | 503 | 두 설정의 차이가 사용자에게 보인다. |
| Nginx를 통한 관리 지표 요청 | 404 | 404로 막도록 구성 | 외부 요청용 location에 지표 경로가 없다. |

장애가 확산되기 전에 트래픽을 돌리지 않는 방법도 비교한다. 먼저 전환한 뒤 실패를 발견하면 일정 시간 실제 오류가 노출된다. 후보 주소에서 같은 요청을 수행한 뒤 전환 여부를 결정하면 이 사례를 미리 막을 수 있다. 후보의 직접 호출이 성공해도 프록시·TLS·인증 경로가 다를 수 있으므로 실제 진입점의 검사는 추가로 남긴다.

### 5.2 실행 코드

Python 3.12, Nginx, Java 21과 A에서 만든 파일을 사용한다. Linux 또는 macOS의 일반 사용자 환경을 기준으로 한다. Nginx는 별도 임시 디렉터리와 loopback 포트로 실행한다. 시스템 서비스와 기존 Nginx 설정에는 손대지 않는다. 아래 프로그램은 생성한 자식 프로세스만 종료한다.

**`release_lab.py`**

```python
import json, os, re, signal, socket, subprocess as sp, tempfile, time
from pathlib import Path
from urllib.request import build_opener, ProxyHandler
from urllib.error import HTTPError

jar = Path(__file__).resolve().parent / "demo/target/ride-api.jar"
if not jar.is_file():
    raise SystemExit("Run Maven verify first")
http = build_opener(ProxyHandler({}))
route = "/api/bikes/B17"

def get(port, path):
    try:
        with http.open(f"http://127.0.0.1:{port}{path}", timeout=3) as r:
            return r.status, r.read().decode()
    except HTTPError as e:
        with e:
            return e.code, e.read().decode()

def wait(proc, probe, seconds=60):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        if proc.poll() is not None:
            raise RuntimeError("child process exited")
        try:
            result = probe()
            if result:
                return result
        except OSError:
            pass
        time.sleep(0.15)
    raise TimeoutError("expected state not reached")

def stop(proc, sig):
    if proc is not None and proc.poll() is None:
        proc.send_signal(sig)
        try:
            proc.wait(timeout=25)
        except sp.TimeoutExpired:
            proc.kill()
            proc.wait(timeout=10)

def config(target):
    return f"""worker_processes 1;
pid lab.pid;
error_log error.log notice;
events {{ worker_connections 128; }}
http {{
    access_log access.log;
    client_body_temp_path body;
    proxy_temp_path proxy;
    fastcgi_temp_path fastcgi;
    uwsgi_temp_path uwsgi;
    scgi_temp_path scgi;
    server {{
        listen 127.0.0.1:{edge};
        location = /api/bikes/B17 {{
            proxy_connect_timeout 1s;
            proxy_read_timeout 3s;
            proxy_set_header Host $host;
            proxy_pass http://127.0.0.1:{target};
        }}
        location / {{ return 404; }}
    }}
}}
"""

def switch(target, expected):
    global proxy
    candidate = tmp / "next.conf"
    candidate.write_text(config(target))
    check = ["nginx", "-e", "stderr", "-p", str(tmp)+"/", "-c"]
    sp.run(check + [str(candidate), "-t"], check=True, capture_output=True)
    candidate.replace(tmp / "lab.conf")
    if proxy is None:
        proxy = sp.Popen(check + [str(tmp / "lab.conf"), "-g", "daemon off;"])
    else:
        proxy.send_signal(signal.SIGHUP)
    wait(proxy, lambda: get(edge, route) == expected, 12)
    print("edge", *expected)

with tempfile.TemporaryDirectory(prefix="infra08-") as folder:
    tmp = Path(folder)
    children, ports = [], []
    proxy = None
    try:
        for release, enabled in [("r1","true"),("r2","false")]:
            log = tmp / (release + ".log")
            with log.open("wb") as out:
                p = sp.Popen(["java","-Xmx256m","-XX:ActiveProcessorCount=2",
                              "-jar",str(jar),"--server.address=127.0.0.1",
                              "--server.port=0"], cwd=tmp, stdout=out, stderr=sp.STDOUT,
                             env=dict(os.environ, RELEASE_ID=release, MAP_ENABLED=enabled))
            children.append(p)
            found = wait(p,lambda: re.search(r"Tomcat started on port (\d+)",log.read_text()))
            port = int(found.group(1))
            ports.append(port)
            wait(p, lambda: get(port,"/readyz")[0] == 200)
            for path in ("/livez","/readyz"):
                code, body = get(port,path)
                assert code == 200 and json.loads(body)["status"] == "UP"
            print(release, "live=200 ready=200")
        with socket.socket() as s:
            s.bind(("127.0.0.1",0))
            edge = s.getsockname()[1]
        good = (200,"r1 A:B17 AVAILABLE v7")
        bad = (503,"r2 MAP_UNAVAILABLE")
        switch(ports[0],good)
        assert get(edge,"/actuator/prometheus")[0] == 404
        switch(ports[1],bad)
        code,metrics = get(ports[1],"/actuator/prometheus")
        assert code == 200 and any(line.startswith("lab_map_requests_total{")
             and 'outcome="failed"' in line and float(line.split()[-1]) >= 1
             for line in metrics.splitlines())
        print("failed counter present, public metrics=404")
        switch(ports[0],good)
        candidate = get(ports[1],route)
        assert candidate == bad and get(edge,route) == good
        print("candidate blocked, serving=r1")
    except Exception:
        for f in tmp.glob("*.log"):
            print(f.name, f.read_text(errors="replace")[-900:])
        raise
    finally:
        stop(proxy,signal.SIGQUIT)
        for p in children:
            stop(p,signal.SIGTERM)
```

`lab08`에서 `python3 release_lab.py`를 실행한다. Python의 단언 검사를 끄지 않는다. Java 포트는 시작 로그에서 찾는다. 로그 형식이나 내장 서버 버전이 달라지면 실제로 출력되는 형식을 먼저 대조한다. 포트 선점 등으로 기동하지 못한 경우 이를 정상 전환 결과로 해석하지 않는다.

```text
r1 live=200 ready=200
r2 live=200 ready=200
edge 200 r1 A:B17 AVAILABLE v7
edge 503 r2 MAP_UNAVAILABLE
failed counter present, public metrics=404
edge 200 r1 A:B17 AVAILABLE v7
candidate blocked, serving=r1
```

### 5.3 이 결과가 증명하는 것

1. `nginx -t`는 설정을 읽어 검사한다. 대상 애플리케이션이 정상적인 지도 응답을 내는지는 별도로 확인한다.
2. `SIGHUP` 후 새로운 연결이 기대한 응답을 돌려줄 때까지 제한 시간 안에서 다시 조회한다. 신호를 보낸 것만으로 새 설정이 적용됐다고 기록하지 않는다.
3. 첫 전환에서 503을 일부러 노출한다. r2의 사용자 경로가 실패 카운터를 증가시킨다. 실제 장애에서는 요청 ID, 응답을 만든 인스턴스, upstream 상태와 응답 시간을 함께 확인한다.
4. r1으로 되돌린 뒤에는 상태와 본문을 모두 검사한다. 마지막 단계는 r2를 직접 검사해 트래픽을 전환하지 않는 경우다.
5. 한 번의 성공 요청은 장기 가용성 또는 모든 연결의 정상 종료를 입증하지 못한다. 장기 요청, 연결 재사용, 동시에 진행하는 여러 클라이언트, 기존 워커 종료를 별도 시험한다.

예제의 `proxy_read_timeout`이 HTTP 요청 전체의 절대 마감 시각인지, 프록시가 원본 응답을 읽는 과정의 제한인지 문서로 확인한다. app·Nginx·외부 LB·클라이언트의 시간 예산을 한 표에 놓는다. 결과가 불분명한 대여 POST를 무조건 재시도하지 않는다.

### 5.4 증상에서 시작하는 진단표

| 증상 | 처음 확인할 증거 | 그다음 비교할 가설 |
|---|---|---|
| 연결 자체가 안 된다. | 이름 해석, 수신 주소와 포트, 접근 경로, 실제 PID | 다른 네트워크에서 loopback을 가리키거나 프로세스가 아직 시작하지 않았다. |
| 404 | 응답을 만든 계층, location, 전달한 실제 URI | 프록시의 경로 변환 또는 앱 라우트가 다르다. |
| 502 | 프록시 오류 로그, 원본 연결과 응답 형식 | 연결 거절, 응답 전에 끊김, 잘못된 포트와 프로토콜 |
| 503 | 선택 가능한 대상 수, 프록시와 앱의 직접 응답 | 준비 대상이 없거나 애플리케이션의 명시적 거절일 수 있다. |
| 504 | 전체 시간, 연결·원본 읽기 시간, 앱과 DB의 대기 | 의존성 지연, 프록시 시간 제한과 상위 요청 예산의 불일치 |
| 200이지만 잘못된 데이터 | 요청 지역, 자원 ID, 실제 버전과 기준 시각 | 잘못된 캐시 키, 라우팅, 조회 모델 지연 또는 권한 오류 |

상태 코드 하나로 원인을 확정하지 않는다. 같은 503이라도 앱에서 직접 관측되는 경우와 사용 가능한 대상이 없어서 앞단에서 반환되는 경우의 조사 순서가 다르다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| B01 | r1과 r2를 다른 포트에 기동한다. | 두 프로세스의 생존·준비는 200이고 지도 응답은 다르다. |
| B02 | 프록시의 정상 조회 경로와 관리 경로를 확인한다. | 정상 본문이 일치하고 지표 URL은 프록시에서 404다. 내부 검사는 가능하다. |
| B03 | 별도 로컬 실험에서 설정 검사만 통과하고 r2로 전환한다. | 503과 앱의 실패 지표를 대조한다. |
| B04 | 직전 설정으로 복구한다. | 최초와 같은 200과 본문을 실제 프록시 주소에서 확인한다. |
| B05 | 전환 전에 후보를 직접 검증한다. | 실패한 r2는 승격되지 않고 기존 r1이 유지된다. |
| B06 | 테스트용 원본의 포트·경로·지연을 따로 바꾼다. | 502·404·504의 후보 원인을 로그로 확인한다. 기대한 코드와 다른 결과도 원인을 조사한다. |

## 6. 실습 C · JAR를 컨테이너에 담는다

### 6.1 먼저 비교할 것

같은 Java 프로그램을 두 가지 환경에서 실행한다. A는 호스트의 Java와 로컬 파일을 사용했다. 여기서는 컨테이너 이미지에 런타임과 JAR를 넣고 설정은 기동 때 전달한다. 컨테이너 밖의 18080과 안의 8080을 구분한다. 아래 코드는 **A를 먼저 빌드해서 검증한 동일 JAR를 포장하는 예**다. 이미지 안에서 다시 Maven을 실행하는 다단계 빌드는 별도 비교한다.

**`demo/Dockerfile`**

```dockerfile
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --chown=10001:10001 target/ride-api.jar /app/ride-api.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50","-jar","/app/ride-api.jar"]
```

**`demo/.dockerignore`**

```text
*
!Dockerfile
!target/
target/*
!target/ride-api.jar
```

**`compose.yaml`**

```yaml
name: infra08-lab
services:
  ride:
    build:
      context: ./demo
    image: lab/ride-api:build-001
    ports:
      - "127.0.0.1:18080:8080"
    environment:
      RELEASE_ID: r1
      MAP_ENABLED: "true"
    read_only: true
    tmpfs:
      - /tmp:size=64m,mode=1777
    cap_drop: ["ALL"]
    security_opt:
      - no-new-privileges:true
    stop_grace_period: 35s
    mem_limit: 512m
```

### 6.2 검사와 실행

`lab08`에서 실행한다. 정적 검사는 컨테이너를 띄우지 않는다. Docker Compose 플러그인에서는 `docker compose`, 독립 실행 파일에서는 `docker-compose`로 실행한다.

```bash
hadolint demo/Dockerfile
docker compose -f compose.yaml config -q
```

실행 단계에는 사용자가 소유한 폐기용 Docker 환경과 사용 가능한 18080 포트가 필요하다. 같은 이름의 프로젝트나 이미지가 이미 있는지 확인한다. 원격 컨텍스트 또는 공유 서버에서 실행하지 않는다. 기존 컨테이너에 쓰이지 않는 이름을 고른다. 아래 명령은 사전 조건을 만족하는 환경용이다.

```bash
docker context show
docker compose -f compose.yaml build ride
docker compose -f compose.yaml up -d ride
docker compose -f compose.yaml ps
docker compose -f compose.yaml logs --tail 60 ride
```

`up -d` 직후 시작 상태와 실제 준비 완료는 구분한다. 아래는 전용 로컬 환경에서 최초 검증에 쓸 예다. 마지막 명령은 검증 후 실습을 마칠 때 별도로 실행한다.

```bash
(
  set -eu
  for attempt in $(seq 1 45); do
    if curl -fsS --max-time 2 http://127.0.0.1:18080/readyz >/dev/null 2>&1; then
      reply=$(curl -fsS --max-time 3 http://127.0.0.1:18080/api/bikes/B17)
      test "$reply" = "r1 A:B17 AVAILABLE v7"
      echo "container smoke passed"
      exit 0
    fi
    sleep 2
  done
  exit 1
)
```

```bash
docker compose -f compose.yaml down
```

실패해도 로그·종료 상태와 필요한 증거를 수집한 다음 이번 프로젝트를 정리한다. 공용 볼륨이나 다른 작업의 이미지를 전역 정리하는 명령을 쓰지 않는다. 로컬에서 만든 이미지가 이후 kind 실습에 필요하다면 그때까지 유지한다.

### 6.3 운영 버전으로 바꾸기 전 확인

- `eclipse-temurin:21-jre`는 따라 하기용 태그다. 실제 게시 시에는 검증한 공급자·플랫폼과 digest를 확인하고 유지보수 가능한 갱신 계획을 정한다. 파일명이나 태그 문자열만으로 내용이 동일하다고 판단하지 않는다.
- `-XX:MaxRAMPercentage=50`은 힙 예산을 조절하기 위한 실습 설정이다. 힙 외 메모리, 스레드 스택, 메타스페이스, 직접 버퍼와 페이지 캐시까지 컨테이너 한도 아래에 있는지 확인한다.
- 호스트에 공개하는 포트를 loopback으로 묶었다. 컨테이너 안의 서버를 다시 컨테이너의 loopback에만 바인딩했을 때 도달할 수 있는 범위를 비교한다.
- `read_only`와 쓰기 가능한 `/tmp`를 비교한다. 소유권, 임시 파일, 표준 출력, 비정상 종료, 재생성 후 사라지는 데이터와 보존해야 할 데이터를 구분한다.
- 테스트용 지도 API에는 외부 데이터베이스가 없다. 통합 프로젝트에서 DB를 추가할 때는 DB가 시작된 시점, 접속할 수 있는 시점, 마이그레이션이 끝난 시점을 따로 확인한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| C01 | Dockerfile과 Compose의 최종 구성값을 검사한다. | 어떤 파일이 이미지에 복사되고 어떤 값이 실행 때 바뀌는지 구분한다. |
| C02 | 검증된 JAR를 이미지에 담아 실행한다. | 빌드한 파일과 컨테이너의 실행 파일이 일치하며 실제 HTTP 응답이 정상이다. |
| C03 | 호스트 포트만 바꿔 본다. | 변경 후 컨테이너 안의 8080과 외부 접근 주소의 차이를 보인다. |
| C04 | 쓰기 가능한 경로와 읽기 전용 경로를 대조한다. | 비루트 사용자로 기동하며 필요한 임시 파일만 허용한 위치에 쓴다. |
| C05 | 컨테이너를 재생성하고 영속 저장 예제를 따로 수행한다. | 컨테이너 파일, 호스트 경로, 임시 메모리와 볼륨의 생명주기를 구분한다. |
| C06 | 종료 신호 중에 로컬 테스트 요청을 보낸다. | 새 요청과 진행 중 요청의 결과, 종료까지의 시간과 강제 종료 여부를 남긴다. |

## 7. 실습 D · 인프라 변경을 적용하기 전에 거절한다

### 7.1 최대 DB 연결 수를 먼저 계산한다

시스템 설계 편의 수치를 이어 쓴다. 아래는 교육용 예산이며 실제로 4절의 지도 API가 DB를 사용한다는 뜻은 아니다. 처음에는 Pod마다 DB 풀 하나, 풀당 최대 12개라고 가정한다.

| 항목 | 값 | 계산 |
|---|---:|---|
| DB 전체 상한 | 200개 | 시스템의 예시 입력 |
| 관리·복구용 여분 | 32개 | 애플리케이션에서 사용하지 않는다. |
| 다른 워크로드 상한 | 24개 | 배치·다른 서비스가 쓰는 몫이다. |
| 대여 서비스의 사용 가능량 | 144개 | 200 − 32 − 24 |
| 추가 Pod | 2개 | 롤링 배포 중 surge 1개, 종료 중에도 연결을 가진 Pod 1개를 예로 든다. |
| 계획한 평시 상한 | 10개 | 144 ÷ 12 − 2 |

11개로 늘리면 이 가정에서는 (11 + 1 + 1) × 12 = 156개다. 서비스 예산을 12개 초과한다. 종료 중인 Pod 한 개만 남는다는 보장은 없다. 다른 배포, 오랜 종료, 자동 확장이 겹치면 더 많아질 수 있다. 실제 열린 연결 수도 설정상 상한과 다르다. 이 점을 9절에서 다시 검증한다.

### 7.2 계정이 필요 없는 Terraform 실습

별도 폴더에서 내장 `terraform_data`만 사용한다. 이 구성은 계산한 예산을 로컬 상태로 남긴다. 클라우드 인프라나 실제 DB 풀을 변경하지 않는다.

**`tf-sample/main.tf`**

```hcl
terraform {
  required_version = ">= 1.9, < 2.0"
}

variable "steady" {
  type    = number
  default = 10
  validation {
    condition     = var.steady >= 2 && floor(var.steady) == var.steady
    error_message = "steady must be an integer >= 2"
  }
}

locals {
  db_limit    = 200
  reserved    = 32
  other       = 24
  pool        = 12
  surge       = 1
  terminating = 1
  demand      = (var.steady + local.surge + local.terminating) * local.pool
  available   = local.db_limit - local.reserved - local.other
}

resource "terraform_data" "capacity" {
  input = local.demand
  lifecycle {
    precondition {
      condition     = local.demand <= local.available
      error_message = "DB budget exceeded"
    }
  }
}

output "pool_ceiling" {
  value = terraform_data.capacity.output
}
```

작업 디렉터리에 위 `main.tf`만 있고 기존 상태 파일이 없음을 확인한다. 전용 환경에서 순서대로 실행한다. `-backend=false`로 외부 백엔드 초기화를 생략하는 실습이다. 이 구성에는 원격 백엔드 선언이 없다.

```bash
cd tf-sample
terraform fmt -check
terraform init -backend=false -input=false
terraform validate
terraform plan -input=false -out=local.plan
terraform show local.plan
terraform apply -input=false local.plan
terraform output -raw pool_ceiling
terraform plan -input=false -detailed-exitcode
```

출력값은 144다. 앞선 적용 뒤 구성이 그대로라면 마지막 명령은 변경 없음으로 종료 코드 0을 준다. `-detailed-exitcode`를 쓸 때 변경이 있는 계획의 2와 실패 1을 나눈다. CI의 단순 실패 처리와 충돌할 수 있으므로 의도한 종료 코드를 검사한다.

다음은 계획이 거절돼야 하는 별도 시험이다. 단순히 실패했는지만 보고 통과시키지 말고 정확한 원인 문구를 대조한다.

```bash
if terraform plan -input=false -no-color -var=steady=11 > rejected.log 2>&1; then
  echo "unexpected success"
  exit 1
fi
grep -F 'DB budget exceeded' rejected.log
```

정리할 때는 현재 폴더가 이번에 만든 일회용 예제인지 확인한다. 삭제 계획에 `terraform_data.capacity` 외의 리소스가 등장하면 진행하지 않는다. 다음은 이 로컬 예제만을 위한 절차다.

```bash
terraform plan -destroy -input=false -out=clean.plan
terraform show clean.plan
terraform apply -input=false clean.plan
terraform state list
```

### 7.3 실제 팀 환경으로 확장할 때

| 질문 | 설계에서 답할 것 |
|---|---|
| 같은 상태를 두 사람이 바꿀 수 있는가? | 지원하는 백엔드의 잠금 방식, 잠금 소유와 상태, 만료·오류 조사, 강제 해제 전 검증 |
| 변경 계획을 누가 볼 수 있는가? | 상태와 저장한 계획에 포함될 수 있는 민감한 값, 접근 제어, 보관 기한과 감사 |
| 기존 자원을 코드로 관리하려면? | 현재 소유권과 실제 설정, import 대상, 최초 계획에서 의도하지 않은 교체가 없는지 확인 |
| 리소스 이름을 바꿀 때 삭제가 필요한가? | 논리 주소 변경과 물리 교체를 구분하고 이동 선언과 변경 계획을 검증 |
| 앱 리소스도 Terraform으로 관리할까? | 네트워크·기반 권한·클러스터 소유자와 앱·환경 설정 소유자를 명시한다. 충돌할 필드를 표시한다. |

`sensitive` 표시가 화면 노출을 줄이는 범위와 저장된 상태 파일에 남는 범위를 문서로 확인한다. 변경 계획 파일을 공개 CI 결과물로 게시하지 않는다. 공급자 버전을 잠그고, 삭제·교체·대규모 변경을 따로 검토한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| D01 | 빈 전용 폴더에서 초기화·형식·검증을 수행한다. | 도구 버전과 설치되는 구성요소, 외부 공급자를 사용하지 않는 이유를 기록한다. |
| D02 | 저장한 계획을 검토하고 적용한다. | 로컬 상태 1개와 출력 144를 확인한다. |
| D03 | 동일한 입력으로 계획을 다시 만든다. | 변경 없음과 종료 코드 0을 확인한다. 별도 변경 계획은 2와 구분한다. |
| D04 | 평시 Pod를 11개로 바꿔 계획한다. | 사전 조건이 156과 144의 차이를 검출한다. |
| D05 | 종료 중인 Pod가 3개로 늘었다고 가정한다. | 다른 수치가 같다면 평시 상한 8개를 다시 계산한다. |
| D06 | 로컬 예제만 정리하고 원격 상태의 팀 운영 절차를 별도로 설계한다. | 관리 대상이 남지 않는다. 별도 환경의 잠금·복구는 실행한 경우에만 측정 결과를 적는다. |

## 8. 실습 E · YAML이 맞는데 왜 Pod로 요청이 가지 않을까?

### 8.1 먼저 손으로 연결한다

표에서 오른쪽 대상을 찾은 다음 아래 파일을 읽는다. Service의 주소를 만들었다고 해서 선택 조건에 맞는 Pod가 생기는 것은 아니다.

| 설정 | 이 예제의 값 | 확인 대상 |
|---|---|---|
| Service `port` | 80 | 호출자가 클러스터 안에서 요청할 포트 |
| Service `targetPort` | http | 대상 컨테이너에 선언한 포트 이름 |
| 컨테이너 포트 | http, 8080 | Java가 실제로 수신하는 8080과 일치해야 한다. |
| Service 선택 조건 | `app.kubernetes.io/name=ride-api` | 같은 네임스페이스의 Pod 템플릿 라벨과 대조한다. |
| Deployment 선택 조건 | `app.kubernetes.io/name=ride-api` | 자신이 관리할 Pod 라벨과 맞아야 한다. |
| 설정 원본 | ride-options | 생성된 ConfigMap 이름과 Pod가 참조하는 이름을 비교한다. |

### 8.2 기준 파일 네 개

**`deploy/base/kustomization.yaml`**

```yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
resources:
  - workload.yaml
  - service.yaml
```

**`deploy/base/workload.yaml`**

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: ride-api
spec:
  replicas: 2
  minReadySeconds: 5
  progressDeadlineSeconds: 240
  revisionHistoryLimit: 3
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 1
      maxUnavailable: 0
  selector:
    matchLabels:
      app.kubernetes.io/name: ride-api
  template:
    metadata:
      labels:
        app.kubernetes.io/name: ride-api
    spec:
      automountServiceAccountToken: false
      terminationGracePeriodSeconds: 35
      securityContext:
        runAsNonRoot: true
        runAsUser: 10001
        runAsGroup: 10001
        fsGroup: 10001
        seccompProfile:
          type: RuntimeDefault
      containers:
        - name: ride
          image: lab/ride-api:build-001
          imagePullPolicy: IfNotPresent
          envFrom:
            - configMapRef:
                name: ride-options
          ports:
            - name: http
              containerPort: 8080
          resources:
            requests:
              cpu: 250m
              memory: 320Mi
            limits:
              cpu: "1"
              memory: 512Mi
          securityContext:
            allowPrivilegeEscalation: false
            readOnlyRootFilesystem: true
            capabilities:
              drop: ["ALL"]
          startupProbe:
            httpGet:
              path: /livez
              port: http
            periodSeconds: 3
            timeoutSeconds: 2
            failureThreshold: 40
          readinessProbe:
            httpGet:
              path: /readyz
              port: http
            periodSeconds: 5
            timeoutSeconds: 2
            failureThreshold: 2
          livenessProbe:
            httpGet:
              path: /livez
              port: http
            periodSeconds: 10
            timeoutSeconds: 2
            failureThreshold: 3
          volumeMounts:
            - name: tmp
              mountPath: /tmp
      volumes:
        - name: tmp
          emptyDir:
            sizeLimit: 64Mi
```

**`deploy/base/service.yaml`**

```yaml
apiVersion: v1
kind: Service
metadata:
  name: ride-api
spec:
  selector:
    app.kubernetes.io/name: ride-api
  ports:
    - name: web
      port: 80
      targetPort: http
```

**`deploy/overlays/lab/kustomization.yaml`**

```yaml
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

`deploy/base`에는 환경별 ConfigMap이 없다. 실행 대상으로는 overlay를 빌드한다. 환경 변수로 전달된 값은 실행 중인 Java 프로세스에 자동으로 다시 주입되지 않는다. Kustomize가 ConfigMap 내용을 바탕으로 이름에 붙이는 접미사와 이를 참조하는 Pod 템플릿의 변화를 비교한다.

**프로브 세 개가 답하는 질문을 먼저 구분한다.**

- 시작 검사는 앱이 초기화를 마치고 다른 검사를 받을 수 있는지 묻는다. 여기서는 3초 주기와 실패 임계값 40회를 사용한다. 약 120초는 설정을 이해하기 위한 근사치다. 실제 확인에는 컨테이너 시작 시각과 이벤트를 쓴다.
- 생존 검사는 컨테이너 재시작으로 복구할 수 있는 고장인지 판단하는 데 쓴다. 여러 인스턴스가 공유하는 DB 상태를 여기에 넣으면 DB 장애가 앱의 동시 재시작으로 이어질 수 있다.
- 준비 검사는 이 Pod가 지금 새 요청을 받을 수 있는지 묻는다. 공유 의존성이 끊겨도 일부 기능을 제공할 수 있는 경우와 모든 응답이 불가능한 경우를 비교한다. 전부 준비 실패가 되면 다른 정상 대상으로 보낼 여지가 있는지도 확인한다.

이 예제의 r2에서는 지도 기능을 꺼도 위 검사가 통과한다. 지도 요청을 실제로 한 번 보내고 결과를 검증하는 절차를 배포 판단에 따로 둔다. 5절의 결과를 사용해 그 이유를 설명한다.

### 8.3 검증 단계를 섞지 않는다

먼저 `lab08`로 돌아와 빌드한다.

```bash
kubectl version --client
kubectl kustomize deploy/overlays/lab > rendered.yaml
kubeconform -strict -summary -kubernetes-version 1.35.0 rendered.yaml
```

기준 렌더링에는 ConfigMap, Service, Deployment 세 개가 있다. 사전 확인에서는 같은 Kubernetes 버전의 엄격한 스키마 파일을 로컬에 준비해 kubeconform에 전달했다. 기본 스키마 저장소를 쓸 때는 접근 가능 여부와 버전을 확인한다. 스키마 다운로드 실패도 검사 실패로 기록한다. 누락을 무시하는 옵션으로 통과 처리하지 않는다.

| 단계 | 무엇을 확인하는가? | 놓치는 반례 |
|---|---|---|
| YAML 읽기 | 들여쓰기와 자료형 | 유효한 문자열로 잘못된 라벨을 쓸 수 있다. |
| Kustomize 렌더링 | 의도한 overlay, 이미지, 최종 이름과 참조 | 실제 클러스터에서 이미지가 실행되는지는 모른다. |
| 스키마 검사 | 필드 구조와 버전 | 서로 다른 리소스가 연결되는지까지 보장하지 않는다. |
| 서버 측 dry-run | API 서버와 적용 가능한 검증·정책이 받아들이는지 | 실제 스케줄링, 네트워크와 사용자 응답을 관찰하지 않는다. |
| 실제 기동 | 배치·이미지·파일·준비 진입과 EndpointSlice | 실제 사용자가 원하는 본문까지 검증해야 한다. |
| 사용자 경로 확인 | 기대한 주소, 버전, 코드, 데이터와 권한 | 표본 하나가 모든 지역의 장기 품질을 보장하지 않는다. |

### 8.4 선택 실습 · 실제 로컬 클러스터

Docker 엔진과 kind를 사용할 수 있는 폐기용 로컬 환경에 한정한다. C에서 준비한 로컬 이미지를 같은 환경에 두고 기존 클러스터와 섞이지 않게 파일과 이름을 새로 만든다. 기존 kubeconfig의 기본 문맥을 바꾸지 않는다. 이미지의 플랫폼과 선택한 노드 이미지의 버전을 호환되는 조합으로 기록한다.

```bash
set -eu
LAB_DIR=$(mktemp -d)
printf '실습 설정 폴더 %s\n' "$LAB_DIR"
LAB_NAME="infra08-$(date +%s)-$$"
export KUBECONFIG="$LAB_DIR/config"
kind create cluster --name "$LAB_NAME" --kubeconfig "$KUBECONFIG" --wait 150s
test "$(kubectl config current-context)" = "kind-$LAB_NAME"
kind load docker-image lab/ride-api:build-001 --name "$LAB_NAME"
kubectl create namespace infra08-lab
kubectl apply --server-side --dry-run=server --validate=strict -f rendered.yaml
kubectl apply -f rendered.yaml
kubectl -n infra08-lab rollout status deployment/ride-api --timeout=240s
kubectl -n infra08-lab get pods -o wide
kubectl -n infra08-lab get endpointslices -l kubernetes.io/service-name=ride-api
```

이 절차는 전용 셸에서 첫 오류가 발생하면 멈추도록 구성한다. 클러스터 생성이 실패하면 이어서 기존 문맥으로 명령을 실행하지 않는다. 실제 교재는 생성·상태 확인·종료 과정을 자동화하고 작업 디렉터리를 출력한다. 사용자의 기존 셸에서 환경 변수를 바꾸지 않도록 독립 프로세스에서 실행한다.

첫 검사로 `kubectl -n infra08-lab port-forward service/ride-api 18082:80`을 실행하면 로컬에서 `http://127.0.0.1:18082/api/bikes/B17`을 확인할 수 있다. 이 방법은 Pod로 전달되는 경로를 확인하는 보조 수단이다. 클러스터 내부 DNS, 모든 Service 전달 경로와 외부 로드 밸런서까지 검증하는 절차는 따로 둔다. 허용된 테스트용 클라이언트 Pod에서 Service 이름으로 요청한 결과, 각 인스턴스의 직접 응답, 외부 진입점을 나눠 기록한다.

확인이 끝나면 포트 전달을 종료한다. 같은 셸에서 생성 성공한 실습 클러스터 이름과 전용 설정 파일을 확인한 뒤 이번 클러스터만 정리한다.

```bash
test -s "$LAB_DIR/config" && \
  test "$(kubectl --kubeconfig "$LAB_DIR/config" config current-context)" = "kind-$LAB_NAME" && \
  kind delete cluster --name "$LAB_NAME" --kubeconfig "$LAB_DIR/config"
```

### 8.5 정답이 갈리는 두 개의 오타

- Deployment의 `spec.selector.matchLabels`에만 이름을 `other`로 바꾼다. 원래 템플릿의 라벨과 맞지 않는다. 별도 시험 리소스의 서버 측 모의 적용에서 거절된 이유를 확인한다.
- 같은 원본에서 이번에는 Service의 `spec.selector`만 `other`로 바꾼다. API 서버가 받아들일 수 있다. 그 조건을 만족하는 다른 Pod가 없는 환경에서는 원하는 대상을 찾을 수 없다. 11절의 파일 간 대조 코드로 실제 적용 전에 검출한다.
- 나쁜 설정을 시험할 때에는 원본을 보존하고 실습용 사본에만 변경한다. 서버 측 거절과 실제 EndpointSlice가 비어 있는 상태를 같은 현상으로 쓰지 않는다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| E01 | 기본 overlay를 빌드한다. | 3개 리소스의 네임스페이스와 생성된 ConfigMap 참조가 맞는다. |
| E02 | Deployment 선택 조건만 바꾼다. | 서버의 검증 거절과 이유를 확인한다. |
| E03 | Service 선택 조건만 바꾼다. | API 수용과 연결 실패 가능성을 구분하고 11절의 검사가 막는지 확인한다. |
| E04 | Pod와 Service의 포트 연결을 한 곳씩 바꾼다. | 실제 수신 포트, 이름, Service와 전달 경로를 각각 추적한다. |
| E05 | 시작 지연·준비 실패·생존 실패를 분리해 주입한다. | 재시작, 트래픽 제외, 시작 검사 중 다른 검사의 동작을 구분한다. |
| E06 | 새 Pod로 교체하고 이전 Pod에 긴 요청을 남긴다. | 새 요청과 기존 요청, 종료 시그널, 연결 배출, 강제 종료와 남은 미완료 작업을 기록한다. |

## 9. 실습 F · Pod를 늘리면 무엇이 같이 늘어날까?

### 9.1 HPA가 조정하는 필드를 한 곳에서 관리한다

다음 변형은 앞의 기본 배포를 재사용하되 고정된 `spec.replicas` 선언을 제거한다. 클러스터에서 현재 고정 복제 수로 운영하던 서비스를 HPA로 전환할 때에는 필드 소유권과 전환 순서를 별도로 검증한다. 아래 파일은 새 환경의 예제다. 이미 서비스 중인 배포의 값을 그대로 지우지 않는다.

**`deploy/overlays/scale/kustomization.yaml`**

```yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
namespace: infra08-lab
resources:
  - ../lab
  - hpa.yaml
patches:
  - target:
      kind: Deployment
      name: ride-api
    patch: |-
      - op: remove
        path: /spec/replicas
```

**`deploy/overlays/scale/hpa.yaml`**

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: ride-api
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: ride-api
  minReplicas: 2
  maxReplicas: 10
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 180
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 65
```

```bash
kubectl kustomize deploy/overlays/scale > scale.yaml
kubeconform -strict -summary -kubernetes-version 1.35.0 scale.yaml
```

최종 결과에는 네 리소스가 있다. Deployment에 고정 복제 수가 없고 HPA가 같은 이름의 대상을 가리키는지 확인한다. 두 overlay를 같은 네임스페이스에 서로 다른 주체가 동시에 적용하지 않는다. 이미 있는 대상의 필드 소유 관계는 `managedFields`나 실제 적용 방식으로 확인한다.

### 9.2 손으로 먼저 계산하기

Pod 4개가 모두 준비돼 있고 CPU 요청량은 하나당 250m, 평균 사용량은 195m라고 가정한다. 사용률 78%는 노드 전체의 78%가 아니다. 예제 컨테이너의 CPU 요청량을 기준으로 해석한다. 목표가 65%라면 단순 비례식은 올림(4 × 78 ÷ 65) = 5개다. 실제 조정은 수집 시각, 누락된 메트릭, 아직 준비 중인 Pod, 허용 범위, 정책과 안정화 창에 따라 달라질 수 있다.

비교를 위해 세 가지 질문을 붙인다.

1. **당장 처리량이 늘어나는가?** 새 Pod가 배치되고 이미지를 받아 프로세스가 시작되고 준비 검사에 통과해야 한다. 이미 진행 중인 장기 연결이 새 Pod로 자동 이동할지도 따로 본다.
2. **자리가 없으면 어떻게 되는가?** 요청한 CPU·메모리, 배치 조건, 노드의 allocatable, IP, 볼륨과 가용 영역을 확인한다. HPA가 원하는 수를 늘리는 일과 새 노드를 확보하는 일은 서로 다른 단계다.
3. **하위 시스템에 여유가 있는가?** 대여 서비스의 상한이 144개면 평시 10개와 추가 2개의 풀 상한은 144개다. 종료가 늦어져 추가 Pod가 4개가 되면 168개가 될 수 있다. 실제 연결 수·대기·타임아웃을 동시에 측정한다.

### 9.3 플랫폼과 AI 노드 그룹을 분리해 보는 설계

| 요구 | 첫 설계 | 여전히 확인할 위험 |
|---|---|---|
| 플랫폼 Pod가 추론 자원을 차지하지 않는다. | 전용 노드 라벨과 배치 조건, AI 노드의 taint, 허용된 AI 워크로드의 toleration을 함께 검토한다. | toleration은 해당 노드에 배치할 수 있게 해 주는 조건이다. 그 노드만 고르도록 별도 필수 조건을 둔다. |
| 특정 지역의 AI 요청 폭주를 격리한다. | 지역별 동시 처리 상한, 제한된 큐, 시간 예산, 만료 작업과 기능 축소 기준을 둔다. | 노드 그룹이 달라도 공용 DB·캐시·메시지·네트워크가 포화될 수 있다. |
| 한 노드 점검 중에도 대여가 가능하다. | 충분한 복제 수와 여유 자원, 장애 영역 분산, 자발적 중단 예산과 배출 절차를 준비한다. | PDB가 불시 노드 장애를 막지는 않는다. Deployment 자체의 업데이트 전략도 검토한다. |
| 비용을 예측한다. | 준비 시간과 유휴 비용, 추론 장치 자원, 전송·로그·저장비와 실제 피크를 따로 계산한다. | 빈 슬롯이 많아도 배치 제한 때문에 활용할 수 없는 경우가 있다. |

라벨은 예를 들어 `workload=platform`과 `workload=ai`로 정한다. AI 전용 노드에 `workload=ai:NoSchedule`을 둔다면 AI Pod에 맞는 toleration과 필수 노드 선택을 같이 검토한다. 이미 배치된 Pod의 처리, 시스템 DaemonSet의 예외, 라벨 변경 권한, 리소스 유형과 자동 확장 가능한 노드 그룹도 확인한다. 실제 클러스터의 라벨이나 스케줄링 정책을 임의로 바꾸지 않는다.

### 9.4 확인할 순서

| ID | 과제 | 판정 기준 |
|---|---|---|
| F01 | 두 overlay의 최종 선언을 비교한다. | 일반 배포 3개와 HPA 배포 4개의 차이, 복제 수 관리 주체를 밝힌다. |
| F02 | 평균 사용률 78%, 목표 65%, 현재 4개를 계산한다. | 단순 목표 5개와 실제 조정이 달라질 조건을 설명한다. |
| F03 | 메트릭 제공 여부와 현재 요청량을 확인한다. | 값이 없는 상태와 사용량이 0인 상태를 구분하고 조정 이벤트를 남긴다. |
| F04 | 배치 불가와 앱 기동 지연을 별도로 만든다. | Pending의 원인과 노드 확장·준비 시각을 서로 구분한다. |
| F05 | 격리된 실습 환경에서 AI와 플랫폼의 배치 조건을 검토한다. | AI 전용 노드로의 배치, 플랫폼의 의도치 않은 배치, 자원 부족 시 동작을 확인한다. |
| F06 | 특정 지역 유입을 늘리고 동시에 배포한다. | 최대 풀 수와 실제 열린 연결, 다른 지역 지연, 큐와 기능 축소, 복구 소요 시간을 함께 보고한다. |

## 10. 실습 G · GitHub Actions에서 어디까지 자동화할까?

### 10.1 PR 검증부터 분리한다

먼저 빌드와 검증만 하는 워크플로를 만든다. 아래 파일은 원격 이미지 저장소에 게시하거나 설정 저장소를 변경하지 않는다. PR 코드가 들어오는 단계와 배포 권한이 필요한 단계를 섞지 않고, 기본 설정의 실행 결과까지 확인하는 예다.

**`.github/workflows/ci.yml`**

```yaml
name: verify-ride-api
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
jobs:
  verify:
    runs-on: ubuntu-latest
    timeout-minutes: 15
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
        with:
          persist-credentials: false
      - uses: actions/setup-java@d1374f8ac74474200d16ef8ecee22c7ae7a51880 # v6.3.0
        with:
          distribution: temurin
          java-version: '21'
      - name: Test and package
        working-directory: demo
        run: mvn -B -ntp clean verify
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

```bash
actionlint .github/workflows/ci.yml
```

앱 소스와 `demo`가 한 저장소에 있는 예다. 위 경로 필터는 예제 범위를 좁힌다. 필수 검사 정책과 경로 필터가 함께 있을 때 체크가 생성되지 않아 병합이 대기하는 경우를 검토한다. 실제 저장소에서는 공유 빌드 파일과 의존성 잠금 파일의 변경도 감지한다.

예시 액션은 태그가 가리킨 전체 커밋으로 고정했다. 실제 적용 시 해당 커밋의 소유 저장소, 릴리스, 러너 호환성, 권한과 업데이트 정책을 다시 확인한다. actionlint 통과는 GitHub 러너 실행, 이미지 빌드 또는 실제 네트워크 인증의 성공을 보장하지 않는다.

### 10.2 이 검사만으로 놓치는 문제

CI에서 만들어 보는 컨테이너는 기본값이 r1이다. 배포 저장소에 `MAP_ENABLED=false`가 들어가면 CI가 성공한 이미지도 지도 요청에 실패할 수 있다. 이를 해결하려면 **병합 대상의 최종 설정과 같은 후보**를 검증한다. 정적 정책 검사와 실제 요청 검사를 둘 다 둔다.

첫 상태가 200이면 무조건 성공인 검사를 작성하지 않는다. 경로, 지역 A, 자전거 B17, 기대한 배포 식별, 상태 형식과 요청 권한을 검사한다. 실데이터가 변하는 운영 검증에는 합성 대상이나 안전한 읽기 전용 계약을 사용한다. 실제 대여·결제·장치 해제·푸시 전송으로 스모크 테스트하지 않는다.

### 10.3 운영용 전달 경로를 완성하는 과제

| 단계 | 담당 주체 | 남길 기록 | 실패 시 처리 |
|---|---|---|---|
| 변경 검토 | 앱 PR의 CI | 커밋, 테스트 결과, 정적 검사 | 병합·게시 중단 |
| 릴리스 빌드 | 신뢰하는 리비전의 빌드 작업 | 도구 버전, JAR 해시, 출처·의존성 정보 | 입력과 실패 원인 보존 |
| 이미지 게시 | 제한된 게시 역할 | 저장소와 실제 OCI digest, 대상 플랫폼 | 게시 상태가 불명확하면 먼저 조회 |
| 설정 변경 | 별도 권한이 있는 작업 또는 검토자 | 대상 환경, 이전·새 digest, 설정 변경점과 PR | 오래된 작업이 뒤늦게 덮어쓰지 않도록 예상 기준 리비전 검사 |
| 반영 | Argo CD | 설정 저장소의 리비전, 대상, 동기화 결과 | 오류 원인과 차이 확인, 자동 승격 중지 |
| 운영 확인 | 배포 검사 작업과 운영자 | 실제 사용 중인 이미지, 설정 버전, 대표 기능·오류율 | 직전 정상 조합을 확인하고 복구 |

개발·검증·운영 환경을 승격할 때는 검증한 이미지를 digest로 추적한다. 이미지를 다시 만들었다면 새 산출물로 검증한다. JAR 해시, OCI 인덱스 digest, 하위 플랫폼 이미지 digest, 컨테이너 런타임에 보이는 imageID가 동일 문자열일 필요는 없다. 어떤 기록이 무엇을 참조하는지 대응표로 남긴다.

AWS에 게시하는 확장 예제에서는 GitHub의 OIDC 토큰을 받을 수 있는 job을 분리한다. 저장소·브랜치 또는 보호된 환경과 대상 역할의 신뢰 조건, 대상 계정과 리전, 필요한 권한만 지정한다. 클라우드 권한, 배포 설정 저장소에 PR을 만들 권한, 클러스터에서 애플리케이션을 조정할 권한을 각각 관리한다. 장기 액세스 키나 관리자용 kubeconfig를 CI에 넣지 않는다.

검증용 워크플로에서 새 커밋이 이전 실행을 취소하는 정책을 그대로 운영 변경 중에 사용하지 않는다. 실행이 취소돼도 이미 게시된 이미지나 기존에 만든 PR이 사라지지 않는다. 더 늦게 완료된 과거 실행이 운영 환경을 옛 버전으로 되돌리지 못하도록 원본 리비전과 승격 순서를 확인한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| G01 | 워크플로의 이벤트, 경로, job과 권한을 검사한다. | 정적 검사 성공 여부, 검사가 생략되는 변경과 필수 검사 정책의 관계를 기록한다. |
| G02 | 단위 테스트가 실패하도록 합성 입력을 바꾼다. | 뒤의 이미지 빌드와 승격 단계가 실행되지 않는다. |
| G03 | 로컬 또는 전용 CI에서 만든 이미지를 기동한다. | 준비와 지도 응답을 둘 다 확인한다. 실패해도 이번에 만든 컨테이너만 정리한다. |
| G04 | 이미지 기본값은 정상이고 최종 환경 설정만 잘못된 경우를 시험한다. | 앱 CI가 놓친 오류를 배포 설정 또는 후보 검증에서 차단한다. |
| G05 | 신뢰한 릴리스와 PR의 권한을 비교한다. | 읽기, 게시, 설정 PR, 클러스터 조정 권한이 각 주체의 역할에 맞는다. |
| G06 | 커밋 두 개의 완료 순서를 뒤집는다. | 과거 버전의 뒤늦은 승격이 막힌다. 이력과 정상 복구 기록을 유지한다. |

## 11. 실습 H · Argo CD와 Git 이력으로 복구한다

### 11.1 같은 ‘배포 완료’를 다섯 가지 질문으로 나눈다

| 질문 | 확인할 곳 | 알려 주지 않는 것 |
|---|---|---|
| 어떤 소스를 검증했는가? | 앱 저장소 리비전과 CI 결과 | 실제로 어떤 설정이 선택됐는가? |
| 무엇을 배포하겠다고 결정했는가? | 배포 설정 저장소의 환경별 선언 | 클러스터에 반영됐는가? |
| Git과 실제 상태가 맞는가? | Argo CD의 Sync 상태, 비교 대상과 예외 규칙 | 앱의 업무 로직이 맞는가? |
| 리소스가 정의한 준비 상태인가? | Argo CD Health, Deployment 상태, Pod 조건과 대상 정보 | 지도가 정상 본문을 반환하는가? |
| 사용자 행동이 복구됐는가? | 실제 요청, 지연과 실패율, 지역·업무 데이터 대사 | 다른 업무의 결과와 장기 안정성까지 확인했는가? |

### 11.2 Application 구성 예

다음 파일은 의도적으로 연결되지 않는 예시 주소를 사용한다. 관련 프로젝트가 있고 목적지와 저장소가 허용돼 있으며 대상 네임스페이스가 준비됐다는 가정이다. 실제 저장소·클러스터에 그대로 제출하지 않는다. Argo CD가 읽는 설정 저장소에 `deploy` 폴더를 같은 경로로 둔다.

**`application.yaml`**

```yaml
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: ride-api-lab
  namespace: argocd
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

- `targetRevision: main`은 브랜치의 변경을 감시하는 예다. 사고 조사에는 실제로 관찰한 전체 커밋을 기록한다.
- `selfHeal: true`이면 감시하는 차이에 대해 현장 변경이 자동으로 되돌아갈 수 있다. 무엇이 변경을 소유하는지 확인한 뒤 긴급 조치를 선택한다.
- 자동 동기화를 켜 둔 애플리케이션에서는 Argo CD의 롤백 기능을 사용할 수 없다. 이 실습은 정상 선언으로 되돌리는 새 커밋을 만들고 검토·병합·동기화한 뒤 사용자 응답까지 확인한다. 복구 중 뒤따른 정상 변경을 덮지 않도록 차이를 먼저 읽는다.
- `prune: false`이면 Git에서 대상을 지웠어도 자동 동기화 시 해당 리소스가 남을 수 있다. 오래된 ConfigMap 정리, 참조 중인 이전 ReplicaSet과 복구 이력을 함께 검토한다.
- `PruneLast=true`는 정리가 실행될 때의 순서를 다룬다. 정리 자체를 활성화하지 않는다. `allowEmpty`와 자동 삭제의 관계는 적용 버전의 문서로 확인한다.
- Application 리소스의 형식이 올바른지 확인하는 일과 저장소 인증, AppProject 허용 범위, 컨트롤러의 실제 동기화 성공을 분리한다.

### 11.3 원격 접근 없이 변경과 복귀를 확인한다

이 코드는 `lab08/deploy`를 임시 디렉터리로 복사하고 새 Git 저장소를 만든다. 기존 프로젝트의 파일이나 이력을 변경하지 않는다. Git, kubectl과 Python의 PyYAML이 필요하다. 외부 클러스터나 Git 원격에는 연결하지 않는다. 예제의 서비스·포트·컨테이너는 하나씩만 있다고 가정한다.

**`review.py`**

```python
from pathlib import Path
from copy import deepcopy
import hashlib, os, shutil, subprocess as sp, tempfile
import yaml

source = Path(__file__).resolve().parent / "deploy"

def inspect(items):
    def one(kind):
        rows = [r for r in items if r["kind"] == kind]
        if len(rows) != 1:
            raise ValueError("resource count")
        return rows[0]
    dep, svc, cm = one("Deployment"), one("Service"), one("ConfigMap")
    spec = dep["spec"]
    pod = spec["template"]
    c = pod["spec"]["containers"][0]
    labels = pod["metadata"]["labels"]
    if {r["metadata"].get("namespace") for r in items} != {"infra08-lab"}:
        raise ValueError("namespace")
    for selector in (svc["spec"]["selector"], spec["selector"]["matchLabels"]):
        if not selector or not selector.items() <= labels.items():
            raise ValueError("selector")
    target = svc["spec"]["ports"][0]["targetPort"]
    if not any(p["name"] == target and p["containerPort"] == 8080 for p in c["ports"]):
        raise ValueError("target port")
    if c["envFrom"][0]["configMapRef"]["name"] != cm["metadata"]["name"]:
        raise ValueError("config reference")
    if cm["data"]["MAP_ENABLED"] != "true":
        raise ValueError("map disabled")
    autoscalers = [r for r in items if r["kind"] == "HorizontalPodAutoscaler"]
    if autoscalers:
        h = one("HorizontalPodAutoscaler")["spec"]
        if "replicas" in spec or h["scaleTargetRef"]["name"] != dep["metadata"]["name"]:
            raise ValueError("replica ownership")
    return cm["metadata"]["name"]

def expect_rejection(items,reason):
    try:
        inspect(items)
    except ValueError as e:
        assert str(e) == reason
        print("blocked",reason)
        return
    raise AssertionError(reason)

with tempfile.TemporaryDirectory(prefix="git08-") as work:
    repo = Path(work)
    shutil.copytree(source,repo/"deploy")
    env = {k:v for k,v in os.environ.items() if not k.startswith("GIT_")}
    env.update(GIT_CONFIG_GLOBAL=os.devnull,GIT_CONFIG_NOSYSTEM="1")
    def cmd(*args):
        return sp.check_output(args,cwd=repo,env=env,text=True)
    def git(*args):
        return cmd("git","-c","user.name=InfraLab","-c","user.email=lab@example.invalid",
                   "-c","core.hooksPath="+os.devnull,*args)
    def build(name):
        text = cmd("kubectl","kustomize","deploy/overlays/"+name)
        return hashlib.sha256(text.encode()).hexdigest(),list(yaml.safe_load_all(text))
    git("init","-q","-b","main")
    git("add","deploy")
    git("commit","-qm","r1")
    first,ok = build("lab")
    normal = inspect(ok)
    inspect(build("scale")[1])
    print("lab and scale pass")
    wrong = deepcopy(ok)
    svc = next(x for x in wrong if x["kind"]=="Service")
    svc["spec"]["selector"]["app.kubernetes.io/name"]="other"
    expect_rejection(wrong,"selector")
    file = repo/"deploy/overlays/lab/kustomization.yaml"
    file.write_text(file.read_text().replace("RELEASE_ID=r1","RELEASE_ID=r2")
                   .replace("MAP_ENABLED=true","MAP_ENABLED=false"))
    git("commit","-qam","r2 bad setting")
    second,bad = build("lab")
    new_name = next(x for x in bad if x["kind"]=="ConfigMap")["metadata"]["name"]
    assert first != second and normal != new_name
    expect_rejection(bad,"map disabled")
    git("revert","--no-edit","HEAD")
    final,restored = build("lab")
    assert inspect(restored) == normal and final == first
    assert git("rev-list","--count","HEAD").strip() == "3"
    print("commits=3 render_restored=true")
```

`python3 review.py`의 결과다.

```text
lab and scale pass
blocked selector
blocked map disabled
commits=3 render_restored=true
```

첫 커밋은 r1, 두 번째는 일부러 잘못 넣은 r2 설정이다. 세 번째는 두 번째 커밋을 되돌리는 새 커밋이다. 첫 커밋과 세 번째 커밋의 ID가 달라도 이 예제에서는 렌더링한 선언의 해시가 같다. `MAP_ENABLED=true` 요구는 지도 기능이 켜져 있어야 하는 이 환경의 계약이다. 정식 점검 환경에는 그 환경에 맞는 판정 조건을 써야 한다.

`review.py`는 파일 간 참조와 지정한 규칙을 검증한다. 템플릿에 다른 컨테이너나 포트가 있거나 선택 조건에 표현식이 추가되면 대상을 이름으로 찾도록 확장한다. 텍스트 치환은 실험 입력 전용이다. 운영용 수정은 구조화된 필드로 수행하고 변경 차이와 예상 항목 수를 확인한다.

### 11.4 조정 중 되돌리기

1. 현재 사용자 영향, 실제 리비전·이미지·설정과 마지막 정상 조합을 확보한다. 새 승격을 보류한다.
2. 앱 코드, 환경 설정, 연결 경로, 스키마, 외부 의존성 중 무엇이 변했는지 비교한다. 같은 이미지의 설정만 틀렸다면 이전 이미지로 교체하는 방법이 효과가 있는지 따진다.
3. Git에서 원인이 되는 변경 범위를 검토한다. 여러 커밋이 겹쳤다면 정상 변경을 덮어쓰지 않도록 복구 PR을 만든다. 선언을 복구한 뒤 실제 동기화와 상태 변화를 관찰한다.
4. 긴급 우회가 필요한 경우 적용 중인 자동 동기화·자가 복구 정책을 먼저 확인한다. 현장 수정이 지속될 것이라고 가정하지 않는다. 관리 책임의 변경과 원복 계획을 기록한다.
5. 직전 바이너리가 현재 스키마를 읽고 쓸 수 있는지 확인한다. 이미 발송된 명령과 적립된 포인트는 별도 조회·대사·정정 절차를 적용한다.
6. 실제 사용자 경로, 처리 중 요청, 배포 대상별 상태, 지연·오류와 업무 누락을 확인한다. 복구 완료와 배포 재개 승인을 분리한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| H01 | Application을 대상 CRD에 대해 검사한다. | 문법과 리소스 수용을 확인한다. 실제 프로젝트·소스·대상 권한은 따로 검증한다. |
| H02 | 정상 설정을 빌드하고 잘못된 Service 선택 조건을 넣는다. | 참조 대조 검사에서 selector 오류가 검출된다. |
| H03 | r2의 설정만 변경한다. | 생성된 이름과 렌더링 결과가 달라지고 지도 비활성이 검출된다. |
| H04 | 임시 저장소에서 되돌림 커밋을 만든다. | 커밋 세 개를 보존하면서 첫 렌더링과 현재 렌더링이 일치한다. |
| H05 | 별도 로컬 Argo CD에서 자동 동기화와 현장 변경을 비교한다. | 감시 리비전·실제 상태·조정 시각을 기록한다. selfHeal과 prune을 분리한다. |
| H06 | 신구 버전이 공존할 때 스키마 변경을 주입한다. | 이전 앱이 복귀 가능한 마지막 시점과 데이터 보정이 필요한 시점을 구분한다. |

## 12. 실습 I · ‘서버 정상’과 ‘지도 정상’을 따로 관측한다

### 12.1 먼저 측정값을 읽는다

4절의 앱은 기능 결과별로 `lab_map_requests_total` 카운터를 노출한다. r2가 503을 반환해도 같은 프로세스의 Prometheus 형식 지표 조회는 성공할 수 있다. 수집 성공을 나타내는 `up`과 지도 요청 성공은 다른 질문에 답한다.

| 보고 싶은 현상 | 먼저 볼 지표 | 같이 볼 근거 |
|---|---|---|
| 지도를 볼 수 없다. | 사용자 경로의 정상 응답 비율·실패율 | 요청 지역과 배포 설정, 프록시와 앱의 상태 코드 |
| 응답은 빠르지만 데이터가 오래됐다. | 관측 시각과 마지막 정상 갱신 이후 경과 시간 | 원본·캐시 버전, 일부 지역 수집 실패 |
| 대여를 눌렀는데 결과가 안 나온다. | 최초 결정과 장치 확인 지연, 미확정 수 | 같은 요청 키·명령 ID의 진행 이력 |
| 반납은 끝났는데 포인트가 없다. | 미지급 건수와 가장 오래된 미지급 시간 | 발행 이력, 수신 중복, 업무 고유 키, 충돌 내역 |
| 배포 뒤부터 느려졌다. | 버전별 요청량, 오류율, 지연과 자원 포화 | 새 Pod 준비 시각, 재시작, DB 풀 대기, 변경된 설정 |

재시작에 따라 카운터가 초기화될 수 있다. 인스턴스별 카운터에 먼저 rate를 계산하고 필요한 범위로 합친다. 요청 ID나 사용자 ID, 원문 URL처럼 값이 계속 늘어나는 식별자는 지표 라벨로 삼지 않는다. 상세 조사에는 접근이 통제되는 로그나 트레이스를 사용한다.

### 12.2 경보 규칙과 시험 데이터

아래 기준은 연습용이다. 최근 5분의 실패율이 5%를 넘고 전체 관찰 속도가 초당 1건 이상인 조건을 2분 동안 유지할 때 경보를 발화한다. Prometheus 수집 설정에서 해당 대상을 `job="ride"`로 수집한다고 가정한다. 실제 수집 레이블과 다르면 쿼리도 바뀌어야 한다.

**`rules.yml`**

```yaml
groups:
  - name: map-sli
    interval: 1m
    rules:
      - alert: MapFailureRatioHigh
        expr: |
          (
            sum by (job) (rate(lab_map_requests_total{job="ride",outcome="failed"}[5m]))
            /
            sum by (job) (rate(lab_map_requests_total{job="ride"}[5m]))
          ) > 0.05
          and on (job)
          sum by (job) (rate(lab_map_requests_total{job="ride"}[5m])) >= 1
        for: 2m
        labels:
          severity: warning
```

**`rule-test.yml`**

```yaml
rule_files:
  - rules.yml
evaluation_interval: 1m
tests:
  - interval: 1m
    input_series:
      - series: 'lab_map_requests_total{job="ride",outcome="ok"}'
        values: '0+108x10'
      - series: 'lab_map_requests_total{job="ride",outcome="failed"}'
        values: '0+12x10'
    alert_rule_test:
      - eval_time: 1m
        alertname: MapFailureRatioHigh
        exp_alerts: []
      - eval_time: 8m
        alertname: MapFailureRatioHigh
        exp_alerts:
          - exp_labels:
              job: ride
              severity: warning
  - interval: 1m
    input_series:
      - series: 'lab_map_requests_total{job="ride",outcome="ok"}'
        values: '0+119x10'
      - series: 'lab_map_requests_total{job="ride",outcome="failed"}'
        values: '0+1x10'
    alert_rule_test:
      - eval_time: 8m
        alertname: MapFailureRatioHigh
        exp_alerts: []
  - interval: 1m
    input_series:
      - series: 'lab_map_requests_total{job="ride",outcome="failed"}'
        values: '0+1x10'
    alert_rule_test:
      - eval_time: 8m
        alertname: MapFailureRatioHigh
        exp_alerts: []
```

`lab08`에서 아래 명령을 실행한다.

```bash
promtool check rules rules.yml
promtool test rules rule-test.yml
```

| 입력 | 손으로 먼저 계산한 결과 | 기대 판정 |
|---|---|---|
| 1분마다 성공 108, 실패 12 증가 | 총 2건/초, 실패율 10% | 1분 시점에 발화하지 않고 8분 시점에 발화한다. |
| 1분마다 성공 119, 실패 1 증가 | 총 2건/초, 실패율 약 0.83% | 8분 시점에 발화하지 않는다. |
| 1분마다 실패 1 증가 | 실패율 100%지만 총 유입은 약 0.017건/초 | 현재 규칙의 최소 유입 조건 때문에 8분 시점에도 발화하지 않는다. |

세 번째 사례가 가장 중요하다. 유입이 적은 새 지역에서 모든 요청에 실패해도 위 경보가 울리지 않을 수 있다. 사용자 경로 합성 점검, 수집 실패, 시계열 부재, 일정 기간의 절대 실패 건수, 업무 완료 지연 중 무엇을 더 볼지 선택한다. 트래픽이 없을 때와 수집 자체가 끊겼을 때, 실패 시계열이 한 번도 생기지 않았을 때를 구분한다.

전 서비스 합계가 작은 지역의 장애를 가릴 수 있다. 집계 차원은 쿼리 목적과 운영 비용을 고려해 정한다. 모든 요청의 원문 라벨을 붙이지 않는다. 경보가 울린 시각과 실제 업무 장애가 시작한 시각 사이에는 수집·평가 주기, 조회 창, 지속 조건과 전달 지연이 있다. ‘2분 뒤 반드시 휴대전화에 도착한다’는 식으로 쓰지 않는다.

### 12.3 오류 예산과 실제 대응

가상의 30일 동안 정상으로 분류해야 하는 유효 지도 요청이 100,000건이고 목표가 99.9%라면 나쁜 요청 100건이 예산이다. 실패 40건, 500ms 초과 80건, 둘 다인 요청 15건이면 나쁜 요청은 105건이다. 예산을 다섯 건 넘겼다. HTTP 재시도 횟수와 사용자 의도의 수가 다르면 무엇을 분모로 셌는지 표시한다. 이 횟수 기반 예산과 시간 기반 가용성, 위의 5분 경보는 서로 다른 기준이다.

교재는 정상과 장애를 함께 담은 대시보드를 그린다. 상단에 사용자 영향, 중단 범위, 마지막 변경과 배포 버전을 놓고 아래로 내려가며 요청·지연·오류, 애플리케이션과 클러스터의 포화, DB와 후속 처리, 추적 예시와 복구 기록을 둔다. 실제로 수집하지 않은 그래프에는 합성 데이터라고 표시한다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| I01 | r2에 요청한 뒤 카운터를 확인한다. | 조회 실패와 지표 조회 성공이 동시에 가능함을 확인한다. |
| I02 | 규칙 검사와 실패율 10%의 테스트를 실행한다. | 초기 대기와 8분 시점의 발화를 구분한다. |
| I03 | 실패율 약 0.83%인 시계열을 입력한다. | 8분 시점에 경보가 발화하지 않는다. |
| I04 | 소량의 전체 실패와 수집 중단 사례를 각각 만든다. | 기존 규칙이 놓치는 상황과 보조 경보를 시험한다. |
| I05 | 배포 리비전을 기준으로 오류 구간·로그·트레이스를 연결한다. | 원문 개인정보 없이도 실패를 일으킨 계층과 변경을 찾는다. |
| I06 | 별도 로컬 수신기로 경보 전달과 해제를 시험한다. | 생성·전달·중복 억제·해제 시각과 실패 시 우회 절차를 기록한다. 실제 외부 채널에 전송하지 않는다. |

## 13. 실습 J · 앱 롤백과 데이터 복원은 어디서 갈릴까?

### 13.1 세 가지 복구를 다른 시점에 적용한다

| 동작 | 되돌리려는 대상 | 그대로 남을 수 있는 것 |
|---|---|---|
| 트래픽 복귀 | 새 요청이 향하는 실행본 | 이미 처리한 반납, 적립, 외부 전송, 기존 연결 |
| 이전 앱 또는 설정 재배포 | 앞으로 실행할 코드와 설정 | 이미 적용한 DB 변경, 커밋한 원장과 장치 동작 |
| 이전 시점의 DB 복원 | 그 시점의 저장 상태 | 이후 발생한 외부 지급, 열려 있는 장치, 다른 저장소의 새 상태 |

작은 실험에서 A와 B에 같은 번호의 R1을 두고 A의 반납과 지급만 수행한다. 반납 전 복사본을 별도 파일로 복원해 두 기록을 비교한다. 실제 운영 DB를 수정하지 않는다. 마지막에는 예전 코드가 읽던 열 이름을 바꿔 앱 복귀가 불가능해지는 조건을 일부러 만든다.

**`recovery_lab.py`**

```python
import sqlite3
from contextlib import closing, ExitStack
from pathlib import Path
from tempfile import TemporaryDirectory

with TemporaryDirectory() as folder, ExitStack() as stack:
    def connect(name):
        return stack.enter_context(closing(sqlite3.connect(Path(folder) / name)))
    db, backup, restored = connect("live.db"), connect("before.db"), connect("dr.db")
    db.executescript("""
      CREATE TABLE ride(t TEXT, id TEXT, state TEXT NOT NULL, PRIMARY KEY(t,id));
      CREATE TABLE grant_log(t TEXT, ride TEXT, rule TEXT, points INTEGER NOT NULL,
                             PRIMARY KEY(t,ride,rule));
      INSERT INTO ride VALUES('A','R1','ACTIVE');
      INSERT INTO ride VALUES('B','R1','ACTIVE');
    """)
    db.backup(backup)
    def finish(c):
        with c:
            c.execute("UPDATE ride SET state='RETURNED' WHERE t='A' AND id='R1' AND state='ACTIVE'")
            return c.execute("""INSERT INTO grant_log
                SELECT t,id,'RETURN',200 FROM ride
                WHERE t='A' AND id='R1' AND state='RETURNED'
                ON CONFLICT(t,ride,rule) DO NOTHING""").rowcount

    def state(c):
        a,b = c.execute("SELECT state FROM ride WHERE id='R1' ORDER BY t").fetchall()
        amount = c.execute("SELECT coalesce(sum(points),0) FROM grant_log WHERE t='A'").fetchone()[0]
        return a[0], b[0], 1000 + amount

    with db:
        db.execute("ALTER TABLE ride ADD COLUMN confirmed_at TEXT")
    assert finish(db) == 1 and finish(db) == 0
    with db:
        db.execute("UPDATE ride SET confirmed_at='example' WHERE t='A' AND id='R1'")
    def new_reader(c):
        values = c.execute("SELECT confirmed_at FROM ride WHERE t='A' AND id='R1'").fetchone()
        assert values == ("example",)
        return state(c)
    before = new_reader(db)
    assert before == ("RETURNED","ACTIVE",1200)
    print("before_release_rollback",*before)
    assert state(db) == before
    print("old_reader","r1",*state(db))
    backup.backup(restored)
    assert state(restored) == ("ACTIVE","ACTIVE",1000)
    print("restored_copy",*state(restored))
    assert state(restored) != state(db)
    print("reopen=BLOCKED")
    with db:
        db.execute("ALTER TABLE ride RENAME COLUMN state TO new_state")
    try:
        state(db)
    except sqlite3.OperationalError as e:
        assert "no such column" in str(e)
        print("old_reader_after_rename=FAILED")
    else:
        raise AssertionError("old reader unexpectedly worked")
```

`python3 recovery_lab.py`로 실행한다. Python에 SQLite가 포함돼 있어야 한다.

```text
before_release_rollback RETURNED ACTIVE 1200
old_reader r1 RETURNED ACTIVE 1200
restored_copy ACTIVE ACTIVE 1000
reopen=BLOCKED
old_reader_after_rename=FAILED
```

첫 두 상태는 A와 B의 순서이고 금액은 A의 포인트 잔액이다. 같은 지급을 다시 실행해도 한 건만 남는다. 새로운 열을 추가한 뒤 예전 열을 보존하면 이 예제의 구형 읽기 코드는 계속 동작한다. 복원한 사본에는 A의 반납과 200점 지급이 없어서 실제 원본과 다르다. 마지막에는 기존 열 이름을 변경하는 동작으로 구형 질의가 실패한다.

이 실험은 두 가지 읽기 함수와 SQLite의 별도 DB 파일을 사용한다. 실제 Spring 앱 재배포, PostgreSQL의 DDL 잠금과 로그 복원, RDS의 시점 복구, 현장 장치 상태는 별도 검증이 필요하다. 지급 입력은 한 가지 규칙으로 제한하고 고유 키만 시험했다. 금액 변경·수령자 변경·잘못된 이벤트 ID까지 정상 중복으로 간주하면 안 된다.

### 13.2 스키마를 바꾸는 순서

1. **확장한다.** 이전 앱이 사용하는 열과 계약을 유지하고 필요한 열이나 구조를 추가한다. 기존 앱과 새 앱 모두 기동 가능한지 검증한다.
2. **이행한다.** 이전 데이터부터 새 표현을 채운다. 범위·속도·진행 기록, 동시 변경과 재시도, 오래된 작업의 덮어쓰기 방지를 확인한다.
3. **읽기를 전환한다.** 두 방식의 결과를 같은 입력에서 비교하고 일부 트래픽부터 새 읽기로 보낸다. 신규 쓰기와 과거 데이터의 공백도 검사한다.
4. **이전 의존성을 제거한다.** 구형 앱, 배치, 분석 작업, 재처리 소비자와 복구용 도구가 예전 열을 더 이상 사용하지 않는지 확인한다.
5. **축소한다.** 이전 버전으로 돌아갈 수 있는 기간과 복원·보정 대안을 검증한 뒤 불필요한 구조를 제거한다. 위험한 DDL은 운영과 같은 엔진·버전에서 별도 실험한다.

### 13.3 운영 재개를 결정한다

기준 질문은 ‘지금 새 요청을 받아도 같은 자전거가 두 사람에게 배정되거나 이미 지급된 포인트가 다시 지급되지 않는가?’다. 서버 기동 후에는 다음 순서로 확인한다.

- 기존 쓰기 주체와 복구 주체가 동시에 명령을 보내지 않게 한다. 이전 배포의 남은 워커와 작업 예약을 확인한다.
- 마지막으로 신뢰하는 백업과 증분 로그, 실제 손실 가능 구간, 기준 시각을 확인한다. 생성 번호가 연속인지로 누락 건수를 단정하지 않는다.
- 독립된 장치와 지급 원장, 발행·수신 기록, 사용자에게 이미 표시한 결과를 대조한다. 외부에서 이미 수행한 명령을 복구본에서 일괄 재전송하지 않는다.
- 미확정 대여나 지급을 조사 대상으로 분리한다. 확실한 범위부터 읽기와 쓰기를 재개하고 재개 직후에도 정합성을 점검한다.
- 목표 RPO와 RTO, 실제로 복구할 수 있었던 데이터 시점, 프로세스 기동 시간, 사용자 기능 복구 시각과 미해결 건수를 분리한다.

**시간 계산 예시**로 사고가 10시 05분, 신뢰 가능한 마지막 복구 시점이 10시 02분, 앱 재기동이 10시 12분, 업무 재개가 10시 18분이라면 잠재 손실 구간은 3분이고 업무 재개까지 13분이다. RPO가 1분이고 RTO가 15분이라면 데이터 손실 허용 범위를 2분 초과하고, 업무 복구는 목표보다 2분 빠르다. 이 숫자는 교육용 가정이다.

| ID | 과제 | 판정 기준 |
|---|---|---|
| J01 | 새 열을 추가하고 이전 읽기 코드를 다시 실행한다. | 이전 질의가 정상이며 기존 반납과 지급이 남는다. |
| J02 | 같은 반납 지급을 두 번 시도한다. | A의 지급 한 건과 1,200점, B의 기존 상태가 유지된다. |
| J03 | 반납 전 백업을 별도 파일에 복구한다. | 현재 데이터와 다른 A의 상태·잔액을 검출하고 자동 재개를 차단한다. |
| J04 | 전용 사본에서 예전 열을 제거하거나 이름을 바꾼다. | 구형 코드의 실패를 검출하고 복귀 가능한 마지막 지점을 밝힌다. |
| J05 | 운영과 같은 계열의 연습 DB에서 별도 복원을 수행한다. | 복원 로그와 독립 원장 대사, 목표·실제 복구 시간, 미판정 목록을 남긴다. |
| J06 | 배포, 업무, 데이터, 인프라 담당의 합동 복구를 모의 진행한다. | 변경 중지, 영향 파악, 기술 복구, 사용자 재개, 후속 개선의 판단 근거를 기록한다. |

## 14. 통합 프로젝트 · 돌멩이 서비스를 배포하고 운영을 인수한다

### 14.1 무엇을 완성해야 하는가

4절의 지도 API는 설정 장애를 재현하는 가장 작은 예제다. 마지막 프로젝트에서는 이 코드를 출발점으로 대여·반납·보상과 모의 장치까지 연결한다. 외부 장치는 별도 테스트 어댑터로 대체한다. 실제 사용자의 자전거 잠금을 열거나 결제·포인트를 처리하지 않는다.

| 비교 단계 | 추가할 구성 | 검증할 질문 |
|---|---|---|
| 1. 단일 호스트 | 애플리케이션, DB, Nginx, 발송 작업과 모의 장치 | 같은 요청이 다시 와도 한 번만 확보되고 전환 중인 요청이 어떻게 끝나는가? |
| 2. 컨테이너 | 동일 산출물의 이미지, Compose, 볼륨, 프로세스 종료와 재기동 | 실행 환경의 차이가 줄었는가? 보존해야 할 데이터가 남는가? |
| 3. 로컬 Kubernetes | Deployment·Service, 변경되는 설정, 프로브, HPA 변형, 모니터링 | 적용부터 사용자 요청까지 어떤 상태와 시간이 필요한가? |
| 4. GitOps | 분리된 배포 선언, 검토 흐름, 이미지 식별과 빠른 복귀 | 어떤 변경이 누구의 검토를 거쳐 실제 어떤 버전으로 반영됐는가? |
| 5. AWS 설계 | VPC와 진입점, EKS 노드 그룹, IAM, 데이터 계층, 백업과 비용 | 어떤 운영 요건이 있어야 이 비용과 복잡도가 정당화되는가? |

운영용 아키텍처를 설계하는 일과 실제 유료 자원을 만드는 일을 구분한다. 클라우드 계정 없이도 로컬 검증, IaC 코드, 예상 비용식, 배치도, 실행 전 조건과 실제 배포 후 확인할 지표를 완성한다.

### 14.2 리소스 소유권과 배포할 순서

| 책임 | 주된 소유자 예 | 변경 근거와 충돌 방지 |
|---|---|---|
| VPC·서브넷·라우팅·클러스터·기반 IAM | 인프라 코드 | 계획 차이와 교체·비용 검토, 환경별 상태와 잠금 |
| 클러스터 애드온과 컨트롤러 | 팀이 한 곳으로 정한 설치 주체 | 버전 호환성, CRD와 컨트롤러 순서, 중복 설치 방지 |
| 앱 이미지 | 빌드 작업과 이미지 저장소 | 태그 외에 검증한 digest, 원본 리비전과 빌드 입력 기록 |
| 앱 배포 설정 | 환경별 설정 저장소와 Argo CD | 변경 검토, 실제 리비전, 동기화와 건강 상태, 되돌리기 절차 |
| 복제 수 | 고정형은 선언, 자동 확장형은 HPA | 두 주체가 같은 필드에 다른 숫자를 쓰지 않도록 한다. |
| 비밀값 | 지정한 비밀 관리 서비스와 전달 주체 | 접근 역할, 회전, 애플리케이션 반영 여부와 이전 값 폐기 |
| 스키마·백필 | 승인된 마이그레이션 프로세스 | 적용 이력, 중복 실행 방지, 재개 위치와 신구 버전 호환 |
| 사용자 기능 검증 | 릴리스 담당과 서비스 운영자 | 실제 진입점, 업무 불변 조건, 전환 중지 권한과 재개 조건 |

예시 설치 순서는 기반 네트워크·권한 → 클러스터 → 필수 컨트롤러와 스토리지 → 네임스페이스·권한·설정 → 호환 가능한 스키마 → 후보 앱 → 사용자 경로 검증 → 점진적 전환이다. 각 단계가 실패했을 때 마지막으로 사용할 수 있는 상태를 적는다. 자원 파일의 적용 순서만으로 DB 이행 완료나 외부 대상 등록을 보장하지 않는다.

### 14.3 배포를 멈춰야 하는 순간

다음 그림에서 신규 후보의 승격을 멈추는 것과 이미 사용자에게 노출된 실패를 복구하는 것을 구분한다.

```mermaid
flowchart TD
    A["새 후보 준비"] --> B{"설정과 API 검사 통과?"}
    B -->|아니요| C["승격 중단과 후보 수정"]
    B -->|예| D["제한된 경로로 전환"]
    D --> E{"사용자 영향 확인"}
    E -->|정상| F["다음 비율로 확대"]
    E -->|관측 부족| G["확대 보류와 표본 확인"]
    E -->|이상| H["기존 정상 경로로 복귀"]
    G --> E
    H --> I{"기록과 장치 상태 일치?"}
    I -->|아니요| J["위험한 작업 보류와 대사"]
    I -->|예| K["복구 확인과 재발 방지"]
    J --> K
```

운영에서 실제 승격·보류·중단 기준을 문서화한다. 정상 기준선, 신규 대상의 최소 표본 수, 비교 구간, 오류와 지연의 한계, 업무 불변 조건, 복구 예산을 정한다. 데이터가 부족하면 성공 판정을 보류한다. 이중 배정이나 다른 지역 데이터 노출을 평균 오류율에 섞어 허용하지 않는다.

### 14.4 필수 인수 시나리오

| 단계 | 넣을 조건 | 통과를 확인할 증거 |
|---|---|---|
| 정상 기준 확보 | A의 B17, 버전 7, U1 잔액 1,000점 | 사용자 조회와 원본이 일치하고 B의 같은 번호는 독립적이다. |
| 설정 변경 | 이미지 유지, r2만 지도 기능 비활성 | 준비 검사와 사용자 요청 결과의 차이가 보인다. 전환 전에 차단하거나 이미 전환했으면 r1으로 복구한다. |
| 대상 연결 오류 | Service 선택 조건 불일치 | 형식 검사와 실제 연결의 차이, 선택 대상 수와 수정 후 정상 경로를 확인한다. |
| 응답 유실 | DB에서 K1과 R1·C1을 저장한 직후 이전 실행본 종료 | 새 실행본이 K1의 기존 결과를 조회한다. 동일 업무에 유효한 확보와 발송할 명령이 한 건씩이다. |
| 장치 결과 미확정 | 이미 전송된 C1의 확인이 늦게 도착 | 확인 중에는 다른 사용자에게 재배정하지 않는다. 늦은 확인과 중복 처리를 따로 검증한다. |
| 보상 소비자 재시작 | E1 지급 직후 중지, 재전달과 E2 추가 | 지급 원장 한 건과 잔액 1,200점이다. ID가 같은데 내용이 달라진 사건은 별도로 조사한다. |
| AI 부하 급증 | 특정 지역의 추론 유입을 합성 데이터로 늘림 | AI 처리 대기와 플랫폼 승인 지연을 분리해 측정한다. 공유한 연결과 데이터 계층의 포화도 기록한다. |
| 확장과 배포 중첩 | HPA가 증가하는 동안 새 버전으로 교체 | 시작·준비·종료 중인 수, 풀 상한과 실제 연결 수, 다른 지역의 지연을 대조한다. |
| 이전 DB 사본 | 반납 이전 시점의 사본과 더 최신인 장치·원장을 결합 | 불일치를 발견하고 위험한 신규 할당과 이중 지급을 방지한다. |
| 작업 종료 | 앱·실습 클러스터·임시 저장소 정리 | 이번에 만든 자원만 정리했다는 기록, 보존할 증거와 잔여 비용 확인 방법을 남긴다. |

뒤의 통합 과제는 앞의 최소 예제에서 자동으로 제공되지 않는다. 고유 키와 상태 전이, 원장 대사, 배포 전후 재시도 테스트를 실제 코드와 입력으로 구현한다. 503 실습의 고정 문자열을 실제 대여·지급 검증으로 대신하지 않는다.

### 14.5 운영자가 새벽에 받는 장애 대응서

증상별로 다음 여덟 항목을 한눈에 찾게 한다. 정상 증거와 반례를 같이 제공한다.

1. **사용자 영향**을 먼저 기록한다. 언제부터 어떤 지역과 기능이 영향을 받았는가?
2. **첫 확인**에는 최근 배포·설정·인증서·DB 변경 시각과 실제 사용 중인 리비전을 놓는다.
3. **가설과 관측**에서는 최소 두 가지 원인을 세우고 서로 구분할 수 있는 로그·명령·기준값을 둔다.
4. **임시 완화**에서 어떤 트래픽을 제한하고 어떤 쓰기를 보류할지 지정한다.
5. **복구 작업**은 실행 대상, 필요한 권한, 선행 조건, 예상 결과, 실패 시 중단 기준을 포함한다.
6. **데이터 대사**에는 미확정 대여·중복 명령·미지급·잘못된 지역 접근 여부를 포함한다.
7. **종료 판정**은 실제 사용자 경로, 관측 구간, 남은 대기, 경보 해제와 재개 가능 범위를 포함한다.
8. **후속 조치**는 재현 테스트, 자동 차단, 문서와 경보 개선, 담당 역할과 확인 기한으로 남긴다.

필수 장애 목록은 이미지 가져오기 실패, 준비되지 않는 Pod, 잘못된 서비스 대상, Nginx 502·503·504, DB 풀 대기 증가, 설정 저장소와 클러스터의 불일치, 노드 자원 부족, 경보 수집 중단, 복원 후 원장 불일치다. 프로세스를 재시작하기 전에 사라질 수 있는 로그와 종료 상태를 먼저 수집한다.

### 14.6 비용과 의사결정

월 비용은 사용한 지역과 단가 기준일, 자원 수, 유효 시간, 저장·처리·전송량을 표시한다. 노드와 클러스터, 로드 밸런서, NAT 시간·처리량, 리전과 가용 영역 간 데이터, 공인 주소, 이미지, 디스크와 스냅샷, 모니터링·로그 수집과 보존을 분리한다. 고정비와 사용량에 따라 늘어나는 금액을 나눠 보고 무료 구간이나 할인은 적용 근거가 있을 때만 반영한다.

최종 판단은 ‘왜 이 규모에서 이 구성이 필요한가’에 답한다. 단일 호스트가 충분하다면 그 조건과 한계를 말한다. Kubernetes나 별도 AI 노드 그룹을 선택했다면 더 단순한 대안에서 해결되지 않는 요구를 측정값 또는 명확한 제약으로 밝힌다. 선택을 되돌릴 비용도 적는다.

## 15. 주제별 근거와 사전 검증 내역

### 15.1 먼저 확인할 공식 자료

아래는 확인할 문서의 출발점이다. 실제로 사용한 절과 링크, 제품 버전과 확인일은 해당 장의 주장 가까이에 둔다. 공식 명세, 클라우드 제공자의 구현, 운영팀이 선택한 정책, 이 교재의 가정을 구별한다. 최신·안정 버전을 가리키는 링크의 내용은 바뀔 수 있다.

| 주제 | 원문과 프로젝트 문서 |
|---|---|
| Linux와 프로세스 | [신호](https://man7.org/linux/man-pages/man7/signal.7.html) · [systemd 서비스](https://www.freedesktop.org/software/systemd/man/latest/systemd.service.html) · [journalctl](https://www.freedesktop.org/software/systemd/man/latest/journalctl.html) · [cgroup v2](https://docs.kernel.org/admin-guide/cgroup-v2.html) · [네임스페이스](https://man7.org/linux/man-pages/man7/namespaces.7.html) |
| Nginx | [리버스 프록시](https://nginx.org/en/docs/http/ngx_http_proxy_module.html) · [설정 재적용과 종료](https://nginx.org/en/docs/control.html) · [upstream](https://nginx.org/en/docs/http/ngx_http_upstream_module.html) |
| Java 빌드 | [Maven 생명주기](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html) · [실행 JAR](https://docs.spring.io/spring-boot/4.1/maven-plugin/packaging.html) · [Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html) · [외부 설정](https://docs.spring.io/spring-boot/4.1/reference/features/external-config.html) |
| 상태와 종료 | [Actuator 엔드포인트](https://docs.spring.io/spring-boot/4.1/reference/actuator/endpoints.html) · [정상 종료](https://docs.spring.io/spring-boot/4.1/reference/web/graceful-shutdown.html) · [지표](https://docs.spring.io/spring-boot/4.1/reference/actuator/metrics.html) · [Kubernetes 프로브](https://kubernetes.io/docs/concepts/configuration/liveness-readiness-startup-probes/) |
| 컨테이너 이미지 | [Docker 구조](https://docs.docker.com/get-started/docker-overview/) · [Dockerfile](https://docs.docker.com/reference/dockerfile/) · [이미지 빌드 지침](https://docs.docker.com/build/building/best-practices/) · [다단계 빌드](https://docs.docker.com/build/building/multi-stage/) |
| Docker 실행과 공급망 | [빌드 비밀값](https://docs.docker.com/build/building/secrets/) · [증명 자료](https://docs.docker.com/build/metadata/attestations/) · [볼륨](https://docs.docker.com/engine/storage/volumes/) · [Compose 네트워크](https://docs.docker.com/compose/how-tos/networking/) |
| 구성 검증 | [Compose 의존성](https://docs.docker.com/compose/how-tos/startup-order/) · [compose config](https://docs.docker.com/reference/cli/docker/compose/config/) · [Hadolint](https://github.com/hadolint/hadolint) · [actionlint](https://github.com/rhysd/actionlint) |
| VPC와 트래픽 | [VPC](https://docs.aws.amazon.com/vpc/latest/userguide/what-is-amazon-vpc.html) · [경로표](https://docs.aws.amazon.com/vpc/latest/userguide/VPC_Route_Tables.html) · [NAT Gateway](https://docs.aws.amazon.com/vpc/latest/userguide/vpc-nat-gateway.html) · [ALB 상태 검사](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/target-group-health-checks.html) |
| AWS 접근 통제 | [보안 그룹](https://docs.aws.amazon.com/vpc/latest/userguide/security-group-rules.html) · [네트워크 ACL](https://docs.aws.amazon.com/vpc/latest/userguide/vpc-network-acls.html) · [IAM 원칙](https://docs.aws.amazon.com/IAM/latest/UserGuide/best-practices.html) · [ECR 태그 변경 제한](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-tag-mutability.html) |
| Terraform | [terraform_data](https://developer.hashicorp.com/terraform/language/resources/terraform-data) · [plan](https://developer.hashicorp.com/terraform/cli/commands/plan) · [validate](https://developer.hashicorp.com/terraform/cli/commands/validate) · [모듈](https://developer.hashicorp.com/terraform/language/modules) · [리팩터링](https://developer.hashicorp.com/terraform/language/modules/develop/refactoring) |
| Terraform 상태 | [상태](https://developer.hashicorp.com/terraform/language/state) · [잠금](https://developer.hashicorp.com/terraform/language/state/locking) · [S3 백엔드](https://developer.hashicorp.com/terraform/language/backend/s3) · [민감한 값](https://developer.hashicorp.com/terraform/language/manage-sensitive-data) |
| Kubernetes 기본 | [구성요소](https://kubernetes.io/docs/concepts/overview/components/) · [노드](https://kubernetes.io/docs/concepts/architecture/nodes/) · [Pod](https://kubernetes.io/docs/concepts/workloads/pods/) · [Pod 수명 주기](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/) |
| 워크로드 | [Deployment](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/) · [StatefulSet](https://kubernetes.io/docs/concepts/workloads/controllers/statefulset/) · [DaemonSet](https://kubernetes.io/docs/concepts/workloads/controllers/daemonset/) · [Job](https://kubernetes.io/docs/concepts/workloads/controllers/job/) · [CronJob](https://kubernetes.io/docs/concepts/workloads/controllers/cron-jobs/) |
| 클러스터 경로 | [Service](https://kubernetes.io/docs/concepts/services-networking/service/) · [EndpointSlice](https://kubernetes.io/docs/concepts/services-networking/endpoint-slices/) · [DNS](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/) · [Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/) · [Gateway](https://kubernetes.io/docs/concepts/services-networking/gateway/) |
| 배포·종료 | [프로브 구성](https://kubernetes.io/docs/tasks/configure-pod-container/configure-liveness-readiness-startup-probes/) · [종료 중인 엔드포인트](https://kubernetes.io/docs/tutorials/services/pods-and-endpoint-termination-flow/) · [이미지 식별](https://kubernetes.io/docs/concepts/containers/images/) · [중단과 PDB](https://kubernetes.io/docs/concepts/workloads/pods/disruptions/) |
| 환경과 저장 | [ConfigMap](https://kubernetes.io/docs/concepts/configuration/configmap/) · [Secret](https://kubernetes.io/docs/concepts/configuration/secret/) · [PV와 PVC](https://kubernetes.io/docs/concepts/storage/persistent-volumes/) · [StorageClass](https://kubernetes.io/docs/concepts/storage/storage-classes/) |
| 워크로드 격리 | [서비스 계정](https://kubernetes.io/docs/concepts/security/service-accounts/) · [RBAC 원칙](https://kubernetes.io/docs/concepts/security/rbac-good-practices/) · [Pod 보안 표준](https://kubernetes.io/docs/concepts/security/pod-security-standards/) · [NetworkPolicy](https://kubernetes.io/docs/concepts/services-networking/network-policies/) |
| 배치와 자원 | [자원 요청과 제한](https://kubernetes.io/docs/concepts/configuration/manage-resources-containers/) · [노드 선택](https://kubernetes.io/docs/concepts/scheduling-eviction/assign-pod-node/) · [taint와 toleration](https://kubernetes.io/docs/concepts/scheduling-eviction/taint-and-toleration/) · [토폴로지 분산](https://kubernetes.io/docs/concepts/scheduling-eviction/topology-spread-constraints/) |
| 확장 | [HPA](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/) · [노드 자동 확장](https://kubernetes.io/docs/concepts/cluster-administration/node-autoscaling/) · [EKS 관리형 노드 그룹](https://docs.aws.amazon.com/eks/latest/userguide/managed-node-groups.html) · [EKS의 확장](https://docs.aws.amazon.com/eks/latest/userguide/cluster-autoscaler.html) |
| EKS 설계 | [EKS 구조](https://docs.aws.amazon.com/eks/latest/userguide/what-is-eks.html) · [네트워킹](https://docs.aws.amazon.com/eks/latest/best-practices/networking.html) · [신뢰성](https://docs.aws.amazon.com/eks/latest/best-practices/reliability.html) · [AWS Load Balancer Controller](https://docs.aws.amazon.com/eks/latest/userguide/aws-load-balancer-controller.html) |
| EKS 운영 | [Pod Identity](https://docs.aws.amazon.com/eks/latest/userguide/pod-identities.html) · [IRSA](https://docs.aws.amazon.com/eks/latest/userguide/iam-roles-for-service-accounts.html) · [버전](https://docs.aws.amazon.com/eks/latest/userguide/kubernetes-versions.html) · [업그레이드](https://docs.aws.amazon.com/eks/latest/userguide/update-cluster.html) |
| GitHub Actions | [워크플로 문법](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax) · [안전한 사용](https://docs.github.com/en/actions/reference/security/secure-use) · [실행 동시성](https://docs.github.com/en/actions/concepts/workflows-and-actions/concurrency) · [환경과 보호 규칙](https://docs.github.com/en/actions/how-tos/deploy/configure-and-manage-deployments/manage-environments) |
| 클라우드 인증 | [OIDC](https://docs.github.com/en/actions/concepts/security/openid-connect) · [GitHub에서 AWS 연결](https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws) · [아티팩트 증명](https://docs.github.com/en/actions/concepts/security/artifact-attestations) |
| 선언과 변경 이력 | [OpenGitOps](https://opengitops.dev/) · [Kustomize](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/) · [git revert](https://git-scm.com/docs/git-revert) · [CI와 Argo CD](https://argo-cd.readthedocs.io/en/stable/user-guide/ci_automation/) |
| Argo CD | [핵심 개념](https://argo-cd.readthedocs.io/en/stable/core_concepts/) · [Application 명세](https://argo-cd.readthedocs.io/en/stable/user-guide/application-specification/) · [Kustomize](https://argo-cd.readthedocs.io/en/stable/user-guide/kustomize/) · [프로젝트](https://argo-cd.readthedocs.io/en/stable/user-guide/projects/) |
| Argo CD 운영 | [자동 동기화](https://argo-cd.readthedocs.io/en/stable/user-guide/auto_sync/) · [동기화 옵션](https://argo-cd.readthedocs.io/en/stable/user-guide/sync-options/) · [순서와 웨이브](https://argo-cd.readthedocs.io/en/stable/user-guide/sync-waves/) · [상태 평가](https://argo-cd.readthedocs.io/en/stable/operator-manual/health/) · [차이 비교](https://argo-cd.readthedocs.io/en/stable/user-guide/diffing/) |
| 실습 도구 | [kind](https://kind.sigs.k8s.io/docs/user/quick-start/) · [envtest](https://book.kubebuilder.io/reference/envtest) · [kubeconform](https://github.com/yannh/kubeconform) · [Pod 진단](https://kubernetes.io/docs/tasks/debug/debug-application/debug-pods/) |
| Prometheus | [규칙 단위 테스트](https://prometheus.io/docs/prometheus/latest/configuration/unit_testing_rules/) · [경보 규칙](https://prometheus.io/docs/prometheus/latest/configuration/alerting_rules/) · [히스토그램](https://prometheus.io/docs/practices/histograms/) · [지표 이름](https://prometheus.io/docs/practices/naming/) |
| 관측 | [OpenTelemetry 신호](https://opentelemetry.io/docs/concepts/signals/) · [문맥 전달](https://opentelemetry.io/docs/concepts/context-propagation/) · [Loki 라벨](https://grafana.com/docs/loki/latest/get-started/labels/) · [Grafana 대시보드](https://grafana.com/docs/grafana/latest/dashboards/) |
| 운영 목표 | [모니터링](https://sre.google/sre-book/monitoring-distributed-systems/) · [SLO 구현](https://sre.google/workbook/implementing-slos/) · [오류 예산 경보](https://sre.google/workbook/alerting-on-slos/) · [DORA 지표](https://dora.dev/guides/dora-metrics-four-keys/) |
| 배포와 사고 | [카나리](https://sre.google/workbook/canarying-releases/) · [사후 분석](https://sre.google/sre-book/postmortem-culture/) · [사고 대응](https://sre.google/sre-book/managing-incidents/) · [연쇄 장애](https://sre.google/sre-book/addressing-cascading-failures/) |
| 데이터 복구 | [PostgreSQL 시점 복구](https://www.postgresql.org/docs/17/continuous-archiving.html) · [파일 시스템 백업](https://www.postgresql.org/docs/17/backup-file.html) · [Flyway](https://documentation.red-gate.com/flyway) · [RDS 복구](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_PIT.html) · [재해 복구 시험](https://docs.aws.amazon.com/wellarchitected/latest/reliability-pillar/rel_planning_for_recovery_dr_tested.html) |

문서에 표시된 기본값과 애플리케이션이 실제로 사용한 설정이 같은지 확인한다. Kubernetes 기능은 서버와 클라이언트 버전, 리소스 API, 애드온, 컨트롤러 조합을 기록한다. 클라우드 비용·지원 기한·기본 동작이 바뀔 수 있는 항목은 집필 시점의 공식 자료를 다시 확인한다. 가격을 확인하지 못했을 때에는 계산식과 필요한 입력값만 제시한다.

### 15.2 이 지시서를 준비할 때 확인한 범위

| 실습 | 사전에 확인한 것 | 교재 집필자가 추가할 검증 |
|---|---|---|
| A | Java 21과 Maven에서 Spring Boot 애플리케이션 빌드와 테스트 두 건을 통과했다. | 독립적인 재빌드와 의존성, 이미지 안에서의 JVM 자원 한도 |
| B | 로컬 Nginx와 실제 Java 프로세스 두 개에서 생존·준비 200, 조회 200 → 503 → 200, 후보 차단과 실패 지표를 확인했다. | 실제 TLS·외부 로드 밸런서와 진행 중 요청 종료 |
| C | Dockerfile 정적 검사, Compose 구성 해석을 확인했다. | 이미지 빌드·실행, 보안 옵션, 리소스와 네트워크의 실제 동작 |
| D | Terraform 로컬 초기화·검증·계획·적용·변경 없음·상한 위반·정리를 확인했다. | 원격 상태 잠금, 클라우드 권한과 리소스, 비용 |
| E | 두 Kustomize 결과의 스키마 검사, 임시 Kubernetes API 서버에서 서버 측 모의 적용과 선택 조건 반례를 확인했다. | 노드에 배치, 컨테이너 기동, CNI와 EndpointSlice, 실제 Service 통신 |
| F | HPA 선언을 포함한 결과의 형식과 API 수용 여부, 연결 상한 계산을 확인했다. | 실제 메트릭, HPA 조정과 노드 증설, AI·플랫폼 자원 경합 |
| G | actionlint로 CI 정의를 정적으로 검사했다. | GitHub 호스팅 실행, 이미지 게시, AWS 인증과 배포 설정 PR |
| H | 등록한 Argo CD Application CRD에 대한 API 검사, 임시 Git 커밋 3개와 설정 복귀를 확인했다. | 실제 Argo CD 컨트롤러, 저장소 접근, 동기화・상태 평가와 복구 소요 시간 |
| I | 애플리케이션의 Prometheus 형식 지표와 promtool의 경보 규칙 테스트를 확인했다. | 외부 수집기, 실제 경보 전달, 로그·추적 연결과 대시보드 |
| J | SQLite로 별도 복원한 사본의 1,000점과 반납 후 원본의 1,200점을 비교했다. 열 이름을 바꾼 뒤 이전 읽기 코드가 실패하는 경우도 재현했다. | PostgreSQL 시점 복구, 클러스터·장치와 독립 원장을 포함한 종합 복구 훈련 |

실습용 버전은 JDK 21, Maven 3.9.11, Spring Boot 4.1.3, Nginx 1.26.3, Python 3.12, Docker Compose 2.40.3, Hadolint 2.14.0, Terraform 1.13.5, kubectl과 로컬 API 서버 1.35.0, 내장 Kustomize 5.7.1, kubeconform 0.7.0, actionlint 1.7.7, Argo CD 3.2.0의 Application CRD, promtool 2.53.3이다. 운영 환경에 사용할 버전은 보안 지원과 호환성을 별도로 확인한다.

이 표는 집필 에이전트의 검증 결과가 아니다. 새로 실행한 기록과 따로 보관한다. 특정 실습의 앞부분이 성공해도 뒤의 클라우드 작업이나 외부 연동을 자동으로 통과 처리하지 않는다.

## 16. 산출물과 완료 기준

### 16.1 독자가 받을 파일

새 작업에는 전용 폴더 `Infra_DevOps_A_to_Z/`를 만든다. 이어 쓰기라면 16.4절에 따라 현재 파일과 진행 기록부터 확인한다. UTF-8 Markdown을 기준으로 작성한다. 첫 독자가 길을 잃지 않도록 시작점은 `README.md` 하나로 둔다.

| 경로 | 완성해야 할 내용 |
|---|---|
| `README.md` | 첫 사건, 학습 경로 네 가지, 환경별 준비물, 첫 실습의 시작과 종료, 목차·증상별 색인, 검증 범위 |
| `parts/01-foundations.md`부터 `parts/16-capstone.md`까지 | 부당 네 장씩 00~63장. 선수 지식, 앞뒤 장, 실습, 문제, 해설과 근거로 연결 |
| `Infra_DevOps_All_in_One.md` | 부별 원고에서 생성한 합본 한 권. 목차, 본문, 핵심 코드와 그림, 운영 판단, 문제와 해설, 근거 포함 |
| `lab08/` | 이 지시서의 파일 21개, 추가 구현과 실습지, 버전 점검, 합성 입력, 실행·종료 명령, 검증 스크립트 |
| `lab08/verification.md` | A01~J06의 60개 행. 각 과제의 실행 환경, 실제 명령, 기대값, 관찰값, 증거 경로, 판정, 미확인 조건과 재검증 방법 |
| `architecture/` | 요청·배포·권한·데이터 경로별 그림, 네트워크와 노드 배치, 배포 변경안과 대안별 결정 기록 |
| `capstone/` | 14절 통합 프로젝트, 로컬 실행 프로필, 모의 장치와 원장, 배포 구성, 정상·장애 인수 시험, 10분 시연 절차 |
| `operations/` | 배포 전 체크리스트, 전환·중단·복귀, 경보와 당직 대응, 복원 훈련, 데이터 대사, 장애 보고서 예시 |
| `reference/glossary.md` | 쉬운 설명, 정확한 정의, 적용 단위, 헷갈리는 용어, 첫 등장 장과 반례 |
| `reference/calculations.md` | CPU·메모리·연결·SLO·복구 시간·비용의 입력, 단위, 가정, 계산식과 실제 측정 방법 |
| `reference/sources.md` | 장별 핵심 주장, 공식 원문 절과 URL, 대상 버전과 확인일, 남은 불확실성 |
| `workbook/questions.md`와 `workbook/solutions.md` | 00~63장마다 독립 문제 한 개 이상과 같은 번호의 풀이, 흔한 오답, 반례와 채점 기준 |
| `workbook/interview.md` | 장별 본문항, 30초 답변, 근거를 붙인 심화 답변, 조건을 바꾼 꼬리 질문과 해설 |
| `PROGRESS.md` | 원고와 구현, 실행 검증을 분리한 진행 기록과 다음 작업 위치 |

합본과 부별 파일은 같은 원고를 사용한다. 합칠 때 상대 경로와 중복 제목을 처리하고 표·그림·코드가 손상되지 않았는지 확인한다. 독자는 합본만 읽어도 핵심 사례와 판단을 이해할 수 있어야 한다. 실행에 필요한 파일은 실습 폴더에 보존한다. HTML은 필수 산출물에 포함하지 않는다.

색인에는 ‘배포 성공 후 503’, ‘Service에 연결된 Pod가 없음’, ‘Pod가 늘 때 DB 대기 증가’, ‘Git 병합 후 반영 지연’, ‘앱 복귀 뒤 포인트 불일치’처럼 증상으로 찾을 수 있는 항목을 넣는다. 각 항목을 **처음 볼 증거 → 관련 장 → 실습 → 복구 절차** 순으로 연결한다.

### 16.2 연습문제의 깊이

**33장 예시 · Pod를 몇 개까지 허용할 수 있을까?**

대여 서비스의 DB 연결 예산은 144개다. Pod마다 최대 12개를 쓰는 풀이 하나씩 있다. 평시 상한은 10개로 설정했다. 배포 중 새 Pod가 한 개 더 실행되고, 종료 중인 세 개가 아직 풀을 닫지 않았다. 이 네 개는 평시 상한에 포함되지 않는다. 현재 정책의 위험과 수정안을 설명하라. 실제 DB에서 관찰한 연결이 90개였다면 판단을 바꿀지도 답하라.

**기대하는 풀이**

1. 같은 시점에 풀이 살아 있는 Pod는 최대 14개다. 각 풀이 상한까지 연결을 열면 168개로 예산을 24개 초과한다.
2. 풀 크기와 추가 Pod 수가 고정이라면 평시 상한은 ⌊144 ÷ 12⌋ − 4 = 8개다. 평시 10개를 유지하려면 이 가정에서 풀당 상한은 ⌊144 ÷ 14⌋ = 10개다. 두 경우의 총상한은 각각 144개와 140개다.
3. 두 안 모두 처리량을 확인해야 한다. 풀을 줄이면 연결을 기다리는 시간이 길어질 수 있고, Pod 수를 줄이면 CPU나 요청 대기가 먼저 한계에 도달할 수 있다. 종료 시간을 줄이는 방안은 진행 중인 요청이 끊기는지도 함께 검증한다.
4. 90개는 특정 시점의 관찰값이다. 배포와 부하가 겹친 구간의 활성·유휴·대기 연결, 타임아웃, 요청 지연, 종료 중인 Pod의 수명을 함께 확인한다. 종료 중인 수가 세 개를 넘어갈 수 있다면 계산에 쓴 가정도 다시 검토한다.

**채점 기준**은 상한과 초과분 3점, 수정안 두 가지의 계산 3점, 관측과 상한 구분 2점, 변경에 따른 부작용과 검증 방법 2점이다. 단순히 144를 12로 나눠 12개를 정답으로 제시했다면 그 계산에서 누락한 실행본을 표시해 준다.

### 16.3 면접 답변의 깊이

**00장 예시 · 두 인스턴스 모두 준비 검사에 성공했는데 지도 요청이 실패했다. 어디부터 조사하겠는가?**

**30초 답변**

“실패한 지도 요청의 시각과 대상 버전을 확인하고, 같은 조건으로 프록시를 거친 응답과 각 앱에 직접 보낸 응답을 비교하겠습니다. 준비 검사가 확인하는 범위에 지도 기능이 빠져 있을 수 있습니다. 새 버전에서만 직접 호출도 실패한다면 우선 전환을 멈추고 직전 정상 설정으로 복귀하겠습니다. 마지막으로 실제 지도 경로의 상태 코드와 지역·자전거 번호를 함께 검증하겠습니다.”

**추가 조건을 제시한 뒤 결론이 어떻게 바뀌는지 묻는다.**

| 바뀐 조건 | 좋은 답변에 들어갈 근거 |
|---|---|
| 두 앱에 직접 요청하면 모두 200이다. | 호스트·경로·헤더를 맞춘 뒤 프록시 로그, 실제로 선택된 대상, 포트와 프로토콜, 전달 중 시간 초과를 확인한다. |
| 앱이 200을 반환했지만 다른 지역의 B17이 보인다. | 즉시 노출 범위를 제한하고 지역 식별과 권한, 캐시 키, 조회 조건을 대조한다. 상태 코드만으로 승격하지 않는다. |
| 공통 DB가 실패할 때 모든 앱을 재시작하자는 의견이 있다. | 재시작으로 회복할 수 있는 문제인지 먼저 묻는다. 공통 장애에서 재시작이 연결 폭주를 키우는 경우와 모든 준비 대상이 사라지는 경우를 검토한다. |
| 복귀 직전에 보상이 지급됐다. | 트래픽이 돌아온 시각과 지급이 커밋된 시각을 분리한다. 업무 키와 원장을 확인한 뒤 재처리 범위를 정한다. |

이 수준의 문제를 장마다 새로 만든다. 한 질문에 딸린 네 조건을 네 개의 독립 본문항으로 세지 않는다. 실습 과제, 회상용 질문, 채점하는 연습문제와 면접 본문항은 각각 구별한다.

### 16.4 시작과 재개

1. 새 작업이라면 `README.md`에 짧은 진입 경로를 만들고 바로 **00장 본문과 A·B의 최소 실험**을 쓴다. 먼저 결과를 예측하게 하고, 실행한 범위와 남은 증거를 보여 준 뒤 01장 이후로 이어 간다.
2. 부를 마칠 때마다 원고와 관련 파일, 연습문제·해설, 면접 답변과 검증 기록을 함께 갱신한다. 뒷부분에서 완성하는 실습은 해당 과제의 남은 조건과 연결 장을 기록한다.
3. 기존 작업에서는 `PROGRESS.md`와 마지막 원고, 실제 파일, 최근 검증 결과를 대조한다. 손상되거나 비어 있는 부분을 먼저 보완하고 첫 미완료 절부터 계속한다. 이미 완료한 내용을 다시 요약하면서 분량을 소모하지 않는다.
4. 실행 환경이 부족한 경우 해당 과제에 미실행 이유와 재현할 환경을 적고 가능한 계산·구현·정적 검증과 다른 장은 계속 진행한다. 권한 없는 원격 변경, 비용 발생, 실데이터 수정은 실행하지 않는다.
5. 도구나 응답 한계로 멈춰야 한다면 완성된 파일을 저장한 뒤 아래 다섯 항목을 남긴다. 별도 승인 요청으로 매 장의 진행을 끊지 않는다. 파일을 쓰지 못하는 환경에서는 동일한 경로를 제목으로 한 복사 가능한 원문과 진행 기록을 순서대로 전달한다.

| 기록 항목 | 무엇을 남길까? |
|---|---|
| 마지막 완료 지점 | 장·절, 독자가 할 수 있게 된 일, 남아 있는 예외 |
| 작성한 파일 | 실제 경로와 변경한 부분, 해당 실습 ID |
| 검증 상태 | 실행 통과·일부 확인·실행 실패·미실행, 실제 버전과 관찰값, 로그 위치 |
| 확인할 조건 | 미완료 이유, 필요한 환경, 보존할 결정과 바꾸면 안 되는 입력 |
| 다음 시작점 | 다음 파일과 절, 바로 할 첫 작업, 통과 기준 |

### 16.5 최종 검수

- [ ] 16부가 네 장씩 이어지며 00~63장의 본문이 중복되거나 빠지지 않았다. 각 장에 처음 읽는 사람이 이해할 수 있는 설명과 실제 판단 사례가 있다.
- [ ] 60개 실습의 ID가 빠지거나 겹치지 않는다. 각 실습의 시작·실패·복구·종료 절차와 판정 근거를 확인했다.
- [ ] A·B의 정상, 실패, 복귀와 사전 차단을 서로 다른 관찰값으로 설명했다. 코드의 테스트가 통과한 이유도 설명했다.
- [ ] C·D의 이미지와 실행 환경, 계획과 실제 적용, 연결 예산과 측정값을 구분하고 정리 절차를 검토했다.
- [ ] E·F의 렌더링, API 수용, 실제 기동과 통신, HPA 조정, 노드 추가와 하위 자원 한계를 구분했다.
- [ ] G·H의 커밋, 이미지 식별자, 배포 선언, 실제 반영 버전과 사용자 응답을 추적했다. 권한과 복귀 가능 시점을 검토했다.
- [ ] I·J의 경보 조건과 무데이터 구간, 복원 시점과 현재 원장을 비교했다. 외부 지급과 장치 상태를 복구 판정에 포함했다.
- [ ] 14절 프로젝트에 지역 분리, 요청 재시도, 재전달, AI 과부하와 복구 인수 시험이 있다. 실행한 내용과 검토만 한 내용이 명시돼 있다.
- [ ] 독립 연습문제와 면접 본문항이 각각 64개 이상이며 해설과 반례가 있다. 합본, 개별 원고, 실행 파일의 숫자·경로·명령이 일치한다.
- [ ] 새 폴더에서 필요한 파일만으로 가능한 실습을 재실행했다. 링크, Markdown 표, Mermaid, 설정 구문과 종료 후 남은 자원을 확인했다.
- [ ] 원고 완성도와 시스템 검증 수준을 따로 보고한다. 확인하지 못한 동작에 성공 표시를 붙이지 않았다.

마지막 보고에는 읽기 시작할 파일, 완성한 범위, 직접 관찰한 대표 결과, 미확인 항목과 재검증 절차를 짧게 적는다. 독자가 처음 실행할 명령 하나와 정상일 때 확인할 값 하나를 안내한다.

**이제 00장으로 시작하라.** 독자가 “배포가 끝났다”는 말을 듣고 실제 사용자의 자전거 조회까지 어떤 증거가 더 필요한지 스스로 답할 수 있게 하라.
