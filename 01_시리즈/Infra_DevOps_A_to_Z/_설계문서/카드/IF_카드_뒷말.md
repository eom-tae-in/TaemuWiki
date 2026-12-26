## 60개를 한눈에 ^vf-all

| 묶음 | 실행 통과 | 실행 실패 | 일부 확인 | 미실행 |
|---|---:|---:|---:|---:|
| A | 6 | 0 | 0 | 0 |
| B | 6 | 0 | 0 | 0 |
| C | 6 | 0 | 0 | 0 |
| D | 6 | 0 | 0 | 0 |
| E | 6 | 0 | 0 | 0 |
| F | 6 | 0 | 0 | 0 |
| G | 6 | 0 | 0 | 0 |
| H | 6 | 0 | 0 | 0 |
| I | 6 | 0 | 0 | 0 |
| J | 6 | 0 | 0 | 0 |
| **합** | **60** | **0** | **0** | **0** |

**실행 통과**는 "적어 둔 기대와 관측이 맞았다"는 뜻이에요. 흉내 낸 부품이 진짜와 같다는 뜻은 아니에요. 그래서 한 카드 안에서도 못 해 본 것은 판정 옆에 따로 적었어요. {{D06}}의 원격 상태, {{G05}}의 로그인, {{J05}}의 RDS, {{J06}}의 사람이에요.

| 묶음 | 진짜로 돌린 것 | 흉내이거나 셈인 것 |
|---|---|---|
| A 앱과 빌드 | Maven, 자바, 실행 JAR, 컨테이너의 메모리 한도 | 다른 운영체제 |
| B 앞문과 전환 | Nginx와 앱 두 벌, 전환과 되돌리기 | 이용자는 요청을 하나씩 보내는 대본 |
| C 컨테이너 | 이미지, 네트워크, 볼륨, 신호, 정적 검사 | |
| D Terraform | 계획, 적용, 규칙, 잠금 | **AWS 전부.** 가짜 AWS(moto)와 `terraform_data` |
| E Service와 준비 검사 | 쿠버네티스 1.35, Service, 프로브, 종료 | 노드는 한 컴퓨터 안의 컨테이너 |
| F 자원과 확장 | HPA, metrics-server, 스케줄러, taint | **노드의 자동 증설**은 손으로 붙이기 |
| G CI와 이미지 | 이미지 창고, 서명, 배포할 설정으로 켜 보기 | **GitHub의 러너와 로그인.** act와 모델 |
| H GitOps와 표 바꾸기 | Argo CD, git 서버, PostgreSQL의 잠금 | 웹훅은 GitHub의 모양을 흉내 냄 |
| I 관측 | Prometheus, 경보 규칙, 추적, 로그, 화면 | 경보를 받는 쪽. **사람에게는 안 보냈어요** |
| J 복구와 사고 | PostgreSQL의 시점 복구, 통합 프로젝트의 사고 | 사람 넷, RDS, 자물쇠 |

## 통합 프로젝트의 검증 ^vf-capstone

| 무엇을 | 어떻게 | 결과 |
|---|---|---|
| 프로세스로 켠 것 | `scripts/60-host.sh` | 인수 확인 26개 통과. 전환하는 순간의 3초짜리 대여도 안 끊김 |
| 쿠버네티스와 GitOps로 켠 것 | `scripts/62-accept.sh` | 27개 통과 |
| 잘못된 배포 셋 | `scripts/61-blocked.sh` | 둘은 이용자 실패 0, 하나는 30초쯤 아프고 되돌림 |
| 소스에서 이용자까지 | `scripts/61-trail.sh` | 대여 번호에서 바뀐 소스 줄까지 거꾸로 찾음 |
| 확장과 배포가 겹침, 옛 DB | `scripts/62-overlap.sh`, `scripts/62-oldcopy.sh` | 실패 0, 어긋난 자전거만 잠금 |
| 이름공간의 울타리 | `scripts/62-fence.sh` | 이웃은 막히고 대여와 배포는 그대로 |
| 운영 안내서의 명령 | `scripts/63-handover.sh` | 고장 여섯이 저마다 다른 답으로 보임 |
| AWS 설계 | `scripts/63-aws.sh` | 네트워크와 DB는 가짜 AWS에 만듦. EKS는 **계획만** |

## 처음부터 다시 돌려 봤어요 ^vf-again

다 쓴 뒤에 실습 폴더만 새 폴더로 복사해서 1부부터 16부까지 다시 돌렸어요. 도구도 새로 받았어요. 책에 실은 기록과 하나씩 견줬어요.

| 견준 결과 | 기록 수 |
|---|---:|
| 글자까지 같음 | 93 |
| 무작위 이름, 시각, 걸린 시간, 처리량만 다름 | 69 |
| 대본이나 표의 모양을 고쳐 새 기록으로 바꿔 실음 | 17 |
| 끝까지 못 돌거나 답이 비었음. 까닭을 찾아 고침 | 6 |
| **합** | **185** |

같은 컴퓨터에서 **199분** 걸렸어요. 고친 것은 새 폴더에서 다시 돌려 끝까지 되는 것을 봤어요. 장부 어긋남 0, 두 번 지급 0, 200과 503의 갈림처럼 **규칙을 지키는지 센 숫자는 모두 그대로**였어요.

처음 결과만 믿었다면 몰랐을 것들이에요.

| 다시 돌리니 | 까닭 | 이렇게 고쳤어요 |
|---|---|---|
| {{32}}의 `kubectl top`이 `Metrics API not available` | metrics-server는 `Running`인데 API 서버의 요청을 403으로 거절했어요. 그 연결 둘만 끊자 바로 풀렸어요. 처음 맺을 때 신분증이 안 붙은 것으로 **짐작해요** | 얹은 뒤 **답하는지까지** 확인하고, 안 되면 다시 켜요. 다시 켜면 그 연결 둘이 새것으로 바뀌는 것을 봤어요 |
| 같은 때 이름공간 셋이 `Terminating`에서 멈췄어요 | 답 없는 API가 하나 있으면 지울 것을 다 못 세요 | 답 없는 API를 일부러 등록해 같은 일을 만들어 보고 {{25}}에 실었어요 |
| {{51}}의 기록 칸이 비었어요 | 앞문이 새 설정으로 바뀌기 **전에** 불러서 r1이 답했어요. `reload`는 옛 일꾼을 잠깐 남겨요 | r2가 답하는 것을 본 뒤에 넘어가요 |
| {{63}}의 안내서 시험이 파일을 못 찾았어요 | 실습 폴더만 복사해서 안내서가 없었어요 | 없으면 무엇이 필요한지 말하고 멈춰요 |
| {{63}}의 장부 확인이 고장을 넣어도 "없음"이었어요 | 바꿀 지급이 한 줄도 없어서 SQL이 아무것도 안 고쳤어요. **고장이 안 들어간 시험은 늘 통과해요** | 지급을 한 줄 만들고 시작해요. 넣은 고장마다 답이 달라지는지 봤어요 |
| {{63}}의 "준비" 명령이 다른 Pod의 옛 기록을 보여 줬어요 | 이벤트를 시각 순서로 안 세웠어요 | 순서대로 세우고, 때와 Pod의 이름도 함께 보여 줘요 |
| 통합 프로젝트 뒤에 돌린 {{E05}}의 Pod가 `ErrImagePull` | 이미지는 노드에 있었어요. 1.35의 kubelet이 **창고에서 받은 이름**과 다르다고 다시 물었어요 | 실습 클러스터에서 그 확인을 끄고 {{37}}에 적었어요 |
| 운영 안내서와 로드맵이 가리키는 실습 카드 열네 곳이 엉뚱했어요 | 카드 번호를 제목과 안 맞대고 적었어요 | 카드 60개의 제목을 펴 놓고 모두 다시 이었어요 |
| {{61}}의 "무엇을 바꿨나"가 빈칸이었어요 | 대본이 바뀐 줄을 못 집어냈어요 | 고친 한 줄이 나오게 했어요 |
| {{43}}의 마지막 개수가 2개에서 3개가 됐어요 | HPA와 Argo CD가 다투는 중이라 본 순간에 달렸어요 | 그렇다고 본문에 적었어요 |
| {{32}}의 천장에 막힌 일이 2.0초에서 2.7초가 됐어요 | 바로 앞에 쓴 CPU에 따라 흔들려요 | "네다섯 배"로 적었어요 |

실습 카드 60개도 `./lab A01`부터 `./lab J06`까지 한 줄 명령으로 하나씩 다시 돌렸어요. 켜고, 돌리고, 지우는 것까지 합쳐 **78분**이에요.

| 카드의 결과를 기록과 견주면 | 카드 수 |
|---|---:|
| 글자까지 같음 | 37 |
| 무작위 이름, 시각, 걸린 시간, 처리량만 다름 | 23 |
| 끝까지 못 돎 | 0 |

처음 돌렸을 때는 59개가 됐고 {{E05}}만 멈췄어요. 위 표의 `ErrImagePull`이에요. 고친 뒤 끝까지 됐고, 표는 그 결과까지 센 거예요. 통합 프로젝트를 먼저 켰을 때만 나는 일이라 1부부터 차례대로 돌렸을 때는 몰랐어요.

**이 결과가 말하지 않는 것**: 같은 컴퓨터, 같은 버전에서 다시 했을 뿐이에요. 이 컴퓨터가 못 받는 주소가 있어 Terraform의 공급자는 앞서 받아 둔 것을 옮겨 썼고, helm과 nginx는 소스로 만들었어요. Mac, 윈도우, ARM 컴퓨터와 진짜 AWS에서는 돌려 보지 않았어요. 시간과 처리량은 여러분의 컴퓨터에서 다르게 나와요.

## 확인하지 못한 것과 확인하는 방법 ^vf-open

책에는 단정하지 않았지만, 여러분의 서비스에서는 답이 필요한 것들이에요.

| 확인하지 못한 것 | 이 책에서 한 만큼 | 이렇게 확인하세요 |
|---|---|---|
| 진짜 AWS에 만들기. 한도, IAM의 거절, 이름 겹침 | 문법, 계획, 가짜 AWS | 시험 계정에서 예산 경보를 먼저 걸고 `infra/aws`부터. 다 보면 `destroy`하고 다음 날 청구서 |
| EKS의 업그레이드, VPC CNI의 주소 부족, Karpenter | 공식 문서, kind의 노드 셋 | 시험 클러스터에서 {{34}}, {{57}}의 순서대로 |
| GitHub의 진짜 러너, OIDC 토큰, 환경 승인, 필수 검사 | act, 토큰과 IAM 규칙의 모델 | 비공개 저장소에서 {{36}}과 {{38}}의 워크플로를 그대로. **틀린 저장소의 토큰이 거절되는지**부터 |
| ALB의 502, 503, 504와 배출 | HAProxy, 공식 문서 | 시험 ALB에서 {{18}}의 표를 하나씩 |
| 영역 하나가 통째로 꺼지는 날 | 셈, 노드 하나를 멈추기 | RDS의 강제 전환과 한쪽 노드 비우기를 낮에 |
| RDS의 시점 복구 시간 | 작은 PostgreSQL을 손으로 | 운영 크기의 사본으로 한 번. 걸린 시간을 약속에 적기 |
| 진짜 자물쇠가 같은 명령을 기억하나 | 흉내 | 실물 하나로 답이 안 온 경우부터 |
| 경보가 사람의 전화까지 가나 | 가짜 수신기 | 달마다 한 번, 예고하고 시험 경보 |
| 사람이 하는 사고 대응 | 대본이 네 역할을 맡음 | 안내서만 주고 {{J06}}을 네 사람이 |
| 하루 넘게 이어지는 부하 | 길어야 몇 분 | 평소의 1.5배를 24시간. 메모리, 로그, 디스크 |
| 노드를 나눈 효과의 크기 | 한 컴퓨터의 CPU 넷을 나눠 씀 | 진짜 노드 두 무리에서 {{F05}}, {{F06}} |
| 진짜 청구서 | 2026년 12월에 게시된 서울의 정가 | 첫 달 청구서를 [[IF_용량과_비용_계산표\|계산표]]와 줄마다 견주기 |
| 윈도우, Mac, ARM에서의 실습 | 리눅스 x86_64만 | [[IF_실습_안내\|실습 안내]]의 순서대로 |

## 버전이 바뀌면 다시 볼 것 ^vf-next

기본값과 지원 기한은 바뀌어요. 이 책은 버전을 못 박아 두고 확인했어요.

| 올린 것 | 다시 돌릴 부 | 특히 볼 것 |
|---|---|---|
| 쿠버네티스 | 7~9부, 11부, 12부, 14부 | 프로브와 종료, HPA의 0개, 이미지 자격 확인 |
| Argo CD, Kustomize, Helm | 11부, 12부 | 동기화의 기본값, 차이를 보는 방식 |
| Terraform, AWS 공급자 | 5부, 6부 | 잠금, 폐기된 인자 |
| Docker, Compose | 4부 | 빌드의 기본값, 시작 순서 |
| Spring Boot, Java | 3부, 4부, 13부 | 끝내기의 기본값, 메모리 |
| Prometheus, OpenTelemetry | 13부 | 지표의 이름, 규칙의 문법 |
| AWS의 가격과 한도 | 5부, 15부 | 단가, EKS의 지원 기한 |

이 순서로 하면 빨라요. 먼저 `./lab B01`, 다음 `./lab E05`와 `./lab H05`, 마지막이 `./scripts/62-accept.sh`예요. 여기까지 통과하면 나머지는 관계있는 부만 다시 해요.

## 장마다 읽은 원문 ^vf-sources

2026-12-24와 25일에 원문을 열어, 인용한 내용이 있는지 확인했어요. 공식 문서와 명세를 먼저 읽었어요. 주소에 판 번호가 없는 것은 **나중에 내용이 바뀔 수 있어요.** `kubernetes.io`처럼 클라우드에서 막힌 곳은 그 문서의 원본 저장소(GitHub)를 읽었어요.

모두 299곳이에요. 쿠버네티스 공식 문서 81, AWS 문서 51, 그 밖의 논문과 글 29, 관측 도구의 문서 17, Docker와 OCI 16, Terraform 문서 16, Argo CD 문서 16, PostgreSQL 17 문서 11, Spring 문서 10, IETF의 RFC 10, Google SRE 책과 DORA 10, 리눅스와 systemd 문서 9, GitHub 문서 9, Nginx 문서 7, 자바와 빌드 도구 7.

> [!note]- 1부. 내 컴퓨터에서 실행 중인 서버
>
> **{{00}}**
>
> - 생존 상태와 준비 상태의 뜻, 바깥 서비스를 기본으로 넣지 않는 까닭: [Spring Boot, Kubernetes Probes](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html#actuator.endpoints.kubernetes-probes)
> - 503의 뜻: [RFC 9110, 15.6.4](https://www.rfc-editor.org/rfc/rfc9110.html#name-503-service-unavailable)
> - `proxy_pass`에 주소가 붙었을 때의 규칙, 캐시의 열쇠: [Nginx, ngx_http_proxy_module](https://nginx.org/en/docs/http/ngx_http_proxy_module.html)
>
> **{{01}}**
>
> - Pod는 옮겨지지 않고 새것으로 바뀐다는 것, 볼륨의 수명: [Kubernetes, Pod Lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/)
> - 노드가 응답하지 않을 때 5분을 기다리는 기본 설정: [Kubernetes, Taints and Tolerations](https://kubernetes.io/docs/concepts/scheduling-eviction/taint-and-toleration/)
> - `emptyDir`이 Pod와 함께 사라지고 컨테이너 재시작에는 남는 것: [Kubernetes, Volumes](https://kubernetes.io/docs/concepts/storage/volumes/#volume-types)
>
> **{{02}}**
>
> - `/proc/번호` 아래 파일들의 뜻: [Linux man-pages, proc(5)](https://man7.org/linux/man-pages/man5/proc.5.html)
> - 126, 127, 128+신호 번호: [Bash Reference Manual, Exit Status](https://www.gnu.org/software/bash/manual/html_node/Exit-Status.html)
> - 여러 명령을 이었을 때의 종료 코드와 `pipefail`: [Bash Reference Manual, Pipelines](https://www.gnu.org/software/bash/manual/html_node/Pipelines.html)
>
> **{{03}}**
>
> - `Restart=`의 값마다 되살리는 경우, 정상 종료로 치는 신호, `TimeoutStopSec=`: [systemd.service](https://www.freedesktop.org/software/systemd/man/latest/systemd.service.html)
> - `StartLimitBurst=`와 `reset-failed`: [systemd.unit](https://www.freedesktop.org/software/systemd/man/latest/systemd.unit.html)
> - `MemoryMax=`를 넘었을 때의 OOM: [systemd.resource-control](https://www.freedesktop.org/software/systemd/man/latest/systemd.resource-control.html)
> - 이름을 지워도 연 프로세스가 있으면 내용이 남는 것: [Linux man-pages, unlink(2)](https://man7.org/linux/man-pages/man2/unlink.2.html)

> [!note]- 2부. 요청이 사용자에게 돌아오는 길
>
> **{{04}}**
>
> - 사설 주소의 범위: [RFC 1918](https://www.rfc-editor.org/rfc/rfc1918.html). 예시에 쓴 `203.0.113.0/24`는 문서용 주소예요: [RFC 5737](https://www.rfc-editor.org/rfc/rfc5737.html)
> - 앞의 칸 수로 동네를 적는 법: [RFC 4632](https://www.rfc-editor.org/rfc/rfc4632.html)
> - 이름공간이 네트워크를 따로 가지는 것: [Linux man-pages, network_namespaces(7)](https://man7.org/linux/man-pages/man7/network_namespaces.7.html)
>
> **{{05}}**
>
> - 이름을 맡기는 방식과 TTL: [RFC 1034](https://www.rfc-editor.org/rfc/rfc1034.html). 없다는 답을 기억하는 시간: [RFC 2308](https://www.rfc-editor.org/rfc/rfc2308.html)
> - 자바가 이름을 기억하는 시간의 설정: [Java 21, Networking Properties](https://docs.oracle.com/en/java/javase/21/core/java-networking.html)
> - 인증서의 사슬을 확인하는 규칙: [RFC 5280](https://www.rfc-editor.org/rfc/rfc5280.html). 이름을 대조하는 규칙: [RFC 9525](https://www.rfc-editor.org/rfc/rfc9525.html)
>
> **{{06}}**
>
> - `location`을 고르는 순서: [Nginx, ngx_http_core_module](https://nginx.org/en/docs/http/ngx_http_core_module.html#location)
> - `proxy_pass`의 주소 바꾸기, 제한 시간의 뜻, 기본 `Host`, `non_idempotent`: [Nginx, ngx_http_proxy_module](https://nginx.org/en/docs/http/ngx_http_proxy_module.html)
> - `max_fails`와 `fail_timeout`: [Nginx, ngx_http_upstream_module](https://nginx.org/en/docs/http/ngx_http_upstream_module.html)
> - 거쳐 온 주소를 적는 표준 머리글: [RFC 7239](https://www.rfc-editor.org/rfc/rfc7239.html)
>
> **{{07}}**
>
> - 404, 502, 503, 504의 뜻: [RFC 9110, 15.5와 15.6](https://www.rfc-editor.org/rfc/rfc9110.html#name-client-error-4xx)
> - `$upstream_status`와 여러 upstream의 기록 방식: [Nginx, ngx_http_upstream_module](https://nginx.org/en/docs/http/ngx_http_upstream_module.html#variables)
> - `$request_id`: [Nginx, ngx_http_core_module](https://nginx.org/en/docs/http/ngx_http_core_module.html#variables)
> - 499는 Nginx의 소스에만 정의된 값이에요. 표준에는 없어요: [nginx, ngx_http_request.h](https://github.com/nginx/nginx/blob/master/src/http/ngx_http_request.h)

> [!note]- 3부. 코드를 실행 가능한 산출물로 만든다
>
> **{{08}}**
>
> - 커밋, 가지, 태그의 뜻: [Git, gitglossary](https://git-scm.com/docs/gitglossary), 태그를 옮길 때의 주의: [git-tag](https://git-scm.com/docs/git-tag)
> - 같은 바이트를 다시 만드는 조건: [Maven, Configuring for Reproducible Builds](https://maven.apache.org/guides/mini/guide-reproducible-builds.html)
> - 다시 싸는 단계: [Spring Boot 4.1, Packaging Executable Archives](https://docs.spring.io/spring-boot/4.1/maven-plugin/packaging.html)
>
> **{{09}}**
>
> - 단계와 순서, `verify`를 권하는 까닭: [Maven, Introduction to the Build Lifecycle](https://maven.apache.org/guides/introduction/introduction-to-the-lifecycle.html)
> - Wrapper가 하는 일과 해시 검사: [Gradle, Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html)
> - 기본 문자 집합과 `System.out`의 예외: [JEP 400](https://openjdk.org/jeps/400)
> - `--release`의 뜻: [Java 21, javac](https://docs.oracle.com/en/java/javase/21/docs/specs/man/javac.html)
>
> **{{10}}**
>
> - 덮어쓰는 순서와 환경 변수의 이름 규칙: [Spring Boot 4.1, Externalized Configuration](https://docs.spring.io/spring-boot/4.1/reference/features/external-config.html)
> - 프로필: [Spring Boot 4.1, Profiles](https://docs.spring.io/spring-boot/4.1/reference/features/profiles.html)
> - 설정을 환경에 두자는 제안: [The Twelve-Factor App, Config](https://12factor.net/config)
>
> **{{11}}**
>
> - 기다리는 종료와 기본값: [Spring Boot 4.1, Graceful Shutdown](https://docs.spring.io/spring-boot/4.1/reference/web/graceful-shutdown.html)
> - 열린 주소, 값 가리기, `heapdump`의 기본값: [Spring Boot 4.1, Actuator Endpoints](https://docs.spring.io/spring-boot/4.1/reference/actuator/endpoints.html)
> - 최대 힙의 기본 비율(`MaxRAMPercentage`)과 `NativeMemoryTracking`: [Java 21, java 명령](https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html)

> [!note]- 4부. Docker와 실행 환경
>
> **{{12}}**
>
> - 층과 쓰기 층: [Docker, Storage drivers](https://docs.docker.com/engine/storage/drivers/)
> - 이름공간과 cgroup: [namespaces(7)](https://man7.org/linux/man-pages/man7/namespaces.7.html), [cgroups(7)](https://man7.org/linux/man-pages/man7/cgroups.7.html)
> - `ENTRYPOINT`의 두 가지 모양과 신호: [Dockerfile reference](https://docs.docker.com/reference/dockerfile/#entrypoint), CPU와 메모리의 한도: [Resource constraints](https://docs.docker.com/engine/containers/resource_constraints/)
>
> **{{13}}**
>
> - 층의 순서와 다시 쓰기: [Docker, Build cache](https://docs.docker.com/build/cache/), 단계 나누기: [Multi-stage builds](https://docs.docker.com/build/building/multi-stage/)
> - 비밀을 넘기는 방법: [Build secrets](https://docs.docker.com/build/building/secrets/), digest로 못 박기: [Building best practices](https://docs.docker.com/build/building/best-practices/#pin-base-image-versions)
> - 보내는 폴더와 `.dockerignore`: [Build context](https://docs.docker.com/build/concepts/context/), 스프링의 이미지 만들기: [Spring Boot 4.1, Container Images](https://docs.spring.io/spring-boot/4.1/reference/packaging/container-images/index.html)
>
> **{{14}}**
>
> - 직접 만든 네트워크와 이름: [Docker, Bridge network driver](https://docs.docker.com/engine/network/drivers/bridge/), 안에 든 이름 서버: [Networking overview](https://docs.docker.com/engine/network/)
> - 볼륨, 바인드 마운트, tmpfs: [Docker, Storage](https://docs.docker.com/engine/storage/), [tmpfs mounts](https://docs.docker.com/engine/storage/tmpfs/)
>
> **{{15}}**
>
> - 기다리는 조건 셋과 "준비를 기다리지 않는다": [Docker, Control startup order in Compose](https://docs.docker.com/compose/how-tos/startup-order/)
> - 값 채워 넣기: [Compose, Interpolation](https://docs.docker.com/reference/compose-file/interpolation/)
> - `POSTGRES_PASSWORD`를 언제 읽나, 첫 자료를 넣는 동안의 임시 서버: [postgres 공식 이미지 설명](https://hub.docker.com/_/postgres)

> [!note]- 5부. AWS 네트워크와 클라우드 자원
>
> **{{16}}**
>
> - 리전과 영역: [AWS Regions and Availability Zones](https://docs.aws.amazon.com/global-infrastructure/latest/regions/aws-regions-availability-zones.html), 영역 ID: [AZ IDs](https://docs.aws.amazon.com/global-infrastructure/latest/regions/az-ids.html)
> - 서브넷에서 못 쓰는 다섯 주소: [Subnet CIDR blocks](https://docs.aws.amazon.com/vpc/latest/userguide/subnet-sizing.html), NAT와 영역: [NAT gateway basics](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-basics.html), [Regional NAT gateways](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateways-regional.html)
> - 책임 나누기: [Shared Responsibility Model](https://aws.amazon.com/compliance/shared-responsibility-model/)
>
> **{{17}}**
>
> - 경로표: [Configure route tables](https://docs.aws.amazon.com/vpc/latest/userguide/VPC_Route_Tables.html), 보안 그룹과 NACL 견주기: [Infrastructure security in Amazon VPC](https://docs.aws.amazon.com/vpc/latest/userguide/infrastructure-security.html)
> - NAT의 350초와 문제 해결: [Troubleshoot NAT gateways](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-troubleshooting.html), 게이트웨이 엔드포인트: [Gateway endpoints](https://docs.aws.amazon.com/vpc/latest/privatelink/gateway-endpoints.html)
> - 임시 포트와 504: [Troubleshoot your Application Load Balancers](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-troubleshooting.html)
> - 요금: AWS Price List Bulk API의 서울 리전, 2026-12에 나온 표. 할인과 무료 사용량과 세금은 뺐고 앱과 DB가 영역을 건너는 값도 뺐어요
>
> **{{18}}**
>
> - 상태 검사의 값과 대상의 상태: [Health checks for ALB target groups](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/target-group-health-checks.html), 등록 해제 지연: [Edit target group attributes](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/edit-target-group-attributes.html)
> - 502와 503과 504의 까닭: [Troubleshoot your Application Load Balancers](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-troubleshooting.html), NLB와 손님의 주소: [Edit target group attributes for your NLB](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/edit-target-group-attributes.html)
> - 앞문의 머리글을 믿기: [Spring Boot, Running Behind a Front-end Proxy Server](https://docs.spring.io/spring-boot/4.1/how-to/webserver.html#howto.webserver.use-behind-a-proxy-server)
>
> **{{19}}**
>
> - 인스턴스 스토어의 수명: [Data persistence for instance store](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/instance-store-lifetime.html), 서버를 지울 때의 EBS: [Preserve data when an instance is terminated](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/preserving-volumes-on-termination.html)
> - Multi-AZ와 걸리는 시간: [Multi-AZ DB instance deployments](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.MultiAZSingleStandby.html), [Failing over a Multi-AZ DB instance](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.MultiAZ.Failover.html), DB를 지울 때의 백업: [Deleting a DB instance](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_DeleteInstance.html), [DeleteDBInstance](https://docs.aws.amazon.com/AmazonRDS/latest/APIReference/API_DeleteDBInstance.html)
> - S3의 버전: [How S3 Versioning works](https://docs.aws.amazon.com/AmazonS3/latest/userguide/versioning-workflows.html), PostgreSQL의 동기 복제: [Log-Shipping Standby Servers](https://www.postgresql.org/docs/17/warm-standby.html#SYNCHRONOUS-REPLICATION)

> [!note]- 6부. 클라우드 자원을 코드로 관리한다
>
> **{{20}}**
>
> - 다섯 조각과 순서: [Terraform language](https://developer.hashicorp.com/terraform/language), 계정 없는 연습용 자원: [terraform_data](https://developer.hashicorp.com/terraform/language/resources/terraform-data)
> - 공급자의 버전을 잠그기: [Dependency Lock File](https://developer.hashicorp.com/terraform/language/files/dependency-lock)
> - 라이선스: [Terraform LICENSE](https://github.com/hashicorp/terraform/blob/main/LICENSE), [OpenTofu FAQ](https://opentofu.org/faq/)
>
> **{{21}}**
>
> - 계획의 걸음과 종료 코드, `-target`과 `-refresh-only`: [terraform plan](https://developer.hashicorp.com/terraform/cli/commands/plan)
> - 저장한 계획은 묻지 않고 적용, 실패해도 되돌리지 않음: [terraform apply](https://developer.hashicorp.com/terraform/cli/commands/apply)
> - 조건으로 거절하기: [Custom conditions](https://developer.hashicorp.com/terraform/language/expressions/custom-conditions)
>
> **{{22}}**
>
> - S3 백엔드와 `use_lockfile`, DynamoDB 방식의 예고, 버전 관리 권고: [Backend Type: s3](https://developer.hashicorp.com/terraform/language/backend/s3)
> - 잠금과 강제로 풀기: [State locking](https://developer.hashicorp.com/terraform/language/state/locking), 이름 바꾸기: [Refactor modules](https://developer.hashicorp.com/terraform/language/modules/develop/refactoring), 들여오기: [Import existing resources](https://developer.hashicorp.com/terraform/language/import/single-resource)
> - 장부에 남는 비밀번호, 쓰기 전용 인자: [Manage sensitive data](https://developer.hashicorp.com/terraform/language/manage-sensitive-data), 워크스페이스의 한계: [Workspaces](https://developer.hashicorp.com/terraform/cli/workspaces)
>
> **{{23}}**
>
> - 칸마다 주인과 충돌: [Server-Side Apply](https://kubernetes.io/docs/reference/using-api/server-side-apply/)
> - 클러스터와 그 안을 따로 적용하라는 권고: [Kubernetes Provider, Stacking with managed cluster resources](https://registry.terraform.io/providers/hashicorp/kubernetes/latest/docs#stacking-with-managed-kubernetes-cluster-resources)
> - 칸을 놓아주기: [lifecycle](https://developer.hashicorp.com/terraform/language/meta-arguments/lifecycle), 장부에서만 빼기: [removed block](https://developer.hashicorp.com/terraform/language/block/removed), Argo CD가 볼 칸을 고르기: [Diff customization](https://argo-cd.readthedocs.io/en/stable/user-guide/diffing/)

> [!note]- 7부. Kubernetes가 원하는 상태를 유지하는 방식
>
> **{{24}}**
>
> - 부품과 책임: [Kubernetes Components](https://kubernetes.io/docs/concepts/overview/components/), 문을 지나는 순서: [Controlling Access to the Kubernetes API](https://kubernetes.io/docs/concepts/security/controlling-access/)
> - 바뀐 것을 지켜보기: [API Concepts, watches](https://kubernetes.io/docs/reference/using-api/api-concepts/#efficient-detection-of-changes), Pod의 안전 규칙: [Pod Security Standards](https://kubernetes.io/docs/concepts/security/pod-security-standards/)
>
> **{{25}}**
>
> - 조정 고리: [Controllers](https://kubernetes.io/docs/concepts/architecture/controller/), 주인과 함께 지우기: [Garbage Collection](https://kubernetes.io/docs/concepts/architecture/garbage-collection/)
> - 다시 켜기와 Pod의 수명: [Pod Lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/), 버전마다 ReplicaSet: [Deployments](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/), 표시가 붙은 자원: [Finalizers](https://kubernetes.io/docs/concepts/overview/working-with-objects/finalizers/), API를 보태는 앱: [Kubernetes API Aggregation Layer](https://kubernetes.io/docs/concepts/extend-kubernetes/api-extension/apiserver-aggregation/)
>
> **{{26}}**
>
> - 고르기: [Workload Management](https://kubernetes.io/docs/concepts/workloads/controllers/), 두 번 시작될 수 있음과 다시 하기: [Jobs](https://kubernetes.io/docs/concepts/workloads/controllers/job/)
> - 겹침, 놓친 때 100번, 시간대: [CronJob](https://kubernetes.io/docs/concepts/workloads/controllers/cron-jobs/), 이름과 디스크: [StatefulSets](https://kubernetes.io/docs/concepts/workloads/controllers/statefulset/)
>
> **{{27}}**
>
> - 상태와 다시 켜기, 기다리는 시간: [Pod Lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/), 볼 곳: [Debug Pods](https://kubernetes.io/docs/tasks/debug/debug-application/debug-pods/), [Debug Running Pods](https://kubernetes.io/docs/tasks/debug/debug-application/debug-running-pod/)
> - 이미지 받기: [Images](https://kubernetes.io/docs/concepts/containers/images/), 검사 셋: [Probes](https://kubernetes.io/docs/concepts/workloads/pods/probes/)

> [!note]- 8부. 트래픽, 설정, 데이터와 상태 검사
>
> **{{28}}**
>
> - Service와 명단: [Service](https://kubernetes.io/docs/concepts/services-networking/service/), [EndpointSlices](https://kubernetes.io/docs/concepts/services-networking/endpoint-slices/), 노드의 규칙: [Virtual IPs and Service Proxies](https://kubernetes.io/docs/reference/networking/virtual-ips/)
> - 이름: [DNS for Services and Pods](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/), 스키마 검사: [kubeconform](https://github.com/yannh/kubeconform)
>
> **{{29}}**
>
> - 자원과 컨트롤러: [Gateway API](https://kubernetes.io/docs/concepts/services-networking/gateway/), [Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/), 500과 503의 규칙: [Gateway API 1.4 규격](https://gateway-api.sigs.k8s.io/reference/api-spec/1.4/spec/)
> - 관리가 끝난 컨트롤러: [Ingress NGINX Retirement](https://kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/), AWS의 지원: [Load Balancer Controller와 Gateway API](https://aws.amazon.com/blogs/networking-and-content-delivery/aws-load-balancer-controller-adds-general-availability-support-for-kubernetes-gateway-api)
>
> **{{30}}**
>
> - 설정과 비밀: [ConfigMaps](https://kubernetes.io/docs/concepts/configuration/configmap/), [Secrets](https://kubernetes.io/docs/concepts/configuration/secret/), 디스크: [Persistent Volumes](https://kubernetes.io/docs/concepts/storage/persistent-volumes/), [Storage Classes](https://kubernetes.io/docs/concepts/storage/storage-classes/)
> - 순서가 있는 앱: [StatefulSets](https://kubernetes.io/docs/concepts/workloads/controllers/statefulset/), 접미사: [Kustomize로 관리하기](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/)
>
> **{{31}}**
>
> - 검사 셋: [Liveness, Readiness, and Startup Probes](https://kubernetes.io/docs/concepts/workloads/pods/probes/), 종료 순서와 유예: [Pod Lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/#pod-termination), preStop: [Container Lifecycle Hooks](https://kubernetes.io/docs/concepts/containers/container-lifecycle-hooks/)
> - 스프링 부트의 두 주소: [Kubernetes Probes](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html#actuator.endpoints.kubernetes-probes), 얌전히 끝내기: [Graceful Shutdown](https://docs.spring.io/spring-boot/reference/web/graceful-shutdown.html)

> [!note]- 9부. 용량, 오토스케일링과 EKS
>
> **{{32}}**
>
> - 요청과 한도: [Resource Management for Pods and Containers](https://kubernetes.io/docs/concepts/configuration/manage-resources-containers/), 종류와 쫓겨나는 차례: [Pod QoS Classes](https://kubernetes.io/docs/concepts/workloads/pods/pod-qos/), 줄 수 있는 것: [Reserve Compute Resources](https://kubernetes.io/docs/tasks/administer-cluster/reserve-compute-resources/)
> - 도는 채로 바꾸기: [Resize CPU and Memory Resources](https://kubernetes.io/docs/tasks/configure-pod-container/resize-container-resources/)
>
> **{{33}}**
>
> - 셈과 허용 범위, 안정화: [Horizontal Pod Autoscaling](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/), 지표를 모으는 길: [Resource metrics pipeline](https://kubernetes.io/docs/tasks/debug/debug-cluster/resource-metrics-pipeline/)
> - 큐를 보고 늘리기: [KEDA](https://keda.sh/docs/latest/concepts/), 연결의 상한: [PostgreSQL Connections](https://www.postgresql.org/docs/17/runtime-config-connection.html)
>
> **{{34}}**
>
> - 노드를 늘리고 줄이기: [Node Autoscaling](https://kubernetes.io/docs/concepts/cluster-administration/node-autoscaling/), 우선순위: [Pod Priority and Preemption](https://kubernetes.io/docs/concepts/scheduling-eviction/pod-priority-preemption/), 지킴이: [Overprovision Node Capacity](https://kubernetes.io/docs/tasks/administer-cluster/node-overprovisioning/)
> - EKS: [Karpenter와 Cluster Autoscaler](https://docs.aws.amazon.com/eks/latest/userguide/autoscaling.html), [노드마다 Pod의 상한](https://docs.aws.amazon.com/eks/latest/userguide/choosing-instance-type.html)
>
> **{{35}}**
>
> - 노드를 고르고 막기: [Taints and Tolerations](https://kubernetes.io/docs/concepts/scheduling-eviction/taint-and-toleration/), [Assigning Pods to Nodes](https://kubernetes.io/docs/concepts/scheduling-eviction/assign-pod-node/), [Topology Spread Constraints](https://kubernetes.io/docs/concepts/scheduling-eviction/topology-spread-constraints/)
> - EKS: [노드를 관리하는 세 방식](https://docs.aws.amazon.com/eks/latest/userguide/eks-compute.html), Terraform의 [aws_eks_node_group](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/eks_node_group)

> [!note]- 10부. CI와 소프트웨어 공급망
>
> **{{36}}**
>
> - 문법: [Workflow syntax](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax), 동시 실행과 `queue`: [Concurrency](https://docs.github.com/en/actions/concepts/workflows-and-actions/concurrency)
> - 건너뛴 필수 검사: [Troubleshooting required status checks](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/troubleshooting-required-status-checks)
>
> **{{37}}**
>
> - 이미지의 구조: [OCI Image Index](https://github.com/opencontainers/image-spec/blob/main/image-index.md), 여러 CPU: [Multi-platform builds](https://docs.docker.com/build/building/multi-platform/)
> - 노드가 이미지를 받는 규칙: [Images](https://kubernetes.io/docs/concepts/containers/images/), 태그 잠그기: [ECR tag immutability](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-tag-mutability.html)
>
> **{{38}}**
>
> - 신분증의 내용과 새 모양: [OpenID Connect reference](https://docs.github.com/en/actions/reference/security/oidc), AWS에 잇기: [OIDC in AWS](https://docs.github.com/en/actions/how-tos/secure-your-work/security-harden-deployments/oidc-in-aws)
> - 역할 만들기: [Create a role for OIDC federation](https://docs.aws.amazon.com/IAM/latest/UserGuide/id_roles_create_for-idp_oidc.html), 올리는 데 필요한 권한: [Pushing an image to ECR](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-push-iam.html)
>
> **{{39}}**
>
> - 안전하게 쓰기: [Secure use reference](https://docs.github.com/en/actions/reference/security/secure-use), 이벤트의 차이: [Events that trigger workflows](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows)
> - 액션이 바뀐 사고: [CVE-2025-30066](https://github.com/advisories/GHSA-mrrh-fwg8-r2c3), 캐시의 울타리: [Dependency caching](https://docs.github.com/en/actions/reference/workflows-and-actions/dependency-caching), 외부 PR을 거절하는 [checkout 7](https://github.com/actions/checkout/blob/v7.0.1/README.md)
> - 도구: [Syft](https://github.com/anchore/syft) 1.58.0, [Trivy](https://github.com/aquasecurity/trivy) 0.77.0, [Cosign](https://github.com/sigstore/cosign) 3.1.7, 출처 증명: [Artifact attestations](https://docs.github.com/en/actions/concepts/security/artifact-attestations)

> [!note]- 11부. GitOps와 Argo CD
>
> **{{40}}**
>
> - 묻는 간격과 섞는 시간: [Automated Sync Policy](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/auto_sync/), 웹훅: [Git Webhook Configuration](https://argo-cd.readthedocs.io/en/release-3.2/operator-manual/webhook/)
> - 앞의 답을 기억해 두는 것: 소스의 [appcontroller.go](https://github.com/argoproj/argo-cd/blob/v3.2.0/controller/appcontroller.go)와 [reposerver/cache](https://github.com/argoproj/argo-cd/blob/v3.2.0/reposerver/cache/cache.go) (`revision-cache-expiration`)
> - 안의 구성: [Architecture](https://argo-cd.readthedocs.io/en/release-3.2/operator-manual/architecture/), 저장소 나누기: [Best Practices](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/best_practices/)
>
> **{{41}}**
>
> - 덧쓰기와 이미지 바꾸기, 이름의 지문: [Kustomize](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/), [Kustomize reference](https://github.com/kubernetes-sigs/kustomize/tree/master/examples)
> - Helm의 틀: [Chart Template Guide](https://helm.sh/docs/chart_template_guide/getting_started/), Argo CD가 Helm을 쓰는 법: [Helm in Argo CD](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/helm/)
>
> **{{42}}**
>
> - 상태의 뜻: [Core Concepts](https://argo-cd.readthedocs.io/en/release-3.2/core_concepts/), 자원마다의 규칙: [Resource Health](https://argo-cd.readthedocs.io/en/release-3.2/operator-manual/health/)
> - 울타리: [Projects](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/projects/), 자동일 때 되돌리기: [Automated Sync Semantics](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/auto_sync/)
>
> **{{43}}**
>
> - 되돌리기와 지우기: [Automated Sync Policy](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/auto_sync/), [Sync Options](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/sync-options/), 차례: [Sync Phases and Waves](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/sync-waves/), 무시하기: [Diff Customization](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/diffing/)
> - 필드의 주인: [Server-Side Apply](https://kubernetes.io/docs/reference/using-api/server-side-apply/)

> [!note]- 12부. 중단을 줄이는 배포와 복구
>
> **{{44}}**
>
> - 두 숫자와 기한: [Deployments](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/), 약속: [Disruptions](https://kubernetes.io/docs/concepts/workloads/pods/disruptions/), [Specifying a Disruption Budget](https://kubernetes.io/docs/tasks/run-application/configure-pdb/), 내보내기: [API-initiated Eviction](https://kubernetes.io/docs/concepts/scheduling-eviction/api-eviction/)
>
> **{{45}}**
>
> - 무게와 머리글로 나누기: [HTTPRoute](https://gateway-api.sigs.k8s.io/api-types/httproute/), [HTTP traffic splitting](https://gateway-api.sigs.k8s.io/guides/traffic-splitting/), Service의 길: [Virtual IPs and Service Proxies](https://kubernetes.io/docs/reference/networking/virtual-ips/)
> - 이름의 뜻: [BlueGreenDeployment](https://martinfowler.com/bliki/BlueGreenDeployment.html), [CanaryRelease](https://martinfowler.com/bliki/CanaryRelease.html)
>
> **{{46}}**
>
> - 잠금: [Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html), 바꾸기: [ALTER TABLE](https://www.postgresql.org/docs/17/sql-altertable.html), 인덱스: [CREATE INDEX](https://www.postgresql.org/docs/17/sql-createindex.html), 기다릴 시간: [lock_timeout](https://www.postgresql.org/docs/17/runtime-config-client.html)
> - 여러 걸음으로: [ParallelChange](https://martinfowler.com/bliki/ParallelChange.html)
>
> **{{47}}**
>
> - 되돌리기의 범위: [Rolling Back a Deployment](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/#rolling-back-a-deployment), [Automated Sync Policy](https://argo-cd.readthedocs.io/en/release-3.2/user-guide/auto_sync/), [git revert](https://git-scm.com/docs/git-revert)
> - 역할 나누기와 완화 먼저: [Google SRE Book, Managing Incidents](https://sre.google/sre-book/managing-incidents/)

> [!note]- 13부. 사용자가 겪는 문제를 관찰한다
>
> **{{48}}**
>
> - 세 기록과 번호 넘기기: [OpenTelemetry Signals](https://opentelemetry.io/docs/concepts/signals/), [Context propagation](https://opentelemetry.io/docs/concepts/context-propagation/), [W3C Trace Context](https://www.w3.org/TR/trace-context/), 자바 에이전트: [Java agent](https://opentelemetry.io/docs/zero-code/java/agent/)
> - 라벨을 적게: [Loki labels](https://grafana.com/docs/loki/latest/get-started/labels/), 뽑기: [Sampling](https://opentelemetry.io/docs/concepts/sampling/), nginx의 번호: [$request_id](https://nginx.org/en/docs/http/ngx_http_core_module.html#var_request_id)
>
> **{{49}}**
>
> - 가져오기와 `up`: [Jobs and instances](https://prometheus.io/docs/concepts/jobs_instances/), 모양 셋: [Metric types](https://prometheus.io/docs/concepts/metric_types/), `rate`와 `histogram_quantile`: [Functions](https://prometheus.io/docs/prometheus/latest/querying/functions/)
> - 퍼센타일을 평균 내지 않기: [Histograms and summaries](https://prometheus.io/docs/practices/histograms/), 라벨을 적게: [Naming](https://prometheus.io/docs/practices/naming/), 스프링의 지표: [Micrometer Prometheus](https://docs.micrometer.io/micrometer/reference/implementations/prometheus.html)
>
> **{{50}}**
>
> - 목표와 예산: [Google SRE Book: Service Level Objectives](https://sre.google/sre-book/service-level-objectives/), 소진 속도와 창 여럿: [SRE Workbook: Alerting on SLOs](https://sre.google/workbook/alerting-on-slos/)
> - 규칙과 시험: [Alerting rules](https://prometheus.io/docs/prometheus/latest/configuration/alerting_rules/), [Unit testing for rules](https://prometheus.io/docs/prometheus/latest/configuration/unit_testing_rules/), 묶기와 억제: [Alertmanager](https://prometheus.io/docs/alerting/latest/alertmanager/)
>
> **{{51}}**
>
> - 볼 신호 넷: [Google SRE Book: Monitoring Distributed Systems](https://sre.google/sre-book/monitoring-distributed-systems/), 화면을 코드로: [Grafana provisioning](https://grafana.com/docs/grafana/latest/administration/provisioning/)
> - 도구마다: [OpenTelemetry Collector](https://opentelemetry.io/docs/collector/), [Loki](https://grafana.com/docs/loki/latest/), [Tempo](https://grafana.com/docs/tempo/latest/), 관리형: [Amazon Managed Service for Prometheus](https://docs.aws.amazon.com/prometheus/latest/userguide/what-is-Amazon-Managed-Service-Prometheus.html)

> [!note]- 14부. 보안과 데이터 복구
>
> **{{52}}**
>
> - 쿠버네티스의 권한: [Using RBAC Authorization](https://kubernetes.io/docs/reference/access-authn-authz/rbac/), 노드의 권한 [Using Node Authorization](https://kubernetes.io/docs/reference/access-authn-authz/node/), 조심할 권한 [RBAC Good Practices](https://kubernetes.io/docs/concepts/security/rbac-good-practices/)
> - 신분증: [Managing Service Accounts](https://kubernetes.io/docs/reference/access-authn-authz/service-accounts-admin/)
> - 두 길: [IRSA](https://docs.aws.amazon.com/eks/latest/userguide/iam-roles-for-service-accounts.html), [EKS Pod Identity](https://docs.aws.amazon.com/eks/latest/userguide/pod-identities.html), 비교 [Service accounts](https://docs.aws.amazon.com/eks/latest/userguide/service-accounts.html), 사람은 [Access entries](https://docs.aws.amazon.com/eks/latest/userguide/access-entries.html)
>
> **{{53}}**
>
> - 저장할 때 잠그기: [Encrypting Confidential Data at Rest](https://kubernetes.io/docs/tasks/administer-cluster/encrypt-data/), EKS의 기본 [Default envelope encryption](https://docs.aws.amazon.com/eks/latest/userguide/envelope-encryption.html)
> - 밖의 창고: [External Secrets Operator](https://external-secrets.io/latest/introduction/overview/), 고르는 법 [Choosing the right AWS service for managing secrets](https://aws.amazon.com/blogs/security/how-to-choose-the-right-aws-service-for-managing-secrets-and-configurations/)
> - 바꾸기: [Alternating users rotation](https://docs.aws.amazon.com/secretsmanager/latest/userguide/tutorials_rotation-alternating.html), 빌드 비밀 [Build secrets](https://docs.docker.com/build/building/secrets/)
>
> **{{54}}**
>
> - Pod의 등급: [Pod Security Standards](https://kubernetes.io/docs/concepts/security/pod-security-standards/), 붙이는 법 [Pod Security Admission](https://kubernetes.io/docs/concepts/security/pod-security-admission/)
> - 길: [Network Policies](https://kubernetes.io/docs/concepts/services-networking/network-policies/), EKS [Limit Pod traffic with network policies](https://docs.aws.amazon.com/eks/latest/userguide/cni-network-policy.html)
> - 몫: [Resource Quotas](https://kubernetes.io/docs/concepts/policy/resource-quotas/), 여러 손님 [Multi-tenancy](https://kubernetes.io/docs/concepts/security/multi-tenancy/)
> - 줄마다의 벽: [Row Security Policies](https://www.postgresql.org/docs/17/ddl-rowsecurity.html)
>
> **{{55}}**
>
> - 되풀이하기: [Continuous Archiving and Point-in-Time Recovery](https://www.postgresql.org/docs/17/continuous-archiving.html), 논리 백업 [SQL Dump](https://www.postgresql.org/docs/17/backup-dump.html)
> - RDS: [Restoring to a specified time](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_PIT.html), [Backup retention period](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_WorkingWithAutomatedBackups.BackupRetention.html)
> - 목표 세우기: [AWS Well-Architected, Plan for Disaster Recovery](https://docs.aws.amazon.com/wellarchitected/latest/reliability-pillar/plan-for-disaster-recovery-dr.html)

> [!note]- 15부. 실제 운영과 사고 대응
>
> **{{56}}**
>
> - 사고 다루기: [Google SRE Book, Managing Incidents](https://sre.google/sre-book/managing-incidents/), [Emergency Response](https://sre.google/sre-book/emergency-response/)
> - 앞 로그와 종료 까닭: [Debug Running Pods](https://kubernetes.io/docs/tasks/debug/debug-application/debug-running-pod/)
>
> **{{57}}**
>
> - 비우기와 약속: [Safely Drain a Node](https://kubernetes.io/docs/tasks/administer-cluster/safely-drain-node/), [Specifying a Disruption Budget](https://kubernetes.io/docs/tasks/run-application/configure-pdb/)
> - 판의 차이: [Version Skew Policy](https://kubernetes.io/releases/version-skew-policy/), 사라진 API [Deprecated API Migration Guide](https://kubernetes.io/docs/reference/using-api/deprecation-guide/)
> - EKS: [Best practices for cluster upgrades](https://docs.aws.amazon.com/eks/latest/best-practices/cluster-upgrades.html), [Kubernetes version lifecycle](https://docs.aws.amazon.com/eks/latest/userguide/kubernetes-versions.html), [Managed node update behavior](https://docs.aws.amazon.com/eks/latest/userguide/managed-node-update-behavior.html)
>
> **{{58}}**
>
> - 단가: AWS Price List Bulk API의 서울 리전 파일. 가격표가 나온 날과 내려받은 날은 `infra/prices.json`에 적었어요
> - 길마다의 값: [NAT gateway pricing](https://aws.amazon.com/vpc/pricing/), [EC2 data transfer](https://aws.amazon.com/ec2/pricing/on-demand/), [EKS pricing](https://aws.amazon.com/eks/pricing/), [CloudWatch pricing](https://aws.amazon.com/cloudwatch/pricing/)
> - 줄이기: [Cost Optimization Pillar](https://docs.aws.amazon.com/wellarchitected/latest/cost-optimization-pillar/welcome.html)
>
> **{{59}}**
>
> - 사고 기록: [Google SRE Book, Postmortem Culture](https://sre.google/sre-book/postmortem-culture/)
> - 다섯 지표와 뜻의 바뀜: [DORA's software delivery performance metrics](https://dora.dev/guides/dora-metrics/), [A history of DORA's metrics](https://dora.dev/insights/dora-metrics-history/)

> [!note]- 16부. 돌멩이 서비스 통합 프로젝트와 기술 면접
>
> **{{60}}**
>
> - 되살리기: [systemd.service, Restart](https://www.freedesktop.org/software/systemd/man/latest/systemd.service.html), 노드가 꺼진 것을 아는 시간: [Node controller](https://kubernetes.io/docs/concepts/architecture/nodes/#node-controller)
> - 고르기: [AWS, Choosing a container service](https://docs.aws.amazon.com/decision-guides/latest/decision-guides/choosing-aws-container-service.html), 단가: AWS Price List Bulk API의 서울 리전 파일
>
> **{{61}}**
>
> - 이미지의 이름표: [OCI Image Spec, Annotations](https://github.com/opencontainers/image-spec/blob/main/annotations.md), 배포의 차례: [Argo CD Sync Phases and Waves](https://argo-cd.readthedocs.io/en/stable/user-guide/sync-waves/)
> - 곁에 켜는 컨테이너: [Sidecar Containers](https://kubernetes.io/docs/concepts/workloads/pods/sidecar-containers/)
>
> **{{62}}**
>
> - 0개로 줄인 앱과 HPA: [Horizontal Pod Autoscaling](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/)
> - 사본과 되살리기: [PostgreSQL 17, pg_dump](https://www.postgresql.org/docs/17/app-pgdump.html), [pg_restore](https://www.postgresql.org/docs/17/app-pgrestore.html)
>
> **{{63}}**
>
> - 넘겨받을 때 보는 것: [Google SRE Book, Launch Coordination Checklist](https://sre.google/sre-book/launch-checklist/), [AWS Operational Readiness Reviews](https://docs.aws.amazon.com/wellarchitected/latest/framework/ops_ready_to_support_const_orr.html)
