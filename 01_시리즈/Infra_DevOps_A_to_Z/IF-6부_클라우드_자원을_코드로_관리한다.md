---
tags: [infra, java, spring]
---
# 6부. 클라우드 자원을 코드로 관리한다 ^part-06

이전: [[IF-5부_AWS_네트워크와_클라우드_자원|5부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식|7부]]

> [!abstract] 6부에서 할 수 있게 되는 일
> 클릭으로 만들던 자원을 **파일로 적고, 바뀔 것을 미리 읽고, 여럿이 안전하게** 바꿔요. 위험한 변경을 적용 전에 거절하고, 이미 있는 자원을 지우지 않고 들여와요. 그리고 Terraform이 맡을 것과 맡지 않을 것에 줄을 그어요.

![[if-p6_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-6부_클라우드_자원을_코드로_관리한다#^if-20\|20장]] | IaC가 있으면 환경을 다시 만들 수 있을까? | 다시 만들 수 있는 것과 없는 것을 갈라요 |
| [[IF-6부_클라우드_자원을_코드로_관리한다#^if-21\|21장]] | plan과 apply 사이에 무엇이 바뀔 수 있을까? | 계획을 읽고, 위험한 계획을 거절하게 만들어요 |
| [[IF-6부_클라우드_자원을_코드로_관리한다#^if-22\|22장]] | 여러 사람이 같은 상태를 다루면 어떻게 할까? | 잠그고, 나누고, 들여오고, 되찾아요 |
| [[IF-6부_클라우드_자원을_코드로_관리한다#^if-23\|23장]] | 어떤 자원은 Terraform이 만들고 어떤 것은 Argo CD가 맡을까? | 자원마다 주인을 하나로 정해요 |

> [!note] 이번 부의 실험
> Terraform 1.13.5를 진짜로 돌렸어요. 계정이 필요 없는 `terraform_data`는 내 컴퓨터의 상태 파일만 바꿔요. AWS 자원은 5부처럼 **가짜 AWS**(`moto 5.2.7`)에 만들었고, 상태를 두는 S3도 가짜예요. 쿠버네티스는 kind로 띄운 진짜 API 서버예요. 진짜 AWS에서는 돌려 보지 않았어요.

---

## 20장. IaC가 있으면 환경을 다시 만들 수 있을까? ^if-20

**먼저 알면 좋은 것**: [[IF-5부_AWS_네트워크와_클라우드_자원#^if-16|16장]]과 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-17|17장]]에서 그린 네트워크 · 이전 [[IF-5부_AWS_네트워크와_클라우드_자원#^if-19|19장]] · 다음 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-21|21장]]

### 먼저 답부터

**자원의 모양은 코드로 다시 만들 수 있어요. 하지만 그 안의 데이터와, 코드에 적지 않고 손으로 만든 것은 돌아오지 않아요. 그래서 코드와 백업이 둘 다 필요해요.**

![[if-20-1_코드와_상태와_진짜.svg]]

- **무엇을 하라**가 아니라 **어떤 모습이어야 하는지** 적어요.
- 두 번 돌려도 하나예요. 이미 있으면 만들지 않아요.
- 다시 만든 자원은 **번호가 달라요.** 번호를 베껴 쓴 곳은 깨져요.

### 먼저 예상해 보세요

> 5부의 자원 41개를 모두 코드로 적었어요. 어느 날 환경이 통째로 사라졌어요. 코드를 다시 적용하면 무엇이 돌아오고 무엇이 안 돌아올까요?

### 할 일을 적으면 두 개가 되고, 모습을 적으면 하나예요

자원을 콘솔에서 클릭하는 대신 파일로 적어 두는 방식을 **IaC**(Infrastructure as Code, 코드로 관리하는 인프라)라고 해요. 가장 쉬운 방법은 명령을 대본에 적는 거예요.

```bash src=20-twice.sh#script
by_hand() {
  awsc ec2 create-vpc --cidr-block 10.30.0.0/16 \
    --tag-specifications 'ResourceType=vpc,Tags=[{Key=Name,Value=by-hand}]' \
    > /dev/null
}
```

이 대본을 한 번 더 돌리면 VPC가 하나 더 생겨요. "만들어라"라고 적었으니까요. **Terraform**은 "이런 VPC가 있어야 한다"라고 적어요. 돌릴 때마다 지금 있는 것과 견줘요.

```hcl src=infra/small/main.tf#body lines=10-19
resource "aws_vpc" "main" {
  cidr_block = "10.30.0.0/16"
  tags       = { Name = var.name }
}

resource "aws_subnet" "app" {
  vpc_id            = aws_vpc.main.id
  cidr_block        = cidrsubnet(aws_vpc.main.cidr_block, 8, 1)
  availability_zone = data.aws_availability_zones.here.names[0]
}
```

![[if-20-2_두_번_시키면.svg]]

```text out=scripts/20-twice lines=5-7
두 번째 apply가 한 말:
  No changes. Your infrastructure matches the configuration.
  Apply complete! Resources: 0 added, 0 changed, 0 destroyed.
```

두 번째에는 바꿀 것이 없다고 말하고 끝나요. 대본도 "이미 있는지"를 먼저 물으면 되지만, 자원마다 그 물음을 직접 짜야 해요. 이름이 바뀌거나 값이 달라진 경우까지요.

### 다섯 가지 조각으로 적어요

| 조각 | 하는 일 | 위 예에서 |
|---|---|---|
| **공급자**(provider) | 어느 회사의 API를 부를지. AWS용, 쿠버네티스용이 따로 있어요 | `hashicorp/aws` 6.75.0 |
| **변수**(variable) | 환경마다 바꿀 값 | `name` |
| **데이터 조회**(data) | 이미 있는 것을 읽기만 해요. 만들지 않아요 | 쓸 수 있는 가용 영역 |
| **리소스**(resource) | 있어야 할 것. 만들고 고치고 지워요 | VPC, 서브넷 |
| **출력**(output) | 다른 사람이나 도구에게 알려 줄 값 | 서브넷의 번호 |

순서는 적지 않아요. 서브넷에 `aws_vpc.main.id`라고 적으면 Terraform이 "VPC가 먼저"라는 것을 알아내요.

```mermaid
flowchart TD
    D["data: 가용 영역 읽기"] --> S["aws_subnet.app"]
    V["aws_vpc.main"] --> S
    S --> O["output: subnet_id"]
```

```text out=scripts/20-twice lines=9-15
[코드가 알아낸 순서]
  data.aws_availability_zones.here: Reading...
  data.aws_availability_zones.here: Read complete after 1s
  aws_vpc.main: Creating...
  aws_vpc.main: Creation complete after 0s
  aws_subnet.app: Creating...
  aws_subnet.app: Creation complete after 0s
```

서로 기대지 않는 자원은 한꺼번에 만들어요(기본 10개씩). 글에 적은 순서는 상관없어요.

**정확히 말하면** 참조로 드러나지 않는 순서도 있어요. 권한 정책이 먼저 붙어 있어야 앱이 켜지는 경우처럼요. 그럴 때만 `depends_on`으로 직접 적어요. 남발하면 한꺼번에 할 수 있는 일도 줄을 서요.

### 계정 없이 첫 계획을 세워요

클라우드가 없어도 연습할 수 있어요. Terraform에 들어 있는 `terraform_data`는 값을 상태 파일에 적기만 해요. [[IF-4부_Docker와_실행_환경#^if-12|12장]]에서 이미지에, [[IF-5부_AWS_네트워크와_클라우드_자원#^if-19|19장]]에서 DB에 매긴 예산을 여기에 적었어요. 앱의 Pod가 늘 때 DB 연결이 몇 개까지 열리는지예요.

```hcl src=lab08/tf-sample/main.tf lines=14-23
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
```

빈 폴더에서 차례로 돌려요. 바꿀 값은 없어요. 내 컴퓨터의 파일만 바뀌어요.

```bash
terraform init -backend=false -input=false   # 공급자를 받고 폴더를 준비해요
terraform validate                           # 문법과 타입만 봐요
terraform plan -input=false -out=local.plan  # 무엇이 바뀔지 보고 파일로 남겨요
terraform apply -input=false local.plan      # 그 계획대로만 바꿔요
terraform output -raw pool_ceiling           # 144
```

```text out=scripts/20-first lines=9-15
  # terraform_data.capacity will be created
  + resource "terraform_data" "capacity" {
      + id     = (known after apply)
      + input  = 144
      + output = (known after apply)
    }
Plan: 1 to add, 0 to change, 0 to destroy.
```

앞의 `+`는 새로 만든다는 뜻이에요. `(known after apply)`는 만들어 봐야 아는 값이에요. 끝나면 폴더에 `terraform.tfstate`가 생겨요. 이 파일이 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-22|22장]]의 주인공이에요.

| 폴더의 파일 | Git에 넣나요? | 까닭 |
|---|---|---|
| `*.tf` | 넣어요 | 있어야 할 모습이에요 |
| `.terraform.lock.hcl` | 넣어요 | 공급자의 정확한 버전과 지문. 동료도 같은 것을 받아요 |
| `.terraform/` | 안 넣어요 | 받은 공급자. 다시 받으면 돼요 |
| `terraform.tfstate` | **절대 안 돼요** | 비밀번호가 그대로 들어 있을 수 있어요 |
| `*.plan` | 안 돼요 | 여기에도 비밀번호가 들어 있어요 |

이 예제는 바깥 공급자를 쓰지 않아 잠금 파일이 생기지 않았어요. 실습 폴더의 AWS 예제에서는 생겨요.

### 일부러 깨 봐요: 환경을 통째로 없앴어요

5부의 자원 41개를 가짜 AWS에 만들었어요. 그리고 코드에 **없는** 일을 세 가지 했어요. 사진 버킷을 손으로 만들고, DB 스냅샷을 뜨고, 급하다고 보안 그룹에 규칙을 하나 넣었어요. 그다음 가짜 AWS를 비우고 코드를 다시 적용했어요.

```text out=scripts/20-rebuild lines=1-6
Apply complete! Resources: 41 added, 0 changed, 0 destroyed. (89초)
VPC 번호: vpc-dbe02d0099b9e41f8
환경이 통째로 사라졌어요
계획: Plan: 41 to add, 0 to change, 0 to destroy.
Apply complete! Resources: 41 added, 0 changed, 0 destroyed. (85초)
VPC 번호: vpc-bde37ed2e22f1aa2e
```

![[if-20-3_다시_만들_수_있는_것.svg]]

41개는 돌아왔어요. 손으로 한 세 가지는 흔적도 없어요. 계획에도 안 나와요. Terraform은 **자기가 적은 것만** 알아요. 예상 문제의 답이에요.

VPC의 번호도 달라졌어요. 다른 팀이 옛 번호를 설정 파일에 베껴 썼다면 그쪽이 깨져요.

**고친 뒤**: 손으로 만든 버킷과 규칙은 코드로 옮겨요([[IF-6부_클라우드_자원을_코드로_관리한다#^if-22|22장]]의 들여오기). 데이터는 백업에 맡겨요. 백업은 **그 환경과 함께 사라지지 않는 곳**에 둬요([[IF-14부_보안과_데이터_복구#^if-54|54장]]). 번호는 베끼지 말고 출력값이나 이름으로 찾아요.

**그래도 남는 위험**: 가짜 AWS에서는 몇 분이었지만 진짜에서는 DB 하나를 켜는 데만 여러 분이 걸려요. 계정의 한도, 인증서 발급, DNS가 퍼지는 시간도 있어요. "코드가 있으니 금방"인지는 **빈 계정에 만들어 봐야** 알아요.

### 무엇을 고를까요

| | 잘 맞는 때 | 대가 |
|---|---|---|
| **콘솔과 문서** | 배울 때, 한 번 쓰고 버릴 때 | 누가 왜 바꿨는지 안 남아요. 똑같이 다시 못 해요 |
| **CloudFormation, CDK** | AWS만 써요. 상태를 AWS가 맡아 줘요 | AWS 밖의 것(GitHub, 모니터링)은 어려워요 |
| **Terraform**, OpenTofu | 여러 회사의 것을 한 방식으로 | 상태 파일을 우리가 지켜야 해요 |
| **Pulumi** | 익숙한 프로그래밍 언어로 쓰고 싶어요 | 코드가 자유로운 만큼 읽기 어려워질 수 있어요 |
| **Ansible** | 이미 있는 서버 **안**을 설정해요 | 자원을 만들고 지우는 데는 덜 맞아요 |

**정확히 말하면** Terraform은 1.6부터 사업용 소스 공개 라이선스(BSL)를 써요. 우리처럼 자기 인프라에 쓰는 것은 되지만 Terraform과 겨루는 상품을 만드는 것은 제한돼요. OpenTofu는 이 변경에 반대해 갈라진 오픈 소스예요. 상태 파일은 Terraform 1.5까지의 것과 맞는다고 해요. 새 기능은 저마다 달라져요.

> [!example] 실무에서 만나면
> 처음 맡은 저장소가 진짜와 같은지부터 봐요. 셋 다 읽기만 해요.
> ```bash
> terraform init -input=false && terraform providers  # 어떤 공급자를 쓰나
> terraform state list | wc -l                        # 몇 개를 맡고 있나
> terraform plan -input=false -lock=false | tail -20  # 코드와 진짜가 다른가
> ```
> "아무것도 안 고쳤는데 계획에 변경이 나와요"는 누가 콘솔에서 바꿨거나 공급자의 버전이 다르다는 신호예요. **바로 apply하지 말고** 까닭부터 찾아요.

### 일곱 질문으로 정리하면

| 질문 | 코드로 관리하는 인프라 |
|---|---|
| **왜 필요한가** | 클릭은 기록이 안 남고 똑같이 다시 할 수 없어서 |
| **푸는 문제** | 환경을 다시 만들기, 바꾸기 전에 리뷰하기, dev와 prod를 같게 맞추기 |
| **안에서 하는 일** | 코드와 상태와 진짜를 견줘 차이만큼 API를 불러요 |
| **없으면 생기는 일** | 운영 환경의 설정을 아는 사람이 퇴사하면 아무도 몰라요 |
| **쓸 때와 안 쓸 때** | 두 번 이상 만들 것, 오래 둘 것에 써요. 잠깐의 실험은 콘솔이 빨라요 |
| **대안과 대가** | CloudFormation은 상태를 맡아 주지만 AWS에 묶여요 |
| **고장 나면** | 계획을 다시 세워 차이를 읽어요. 급한 손질은 나중에 꼭 코드로 옮겨요 |

### 스스로 확인하기

**핵심 세 문장**

1. 할 일이 아니라 있어야 할 모습을 적어서, 몇 번을 돌려도 결과가 같아요.
2. 코드는 모양을 돌려주고 데이터는 백업이 돌려줘요.
3. 코드에 없는 것은 Terraform이 있는지도 몰라요.

**직접 풀어 보기**: 급한 장애 때 콘솔에서 보안 그룹 규칙을 하나 넣어 살렸어요. 다음 날 동료가 다른 것을 바꾸려고 apply하면 그 규칙은 어떻게 될까요? 규칙을 따로따로 적었을 때와, 보안 그룹 안에 한 덩어리로 적었을 때를 나눠 생각해 보세요. 이어서 [[IF_연습문제#^ex-20|연습문제 20]]. 해설은 [[IF_연습문제_해설#^sol-20|해설 20]].

**면접 질문**: "IaC를 도입하면 무엇이 좋아지고, 무엇은 여전히 해결되지 않습니까?" [[IF_면접_질문#^iv-20|면접 질문 20]]

- 꼬리 질문: 이미 콘솔로 만든 운영 환경이 있다면 어떻게 옮기시겠습니까?

**다음 장으로**: 계획을 보고 "좋아요" 했어요. 그런데 적용은 30분 뒤예요. 그사이 무엇이 달라질 수 있을까요?

### 출처

- 다섯 조각과 순서: [Terraform language](https://developer.hashicorp.com/terraform/language), 계정 없는 연습용 자원: [terraform_data](https://developer.hashicorp.com/terraform/language/resources/terraform-data)
- 공급자의 버전을 잠그기: [Dependency Lock File](https://developer.hashicorp.com/terraform/language/files/dependency-lock)
- 라이선스: [Terraform LICENSE](https://github.com/hashicorp/terraform/blob/main/LICENSE), [OpenTofu FAQ](https://opentofu.org/faq/)
- 실행한 것: `scripts/20-first`, `scripts/20-twice`, `scripts/20-rebuild`. 관련 실습 [[IF_검증_기록과_참고자료#^d01|D01]], [[IF_검증_기록과_참고자료#^d02|D02]]. **증거의 수준**: `terraform_data`는 진짜로 돌렸고, AWS 자원은 가짜 AWS예요. 진짜 계정에서 다시 만드는 시간은 재지 못했어요. 확인한 날 2026-12-25.

---

## 21장. plan과 apply 사이에 무엇이 바뀔 수 있을까? ^if-21

**먼저 알면 좋은 것**: [[IF-6부_클라우드_자원을_코드로_관리한다#^if-20|20장]]의 구성과 상태 · 이전 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-20|20장]] · 다음 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-22|22장]]

### 먼저 답부터

**계획은 세운 순간의 사진이에요. 그사이 다른 사람이 Terraform으로 바꾸면 적용이 거절돼요. 하지만 콘솔에서 바꾼 것은 알아채지 못하고 덮어써요. 계획을 짧게 두고, 거절할 조건을 코드에 적어요.**

![[if-21-1_계획과_적용_사이.svg]]

- 저장한 계획은 **본 그대로만** 적용돼요. 다시 묻지 않아요.
- 종료 코드 0은 바꿀 것 없음, 2는 있음, 1은 오류예요.
- 적용하다 실패해도 **되돌리지 않아요.** 고치고 다시 돌려 앞으로 가요.

### 먼저 예상해 보세요

> 10시에 계획을 저장하고 리뷰를 받았어요. 10시 15분에 누가 콘솔에서 VPC의 이름표를 `do-not-touch`로 바꿨어요. 10시 30분에 저장한 계획을 적용하면 어떻게 될까요? 경고가 나올까요?

### 네 걸음이 하는 일이 달라요

| 명령 | 하는 일 | 진짜 자원을 바꾸나요? |
|---|---|---|
| `init` | 공급자를 받고 상태가 있는 곳에 이어요 | 아니요 |
| `validate` | 문법과 타입을 봐요. 계정도 상태도 안 봐요 | 아니요 |
| `plan` | 진짜를 읽어 상태와 코드에 견줘요 | 아니요 |
| `apply` | 계획대로 API를 부르고, 하나가 끝날 때마다 상태에 적어요 | **네** |

`validate`가 통과해도 계획이 실패할 수 있고, 계획이 통과해도 적용이 실패할 수 있어요. 이미 쓰는 이름인지, 한도를 넘는지는 진짜로 만들어 봐야 알아요.

계획의 기호부터 읽어요. 위험한 것은 아래로 갈수록 커요.

| 기호 | 뜻 | 살펴볼 것 |
|---|---|---|
| `+` | 새로 만들어요 | 이미 있는 것을 또 만드는 건 아닌가 |
| `~` | 그 자리에서 고쳐요 | 고치는 동안 재시작하나. DB의 크기를 바꾸면 멈출 수 있어요 |
| `-` | 지워요 | 데이터가 든 것인가 |
| `-/+` | **지우고 새로 만들어요** | 어떤 값 때문인가. `# forces replacement`를 찾아요 |

```text out=scripts/22-adopt lines=33-36
    # aws_subnet.app must be replaced
    # aws_vpc.core must be replaced
  Plan: 2 to add, 0 to change, 2 to destroy.
    ~ cidr_block = "10.30.0.0/16" -> "10.40.0.0/16" # forces replacement
```

주소 범위 한 줄을 고쳤을 뿐인데 VPC와 그 안의 서브넷까지 새로 만든대요. 주소 범위는 만든 뒤 바꿀 수 없는 값이라서요. 진짜라면 그 안의 앱과 DB도 갈 곳을 잃어요.

### 0도 1도 아닌 2가 있어요

CI에서 계획을 돌리려면 종료 코드로 갈라야 해요. `-detailed-exitcode`를 붙이면 셋으로 나뉘어요.

```text out=scripts/21-plan lines=1-5
한 일                     종료 코드  마지막 말
처음. 아직 아무것도 없음  2          Plan: 1 to add, 0 to change, 0 to destroy.
적용한 뒤 그대로 (D03)    0          No changes.
평시 9개로 바꿈           2          Plan: 0 to add, 1 to change, 0 to destroy.
평시 11개로 바꿈 (D04)    1          Error: Resource precondition failed DB budget exceeded
```

보통 프로그램은 0이 아니면 실패예요. 그래서 CI가 **2를 실패로 여기고** 빨간불을 켜요. 이렇게 받아요.

```bash
terraform plan -input=false -detailed-exitcode -out=pr.plan; code=$?
case $code in
  0) echo "바꿀 것 없음" ;;
  2) echo "바꿀 것 있음. 리뷰를 기다려요" ;;
  *) echo "계획 실패"; exit 1 ;;
esac
```

### 넘치는 계획은 사람이 아니라 코드가 거절해요

평시 Pod를 10개에서 11개로 늘리는 PR이에요. 숫자 하나만 바뀌어서 리뷰하는 사람은 지나쳐요. 배포하는 동안에는 추가 1개와 종료 중 1개가 더 있어요. 13개가 풀을 12씩 열면 156개예요. 예산은 144개고요.

```hcl src=lab08/tf-sample/main.tf lines=25-33
resource "terraform_data" "capacity" {
  input = local.demand
  lifecycle {
    precondition {
      condition     = local.demand <= local.available
      error_message = "DB budget exceeded"
    }
  }
}
```

`precondition`은 계획을 세울 때 확인해요. 틀리면 적용까지 가지 못해요. 앞의 표에서 11개로 바꾼 줄이 그 결과예요.

![[if-21-2_예산을_넘는_계획은_거절해요.svg]]

종료 중인 Pod가 하나뿐이라는 것은 **가정**이에요. 종료가 오래 걸려 셋이 겹치면 평시 10개도 넘쳐요.

```text out=scripts/21-plan lines=10-12
  평시 10개: (10 + 1 + 3) × 12 = 168 → 거절
  평시 9개: (9 + 1 + 3) × 12 = 156 → 거절
  평시 8개: (8 + 1 + 3) × 12 = 144 → 통과
```

| 거절하는 곳 | 무엇을 보나 | 예 |
|---|---|---|
| `validation` | 변수 하나의 값 | 2 이상의 정수인가 |
| `precondition` | 여러 값의 관계 | 연결의 합이 예산 안인가 |
| `postcondition`, `check` | 만든 뒤의 진짜 값 | 인증서가 살아 있나 |
| `prevent_destroy` | 지우는 계획 | 운영 DB를 지우려 하나 |

**정확히 말하면** 이 검사는 **적어 둔 숫자**를 봐요. 지금 진짜로 열린 연결 수를 보지 않아요. HPA가 Pod를 늘리는 것도 몰라요. 그래서 [[IF-9부_용량_오토스케일링과_EKS#^if-33|33장]]에서 HPA의 최댓값에 같은 예산을 다시 걸어요.

### 상태가 바뀌면 낡은 계획은 못 써요

계획을 저장한 사이 동료가 먼저 적용했어요.

```bash src=21-plan.sh#stale
# 내가 계획을 저장해요
terraform plan -input=false -var steady=9 -out=mine.plan > /dev/null
# 그사이 동료가 바꿔요
terraform apply -input=false -auto-approve -var steady=8 > /dev/null
# 저장해 둔 계획을 적용해요
terraform apply -input=false -no-color mine.plan 2>&1 |
  grep -E 'Error|stale|applied' | sed 's/^│ */  /'
```

```text out=scripts/21-plan lines=15-17
Error: Saved plan is stale
The given plan file can no longer be applied because the state was changed by
  지금 값: 120
```

상태에는 **몇 번째 판인지** 번호가 있어요. 계획은 자기가 본 번호를 기억해요. 적용할 때 번호가 다르면 거절해요. 값은 동료가 바꾼 120 그대로예요. 할 일은 계획을 다시 세우고 다시 리뷰받는 거예요.

```mermaid
sequenceDiagram
    participant A as 나
    participant S as 상태
    participant B as 동료
    A->>S: plan 저장 (7판을 봄)
    B->>S: apply (8판이 됨)
    A->>S: 저장한 계획을 apply
    S-->>A: 거절. 7판이 아니에요
```

### 콘솔에서 바꾼 것은 못 알아채요

이번에는 동료가 Terraform이 아니라 콘솔에서 이름표를 바꿨어요. 상태의 번호는 그대로예요.

```bash src=21-between.sh#between
# 이름표만 바꾸는 계획을 저장해요
terraform plan -input=false -var name=pebble-new -out=mine.plan > /dev/null
# 그사이 누가 콘솔에서 바꿔요
awsc ec2 create-tags --resources "$id" --tags Key=Name,Value=do-not-touch
printf 'plan을 저장한 뒤 콘솔에서 바꿈\t%s\n' "$(name)"
# 승인받은 계획을 적용해요
terraform apply -input=false -no-color mine.plan > a.log 2>&1; c=$?
```

```text out=scripts/21-between lines=1-7
때                              VPC의 이름표
처음                            pebble-dev
plan을 저장한 뒤 콘솔에서 바꿈  do-not-touch
저장한 계획을 적용              pebble-new

적용의 종료 코드: 0, Apply complete! Resources: 0 added, 1 changed, 0 destroyed.
화면에서 do-not-touch가 나온 줄: 0개
```

경고가 없어요. `do-not-touch`는 화면에 한 번도 안 나왔고 사라졌어요. 예상 문제의 답이에요. 저장한 계획을 적용할 때 Terraform은 진짜를 **다시 읽지 않아요.** 승인받은 그대로 하는 것이 약속이니까요.

줄이는 방법은 셋이에요. 계획과 적용 사이를 짧게 해요. 적용 바로 앞에서 계획을 다시 세워 승인받은 것과 견줘요. 그리고 운영 환경의 콘솔에는 **읽기 권한만** 줘요.

### 일부러 깨 봐요: 중간에 실패했어요

네트워크, DB, 앞문을 차례로 만드는데 둘째에서 실패하게 했어요.

```text out=scripts/21-partial lines=3-6
종료 코드: 1
Error running command 'exit 3': exit status 3. Output: 
  진짜로 만든 것: network
  상태에 적힌 것: database(더럽혀짐), network
```

![[if-21-3_중간에_실패하면.svg]]

네트워크는 남아 있어요. DB의 트랜잭션과 달라요. 전부 되돌려 주지 않아요. DB는 만들다 말았으니 **더럽혀졌다**(tainted)고 적어 두고, 다음에 지우고 새로 만들어요.

**고친 뒤**: 원인을 고치고 다시 계획해요. 되돌리려고 `destroy`부터 하지 않아요.

```text out=scripts/21-partial lines=9-14
  # terraform_data.database is tainted, so must be replaced
  # terraform_data.entry will be created
  Plan: 2 to add, 0 to change, 1 to destroy.

[다시 apply]
Apply complete! Resources: 2 added, 0 changed, 1 destroyed.
```

**그래도 남는 위험**: 더럽혀졌다고 적힌 것이 **데이터가 든 DB**라면 다음 적용이 지워요. 계획에서 `is tainted`를 보면 멈추고, 진짜로 쓸 만한 상태면 `terraform untaint 주소`로 표시를 떼요.

다 쓴 예제를 지울 때도 계획부터 봐요. 내 것이 아닌 이름이 보이면 멈춰요.

```bash src=21-clean.sh#clean
terraform plan -destroy -input=false -out=clean.plan > /dev/null
others=$(terraform show -json clean.plan | $PY -c "
import json, sys
for r in json.load(sys.stdin)['resource_changes']:
    if r['address'] != 'terraform_data.capacity': print(r['address'])")
# 모르는 것이 보이면 멈춰요
[ -z "$others" ] || { echo "다른 자원이 있어요: $others"; exit 1; }
terraform apply -input=false -no-color clean.plan | grep 'Apply complete'
```

### 무엇을 고를까요

| 적용하는 방법 | 좋은 점 | 대가 |
|---|---|---|
| 내 컴퓨터에서 `apply` | 가장 빨라요 | 누가 언제 무엇을 했는지 안 남아요. 모두에게 강한 권한이 필요해요 |
| **PR에서 plan, 병합 뒤 CI가 apply** | 리뷰와 기록이 남아요. 권한이 CI 한 곳에 모여요 | 병합 뒤 실패하면 main과 진짜가 달라요 |
| PR에서 plan과 apply, 그다음 병합 | main에는 성공한 것만 남아요 | 여러 PR의 순서를 잡아 주는 도구가 필요해요(Atlantis 등) |
| 관리형 서비스(HCP Terraform) | 상태, 잠금, 승인, 기록을 함께 줘요 | 요금과, 상태를 밖에 맡기는 부담 |

이 책은 둘째를 써요. [[IF-10부_CI와_소프트웨어_공급망#^if-37|37장]]에서 키 없이 AWS 권한을 받는 법을, [[IF-10부_CI와_소프트웨어_공급망#^if-39|39장]]에서 승인하는 자리를 만들어요.

> [!example] 실무에서 만나면
> 계획이 300줄이면 사람은 안 읽어요. 지우는 것과 새로 만드는 것만 뽑아요.
> ```bash
> terraform show -json pr.plan | jq -r '.resource_changes[]
>   | select(.change.actions | index("delete"))
>   | "\(.change.actions | join("+"))  \(.address)"'
> ```
> 나온 줄이 하나라도 있으면 다른 사람의 승인을 하나 더 받게 CI에서 막아요. 한 자원만 골라 적용하는 `-target`은 사고 때만 써요. 나머지와 어긋난 채로 남거든요.

### 일곱 질문으로 정리하면

| 질문 | plan과 apply |
|---|---|
| **왜 필요한가** | 되돌리기 어려운 변경을 바꾸기 전에 읽고 싶어서 |
| **푸는 문제** | 뜻밖의 삭제와 교체를 미리 보기, 리뷰한 그대로만 적용하기 |
| **안에서 하는 일** | 진짜를 읽어 상태와 코드에 견주고, 할 일의 순서를 세워 파일로 남겨요 |
| **없으면 생기는 일** | 이름 하나를 고쳤는데 DB가 새로 만들어진 것을 끝난 뒤에 알아요 |
| **쓸 때와 안 쓸 때** | 운영 환경은 언제나 저장한 계획으로. 혼자 쓰는 연습 환경은 바로 apply해도 돼요 |
| **대안과 대가** | 적용 바로 앞에서 다시 계획하면 안전하지만 승인받은 것과 다를 수 있어 견주는 일이 생겨요 |
| **고장 나면** | 상태에 무엇이 적혔는지 보고, 원인을 고쳐 다시 계획해요. 손으로 지우지 않아요 |

### 스스로 확인하기

**핵심 세 문장**

1. 저장한 계획은 상태가 바뀌면 거절되지만, 콘솔에서 바꾼 것은 말없이 덮어써요.
2. 종료 코드 2는 실패가 아니라 바꿀 것이 있다는 뜻이에요.
3. 적용은 트랜잭션이 아니에요. 된 것은 남고, 고친 뒤 이어서 해요.

**직접 풀어 보기**: 풀을 12에서 9로 줄이면 평시 Pod는 몇 개까지 될까요(추가 1개, 종료 중 1개)? 풀을 줄이는 것이 공짜가 아닌 까닭도 적어 보세요. 이어서 [[IF_연습문제#^ex-21|연습문제 21]]. 해설은 [[IF_연습문제_해설#^sol-21|해설 21]].

**면접 질문**: "terraform plan을 리뷰했는데 apply에서 사고가 났습니다. 어떤 경우가 있습니까?" [[IF_면접_질문#^iv-21|면접 질문 21]]

- 꼬리 질문: apply가 절반쯤 하다가 실패하면 어떻게 하시겠습니까?

**다음 장으로**: 낡은 계획을 거절해 준 것은 상태 파일이었어요. 이 파일은 어디에 두고, 누가 만질 수 있어야 할까요?

### 출처

- 계획의 걸음과 종료 코드, `-target`과 `-refresh-only`: [terraform plan](https://developer.hashicorp.com/terraform/cli/commands/plan)
- 저장한 계획은 묻지 않고 적용, 실패해도 되돌리지 않음: [terraform apply](https://developer.hashicorp.com/terraform/cli/commands/apply)
- 조건으로 거절하기: [Custom conditions](https://developer.hashicorp.com/terraform/language/expressions/custom-conditions)
- 실행한 것: `scripts/21-plan`, `scripts/21-partial`, `scripts/21-between`, `scripts/21-clean`. 관련 실습 [[IF_검증_기록과_참고자료#^d03|D03]], [[IF_검증_기록과_참고자료#^d04|D04]], [[IF_검증_기록과_참고자료#^d05|D05]], [[IF_검증_기록과_참고자료#^d06|D06]]. **증거의 수준**: 콘솔에서 바꾼 경우는 가짜 AWS에서, 나머지는 `terraform_data`로 확인했어요. 확인한 날 2026-12-25.

---

## 22장. 여러 사람이 같은 상태를 다루면 어떻게 할까? ^if-22

**먼저 알면 좋은 것**: [[IF-6부_클라우드_자원을_코드로_관리한다#^if-21|21장]]의 계획과 상태 기록 · 이전 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-21|21장]] · 다음 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-23|23장]]

### 먼저 답부터

**상태는 코드의 이름과 진짜 자원의 번호를 잇는 장부예요. 한 곳에 두고, 한 번에 한 사람만 쓰게 잠그고, 옛 판을 남기고, 볼 수 있는 사람을 줄여요. 그리고 환경과 팀마다 장부를 나눠 실수가 번지지 않게 해요.**

![[if-22-1_상태는_이름과_번호의_장부.svg]]

- 장부를 잃으면 코드가 있어도 **내 것을 못 알아봐요.**
- 잠금은 **기본으로 켜져 있지 않아요.** S3에서는 `use_lockfile`을 적어야 해요.
- `sensitive`는 화면만 가려요. 장부에는 **그대로** 적혀요.

### 먼저 예상해 보세요

> 코드에서 `aws_vpc.main`을 `aws_vpc.core`로 이름만 바꿨어요. 진짜 VPC에는 손대지 않았어요. 계획에는 무엇이 나올까요?

### 장부는 한 곳에 두고 잠가요

상태가 각자의 컴퓨터에 있으면 내 장부와 동료의 장부가 달라져요. 그래서 함께 보는 곳에 둬요. 이 자리를 **백엔드**라고 해요. AWS를 쓰면 보통 S3예요.

```hcl src=infra/state/main.tf#backend
terraform {
  required_version = ">= 1.11, < 2.0"
  backend "s3" {
    bucket       = "pebble-tfstate"
    key          = "dev/network/terraform.tfstate" # 환경과 팀마다 다른 자리
    region       = "ap-northeast-2"
    encrypt      = true
    use_lockfile = true # 같은 자리에 .tflock을 만들어 잠가요
  }
}
```

동료가 적용하는 동안 내가 계획을 돌려 봤어요.

```bash src=22-lock.sh#both
(cd "$TMP/a"                                       # 동료의 폴더
 terraform apply -no-color -auto-approve -var owner=mate -var slow=6 > a.log 2>&1) &
until_ok 40 'ls_ | grep -q tflock'; say "버킷 안:"; ls_
(cd "$TMP/b"                                       # 내 폴더
 terraform plan -no-color -input=false -var owner=me > b.log 2>&1)
say "내 종료 코드: $?"
```

```text out=scripts/22-lock lines=3-12
버킷 안:
  dev/network/terraform.tfstate.tflock
내 종료 코드: 1
Error: Error acquiring the state lock
  Path:      pebble-tfstate/dev/network/terraform.tfstate
  Operation: OperationTypeApply
  Created:   2026-12-25 09:05:13.595202901 +0000 UTC
동료: Apply complete! Resources: 1 added, 0 changed, 0 destroyed.
버킷 안:
  dev/network/terraform.tfstate
```

상태 옆에 `.tflock` 파일이 생겼고, 나는 거절당했어요. 오류에는 **누가 무엇을 언제부터** 하는지 적혀 있어요. 잠금이 없었다면 둘이 같은 장부를 읽고 저마다 고쳐 써요. 나중에 쓴 사람의 것만 남아요.

```mermaid
sequenceDiagram
    participant B as 동료
    participant S as S3
    participant A as 나
    B->>S: .tflock이 없으면 만들기
    S-->>B: 만들었어요
    A->>S: .tflock이 없으면 만들기
    S-->>A: 이미 있어요 (거절)
    B->>S: 새 상태 쓰고 .tflock 지우기
```

CI에서는 바로 실패하기보다 잠깐 기다리는 편이 나아요. `-lock-timeout=60s`를 붙이니 동료가 끝난 뒤 이어서 성공했어요.

**정확히 말하면** 예전에는 S3만으로 잠글 수 없어 DynamoDB 표를 하나 더 뒀어요. 지금은 S3의 "없을 때만 쓰기"로 잠가요. DynamoDB 방식은 **없앨 예정**이라고 문서에 적혀 있어요. 옛 저장소에서 `dynamodb_table`을 보면 옮길 때예요.

### 장부를 나누면 실수도 나뉘어요

연습 환경을 지우려고 `destroy`를 쳤어요. 장부가 하나라면 운영 환경까지 지워져요. 환경마다 폴더와 장부를 나눴어요. 부품은 하나를 함께 써요.

```hcl src=infra/envs/prod/main.tf#call
module "network" {
  source = "../modules/network"
  env    = "prod"
  cidr   = "10.20.0.0/16"
  zones  = 2
}
```

```text out=scripts/22-envs lines=3-7
상태의 자리: dev/network/terraform.tfstate prod/network/terraform.tfstate

때                    dev의 VPC  prod의 VPC
처음                  1          1
dev 폴더에서 destroy  0          1
```

![[if-22-2_상태를_나누면_실수도_나뉘어요.svg]]

| 무엇으로 나누나 | 까닭 | 이 책의 자리 |
|---|---|---|
| **환경** | dev의 실수가 prod에 닿지 않게. 계정까지 나누면 더 확실해요 | `dev/…`, `prod/…` |
| **바뀌는 때** | 해마다 한 번 바뀌는 VPC와 자주 바뀌는 것을 떼어 놓게 | `prod/network`, `prod/data`, `prod/cluster` |
| **맡은 팀** | 남의 것을 바꿀 권한이 없게 | 팀마다 다른 IAM 역할 |

너무 잘게 나누면 장부끼리 값을 주고받는 일이 늘어요. 처음에는 환경 × 셋 정도면 돼요.

Terraform의 **워크스페이스**도 장부를 나눠 주지만, 같은 코드와 같은 권한을 쓰고 지금 어느 쪽인지 화면에 잘 안 보여요. 운영과 연습을 가르는 데는 폴더가 안전해요.

### 이미 있는 것은 지우지 말고 들여와요

콘솔로 만든 VPC가 있어요. 코드를 쓰고 바로 적용하면 **하나를 더** 만들어요. 장부에 없으니까요. `import`로 번호를 알려 줘요.

```bash src=22-adopt.sh#import lines=1-6
cat > import.tf <<EOF
import {
  to = aws_vpc.main
  id = "$id"
}
EOF
```

```text out=scripts/22-adopt lines=3-10
들여오기 전의 계획:
    # aws_subnet.app will be created
    # aws_vpc.main will be created
  Plan: 2 to add, 0 to change, 0 to destroy.
들여오는 계획:
    # aws_subnet.app will be created
    # aws_vpc.main will be updated in-place
  Plan: 1 to import, 1 to add, 1 to change, 0 to destroy.
```

`2 to add`가 `1 to import`로 바뀌었어요. 코드에 적은 이름표가 진짜에는 없어서 고칠 것도 하나 나왔어요. 들여올 때의 목표는 **지우기와 새로 만들기가 0**인 계획이에요. `~`가 나오면 진짜를 바꿀지 코드를 진짜에 맞출지 하나씩 정해요. 보통은 먼저 코드를 진짜에 맞춰요.

이름을 바꿀 때도 같아요.

![[if-22-3_이름만_바꿨는데_다_지운대요.svg]]

```text out=scripts/22-adopt lines=14-21
이름만 바꾸면:
    # aws_subnet.app must be replaced
    # aws_vpc.core will be created
    # aws_vpc.main will be destroyed
  Plan: 2 to add, 0 to change, 2 to destroy.
moved를 적으면:
    # aws_vpc.main has moved to aws_vpc.core
  Plan: 0 to add, 0 to change, 0 to destroy.
```

장부에는 `main`이 있는데 코드에는 `core`만 있으니 "하나는 지우고 하나는 만들라"로 읽어요. `moved`를 적으면 장부의 이름만 고쳐요. 예상 문제의 답이에요. 부품(module)으로 옮길 때도 똑같이 적어요.

### 콘솔에서 바꾼 것은 계획에 나와요

누가 이름표를 손으로 바꿨어요(외부 변경). 코드와 진짜가 어긋난 이 상태를 **드리프트**(drift)라고 해요.

```text out=scripts/22-adopt lines=24-30
-refresh-only:
    # aws_vpc.core has changed
    ~ "Name" = "pebble-dev" -> "changed-by-hand"
보통 계획:
    # aws_vpc.core will be updated in-place
  Plan: 0 to add, 1 to change, 0 to destroy.
    ~ "Name" = "changed-by-hand" -> "pebble-dev"
```

| 명령 | 하는 일 | 쓸 때 |
|---|---|---|
| `plan -refresh-only` | 진짜와 장부의 차이만 보여 줘요. 적용하면 **장부를** 진짜에 맞춰요 | 무엇이 바뀌었나 조사할 때 |
| 그냥 `plan` | 진짜를 **코드에** 맞추는 계획을 세워요 | 손으로 바꾼 것을 되돌릴 때 |

손으로 바꾼 것이 옳았다면(장애 때 급히 늘린 용량) 코드를 고쳐요. 틀렸다면 적용해 되돌려요. 날마다 새벽에 계획을 돌려 종료 코드 2면 알리게 해 두면 하루 안에 알아요.

### 비밀번호는 장부에 그대로 남아요

비밀번호를 세 가지 방법으로 넘기고, 화면과 파일을 뒤졌어요.

```hcl src=infra/state/secret.tf#secret lines=1-20
variable "seen" {
  type      = string
  sensitive = true # 화면에서만 가려요
}
variable "once" {
  type      = string
  sensitive = true
  ephemeral = true # 계획 파일에도 적지 않아요
}
resource "aws_ssm_parameter" "plain" {
  name  = "/lab/plain"
  type  = "SecureString"
  value = var.seen # 상태 파일에 그대로 남아요
}
resource "aws_ssm_parameter" "writeonly" {
  name             = "/lab/writeonly"
  type             = "SecureString"
  value_wo         = var.once # 보내기만 하고 적어 두지 않아요
  value_wo_version = 1        # 값을 바꿀 때 이 번호를 올려요
}
```

```text out=scripts/22-secret lines=1-4
넘긴 방법                 화면    저장한 계획  상태 파일  AWS에 들어간 값
value, sensitive 변수     없어요  남아요       남아요     lab-only-pw-1
value_wo, sensitive 변수  없어요  남아요       없어요     lab-only-pw-2
value_wo, ephemeral 변수  없어요  없어요       없어요     lab-only-pw-3
```

`sensitive`는 화면만 가려요. `_wo`로 끝나는 **쓰기 전용** 인자(Terraform 1.11부터)는 장부에 안 적어요. 그래도 보통 변수로 넘기면 저장한 계획에는 남아요. 변수에 `ephemeral = true`까지 붙여야 둘 다에서 빠져요.

가장 좋은 답은 Terraform이 비밀번호를 **모르게** 하는 거예요. RDS가 비밀번호를 만들어 Secrets Manager에 넣게 하고(`manage_master_user_password`), Terraform은 그 자리의 이름만 알아요([[IF-14부_보안과_데이터_복구#^if-53|53장]]).

### 일부러 깨 봐요: 적용하다가 컴퓨터가 꺼졌어요

적용 중인 프로세스를 강제로 죽였어요. 잠금을 풀 사람이 없어요.

```text out=scripts/22-lock lines=18-21
버킷 안:
  dev/network/terraform.tfstate
  dev/network/terraform.tfstate.tflock
내 종료 코드: 1
```

이제 아무도 계획조차 못 세워요. 오류에 적힌 번호로 풀어요.

```bash src=22-lock.sh#unlock lines=1-5
# 오류에 적힌 잠금 번호로 풀어요
id=$(grep -oE 'ID: +[0-9a-f-]{36}' "$TMP/b/b.log" | grep -oE '[0-9a-f-]{36}')
cd "$TMP/b"
terraform force-unlock -force "$id" 2>&1 | grep -oE 'successfully unlocked' | head -1
terraform plan -no-color -input=false -var owner=me | grep -E '^Plan:|tainted|must be'
```

```text out=scripts/22-lock lines=22-24
successfully unlocked
  # terraform_data.note must be replaced
Plan: 1 to add, 0 to change, 1 to destroy.
```

**고친 뒤**: 푼 다음에는 반드시 계획부터 봐요. 죽은 적용이 하던 일은 장부에 안 적혔을 수 있어요. 진짜는 이미 바뀌었는데 장부는 옛것이에요. 그럴 때는 `import`로 다시 이어요.

**그래도 남는 위험**: 동료가 **아직 적용하는 중**인데 풀면 둘이 함께 써요. 풀기 전에 오류의 `Who`와 `Created`를 보고 그 사람에게 물어봐요. CI의 일이면 그 실행이 정말 끝났는지 봐요. 버킷의 버전 관리를 켜 두면 망가진 장부를 옛 판으로 되돌릴 수 있어요.

### 무엇을 고를까요

| 상태를 두는 곳 | 좋은 점 | 대가 |
|---|---|---|
| 내 컴퓨터 | 준비할 것이 없어요 | 혼자 쓰는 연습에만. 잃으면 끝이에요 |
| Git 저장소 | 판이 남아요 | **쓰지 않아요.** 잠금이 없고 비밀번호가 기록에 영원히 남아요 |
| **S3**와 잠금 파일 | 싸고, 권한과 암호화와 판 관리를 AWS 것으로 | 버킷을 먼저 손으로 만들어야 해요. 그 버킷의 권한이 곧 인프라 전체의 권한이에요 |
| HCP Terraform 등 | 잠금, 승인, 기록, 화면까지 | 요금. 상태를 밖에 맡겨요 |

> [!example] 실무에서 만나면
> 상태 버킷을 처음 만들 때 넣을 것이에요. `BUCKET`을 바꿔요.
> ```bash
> aws s3api put-bucket-versioning --bucket BUCKET \
>   --versioning-configuration Status=Enabled
> aws s3api put-public-access-block --bucket BUCKET \
>   --public-access-block-configuration "BlockPublicAcls=true,\
> IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true"
> # 몇 판, 몇 개
> terraform state pull | jq '{serial, resources: (.resources | length)}'
> ```
> `terraform state rm`은 진짜를 지우지 않고 장부에서만 빼요. 다음 계획이 **또 만들겠다**고 하니 `import`와 짝으로 써요. 먼저 `terraform state pull > backup.tfstate`로 떠 둬요. 진짜 S3에서는 돌려 보지 못했어요.

### 일곱 질문으로 정리하면

| 질문 | 상태와 잠금 |
|---|---|
| **왜 필요한가** | 코드의 이름만으로는 어느 VPC가 내 것인지 알 수 없어서 |
| **푸는 문제** | 이름과 번호 잇기, 낡은 계획 거절하기, 지워야 할 것 알아채기 |
| **안에서 하는 일** | 자원마다 번호와 마지막 값을 JSON에 적고, 쓸 때마다 판 번호를 올려요 |
| **없으면 생기는 일** | 있는 것을 또 만들어요. 잠금이 없으면 한쪽의 변경이 사라져요 |
| **쓸 때와 안 쓸 때** | 둘 이상이 만지거나 CI가 돌리면 원격 상태와 잠금을 꼭 써요 |
| **대안과 대가** | CloudFormation은 AWS가 장부를 맡아요. 대신 AWS 밖은 못 봐요 |
| **고장 나면** | 누가 쥐었는지 묻고, 백업을 뜨고, 풀고, 계획부터 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 상태는 이름과 번호의 장부라서, 잃으면 있는 자원을 또 만들어요.
2. 잠금은 켜야 켜지고, 강제로 풀기 전에 쥔 사람에게 물어봐요.
3. 이름을 바꿀 때는 `moved`, 이미 있는 것은 `import`를 적어 지우기가 0인 계획을 만들어요.

**직접 풀어 보기**: 상태 파일을 실수로 지웠고 버전 관리도 꺼져 있었어요. 진짜 자원 41개는 잘 돌고 있어요. 서비스를 멈추지 않고 되찾는 순서를 적어 보세요. 이어서 [[IF_연습문제#^ex-22|연습문제 22]]. 해설은 [[IF_연습문제_해설#^sol-22|해설 22]].

**면접 질문**: "Terraform 상태 파일은 왜 필요하고, 팀에서는 어떻게 관리하십니까?" [[IF_면접_질문#^iv-22|면접 질문 22]]

- 꼬리 질문: 잠금이 풀리지 않고 남아 있으면 무엇부터 하시겠습니까?

**다음 장으로**: 장부를 나눠 팀끼리는 안 싸워요. 그런데 Terraform과 **다른 자동화**가 같은 칸을 고치면요?

### 출처

- S3 백엔드와 `use_lockfile`, DynamoDB 방식의 예고, 버전 관리 권고: [Backend Type: s3](https://developer.hashicorp.com/terraform/language/backend/s3)
- 잠금과 강제로 풀기: [State locking](https://developer.hashicorp.com/terraform/language/state/locking), 이름 바꾸기: [Refactor modules](https://developer.hashicorp.com/terraform/language/modules/develop/refactoring), 들여오기: [Import existing resources](https://developer.hashicorp.com/terraform/language/import/single-resource)
- 장부에 남는 비밀번호, 쓰기 전용 인자: [Manage sensitive data](https://developer.hashicorp.com/terraform/language/manage-sensitive-data), 워크스페이스의 한계: [Workspaces](https://developer.hashicorp.com/terraform/cli/workspaces)
- 실행한 것: `scripts/22-lock`, `scripts/22-envs`, `scripts/22-adopt`, `scripts/22-secret`. 관련 실습 [[IF_검증_기록과_참고자료#^d06|D06]]. **증거의 수준**: 잠금은 진짜 Terraform이 가짜 S3에 걸었어요. 진짜 S3와 IAM 권한은 확인하지 못했어요. 확인한 날 2026-12-25.

---

## 23장. 어떤 자원은 Terraform이 만들고 어떤 것은 Argo CD가 맡을까? ^if-23

**먼저 알면 좋은 것**: [[IF-6부_클라우드_자원을_코드로_관리한다#^if-22|22장]]의 상태의 경계 · 이전 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-22|22장]] · 다음 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-24|24장]]

### 먼저 답부터

**한 칸의 주인은 하나여야 해요. 오래 가고 지우면 큰일 나는 네트워크, DB, 클러스터는 Terraform이, 하루에도 몇 번 바뀌는 앱은 Argo CD가 맡아요. 둘 다 맡기면 서로의 변경을 끝없이 되돌려요.**

![[if-23-1_오래_가는_것과_자주_바뀌는_것.svg]]

- 가르는 기준은 **바뀌는 때**와 **지웠을 때의 크기**예요.
- 두 자동화가 같은 칸을 고치면 둘 다 "성공"이라고 말해요. **오류가 안 나요.**
- 경계에서는 값을 **건네줘요.** 같은 것을 두 번 적지 않아요.

### 먼저 예상해 보세요

> Terraform은 앱의 Pod를 2개로, Argo CD는 Git에 적힌 대로 4개로 알고 있어요. 둘 다 몇 분마다 돌아요. 이용자가 많은 저녁, Pod는 몇 개일까요?

### 둘 다 "모습을 적는" 도구지만 일하는 때가 달라요

**Argo CD**는 쿠버네티스 안에서 돌며 Git에 적힌 모습을 클러스터에 맞추는 프로그램이에요([[IF-11부_GitOps와_Argo_CD#^if-42|42장]]). Terraform도 쿠버네티스의 앱을 만들 수 있어요. 그래서 헷갈려요.

| | Terraform | Argo CD |
|---|---|---|
| 도는 때 | 누가 `apply`할 때만 | **늘** 지켜보며 맞춰요 |
| 기억하는 곳 | 상태 파일 | Git과 클러스터. 따로 장부가 없어요 |
| 잘하는 것 | 클라우드의 자원, 의존 순서, 적용 전 계획 | 앱을 자주 바꾸기, 손으로 바꾼 것을 곧바로 되돌리기 |
| 약한 것 | 적용 사이에 바뀐 것을 몰라요 | 쿠버네티스 밖의 자원 |
| 멈추면 | 아무 일도 없어요 | 앱은 계속 돌고, 새 변경만 안 들어가요 |

### 자원마다 주인을 한 명 적어요

돌멩이 서비스의 표예요. "바꾸려면"이 곧 그 자원의 PR을 올릴 저장소예요.

| 자원 | 주인 | 바꾸려면 | 까닭 |
|---|---|---|---|
| VPC, 서브넷, NAT | Terraform `network` | 인프라 저장소의 PR | 해마다 몇 번. 지우면 모두 멈춰요 |
| RDS, S3 | Terraform `data` | 인프라 저장소, 승인 둘 | 데이터가 들어 있어요 |
| EKS와 노드 그룹, IAM 역할 | Terraform `cluster` | 인프라 저장소 | 권한은 한 곳에서 봐야 해요 |
| **Argo CD 자신** | Terraform이 처음 한 번 | 그 뒤에는 Argo CD가 자기를 맡아요 | 닭과 달걀. 누군가는 먼저 넣어야 해요 |
| 컨트롤러, 모니터링 같은 애드온 | Argo CD | 배포 저장소의 PR | 쿠버네티스 안에 살아요 |
| 앱의 Deployment, Service, 설정 | Argo CD | 배포 저장소의 PR | 하루에 몇 번 바뀌어요 |
| Pod의 개수 | **HPA** | HPA의 최소와 최대만 Git에서 | 몇 분마다 바뀌어요([[IF-9부_용량_오토스케일링과_EKS#^if-33\|33장]]) |
| DB의 표 구조 | 앱의 마이그레이션 | 앱 저장소의 PR | 앱의 코드와 함께 가요([[IF-12부_중단을_줄이는_배포와_복구#^if-46\|46장]]) |

**정확히 말하면** 정답은 하나가 아니에요. 애드온을 Terraform에 두는 팀도 많아요. 중요한 것은 표가 **있다**는 것과 같은 줄에 주인이 둘이 아니라는 거예요.

### 경계에서는 값을 건네줘요

앱은 DB의 주소를 알아야 해요. DB는 Terraform이 만들고 앱은 Argo CD가 맡아요. 주소를 Git에 손으로 베끼면 DB를 새로 만든 날 틀려요.

```mermaid
flowchart TD
    T["Terraform이 DB를 만들고<br/>주소를 Parameter Store에 적어요"] --> P["/pebble/prod/db-url"]
    P --> E["클러스터의 External Secrets가 읽어<br/>Secret을 만들어요"]
    E --> A["앱의 Pod가 써요"]
    G["Git에는 이름만<br/>/pebble/prod/db-url"] --> E
```

Git에는 값이 아니라 **값이 있는 자리의 이름**을 적어요. DB가 바뀌어도 이름은 그대로예요.

클러스터를 만드는 코드와 클러스터 **안**을 채우는 코드도 나눠요. 쿠버네티스 공급자의 문서가 따로 적용하라고 권해요. 한 번에 하면 아직 없는 클러스터의 주소로 접속하려다 알기 어려운 오류가 나요.

### API 서버는 칸마다 주인을 기억해요

쿠버네티스는 자원의 **칸마다** 누가 마지막으로 적었는지 남겨요. 다툼을 찾을 때 가장 먼저 볼 곳이에요.

![[if-23-3_칸마다_쥔_이가_있어요.svg]]

```text out=scripts/23-owner lines=17-19
  gitops                     Apply   replicas
  HashiCorp                  Update  progressDeadlineSeconds, revisionHistoryLimit, selector, strategy, template
  kube-controller-manager    Update  (상태만)
```

Terraform이 만든 `replicas`를 GitOps 쪽이 **서버 쪽 적용**(server-side apply)으로 달라고 하면, 처음에는 거절해요.

```text out=scripts/23-owner lines=3-5
Terraform이 만든 뒤: 2개
GitOps 쪽이 자기 것도 달라고 하면:
  conflict with "HashiCorp" using apps/v1 .spec.replicas
```

"이 칸은 `HashiCorp`가 쥐고 있어요"라는 뜻이에요. 이 오류를 귀찮다고 `--force-conflicts`로 넘기면 다툼이 시작돼요.

### 일부러 깨 봐요: 둘이 번갈아 고쳐요

Terraform 코드에는 2개, Git에는 4개라고 적었어요.

```bash src=23-owner.sh#fight
{ printf '바퀴\tGitOps가 맞춘 뒤\tTerraform이 맞춘 뒤\t설정이 바뀐 횟수(generation)\n'
  for r in 1 2 3; do
    git_side --force-conflicts > /dev/null; g=$(live)
    tf_side; n=$(k get deploy ride -o jsonpath='{.metadata.generation}')
    printf '%s\t%s개\t%s개\t%s\n' $r "$g" "$(live)" "$n"
  done; } | table
```

![[if-23-2_둘이_번갈아_고쳐요.svg]]

```text out=scripts/23-owner lines=8-14
바퀴  GitOps가 맞춘 뒤  Terraform이 맞춘 뒤  설정이 바뀐 횟수(generation)
1     4개               2개                  3
2     4개               2개                  5
3     4개               2개                  7
계획만 봐도 보여요:
  ~ replicas                  = "4" -> "2"
  Plan: 0 to add, 1 to change, 0 to destroy.
```

둘 다 성공이라고 말해요. 하지만 Pod는 넷이 됐다 둘이 됐다 해요. 예상 문제의 답은 **마지막에 돈 쪽에 달렸다**는 거예요. 저녁에 누가 VPC를 고치려고 Terraform을 돌리면, 아무 상관 없는 앱의 Pod가 절반으로 줄어요. 계획에 `replicas "4" -> "2"`가 나오지만 VPC만 보던 사람은 지나쳐요.

**고친 뒤**: 주인을 한 명으로 정해요. 가장 좋은 것은 Terraform에서 Deployment를 **아예 빼는** 거예요. 진짜는 남기고 장부에서만 빼려면 `removed`를 적어요.

```bash src=23-owner.sh#removed
# 코드에서 앱을 지우고
sed -i '/^resource "kubernetes_deployment_v1"/,/^}/d' main.tf
cat >> main.tf <<'EOF'
removed {
  from = kubernetes_deployment_v1.ride
  lifecycle { destroy = false }          # 진짜는 지우지 않아요
}
EOF
```

```text out=scripts/23-owner lines=26-27
Apply complete! Resources: 0 added, 0 changed, 0 destroyed.
장부에 남은 것: 0개, 진짜 Pod: 4개
```

당장 못 빼면 다투는 칸만 놓아줘요.

```bash src=23-owner.sh#fix lines=1-3
sed -i 's/#hook/lifecycle { ignore_changes = [spec[0].replicas] }/' main.tf
tf_side; say "Terraform을 돌린 뒤: $(live)개"
terraform plan -no-color -input=false -detailed-exitcode > /dev/null; say "다시 계획한 종료 코드: $?"
```

```text out=scripts/23-owner lines=22-23
Terraform을 돌린 뒤: 4개
다시 계획한 종료 코드: 0
```

**그래도 남는 위험**: `ignore_changes`는 다툼을 멈출 뿐 **진짜 값을 안 보이게** 해요. 누가 0개로 바꿔도 Terraform은 조용해요. 그리고 처음 만들 때는 여전히 2개로 만들어요. Argo CD와 HPA 사이에도 똑같은 다툼이 나요. [[IF-11부_GitOps와_Argo_CD#^if-40|40장]]에서 `replicas`를 Git에서 빼요.

### 무엇을 고를까요

| 나누는 방법 | 맞는 때 | 대가 |
|---|---|---|
| 모두 Terraform | 앱이 한둘이고 자주 안 바뀌어요 | 앱 배포마다 인프라의 장부를 잠가요. 손으로 바뀐 것을 늦게 알아요 |
| **인프라는 Terraform, 클러스터 안은 Argo CD** | 앱이 여럿이고 날마다 배포해요 | 경계에서 값을 건네는 장치가 필요해요 |
| 모두 쿠버네티스에서(Crossplane, ACK) | 플랫폼 팀이 있고 개발자가 DB도 Git으로 신청해요 | 클러스터가 죽으면 인프라를 바꿀 길도 막혀요. 클러스터 자신은 누가 만들지 남아요 |

> [!example] 실무에서 만나면
> "값을 바꿨는데 자꾸 돌아와요"는 누가 쥐었는지부터 봐요. `ride`를 내 것으로 바꿔요.
> ```bash
> kubectl get deploy ride --show-managed-fields -o json |
>   jq -r '.metadata.managedFields[] | "\(.time)  \(.manager)  \(.operation)"'
> ```
> `argocd-controller`와 다른 이름이 몇 분 간격으로 번갈아 나오면 다툼이에요. HPA는 `kube-controller-manager`로 나와요. AWS 자원이면 CloudTrail에서 누가 그 API를 불렀는지 봐요.

### 일곱 질문으로 정리하면

| 질문 | 자원의 소유권 |
|---|---|
| **왜 필요한가** | 자동화가 여럿이면 저마다 자기 기준으로 "고치기" 때문에 |
| **푸는 문제** | 서로 되돌리기, 어디를 고쳐야 하는지 모르기, 권한이 너무 넓은 것 |
| **안에서 하는 일** | 자원과 칸마다 주인을 적고, 나머지는 읽기만 하게 해요 |
| **없으면 생기는 일** | 아무도 안 건드렸는데 값이 바뀌어요. 기록은 모두 성공이에요 |
| **쓸 때와 안 쓸 때** | 자동화가 둘이 되는 날부터 적어요. 하나뿐이면 표가 필요 없어요 |
| **대안과 대가** | 하나로 모으면 경계가 없어지지만 그 도구가 못하는 일까지 시키게 돼요 |
| **고장 나면** | 칸의 주인을 확인하고, 한쪽을 멈추고, 코드에서 그 칸을 빼요 |

### 스스로 확인하기

**핵심 세 문장**

1. 바뀌는 때와 지웠을 때의 크기로 Terraform과 Argo CD의 몫을 갈라요.
2. 같은 칸에 주인이 둘이면 오류 없이 값이 오가요.
3. 경계에서는 값이 아니라 값이 있는 자리의 이름을 건네요.

**직접 풀어 보기**: ALB를 Terraform으로 만들었는데, 클러스터의 컨트롤러도 Ingress를 보고 ALB를 하나 만들었어요. 이름이 어느 쪽을 가리켜야 할까요? 주인을 어떻게 정하겠어요? 이어서 [[IF_연습문제#^ex-23|연습문제 23]]. 해설은 [[IF_연습문제_해설#^sol-23|해설 23]].

**면접 질문**: "Terraform과 Argo CD를 함께 쓸 때 경계를 어떻게 나누십니까?" [[IF_면접_질문#^iv-23|면접 질문 23]]

- 꼬리 질문: 이미 둘이 같은 자원을 관리하고 있다면 어떻게 떼어 내시겠습니까?

**다음 장으로**: 원하는 모습을 적으면 누군가 맞춰 준다는 생각은 쿠버네티스에서 한가운데로 와요. 컨트롤 플레인은 누가 무엇을 맞추고 있을까요?

### 출처

- 칸마다 주인과 충돌: [Server-Side Apply](https://kubernetes.io/docs/reference/using-api/server-side-apply/)
- 클러스터와 그 안을 따로 적용하라는 권고: [Kubernetes Provider, Stacking with managed cluster resources](https://registry.terraform.io/providers/hashicorp/kubernetes/latest/docs#stacking-with-managed-kubernetes-cluster-resources)
- 칸을 놓아주기: [lifecycle](https://developer.hashicorp.com/terraform/language/meta-arguments/lifecycle), 장부에서만 빼기: [removed block](https://developer.hashicorp.com/terraform/language/block/removed), Argo CD가 볼 칸을 고르기: [Diff customization](https://argo-cd.readthedocs.io/en/stable/user-guide/diffing/)
- 실행한 것: `scripts/23-owner`. **증거의 수준**: Terraform과 API 서버는 진짜예요. GitOps 쪽은 `kubectl apply --server-side`로 흉내 냈고, 진짜 Argo CD는 [[IF-11부_GitOps와_Argo_CD#^if-42|42장]]에서 돌려요. Parameter Store에서 값을 받아 오는 것은 [[IF-14부_보안과_데이터_복구#^if-53|53장]]에서 해 봐요. 확인한 날 2026-12-25.

---
