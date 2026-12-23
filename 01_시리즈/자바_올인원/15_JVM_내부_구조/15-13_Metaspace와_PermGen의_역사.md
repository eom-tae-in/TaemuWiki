---
id: "15-13"
title: Metaspace와 PermGen의 역사
part: "[[15-00_JVM_내부_구조_지도]]"
level: 3
since: "8"
checked_jdk: 25
status: review
prereq: ["[[15-11_런타임_데이터_영역]]", "[[15-10_커스텀_클래스_로더와_클래스_언로딩]]", "[[07-02_String_Pool과_intern]]"]
aliases: [Metaspace, 메타스페이스, PermGen, Permanent Generation, 퍼머넌트 영역, 영구 세대, "OutOfMemoryError: PermGen space", "OutOfMemoryError: Metaspace", "OutOfMemoryError: Compressed class space", MaxPermSize, MetaspaceSize, MaxMetaspaceSize, Compressed Class Space, CompressedClassSpaceSize, Metadata GC Threshold, 탄력적 Metaspace, Elastic Metaspace, JEP 122, JEP 387, VM.metaspace]
tags: [java/jvm, level/3, interview]
---

# 15-13. Metaspace와 PermGen의 역사 — 클래스 정보는 어디로 이사했나

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(15-11) HotSpot이 명세의 "메서드 영역"을 Metaspace로 구현하고, `static` 값과 문자열 풀은 힙에 둔다는 걸 봤어요. 클래스는 로더째 내려간다는 것도요(15-10).
> **이 노트**에서는 그 구조가 어떻게 생겨났는지 봐요. 자바 7까지는 힙 옆의 고정 크기 영역 **PermGen**에 클래스 정보, 문자열 풀, `static` 값이 함께 있었어요. 크기를 맞추기 어려워 `OutOfMemoryError: PermGen space`가 단골이었고, 자바 7과 8에 걸쳐 내용물이 하나씩 이사했어요. 지금의 Metaspace를 재 보니 메서드 1개짜리 클래스가 1,123 B, 50개짜리가 10,087 B였어요. 클래스를 계속 만들자 힙은 비어 있는데도 "Metadata GC Threshold"라는 이유로 GC가 일어났고, 4만 개를 버리자 확보했던 100.8 MiB가 1.1 MiB로 돌아왔어요. 옛 옵션 `-XX:MaxPermSize`를 주면 지금은 JVM이 아예 시작하지 않아요.
> **다음**은 힙에 있는 객체 하나의 내부 배치예요: [[15-14_객체의_메모리_레이아웃|15-14 객체의 메모리 레이아웃]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **자바 7까지 HotSpot은 클래스 메타데이터를 힙에 붙은 고정 크기 영역(PermGen)에 뒀고, 자바 8부터는 운영체제에서 필요한 만큼 받는 네이티브 메모리(Metaspace)에 둬요. 그사이 문자열 풀과 `static` 값은 힙으로, 심볼은 네이티브로 옮겨 갔어요.**

> [!tip] 🏭 자바 공장 비유 — 설계도 보관실의 이사
> 옛 공장은 **설계도 보관실**(메서드 영역)을 공용 창고(힙) 한쪽에 **고정 크기 방**(PermGen)으로 만들었어요. 그 방에 설계도뿐 아니라 공용 도장 보관함(문자열 풀)과 설비별 공용 선반(`static` 값)까지 들여놨어요. 방 크기는 공장을 지을 때 정해서(`-XX:MaxPermSize`), 협력 업체가 늘거나 재계약(재배포)이 잦으면 금방 꽉 찼어요.
> 그래서 이사를 했어요. 도장 보관함과 선반은 창고(힙)로 옮기고(자바 7), 설계도는 공장 밖 **별관**(Metaspace)으로 옮겼어요(자바 8). 별관은 필요한 만큼 땅을 빌려 쓰고(운영체제 메모리), 협력 업체 담당자 단위로 칸을 나눠 써서(로더별 덩어리), 업체가 나가면 그 칸을 통째로 돌려줘요.
>
> **비유가 깨지는 지점**: 별관은 기본적으로 **크기 제한이 없어요.** 땅을 계속 빌릴 수 있으니 PermGen처럼 금방 꽉 차진 않지만, 설계도가 새는(로더 누수) 공장은 땅을 끝없이 빌리다 건물주(컨테이너, 운영체제)에게 쫓겨나요(5절).

## 2. PermGen 시절 — 자바 7까지

HotSpot은 처음부터 메서드 영역을 **영구 세대**(Permanent Generation, PermGen)라는 이름으로 구현했어요. GC가 관리하는 힙의 세대(젊은 세대, 늙은 세대) 옆에 붙은 **세 번째 세대**였어요. "영구"라는 이름은 클래스처럼 오래 사는 것을 둔다는 뜻이었지만, 실제로는 전체 GC 때 함께 정리됐어요.

PermGen에 있던 것과 이사 간 곳이에요.

| 내용 | 자바 6까지 | 자바 7 | 자바 8 이후 |
|---|---|---|---|
| 클래스 구조, 메서드 바이트코드, 상수 풀 | PermGen | PermGen | **Metaspace**(네이티브) |
| 심볼(클래스·메서드 이름 문자열) | PermGen | 네이티브 메모리 | 네이티브 메모리 |
| 문자열 풀(`intern`, 리터럴) | PermGen | **힙** | 힙 |
| `static` 필드의 값 | PermGen(클래스 안) | **힙**(`Class` 객체 안) | 힙 |

PermGen의 문제는 **크기가 고정**이라는 점이었어요. 시작할 때 `-XX:MaxPermSize`로 상한을 정해야 했고(기본값은 수십 MiB 수준), 앱이 쓰는 클래스 수를 미리 알기 어려웠어요. 그래서 이런 상황마다 `java.lang.OutOfMemoryError: PermGen space`가 났어요.

- 애플리케이션 서버에서 **재배포**를 반복할 때 — 클래스 로더 누수(15-10)가 PermGen을 채웠어요.
- 프레임워크가 **실행 중에 클래스를 만들 때** — 프록시(CGLIB), JSP 컴파일, 스크립트 엔진.
- **`intern`을 많이 쓸 때** — 문자열 풀도 PermGen에 있었으니까요.

자바 7은 이 중 문자열과 `static` 값을 힙으로 빼서 PermGen의 부담을 줄였어요. 그리고 자바 8에서 PermGen 자체를 없앴어요(JEP 122). 오라클이 인수한 JRockit JVM에는 PermGen이 없었는데, 두 JVM을 하나로 합치는 과정에서 HotSpot도 그 방식을 따른 거예요.

옛 옵션은 지금 이렇게 돼요(실습 ⑤).

```
java -XX:MaxPermSize=256m -version
JDK 25 → Unrecognized VM option 'MaxPermSize=256m'  [시작 실패]
JDK 21 → Unrecognized VM option 'MaxPermSize=256m'  [시작 실패]
```

자바 8에서는 경고만 하고 무시했지만, 지금은 모르는 옵션이라 JVM이 시작하지 않아요. 오래된 시작 스크립트를 새 JDK로 옮길 때 가장 먼저 걸리는 줄이에요.

**핵심 정리** — PermGen(~자바 7) = 힙 옆 고정 크기 세대, 클래스·문자열 풀·`static` 값까지. 크기 맞추기 어려워 `PermGen space` OOM 단골. 7에서 문자열·`static`은 힙으로, 심볼은 네이티브로, 8에서 PermGen 제거 → Metaspace. `-XX:MaxPermSize`는 지금 시작 실패.

## 3. Metaspace — 클래스 하나는 몇 바이트일까

Metaspace는 **운영체제에서 직접 받는 네이티브 메모리**예요. 힙과 따로 있어서 `-Xmx`와 상관없고, 기본 상한도 없어요(`MaxMetaspaceSize` 기본값 = 사실상 무한). 클래스 로더마다 자기 몫의 덩어리를 받아 그 로더의 클래스 메타데이터를 넣고, 로더가 GC되면 덩어리째 돌려줘요(15-10의 `ClassLoaderData`).

Metaspace는 다시 두 칸으로 나뉘어요.

- **Compressed Class Space**: 클래스 구조체(`Klass`)만 담는 칸이에요. 객체 헤더의 압축된 클래스 포인터(15-14)가 가리키는 대상이라 한 덩어리로 모여 있어야 해서, 기본 1 GiB를 예약해 둬요.
- **나머지(non-class)**: 메서드, 바이트코드, 상수 풀, 어노테이션 같은 나머지 메타데이터예요.

ClassFile API로 메서드 수가 다른 클래스를 2,000개씩 만들어 올려 봤어요(실습 ①).

```
메서드  1개짜리 → Metaspace 전체  +2.14 MiB (클래스당  1,123 B) · 그중 Compressed Class Space +1.01 MiB (클래스당  531 B)
메서드 10개짜리 → Metaspace 전체  +4.98 MiB (클래스당  2,609 B) · 그중 Compressed Class Space +1.01 MiB (클래스당  529 B)
메서드 50개짜리 → Metaspace 전체 +19.24 MiB (클래스당 10,087 B) · 그중 Compressed Class Space +1.01 MiB (클래스당  529 B)
```

- **클래스 구조체는 약 530 B로 일정해요.** 메서드 수와 상관없어요(이 클래스들의 메서드는 모두 `static`이라 vtable(15-06)도 늘지 않아요).
- **메서드 하나에 약 220 B**씩 늘었어요((10,087 − 1,123) ÷ 49). 메서드 정보와 바이트코드, 그 메서드가 쓰는 상수 풀 항목이에요.
- 실제 앱의 클래스는 메서드도 많고 어노테이션, 제네릭 시그니처, 람다가 있어서 클래스당 수 KiB~수십 KiB예요. 클래스 2만 개짜리 스프링 앱이면 Metaspace가 100 MiB를 넘기도 해요.

JDK 클래스는 조금 달라요. 시작할 때 쓰는 JDK 클래스 대부분은 **CDS 아카이브**에서 메타데이터째 매핑돼서 Metaspace를 거의 쓰지 않아요. 실습 ⑥의 `jcmd VM.metaspace`가 "3,850 classes (822 shared)"라고 알려 준 822개가 그런 클래스예요. 15-01의 NMT에서 "Shared class space" 13.6 MiB로 따로 잡힌 몫이에요.

**핵심 정리** — Metaspace = 네이티브 메모리, `-Xmx`와 무관, 기본 상한 없음, 로더별 덩어리. Compressed Class Space(클래스 구조체, 1 GiB 예약) + 나머지. 실측 클래스 구조체 약 530 B, 메서드 하나 약 220 B. CDS로 매핑된 JDK 클래스는 Metaspace를 거의 안 씀.

## 4. Metaspace와 GC — 힙이 비어도 GC가 일어난다

Metaspace에는 상한이 없지만, **GC를 부르는 문턱**은 있어요. 처음 문턱은 `-XX:MetaspaceSize`(기본 21 MiB)이고, Metaspace 사용량이 문턱을 넘으면 JVM은 GC를 해서 클래스를 내릴 수 있는지 봐요. 그 뒤 남은 양에 맞춰 문턱을 올리거나 내려요(`MinMetaspaceFreeRatio` 40%, `MaxMetaspaceFreeRatio` 70%).

버릴 로더에 클래스 2,000개씩을 30번 올렸어요(실습 ②, `-Xlog:gc`).

```
GC 78번 중 'Metadata GC Threshold' 7번 · 예: GC(6) Pause Young (Concurrent Start) (Metadata GC Threshold) 20M->4M(132M) 3.884ms
결과: 클래스 60,000개를 버릴 로더로 · Metaspace 확보 최대 70.9 MiB · 내려간 클래스 42,000개
```

`GC(6)`은 힙이 20 MiB밖에 안 찬 상태였는데도 일어났어요. 이유가 **Metadata GC Threshold**예요. G1은 이때 동시 표시를 시작하고(Concurrent Start), 표시가 끝나면 쓰지 않는 로더의 클래스를 내려요(15-10). 그래서 클래스 6만 개를 만들었는데도 Metaspace는 70.9 MiB에서 더 늘지 않았어요. 버리지 않았다면 클래스당 2.6 KiB로 150 MiB가 넘었을 거예요.

GC 로그에서 이 이유가 **자주** 보이면 두 가지 중 하나예요. 시작할 때 클래스를 많이 올리는 앱이라 문턱이 낮은 것이면 `-XX:MetaspaceSize`를 앱의 정상 사용량보다 조금 높게 잡아 시작 중 불필요한 GC를 줄여요. 실행 내내 계속 보이면 클래스가 계속 만들어지고 있다는 뜻이니, 무엇이 클래스를 만드는지 찾아야 해요.

> [!example]- 🔮 예측해 보기: 같은 실험에서 로더를 버리지 않고 **모두 붙잡아 두면** GC 로그는 어떻게 바뀔까요? GC가 더 적어질까요, 많아질까요? (클릭해서 정답 확인)
> **정답**: "Metadata GC Threshold" GC는 여전히 일어나지만, 아무것도 내려가지 않아서 문턱이 계속 올라가고 Metaspace도 계속 커져요.
> **해설**: 문턱을 넘으면 JVM은 일단 GC를 해 봐요. 로더가 살아 있으니 내릴 클래스가 없고, JVM은 남은 사용량에 맞춰 문턱을 올려요(`MinMetaspaceFreeRatio`). 클래스가 계속 늘면 이게 반복돼서, "Metadata GC Threshold" GC가 주기적으로 일어나는데도 Metaspace는 줄지 않아요. 상한이 없으면 컨테이너 한도까지 자라요. 이 패턴(문턱 GC 반복 + 사용량 단조 증가)이 클래스 로더 누수의 GC 로그 모습이에요.

**핵심 정리** — `MetaspaceSize`(기본 21 MiB)는 상한이 아니라 GC 문턱. 넘으면 "Metadata GC Threshold" GC(힙이 비어도), G1은 동시 표시 후 언로딩. 실측 6만 개를 만들어도 70.9 MiB에서 멈춤. 이 이유가 계속 보이면 클래스 생성처를 찾을 것.

## 5. 탄력적 Metaspace와 지금 조심할 것

#### 내린 만큼 돌려준다 — 자바 16

자바 8~15의 Metaspace는 클래스를 내려도 확보했던 메모리를 운영체제에 잘 돌려주지 않았고, 덩어리가 잘게 쪼개져 남는 문제(단편화)도 있었어요. 자바 16의 **탄력적 Metaspace**(JEP 387)가 할당 방식을 바꿔 이걸 해결했어요(🔎). 클래스 4만 개를 올렸다가 버려 봤어요(실습 ③).

```
시작     사용    0.6 MiB · 확보    0.8 MiB
4만 개   사용  100.5 MiB · 확보  100.8 MiB
버린 뒤  사용    0.9 MiB · 확보    1.1 MiB  (내려간 클래스 40,000개)
```

확보했던 100.8 MiB가 GC 뒤 1.1 MiB로 돌아왔어요. 재배포나 플러그인 교체가 잦은 서버, 스크립트를 많이 컴파일하는 서버에서 메모리가 "한 번 늘면 안 줄던" 문제가 이렇게 풀렸어요.

#### 상한이 없다는 것

기본 상한이 없으니, 클래스 로더 누수가 있으면 Metaspace는 **프로세스가 죽을 때까지** 자라요. 힙과 달리 OOM이 나기 전에 컨테이너 한도에 먼저 닿아 OOM Killer에 죽기 쉬워요(15-11의 🔥). 그래서 운영에서는 정상 사용량의 몇 배로 `-XX:MaxMetaspaceSize`를 걸어 두는 게 좋아요. 그러면 죽더라도 `OutOfMemoryError: Metaspace`라는 **이유**를 남겨요(15-11 실습에서 24 MiB 한도로 확인했어요).

#### Compressed Class Space도 넘친다

Metaspace 전체에는 상한이 없어도, 클래스 구조체 칸에는 있어요. `-XX:CompressedClassSpaceSize=8m`으로 띄워 클래스를 계속 올렸어요(실습 ④).

```
[warning][metaspace] CompressedClassSpaceSize adjusted from user input 8388608 bytes to 16777216 bytes
→ java.lang.OutOfMemoryError: Compressed class space (클래스 30556개)
```

JVM이 최소값 16 MiB로 올려 잡았고, 클래스 구조체 약 530 B × 3만 개 ≈ 16 MiB에서 넘쳤어요. 기본 1 GiB면 이런 작은 클래스로 200만 개쯤이에요. 보통은 만날 일이 없지만, 클래스를 대량으로 만드는 시스템에서는 Metaspace 전체가 아니라 이 칸이 먼저 찰 수 있어요.

**핵심 정리** — 자바 16 탄력적 Metaspace: 내린 클래스의 메모리를 운영체제에 돌려줌(실측 100.8 → 1.1 MiB). 기본 상한 없음 → 누수 시 컨테이너 한도까지, `MaxMetaspaceSize`로 이유 남기기. Compressed Class Space(기본 1 GiB, 최소 16 MiB)는 따로 넘칠 수 있음.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. PermGen(~7): 힙 옆 고정 크기, 클래스·문자열 풀·`static` 값 → `PermGen space` OOM 단골
> 2. 자바 7: 문자열 풀·`static` 값 → 힙, 심볼 → 네이티브 / 자바 8: PermGen 제거 → Metaspace(JEP 122)
> 3. Metaspace: 네이티브, `-Xmx` 무관, 기본 상한 없음, 로더별 덩어리 / 클래스 구조체 약 530 B + 메서드당 약 220 B
> 4. `MetaspaceSize`(21 MiB)는 GC 문턱 → "Metadata GC Threshold"(힙이 비어도)
> 5. 자바 16 탄력적 Metaspace: 내린 만큼 돌려줌(100.8 → 1.1 MiB)
> 6. 운영: `MaxMetaspaceSize`로 상한, Compressed Class Space도 따로 넘칠 수 있음
> 7. `-XX:MaxPermSize`는 지금 JVM 시작 실패

## 7. ✅ 스스로 설명해 보기

- [ ] PermGen에 무엇이 있었고, 자바 7·8에서 각각 어디로 옮겨 갔는지 말할 수 있다
- [ ] PermGen이 왜 문제였는지 크기 고정과 재배포를 들어 설명할 수 있다
- [ ] `MetaspaceSize`와 `MaxMetaspaceSize`의 차이를 설명할 수 있다
- [ ] GC 로그의 "Metadata GC Threshold"를 보면 무엇을 의심할지 말할 수 있다
- [ ] Metaspace에 상한을 거는 이유를 컨테이너 환경과 엮어 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 자바 8 이후 `-Xmx`를 늘리면 `OutOfMemoryError: Metaspace`를 막을 수 있다
> B. `-XX:MetaspaceSize`는 Metaspace의 최대 크기다
> C. 자바 7부터 `intern`한 문자열은 힙에 있다
> D. 힙 사용량이 아주 적어도 클래스가 많이 만들어지면 GC가 일어날 수 있다
> E. 자바 25에 `-XX:MaxPermSize=256m`을 주면 경고만 나오고 무시된다
> **정답**: C, D
> **해설**: Metaspace는 힙과 별개의 네이티브 메모리라 `-Xmx`와 무관해요(A). `MetaspaceSize`는 GC 문턱이고 최대는 `MaxMetaspaceSize`예요(B). 실측에서 힙 20 MiB일 때 "Metadata GC Threshold" GC가 났어요(D). 경고 후 무시는 자바 8의 동작이고, 지금은 시작 실패예요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (자바 7 이후) (클릭해서 정답 확인)
> ```java
> public class Quiz {
>     public static void main(String[] args) {
>         String a = new StringBuilder("q15-").append("meta").toString();   // 실행 중에 만든 문자열(풀에 없음)
>         String b = a.intern();
>         String c = "q15-meta";                                           // 리터럴
>         String e = "q15-perm";
>         String d = new StringBuilder("q15-").append("perm").toString();
>         System.out.println((a == b) + " " + (b == c) + " " + (d.intern() == d) + " " + (d.intern() == e));
>     }
> }
> ```
> **정답**: `true true false true`
> **해설**: 문자열 풀이 힙에 있으니, 풀에 없는 문자열을 `intern`하면 JVM은 복사본을 만들지 않고 **힙에 있는 `a` 자체**를 풀에 등록해요. 그래서 `a == b`예요. 리터럴 `"q15-meta"`는 그 줄을 처음 실행할 때 풀에서 찾으니(15-08의 지연 해석) 이미 등록된 `a`를 받아 `b == c`예요. `"q15-perm"`은 `d`보다 **먼저** 리터럴로 풀에 들어갔으니, `d.intern()`은 `d`가 아니라 그 리터럴을 돌려줘요(`false`, `true`). 자바 6에서는 풀이 PermGen에 있어서 `intern`이 PermGen에 **복사본**을 만들었고, 첫 값이 `false`였어요(07-02). JDK 25에서 세 번, `-Xint`로 한 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[15-14_객체의_메모리_레이아웃|15-14 객체의 메모리 레이아웃]] — 힙에 있는 객체 하나가 헤더(마크 워드 + 클래스 포인터)와 필드로 어떻게 배치되는지, 압축 포인터와 자바 25의 Compact Object Headers가 무엇을 줄였는지 재 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`jcmd VM.metaspace` 읽기, 탄력적 Metaspace의 할당 방식, Compressed Class Space가 따로 있는 이유) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/15-13/` (`MetaDemo.java` — ① 클래스당 크기, ② Metadata GC Threshold, ③ 탄력적 Metaspace, ④ Compressed Class Space, ⑤ PermGen 옵션, ⑥ `jcmd VM.metaspace`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/15-13
> javac -d out MetaDemo.java && java -Dstdout.encoding=UTF-8 -cp out MetaDemo     # 1분 안쪽
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> java -Xlog:metaspace*=info -cp out MetaDemo churn | head -40                    # Metaspace의 속사정
> ```
> **변형 과제**
> 1. ②를 `-XX:MetaspaceSize=128m`으로 다시 돌려 보세요. "Metadata GC Threshold" GC 수와 Metaspace 최대 확보량이 어떻게 바뀌나요?
> 2. ①에서 클래스에 인스턴스 메서드(가상 메서드)를 넣으면 Compressed Class Space의 클래스당 크기가 늘까요? 왜일까요(15-06의 vtable)?
> 3. ③을 자바 21로 돌려 보세요(클래스 파일 버전 문제는 `--release 21`로 컴파일). 결과가 같은가요?

### 🔬 내부 동작

#### `jcmd VM.metaspace` 읽기

클래스 3,000개를 올려 둔 JVM에서 찍은 요약이에요(실습 ⑥).

```
Total Usage - 7 loaders, 3850 classes (822 shared):
  Non-Class:  205 chunks,  9.98 MB capacity,  6.55 MB ( 66%) committed,  6.53 MB ( 65%) used, …
      Class:   63 chunks,  1.80 MB capacity,  1.61 MB ( 90%) committed,  1.53 MB ( 85%) used, …
       Both:  268 chunks, 11.78 MB capacity,  8.16 MB ( 69%) committed,  8.06 MB ( 68%) used, …
Virtual space:
  Non-class space:  64.00 MB reserved,  6.56 MB ( 10%) committed,  1 nodes.
      Class space:   1.00 GB reserved,  1.62 MB ( <1%) committed,  1 nodes.
```

- **loaders/classes**: 로더 7개(부트스트랩·플랫폼·앱 + 실험용 3개 + 기타), 클래스 3,850개 중 822개는 CDS 아카이브에서 공유(shared)돼 Metaspace를 거의 안 써요.
- **chunks/capacity/committed/used**: 로더에게 나눠 준 덩어리 수와 그 크기(capacity), 그중 운영체제에서 실제로 받은 양(committed), 실제로 쓴 양(used)이에요.
- **Virtual space**: 주소 공간 예약이에요. Class space는 1 GiB를 예약했지만 1.62 MiB만 확보했어요. 15-11의 스레드 스택처럼 "예약은 크게, 확보는 쓴 만큼"이에요.

#### 탄력적 Metaspace의 할당 방식

자바 16 이전에는 로더에게 크기가 몇 가지로 정해진 덩어리를 나눠 줬고, 로더가 죽어 돌아온 덩어리를 크기별 목록에 넣어 재사용했어요. 크기가 안 맞으면 쓰지 못하고 쌓여 단편화가 생겼고, 운영체제에 돌려주는 일은 드물었어요. JEP 387은 **버디 할당**(buddy allocation)으로 바꿨어요. 큰 루트 덩어리(4 MiB)를 반씩 쪼개 필요한 크기(최소 1 KiB)를 만들고, 돌아온 덩어리는 짝(buddy)과 다시 합쳐 큰 덩어리로 되돌려요. 그리고 메모리를 작은 단위(commit granule, 기본 64 KiB)로 확보·반환해서, 다시 합쳐진 빈 덩어리는 운영체제에 돌려줘요. 실습 ③의 100.8 → 1.1 MiB가 그 결과예요.

#### Compressed Class Space가 따로 있는 이유

64비트 JVM의 객체 헤더에는 클래스 포인터가 있어요(15-14). 이걸 64비트 그대로 두면 객체마다 4바이트를 더 써요. 그래서 HotSpot은 클래스 포인터를 32비트로 **압축**하고(`UseCompressedClassPointers`, 기본 켜짐), "기준 주소 + 압축값 × 8"로 실제 주소를 계산해요. 이 계산이 되려면 모든 `Klass`가 기준 주소에서 일정 범위 안에 모여 있어야 해요. 그 범위가 Compressed Class Space예요. `Klass`가 아닌 메타데이터(메서드, 상수 풀)는 객체 헤더가 직접 가리키지 않으니 일반 Metaspace에 있어도 돼요. 자바 25의 Compact Object Headers(JEP 519)는 클래스 포인터를 더 줄여(22비트) 헤더에 넣는데, 그만큼 담을 수 있는 클래스 수에 상한이 생겨요(15-14).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.3 | HotSpot 기본 — 메서드 영역 = PermGen(`-XX:MaxPermSize`) | |
| 7 | 심볼 → 네이티브, 문자열 풀·`static` 값 → 힙 | |
| 8 | PermGen 제거 → Metaspace, Compressed Class Space, `MaxPermSize`는 경고 후 무시 | JEP 122 |
| 16 | 탄력적 Metaspace — 버디 할당, 운영체제에 반환 | JEP 387 |
| 21·25 | `-XX:MaxPermSize` → `Unrecognized VM option`, 시작 실패(실측) | |
| 24·25 | Compact Object Headers(실험 → 정식, 기본 꺼짐) — 클래스 포인터 22비트 | JEP 450, 519 |

### 🔁 다른 언어로 치면

- **C#(.NET)**: 형식 메타데이터와 JIT 코드는 관리 힙이 아니라 **로더 힙**(네이티브)에 있어요. 수집 가능한 `AssemblyLoadContext`를 내리면 그 로더 힙도 함께 해제돼요. Metaspace와 로더별 덩어리 구조가 거의 같아요.
- **파이썬**: 클래스도 그냥 힙의 객체예요. 클래스를 계속 만들면 일반 객체처럼 메모리가 늘고, 참조가 없으면 GC가 거둬요. 별도 영역이 없는 대신 "클래스 메모리"를 따로 볼 방법도 없어요.
- **Go**: 형식 정보는 컴파일할 때 실행 파일 안에 들어가요. 실행 중에 새 형식을 만들어 올리는 일이 사실상 없으니 이런 영역도, 이런 OOM도 없어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Metaspace는 무한이니 신경 쓸 필요 없다"
> **사실**: 상한이 없다는 건 "넘치지 않는다"가 아니라 "운영체제·컨테이너 한도까지 자란다"예요. 누수가 있으면 OOM 메시지도 없이 OOM Killer에 죽을 수 있어요. 상한을 걸어 이유를 남기세요.

> [!bug] 🙅 흔한 오해: "`-XX:MetaspaceSize`로 Metaspace 크기를 제한한다"
> **사실**: `MetaspaceSize`는 처음 GC 문턱이에요. 넘어도 GC 후 문턱이 올라갈 뿐 오류는 나지 않아요. 상한은 `MaxMetaspaceSize`예요.

> [!bug] 🙅 흔한 오해: "PermGen이 없어졌으니 `static` 변수와 문자열 풀은 Metaspace에 있다"
> **사실**: 둘 다 자바 7에서 이미 **힙**으로 옮겨 갔어요. Metaspace에는 클래스 메타데이터만 있어요(15-11의 64 MiB `static` 실험).

### 🏭 20년차 실무 노트

- **Metaspace 사용량을 지표로 보세요.** 마이크로미터의 `jvm.memory.used{area="nonheap", id="Metaspace"}`가 배포 직후 평평해지지 않고 계속 오르면 클래스가 계속 생기고 있는 거예요. 프록시·스크립트·직렬화 라이브러리가 요청마다 클래스를 만드는지, 로더 누수가 있는지 보세요(15-10).
- **상한은 정상치의 2\~3배로.** 시작 후 안정된 Metaspace 사용량을 재고 그 2\~3배로 `-XX:MaxMetaspaceSize`를 걸면, 누수가 있을 때 컨테이너가 조용히 죽는 대신 `OutOfMemoryError: Metaspace`로 원인을 알려 줘요.
- **시작 시간이 중요하면 `MetaspaceSize`를 정상치 근처로.** 클래스를 많이 올리는 앱은 시작 중에 "Metadata GC Threshold" GC가 여러 번 일어나요. 문턱을 정상 사용량 근처로 올리면 시작 중 GC가 줄어요.
- **옛 스크립트 정리**: `-XX:PermSize`, `-XX:MaxPermSize`, `-XX:+CMSClassUnloadingEnabled`(CMS는 자바 14에서 제거) 같은 옵션이 남아 있으면 지금 JDK는 시작하지 않아요. 업그레이드 체크리스트 첫 줄이에요.

> [!danger] 🔥 실무 사고 — 메모리 그래프는 평평한데 일주일에 한 번 죽는 서버
> **증상**: 정산 규칙을 스크립트로 받아 실행하는 서버가 일주일쯤마다 컨테이너 `OOMKilled`로 재시작됐어요. 힙 그래프는 톱니 모양으로 평평했고, 애플리케이션 로그에 `OutOfMemoryError`는 없었어요.
> **원인**: 비힙 그래프를 따로 그려 보니 Metaspace가 하루 300 MiB씩 일정하게 늘고 있었어요. 규칙 엔진이 요청마다 스크립트를 새로 **컴파일**했고, 컴파일할 때마다 새 클래스가 만들어져 엔진의 캐시가 그 클래스를 붙들고 있었어요. `MaxMetaspaceSize`가 없어서 Metaspace는 컨테이너 한도에 닿을 때까지 조용히 자랐어요.
> **해결**: 스크립트 원문을 키로 컴파일 결과를 재사용하게 바꾸고, 규칙이 바뀔 때만 새 로더로 컴파일한 뒤 옛 로더를 버리게 했어요. `-XX:MaxMetaspaceSize=512m`을 걸고 Metaspace 사용량에 경보를 달았어요.
> **교훈**: 힙만 보면 안 보이는 누수가 있어요. 실행 중에 클래스를 만드는 코드는 "몇 개를 만들고, 언제 버리나"를 설계해야 하고, Metaspace에는 상한과 경보를 두세요.

### 🎤 면접 포인트

> [!question]- Q. PermGen과 Metaspace의 차이, 그리고 바뀐 이유를 설명해 주세요.
> **답변 뼈대**: 자바 7까지 HotSpot은 클래스 메타데이터를 힙에 붙은 고정 크기 영역인 PermGen에 두었습니다. 크기를 `-XX:MaxPermSize`로 미리 정해야 해서, 클래스를 많이 쓰거나 재배포를 반복하거나 실행 중에 클래스를 만드는 앱에서 `OutOfMemoryError: PermGen space`가 자주 났습니다. 자바 7에서 문자열 풀과 `static` 필드 값을 힙으로, 심볼을 네이티브 메모리로 옮겼고, 자바 8에서 PermGen을 없애고 클래스 메타데이터를 네이티브 메모리의 Metaspace로 옮겼습니다(JEP 122). Metaspace는 힙과 별개라 `-Xmx`와 무관하고 기본 상한이 없으며, 클래스 로더별로 메모리를 받아 로더가 GC되면 통째로 돌려줍니다. `MetaspaceSize`는 GC를 일으키는 문턱이고 상한은 `MaxMetaspaceSize`입니다. 자바 16부터는 탄력적 Metaspace로 내린 클래스의 메모리를 운영체제에 더 잘 돌려줍니다.
> **꼬리 질문** → "Metaspace에 상한이 없으면 좋은 것 아닌가요?" → 누수가 있으면 컨테이너나 운영체제 한도까지 자라 OOM 메시지 없이 프로세스가 죽을 수 있어서, 운영에서는 정상 사용량의 몇 배로 `MaxMetaspaceSize`를 걸어 원인을 드러내는 게 좋습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, JDK 21.0.x, 리눅스 6.18, 2코어): `MetaDemo.java`(① 메서드 1/10/50개 × 2,000개 — 클래스당 1,123/2,609/10,087 B, Compressed Class Space 약 530 B, ② `-Xlog:gc:file=…` — 78번 중 Metadata GC Threshold 7번, 6만 개 중 4만 2천 개 언로딩·확보 최대 70.9 MiB, ③ 4만 개 → 확보 100.8 → 1.1 MiB, ④ `CompressedClassSpaceSize` 8m → 16m 조정·3만 556개에서 OOM, ⑤ `-XX:MaxPermSize` JDK 25·21 모두 `Unrecognized VM option`, ⑥ `jcmd VM.metaspace`), `-XX:+PrintFlagsFinal`(`MetaspaceSize` 22,020,096, `MaxMetaspaceSize` 무한, `Min/MaxMetaspaceFreeRatio` 40/70), 퀴즈 2(`true true false true`, 세 번 + `-Xint`)
- JEP 122(Remove the Permanent Generation), JEP 387(Elastic Metaspace), JEP 450, 519
- 📜 JVMS (Java SE 25) 2.5.4(메서드 영역 — 위치와 GC 여부는 구현에 맡김)
- 자바 7 릴리스 노트(“interned strings are no longer allocated in the permanent generation”)
