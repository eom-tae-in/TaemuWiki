---
title: 09. 객체지향 및 설계
part: "09"
tags: [cs]
aliases: [객체지향, OOP, 캡슐화, 다형성, 상속과 합성, SOLID, 의존성 주입, DI, IoC, 디자인 패턴, 응집도, 결합도, 불변 객체]
checked: 2026-12-23
env: JDK 25
---

# 09 · 객체지향 및 설계: 지역별 대여 정책을 추가할 때 왜 여러 클래스가 함께 바뀔까요?

**"지역마다 다르다"는 이유 하나가 코드 여러 곳에 흩어져 있기 때문이에요.**

![C 지역을 더할 때 흩어진 코드는 검사, 요금, 안내문 세 곳을 찾아 고쳐야 하고, 모은 코드는 C 지역의 정책 한 곳만 더하는 비교](assets/cs09_이유는_하나_고칠_곳은_셋.svg)

- 함께 바뀌는 것을 한곳에 모으면, 빠뜨린 것을 컴파일러가 알려 줘요.
- 나누는 기준은 크기가 아니라 바뀌는 이유예요.
- 달라지는 것이 하나뿐이면 조건문 하나가 더 나은 설계예요.

**읽고 나면 할 수 있는 것**

- 변경 하나를 상상하고 어떤 파일이 바뀔지 짚어서 설계를 평가할 수 있어요.
- 상속과 합성 중 무엇을 쓸지 이유와 함께 고를 수 있어요.
- 의존성 역전, 의존성 주입, 제어의 역전이 서로 다른 말임을 설명할 수 있어요.
- 디자인 패턴을 이름이 아니라 **해결하는 문제**로 찾을 수 있어요.
- 언제 분리하지 **않는** 것이 좋은지 말할 수 있어요.

**이동** [← 08 프로그래밍 언어론](08-programming-languages.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [10 소프트웨어 공학 →](10-software-engineering.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 잘 도는 코드를 왜 나누나요?](#^p09-s01)
> - [02 선수 지식](#^p09-s02)
> - [03 기초 개념: 규칙은 부르는 쪽에 둘까요, 객체 안에 둘까요?](#^p09-s03)
>   - [3.1 캡슐화는 규칙을 어길 길을 막는 거예요](#^p09-s03-1) · 객체와 메시지, 캡슐화
>   - [3.2 약속만 부르면 뒤에서 갈아 끼울 수 있어요](#^p09-s03-2) · 추상화와 다형성
>   - [3.3 상속은 부모의 속사정까지 물려받아요](#^p09-s03-3) · 상속과 합성
>   - [3.4 불변 객체는 만들 때 복사해야 완성돼요](#^p09-s03-4)
>   - [3.5 함께 바뀌는 것은 모으고, 자주 바뀌는 것에는 덜 기대요](#^p09-s03-5) · 응집도와 결합도
> - [04 핵심 개념: 승인 코드가 문자 업체를 몰라도 될까요?](#^p09-s04)
>   - [4.1 SOLID는 규칙이 아니라 질문으로 써요](#^p09-s04-1)
>   - [4.2 주입했다고 역전된 것은 아니에요](#^p09-s04-2) · 의존성 역전·주입·제어의 역전
>   - [4.3 패턴은 이름이 아니라 문제로 찾아요](#^p09-s04-3) · 문제로 찾는 패턴 지도
> - [05 내부 동작 원리: C 지역을 더하다 하나를 빠뜨리면 누가 알려 줄까요?](#^p09-s05)
>   - [5.1 모양은 변수가, 몸통은 객체가 골라요](#^p09-s05-1) · 메시지가 메서드를 찾는 과정
>   - [5.2 종류가 느는지, 할 일이 느는지에 따라 좋은 구조가 달라요 (완료 과제)](#^p09-s05-2) · 정책 하나를 추가할 때의 변경 추적
> - [06 심화 개념: `@Transactional`을 붙였는데 왜 트랜잭션이 안 열릴까요?](#^p09-s06)
>   - [6.1 계산 방법이 다를 때만 클래스를 나눠요](#^p09-s06-1) · 전략과 팩토리
>   - [6.2 어댑터는 모양을 맞추고, 데코레이터는 겹겹이 감싸요](#^p09-s06-2) · 어댑터와 데코레이터
>   - [6.3 느슨해 보여도 실패는 묶여 있을 수 있어요](#^p09-s06-3) · 옵서버와 프록시
> - [07 대안과 트레이드오프: 나눌까, 둘까](#^p09-s07)
> - [08 코드와 실습](#^p09-s08)
> - [09 실무 적용](#^p09-s09)
> - [10 장애와 해결: 자전거는 잡혔는데 승인 기록이 없어요](#^p09-s10)
> - [11 다른 CS 분야와의 연결](#^p09-s11)
> - [12 흔한 오해](#^p09-s12)
> - [13 면접과 꼬리 질문](#^p09-s13)
> - [14 복습 문제와 해설](#^p09-s14)
> - [15 핵심 요약과 근거](#^p09-s15)

<a id="^p09-s01"></a>

## 01 정의와 등장 배경: 잘 도는 코드를 왜 나누나요? ^p09-s01

### 잘 도는 코드인데 안내가 틀렸어요

![하루 5,000원까지라는 C 지역의 규칙을 요금 코드에는 넣고 안내문에는 빠뜨려, 고객이 안내와 다르다고 묻는 그림](assets/cs09_안내문을_잊었어요.svg)

A 지역만 있을 때 요금은 `int fee = minutes * 100;` 한 줄이었어요. 처음 10분이 무료이고 새벽에는 쉬는 B 지역이 생기자 요금, 검사, 안내문에 저마다 `if`를 넣었어요. 석 달 뒤 C 지역을 열면서 그중 한 곳을 잊은 거예요.

### 설계는 실행이 아니라 변경을 위한 거예요

컴퓨터에게는 나누든 안 나누든 결과가 같아요. 좋은 설계인지는 "**다음에 바뀔 때 얼마나 조금, 얼마나 확실하게 고칠 수 있는가**"로 봐요.

**객체지향**은 데이터와 그 데이터를 다루는 규칙을 한 덩어리(객체)로 묶고, 덩어리끼리 부탁(메시지)하며 일하게 하는 방법이에요. 변경을 덩어리 안에 가두려는 여러 방법 중 하나이고, 유일한 정답은 아니에요.

<a id="^p09-s02"></a>

## 02 선수 지식 ^p09-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 참조와 별명 | 두 이름이 한 객체를 볼 수 있어요 | [08번 3.4 값과 참조](08-programming-languages.md#^p08-s03-4) |
| 동적 디스패치 | 부를 메서드는 실제 객체를 보고 정해요 | [08번 3.3 타입과 바인딩](08-programming-languages.md#^p08-s03-3) |
| 추상 자료형 | 약속과 구현을 나눠요 | [04번 3.1 추상 자료형과 구현](04-data-structures.md#^p04-s03-1) |
| 불변 조건 | 무엇이 바뀌어도 늘 지켜야 하는 규칙 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](00-overview.md#^p00-s04-2) |

**진단 질문**

- 클래스를 많이 나눌수록 좋은 설계일까요? 그렇다고 생각했다면 [09번 5.2 정책 하나를 추가할 때의 변경 추적](09-design.md#^p09-s05-2)에서 분리한 쪽이 지는 변경을 꼭 보세요.
- "의존성 주입을 하려면 Spring이 필요하다"는 맞을까요? [09번 4.2 의존성 역전·주입·제어의 역전](09-design.md#^p09-s04-2)에서 프레임워크 없이 해요.

<a id="^p09-s03"></a>

## 03 기초 개념: 규칙은 부르는 쪽에 둘까요, 객체 안에 둘까요? ^p09-s03

**객체 안에 두면 어디서 부르든 규칙을 건너뛰지 못해요.**

![화면, 앱, 배치가 저마다 확인하고 상태와 버전을 바꾸면 한 곳이 버전을 빠뜨리지만, 자전거의 hold만 부르면 규칙은 한 벌인 비교](assets/cs09_규칙이_한_벌.svg)

- 캡슐화는 필드가 아니라 규칙을 어길 길을 막는 거예요.
- 상속은 부모의 속사정에, 합성은 공개된 약속에 기대요.
- `record`도 담은 목록의 내용까지 얼려 주지는 않아요.

<a id="^p09-s03-1"></a>

### 3.1 캡슐화는 규칙을 어길 길을 막는 거예요 ^p09-s03-1

![setStatus만 부르면 버전이 그대로라 규칙이 깨지고, hold를 부르면 확인과 상태와 버전이 함께 처리되는 비교](assets/cs09_상태만_바꾸는_길.svg)

**코드: 꺼내서 판단하고 넣기**

```java
if (bike.getStatus().equals("AVAILABLE")) { bike.setStatus("HELD"); bike.setVersion(bike.getVersion() + 1); }
```

이 코드는 규칙("`AVAILABLE`일 때만, 버전도 함께")이 **부르는 쪽에** 있어요. 부르는 곳이 다섯이면 규칙도 다섯 벌이에요. `bike.hold()`는 규칙이 자전거 안에 있어요. **캡슐화(encapsulation)는** 이렇게 데이터와 규칙을 묶고, 밖에서는 **약속한 부탁만** 하게 하는 거예요.

**필드를 `private`으로 하고 getter와 setter를 만드는 것만으로는 캡슐화가 아니에요.** 숨겨야 하는 것은 필드가 아니라 규칙이 깨질 수 있는 길이에요.

**`bike.hold()`가 지키는 것은 이 JVM의 이 객체뿐이에요.** 다른 인스턴스는 다른 객체를 봐요. 최종 판단은 여전히 [DB의 조건부 갱신](07-databases.md#^p07-s04-3)이 해요. 객체의 규칙은 **코드의 실수**를 막고, DB는 **동시에 온 요청**을 막아요.

<a id="^p09-s03-2"></a>

### 3.2 약속만 부르면 뒤에서 갈아 끼울 수 있어요 ^p09-s03-2

![승인 코드는 Notifier라는 약속만 부르고, 그 뒤에 문자와 앱 알림이 있으며 카카오톡을 더해도 승인 코드는 바뀌지 않는 그림](assets/cs09_부르는_코드는_그대로.svg)

**추상화(abstraction)는** 지금 필요한 성질만 남기고 나머지를 감추는 거예요. 대여 서비스에게 알림은 "사용자에게 이 말을 전한다"면 충분해요. 문자인지 앱 알림인지는 몰라도 돼요.

```java
interface Notifier { void send(String userId, String text); }
```

**다형성(polymorphism)은** 같은 부탁에 **받는 객체마다 다르게** 응하는 거예요. 추상화는 **무엇을 약속할지** 정하는 것이고 다형성은 그 약속 뒤에서 **갈아 끼우는** 장치예요.

**구현을 바꾸는데 약속까지 바꿔야 한다면 구현의 사정이 새어 나온 거예요.** `send(String userId, String text, String smsSenderNumber)`에는 문자의 사정이 섞여 있어요. [00번의 새는 추상화](00-overview.md#^p00-s06-1)예요.

<a id="^p09-s03-3"></a>

### 3.3 상속은 부모의 속사정까지 물려받아요 ^p09-s03-3

![HashSet을 상속해 세면 6번, HashSet을 안에 두고 세면 3번이 나오는 결과](assets/cs09_상속과_합성의_횟수.svg)

코드를 다시 쓰는 방법이 둘이에요.

- **상속(inheritance)**: "\~는 \~의 한 종류다." 부모의 코드를 물려받아요.
- **합성(composition)**: "\~가 \~를 갖고 있다." 다른 객체를 안에 두고 시켜요.

> [!quote]- 코드와 실제 출력 전체: 추가된 횟수를 세는 두 집합
> ```java title="labs/09/Inherit.java#code"
> static class CountingSet<E> extends HashSet<E> {              // 상속: 추가된 횟수를 세고 싶어요
>     int added = 0;
>     @Override public boolean add(E e) { added++; return super.add(e); }
>     @Override public boolean addAll(Collection<? extends E> c) { added += c.size(); return super.addAll(c); }
> }
>
> static class CountingBox<E> {                                 // 합성: Set을 안에 두고 시켜요
>     private final Set<E> inside = new HashSet<>();
>     int added = 0;
>     boolean add(E e) { added++; return inside.add(e); }
>     boolean addAll(Collection<? extends E> c) { added += c.size(); return inside.addAll(c); }
> }
> ```
>
> ```text title="labs/09/Inherit.out"
> 세 개를 넣었을 때  상속 6번,  합성 3번
> ```

![우리 addAll이 3을 더한 뒤 부모의 addAll이 우리가 재정의한 add를 세 번 불러 3이 또 더해지는 순서](assets/cs09_부모가_우리를_다시_불러요.svg)

우리 코드만 봐서는 틀린 곳이 없어요. 부모가 나중에 방법을 바꾸면 결과가 또 달라져요. 합성은 이런 일이 없는 대신, 필요한 메서드를 직접 써서 넘겨줘야 해요.

| | 상속 | 합성 |
|---|---|---|
| 기대는 것 | 부모의 내부 동작까지 | 공개된 약속만 |
| 바꾸기 | 컴파일할 때 고정, 부모 하나 | 실행 중에도 갈아 끼움 |
| 어울리는 때 | 진짜 "한 종류"이고 부모가 상속하라고 설계됐을 때 | 그 밖의 거의 모든 때 |

**"상속보다 합성을 먼저"가 상속이 늘 나쁘다는 뜻은 아니에요.** 프레임워크가 확장하라고 열어 둔 클래스를 물려받는 것은 자연스러워요.

<a id="^p09-s03-4"></a>

### 3.4 불변 객체는 만들 때 복사해야 완성돼요 ^p09-s03-4

![목록을 그대로 담은 record는 밖에서 B18을 더하자 함께 바뀌고, 만들 때 복사한 record는 그대로인 결과](assets/cs09_밖에서_고친_목록.svg)

**불변 객체(immutable object)는** 만든 뒤에 내용이 안 바뀌는 객체예요. 바꾸고 싶으면 새것을 만들어요.

그래서 누구에게 넘겨도, 여러 스레드가 함께 봐도 안 바뀌어요. 맵의 키로 써도 안전해요.

> [!quote]- 코드와 실제 출력 전체: 그냥 담은 record와 복사한 record
> ```java title="labs/09/Immutable.java"
> import java.util.*;
>
> /** 바꿀 수 없는 객체인 줄 알았는데 바뀌는 경우와, 진짜로 막는 방법이에요. */
> public class Immutable {
>     record Loose(String userId, List<String> bikes) {}
>     record Tight(String userId, List<String> bikes) {
>         Tight { bikes = List.copyOf(bikes); }                    // 받은 순간의 내용을 복사해 둬요
>         Tight with(String bike) {                                // 바꾸는 대신 새것을 만들어요
>             var more = new ArrayList<>(bikes); more.add(bike);
>             return new Tight(userId, more);
>         }
>     }
>
>     public static void main(String[] args) {
>         var list = new ArrayList<>(List.of("B17"));
>         var loose = new Loose("U1", list);
>         var tight = new Tight("U1", list);
>         list.add("B18");                                          // 원본 목록을 나중에 고침
>         System.out.println("그냥 record   " + loose.bikes());
>         System.out.println("복사한 record " + tight.bikes() + "  새로 만든 것 " + tight.with("B19").bikes());
>         try { tight.bikes().add("B20"); } catch (UnsupportedOperationException e) { System.out.println("꺼낸 목록을 고치려 하면 " + e.getClass().getSimpleName()); }
>     }
> }
> ```
>
> ```text title="labs/09/Immutable.out"
> 그냥 record   [B17, B18]
> 복사한 record [B17]  새로 만든 것 [B17, B19]
> 꺼낸 목록을 고치려 하면 UnsupportedOperationException
> ```

**`record`가 막는 것은 필드에 다른 참조를 넣는 것뿐이에요.** 참조가 가리키는 목록까지 얼려 주지는 않아요.

**값은 불변으로, 상태가 바뀌는 대상은 그대로 둬요.** 금액, 기간, 자전거 번호, 요청 내용이 값이에요. 자전거는 시간이 지나며 상태가 바뀌는 대상이에요. 새로 만드는 비용은 대개 걱정할 정도가 아니지만, 큰 목록에 하나씩 더하며 매번 복사하면 [O(n²)](04-data-structures.md#^p04-s05-1)이 돼요.

<a id="^p09-s03-5"></a>

### 3.5 함께 바뀌는 것은 모으고, 자주 바뀌는 것에는 덜 기대요 ^p09-s03-5

![남의 표를 직접 고치기, 전역 맵을 함께 쓰기, 상대의 흐름 조종하기, 약속만 알기 순서로 결합이 약해지는 그림](assets/cs09_강한_결합에서_약한_결합으로.svg)

설계를 평가하는 두 자예요.

- **응집도(cohesion)**: 한 덩어리 안의 것들이 **같은 이유로 함께 바뀌는가.** 높을수록 좋아요.
- **결합도(coupling)**: 한 덩어리를 바꿀 때 **다른 덩어리도 바꿔야 하는가.** 낮을수록 좋아요.

"C 지역의 규칙"이 세 파일에 흩어진 코드가 응집도가 낮은 예예요. 결합도는 상대가 바뀔 때 무슨 일이 생기는지로 봐요.

| 정도 | 예 | 상대가 바뀌면 |
|---|---|---|
| 남의 속을 직접 만짐 | 다른 서비스의 표를 직접 `update` | 말없이 깨져요 |
| 같은 전역 상태를 함께 씀 | 공용 정적 맵 | 누가 바꿨는지 몰라요 |
| 상대의 흐름을 조종 | `send(text, true, false)` | 상대의 속사정을 알아야 해요 |
| 약속만 앎 | `notifier.send(userId, text)` | 약속이 그대로면 안 깨져요 |

**결합도 0은 목표가 아니에요.** 아무도 안 쓰는 코드만 결합도가 0이에요. **자주 바뀌는 것에 기대는 결합**을 줄이는 것이 목표예요.

<a id="^p09-s04"></a>

## 04 핵심 개념: 승인 코드가 문자 업체를 몰라도 될까요? ^p09-s04

**승인 쪽이 약속을 갖고, 문자 구현이 그 약속을 따르면 돼요.**

![처음에는 승인이 문자 구현을 바라보고, 승인 쪽이 Notifier 약속을 가지면 문자 구현이 승인 쪽을 바라보게 되는 비교](assets/cs09_뒤집힌_화살표.svg)

- 역전은 방향, 주입은 넣어 주는 방법, 제어의 역전은 흐름의 주인이에요.
- SOLID는 규칙이 아니라 질문으로 써요.
- 패턴은 문제가 있을 때 꺼내고, 더 단순한 대안을 먼저 봐요.

<a id="^p09-s04-1"></a>

### 4.1 SOLID는 규칙이 아니라 질문으로 써요 ^p09-s04-1

![보내면 보내진다는 약속의 Notifier 자리에 새벽에는 조용히 버리는 구현을 끼우면, 부른 쪽은 보냈다고 믿는 그림](assets/cs09_약속을_어기는_구현.svg)

규칙으로 외우면 코드를 잘게 부수는 핑계가 돼요.

| 원칙 | 질문 | 대여에서 | 지나치면 |
|---|---|---|---|
| **S** 단일 책임 | 이 클래스를 고치라고 하는 **사람(이유)이** 몇인가? | 요금은 사업팀, 저장은 개발팀. 섞지 않기 | 메서드 하나짜리 클래스가 100개 |
| **O** 개방-폐쇄 | 새 종류를 **기존 코드를 안 고치고** 더할 수 있나? | C 지역을 새 파일로 더하기 | 생기지도 않을 종류를 위해 구멍을 뚫음 |
| **L** 리스코프 치환 | 자식을 부모 자리에 넣어도 **부르는 쪽의 기대**가 안 깨지나? | "보내면 보내진다"는 `Notifier`인데 새벽에는 조용히 버리는 구현 | - |
| **I** 인터페이스 분리 | 쓰지도 않는 메서드 때문에 바뀌어야 하나? | 조회만 하는 화면에 `approve`까지 있는 인터페이스를 주지 않기 | 인터페이스가 메서드 수만큼 늘어남 |
| **D** 의존성 역전 | **중요한 규칙**이 바깥 도구의 사정에 끌려가나? | 승인 규칙이 문자 업체의 클래스를 `import`하지 않기 | 구현이 하나뿐인데 모두 인터페이스 |

**리스코프 치환이 가장 미묘해요.** 그림처럼 약속을 어겨도 컴파일러가 못 잡으니, 구현이 여럿이면 **모든 구현에 같은 시험을 돌리는 것**이 실제 방어예요. [10번 4.1 테스트 계층](10-software-engineering.md#^p10-s04-1)에서 이어져요.

<a id="^p09-s04-2"></a>

### 4.2 주입했다고 역전된 것은 아니에요 ^p09-s04-2

![SmsAdapter를 생성자로 받으면 주입이지만 역전은 아니고, Notifier를 받으면 주입이면서 역전인 비교](assets/cs09_주입과_역전.svg)

세 말은 자주 섞여 쓰이지만 답하는 질문이 달라요.

| 말 | 답하는 질문 | 예 |
|---|---|---|
| **의존성 역전(DIP)** | 화살표가 **어느 쪽을 향하나?** | 문자 구현이 승인 쪽의 `Notifier`를 바라봄 |
| **의존성 주입(DI)** | 필요한 객체를 **누가 넣어 주나?** | 생성자로 받음 |
| **제어의 역전(IoC)** | 전체 흐름을 **누가 쥐고 있나?** | 프레임워크가 내 코드를 부름 |

약속을 승인 쪽이 가지면 문자 업체를 바꿔도 `Rental`은 다시 컴파일할 필요도 없어요.

**주입은 프레임워크 없이도 해요.** 조립을 `main` 한곳에서 하면 돼요.

```java
class Rental {
    private final Notifier notifier;
    Rental(Notifier notifier) { this.notifier = notifier; }     // 받아서 써요. 이것이 주입이에요
}

public static void main(String[] args) {
    var rental = new Rental(new SmsAdapter());                  // 조립은 한곳에서
}
```

시험에서는 `new Rental((user, text) -> {})`로 아무것도 안 보내는 것을 넣을 수 있어요. Spring은 `main`의 **조립을 대신** 해 줘요. Spring의 문서도 의존성 주입을 제어의 역전의 특수한 형태로 설명해요. 객체는 필요한 것을 생성자 등으로 **적어 두기만** 하고, 컨테이너가 만들어 넣어 줘요.

<a id="^p09-s04-3"></a>

### 4.3 패턴은 이름이 아니라 문제로 찾아요 ^p09-s04-3

![조건문 하나로 시작해 세 곳에 흩어져 불편해지면 전략 패턴으로 옮기는 순서](assets/cs09_불편해진_다음에.svg)

**디자인 패턴**은 자주 나오는 문제와 그 해법에 붙인 이름이에요.

| 이런 문제가 있을 때 | 패턴 | 우리 사례 | 더 단순한 대안 |
|---|---|---|---|
| 같은 자리에서 방법만 달라진다 | 전략 | 지역별 정책 | `if` 하나, 람다 |
| 무엇을 만들지 정하는 코드가 흩어진다 | 팩토리 | 지역 이름으로 정책 고르기 | 맵 하나 |
| 못 고치는 코드의 모양이 우리와 다르다 | 어댑터 | 문자 업체의 라이브러리 | 부르는 곳이 하나면 그 자리에서 변환 |
| 원래 기능에 덧붙일 것이 있고 조합이 여럿이다 | 데코레이터 | 재시도, 기록 | 메서드 안에 몇 줄 |
| 일이 생겼을 때 알릴 곳이 자꾸 는다 | 옵서버 | 승인 뒤 알림, 통계 | 직접 호출 두 줄 |
| 부르는 쪽 몰래 앞뒤로 할 일이 있다 | 프록시 | 트랜잭션, 권한 검사 | 메서드 앞뒤에 직접 |

<a id="^p09-s05"></a>

## 05 내부 동작 원리: C 지역을 더하다 하나를 빠뜨리면 누가 알려 줄까요? ^p09-s05

**흩어진 코드에서는 아무도 안 알려 주고, 정책을 모으면 컴파일러가 알려 줘요.**

![흩어진 버전은 C 지역을 그냥 열면 조용히 7,000원을 받고 안내문을 잊어도 시험이 있어야 알지만, 분리한 버전은 바로 멈추고 컴파일이 안 되는 표](assets/cs09_누가_알려_주나.svg)

- 모양은 변수의 타입이, 몸통은 실제 객체가 정해요.
- 종류가 자주 늘면 정책을 모으고, 할 일이 자주 늘면 흩어 두는 편이 쉬워요.
- 모든 변경에 좋은 구조는 없어요.

<a id="^p09-s05-1"></a>

### 5.1 모양은 변수가, 몸통은 객체가 골라요 ^p09-s05-1

![Notifier 변수로 부르면 문자(Object), Sms 변수로 부르면 문자(String)이고, equals를 다른 모양으로 만들면 직접 부를 때만 참이고 List의 contains는 거짓인 결과](assets/cs09_변수와_객체가_나눠_골라요.svg)

> [!quote]- 코드와 실제 출력 전체: 다섯 번의 호출
> ```java title="labs/09/Dispatch.java"
> import java.util.*;
>
> /** 메시지가 메서드를 찾는 과정이에요. 모양은 컴파일할 때, 실제 메서드는 실행할 때 정해져요. */
> public class Dispatch {
>     static class Notifier      { String send(Object to) { return "기본(Object)"; } }
>     static class Sms extends Notifier {
>         @Override String send(Object to) { return "문자(Object)"; }
>         String send(String phone)        { return "문자(String)"; }
>     }
>     static class BadKey {
>         final String id; BadKey(String id) { this.id = id; }
>         public boolean equals(BadKey other) { return id.equals(other.id); }   // 재정의가 아니라 새 메서드
>     }
>
>     public static void main(String[] args) {
>         Notifier n = new Sms();
>         Sms s = new Sms();
>         System.out.println("n.send(\"010\")          " + n.send("010"));
>         System.out.println("s.send(\"010\")          " + s.send("010"));
>         System.out.println("s.send((Object)\"010\")  " + s.send((Object) "010"));
>         BadKey a = new BadKey("B17"), b = new BadKey("B17");
>         System.out.println("a.equals(b)            " + a.equals(b));
>         System.out.println("List.of(a).contains(b) " + List.of(a).contains(b));
>     }
> }
> ```
>
> ```text title="labs/09/Dispatch.out"
> n.send("010")          문자(Object)
> s.send("010")          문자(String)
> s.send((Object)"010")  문자(Object)
> a.equals(b)            true
> List.of(a).contains(b) false
> ```

`n`과 `s`는 똑같이 `Sms` 객체예요. 그런데도 결과가 다른 것은 두 번에 나눠 고르기 때문이에요.

1. **컴파일할 때, 변수의 타입으로 모양을 골라요.** `n`은 `Notifier`라서 `send(Object)`밖에 안 보여요. 바이트코드에 "`send(Object)`를 불러라"가 적혀요. `s`는 `Sms`라서 더 딱 맞는 `send(String)`이 적혀요.
2. **실행할 때, 객체의 타입으로 몸통을 골라요.** `n`이 가리키는 것은 `Sms`이니 `Sms`의 `send(Object)`가 불려요.

**재정의할 때는 언제나 `@Override`를 붙이세요.** `equals(BadKey)`는 재정의가 아니라 **이름만 같은 새 메서드**예요. `a.equals(b)`는 참이지만, `List`는 안에서 `Object`로 다루니 `equals(Object)`를 부르고, 재정의하지 않았으니 참조를 비교해 거짓이 돼요. `@Override`를 붙였다면 컴파일러가 바로 잡아 줬을 거예요.

<a id="^p09-s05-2"></a>

### 5.2 종류가 느는지, 할 일이 느는지에 따라 좋은 구조가 달라요 (완료 과제) ^p09-s05-2

![지역을 줄로, 검사와 요금과 안내를 칸으로 놓은 표에서 분리한 버전은 C 지역 줄을 더하기 쉽고, 흩어진 버전은 환불 칸을 더하기 쉬운 그림](assets/cs09_줄을_더하나_칸을_더하나.svg)

"하루 5,000원까지만 받는 C 지역"을 실제로 더해 봤어요.

**다른 것이 "동시에 몇 대"뿐이라면 조건문 하나로 끝이에요.** C 지역이 한 대까지라면 고칠 것이 없고, 세 대까지라면 한 줄이에요. 여기에 인터페이스와 클래스 셋을 만드는 것은 손해예요.

**코드: 조건문 하나로 끝나는 버전**

```java
static int maxActive(String region) {
    return region.equals("B") ? 2 : 1;
}
```

**다른 점이 셋으로 늘면 한 약속으로 모아요.** 흩어진 버전은 검사, 요금, 안내문에 저마다 지역 조건이 있고, 분리한 버전은 지역마다 이 약속을 하나씩 구현해요.

**코드: 지역마다 달라지는 것을 모은 약속**

```java
public interface RentalPolicy {
    String check(int active, int hour);
    int fee(int minutes);
    String notice();
}
```

> [!quote]- 코드 전체: 흩어진 버전의 요금, 분리한 버전의 약속과 지역 표
> ```java title="labs/09/scattered/Fee.java"
> public class Fee {
>     static int of(String region, int minutes) {
>         if (region.equals("B")) return Math.max(0, minutes - 10) * 100;      // 처음 10분 무료
>         return minutes * 100;
>     }
> }
> ```
>
> ```java title="labs/09/policy/RentalPolicy.java"
> /** 지역마다 달라지는 것을 한곳에 모은 약속이에요. */
> public interface RentalPolicy {
>     String check(int active, int hour);
>     int fee(int minutes);
>     String notice();
> }
> ```
>
> ```java title="labs/09/policy/Policies.java"
> import java.util.Map;
>
> /** 어떤 지역이 어떤 정책을 쓰는지 아는 유일한 곳이에요. */
> public class Policies {
>     static final Map<String, RentalPolicy> BY_REGION = Map.of(
>             "A", new RegionA(),
>             "B", new RegionB());
>
>     static RentalPolicy of(String region) {
>         RentalPolicy p = BY_REGION.get(region);
>         if (p == null) throw new IllegalArgumentException("정책이 없는 지역: " + region);
>         return p;
>     }
> }
> ```
>
> ```java title="labs/09/add_c/RegionC.java"
> public class RegionC implements RentalPolicy {
>     public String check(int active, int hour) { return active < 1 ? "가능" : "한 대까지예요"; }
>     public int fee(int minutes) { return Math.min(5_000, minutes * 100); }
>     public String notice() { return "1분에 100원이고 하루에 5,000원까지만 받아요."; }
> }
> ```

> [!quote]- 실제 출력 전체: 두 버전에 C 지역을 더한 기록
> ```text title="labs/09/change.out"
> [조건문이 흩어진 버전]
>   1) 아무것도 안 고치고 C 지역을 열면
>     실패 C 요금 70분: 기대 [5000], 실제 [7000]
>     실패 C 안내: 기대 [1분에 100원이고 하루에 5,000원까지만 받아요.], 실제 [1분에 100원이에요.]
>     실패 2건
>   2) 요금만 고치고 안내문을 잊으면
>     실패 C 안내: 기대 [1분에 100원이고 하루에 5,000원까지만 받아요.], 실제 [1분에 100원이에요.]
>     실패 1건
>   3) 다 고치면
>     모두 통과
>     고친 파일 2개, 새 파일 0개
> [정책을 분리한 버전]
>   1) 아무것도 안 고치고 C 지역을 열면
>     Exception in thread "main" java.lang.IllegalArgumentException: 정책이 없는 지역: C
>   2) 안내문을 잊으면
>     컴파일 오류: RegionC is not abstract and does not override abstract method notice() in RentalPolicy
>   3) 다 쓰면
>     모두 통과
>     고친 파일 1개, 새 파일 1개
> [간접 호출] 요금 하나를 계산할 때 지나가는 메서드
>     [Rental.fee, Fee.of]
>     [Rental.fee, RegionB.fee]
> [거꾸로] 지역이 아니라 할 일(환불 계산)을 하나 더하면
>     분리한 버전: RegionA에 없는 메서드: refund
>     분리한 버전: RegionB에 없는 메서드: refund
>     흩어진 버전: 새 파일 Refund.java 하나로 끝나요. 기존 지역별 코드는 안 건드려요
> ```

**분리한 버전에도 값이 있어요.** `Rental.fee`만 읽어서는 어느 지역의 코드로 가는지 몰라요. 대신 A와 B의 코드를 안 건드려서, 깨질 수 있는 기존 시험은 `Policies`를 거치는 것뿐이에요. 흩어진 버전은 같은 메서드를 고치니 A, B의 요금과 안내 시험도 다시 봐야 해요.

**"환불 계산"이라는 할 일을 더할 때는 반대가 돼요.** 분리한 버전은 약속과 모든 지역을 고쳐야 하고, 흩어진 버전은 새 파일 하나로 끝나요.

우리는 지역이 분기마다 늘고 할 일은 거의 고정이라 분리한 버전을 골랐어요.

<a id="^p09-s06"></a>

## 06 심화 개념: `@Transactional`을 붙였는데 왜 트랜잭션이 안 열릴까요? ^p09-s06

**안에서 자기 메서드를 부르면, 앞뒤로 할 일을 하는 대리인을 거치지 않아요.**

![컨트롤러가 approve를 부르면 대리인이 시작과 커밋을 붙이지만, approveAll이 안에서 approve를 부르면 대리인을 거치지 않는 그림](assets/cs09_대리인을_건너뛰는_호출.svg)

- 숫자만 다르면 클래스가 아니라 데이터로 둬요.
- 감싸는 순서가 뜻을 바꿔요.
- 코드가 서로를 몰라도, 같은 흐름에서 부르면 실패는 묶여 있어요.

처음 읽는다면 [프록시](#^p09-s06-3)만은 꼭 보세요. Spring을 쓰면 반드시 만나요.

<a id="^p09-s06-1"></a>

### 6.1 계산 방법이 다를 때만 클래스를 나눠요 ^p09-s06-1

![무료 시간, 분당 요금, 하루 상한 같은 숫자만 다르면 표의 줄로 두고, 계산하는 방법이 다르면 클래스를 나누는 비교](assets/cs09_숫자만_다르면_데이터.svg)

[지역별로 분리한 버전](#^p09-s05-2)이 **전략(strategy)** 패턴이에요. 바뀌는 방법(`RentalPolicy`)을 객체로 만들어 갈아 끼워요. `Policies.of(region)`은 무엇을 쓸지 고르는 일을 한곳에 모은 **팩토리(factory)** 역할이에요.

**지역이 5,000곳이어도 숫자만 다르면 클래스는 하나예요.** `TieredPolicy(freeMinutes, perMinute, dailyMax)` 하나를 두고 값을 DB에서 읽으면 돼요. 이 구분을 놓치면 배포해야만 요금을 바꿀 수 있는 시스템이 돼요.

**조건문을 여러 곳에 두면서도 빠뜨림을 막는 방법이 있어요.** Java의 `sealed` 인터페이스와 `switch`를 쓰면, 종류를 하나 더했을 때 **처리하지 않은 `switch`마다 컴파일 오류**가 나요. 할 일이 자주 늘고 종류가 고정일 때 잘 맞아요.

<a id="^p09-s06-2"></a>

### 6.2 어댑터는 모양을 맞추고, 데코레이터는 겹겹이 감싸요 ^p09-s06-2

![우리 약속은 사용자와 글자를 받고 실패를 예외로 알리고, 업체는 바이트와 전화번호를 받고 실패를 숫자로 알려서 어댑터가 사이에서 바꾸는 그림](assets/cs09_모양을_맞추는_어댑터.svg)

**어댑터(adapter)는** 못 고치는 코드의 모양을 우리 약속에 맞춰요.

> [!quote]- 코드 전체: 문자 업체의 코드와 어댑터
> ```java title="labs/09/Patterns.java#adapter"
> /** 바꿀 수 없는 외부 업체의 코드예요. 메서드 이름도 인자의 모양도 우리와 달라요. */
> static class VendorSms { int transmit(byte[] body, String phone) { System.out.println("      업체 전송 " + phone + " " + new String(body)); return 0; } }
>
> static class SmsAdapter implements Notifier {
>     private final VendorSms vendor = new VendorSms();
>     private final Map<String, String> phones = Map.of("U1", "010-0000-0001");
>     public void send(String userId, String text) {
>         if (vendor.transmit(text.getBytes(), phones.get(userId)) != 0) throw new IllegalStateException("전송 실패");
>     }
> }
> ```

**실패를 알리는 방식까지 바꾸지 않으면 실패가 조용히 사라져요.** 업체가 돌려준 숫자를 아무도 안 보니까요.

![기록이 밖이면 두 번 실패하고 성공할 때 기록이 한 번, 재시도가 밖이면 기록이 세 번 찍히는 결과](assets/cs09_감싸는_순서.svg)

**데코레이터(decorator)는** 같은 약속을 지키면서 겹겹이 감싸 기능을 덧붙여요.

> [!quote]- 코드 전체: 재시도와 기록으로 감싸기
> ```java title="labs/09/Patterns.java#decorator"
> record Retry(Notifier inside, int times) implements Notifier {
>     public void send(String userId, String text) {
>         for (int i = 1; ; i++)
>             try { inside.send(userId, text); return; }
>             catch (RuntimeException e) { System.out.println("      " + i + "번째 실패"); if (i == times) throw e; }
>     }
> }
> record Logged(Notifier inside) implements Notifier {
>     public void send(String userId, String text) {
>         System.out.println("      기록: " + userId + "에게 보내기 시작");
>         inside.send(userId, text);
>     }
> }
> ```

**재시도로 감싸도 되는 일인지를 먼저 물어요.** 같은 문자가 세 번 가도 괜찮을까요? 멱등하지 않은 일을 재시도로 감싸면 [00번의 문제](00-overview.md#^p00-s05-3)가 다시 생겨요.

<a id="^p09-s06-3"></a>

### 6.3 느슨해 보여도 실패는 묶여 있을 수 있어요 ^p09-s06-3

![승인을 저장한 뒤 통계가 실패하자 알림은 불리지 않고, 부른 쪽은 오류를 받는 순서](assets/cs09_듣는_쪽의_실패.svg)

**옵서버(observer)는** "일이 생겼다"를 알리면 듣겠다고 한 쪽이 저마다 움직이는 방식이에요. 승인 코드는 누가 듣는지 몰라요. 그래서 통계를 더해도 승인 코드가 안 바뀌어요.

**같은 스레드에서 차례로 부르면 듣는 쪽의 실패가 승인까지 번져요.** 사용자는 실패라고 알고 다시 눌러요. 듣는 쪽의 실패가 승인을 망치면 안 된다면, 예외를 가두고 따로 재시도해야 해요. 앱이 죽어도 잃지 않으려면 [13번의 아웃박스](13-distributed-systems.md#^p13-s04-6)가 필요해요.

![대리인으로 approve를 부르면 시작, 저장, 커밋이 찍히고 approveAll을 부르면 저장만 두 번 찍히는 결과](assets/cs09_안에서_부르면.svg)

**프록시(proxy)는** 진짜와 똑같은 모양의 대리인이에요. 부르는 쪽은 진짜를 부른다고 믿고, 대리인이 앞뒤로 할 일을 해요. Spring의 `@Transactional`이 이 방식으로 움직여요.

> [!quote]- 코드와 실제 출력 전체: 옵서버와 프록시, 그리고 네 패턴의 실행 기록
> ```java title="labs/09/Patterns.java#observer"
> static class Approvals {
>     private final List<Consumer<String>> listeners = new ArrayList<>();
>     void onApproved(Consumer<String> l) { listeners.add(l); }
>     void approve(String bike) {
>         System.out.println("      승인 저장 " + bike);
>         for (var l : listeners) l.accept(bike);                // 누가 듣는지 몰라요
>     }
> }
> ```
>
> ```java title="labs/09/Patterns.java#proxy"
> interface Service { void approve(String bike); void approveAll(List<String> bikes); }
> static class RealService implements Service {
>     public void approve(String bike) { System.out.println("        " + bike + " 저장"); }
>     public void approveAll(List<String> bikes) { for (String b : bikes) approve(b); }     // this.approve
> }
> /** approve가 불릴 때마다 트랜잭션을 여는 대리인이에요. */
> static Service transactional(Service real) {
>     return (Service) Proxy.newProxyInstance(Service.class.getClassLoader(), new Class<?>[]{Service.class}, (p, method, args) -> {
>         if (!method.getName().equals("approve")) return method.invoke(real, args);
>         System.out.println("      시작");
>         try { return method.invoke(real, args); } finally { System.out.println("      커밋"); }
>     });
> }
> ```
>
> ```java title="labs/09/Patterns.java#main"
> public static void main(String[] args) {
>     System.out.println("[1] 어댑터");
>     new SmsAdapter().send("U1", "B17 확보");
>
>     System.out.println("[2] 데코레이터. 감싸는 순서가 뜻을 바꿔요");
>     int[] calls = {0};
>     Notifier flaky = (u, t) -> { if (++calls[0] % 3 != 0) throw new IllegalStateException(); System.out.println("      전송 성공"); };
>     System.out.println("    기록(재시도(알림))"); new Logged(new Retry(flaky, 3)).send("U1", "확보");
>     System.out.println("    재시도(기록(알림))"); new Retry(new Logged(flaky), 3).send("U1", "확보");
>
>     System.out.println("[3] 옵서버. 듣는 쪽이 실패하면");
>     var approvals = new Approvals();
>     approvals.onApproved(b -> { throw new IllegalStateException("통계 서버 응답 없음"); });
>     approvals.onApproved(b -> System.out.println("      알림 " + b));
>     try { approvals.approve("B17"); } catch (RuntimeException e) { System.out.println("      부른 쪽이 받은 오류: " + e.getMessage()); }
>
>     System.out.println("[4] 프록시. 밖에서 부르면");
>     Service s = transactional(new RealService());
>     s.approve("B17");
>     System.out.println("    안에서 자기 메서드를 부르면");
>     s.approveAll(List.of("B17", "B18"));
> }
> ```
>
> ```text title="labs/09/Patterns.out"
> [1] 어댑터
>       업체 전송 010-0000-0001 B17 확보
> [2] 데코레이터. 감싸는 순서가 뜻을 바꿔요
>     기록(재시도(알림))
>       기록: U1에게 보내기 시작
>       1번째 실패
>       2번째 실패
>       전송 성공
>     재시도(기록(알림))
>       기록: U1에게 보내기 시작
>       1번째 실패
>       기록: U1에게 보내기 시작
>       2번째 실패
>       기록: U1에게 보내기 시작
>       전송 성공
> [3] 옵서버. 듣는 쪽이 실패하면
>       승인 저장 B17
>       부른 쪽이 받은 오류: 통계 서버 응답 없음
> [4] 프록시. 밖에서 부르면
>       시작
>         B17 저장
>       커밋
>     안에서 자기 메서드를 부르면
>         B17 저장
>         B18 저장
> ```

**`this.approve()`는 대리인을 안 거치고 진짜 객체를 바로 불러요.** Spring 문서도 이 점을 경고하고, 안에서 부르지 않도록 구조를 바꾸는 것을 가장 권해요.

**데코레이터와 프록시는 모양이 같아요.** 다른 것은 의도예요. 데코레이터는 부르는 쪽이 골라 **기능을 더하고**, 프록시는 부르는 쪽 **모르게 접근을 다뤄요.**

<a id="^p09-s07"></a>

## 07 대안과 트레이드오프: 나눌까, 둘까 ^p09-s07

| 선택 | 이럴 때 | 대가 |
|---|---|---|
| 조건문 하나 | 다른 점이 한 가지, 종류가 둘셋 | 다른 점이 늘면 흩어지기 시작해요 |
| 정책 분리 | 종류가 계속 늘고, 다른 점이 여럿 | 파일과 간접 호출이 늘고, 할 일을 더하기 어려워요 |
| 데이터로 | 숫자와 문구만 다름 | 표현할 수 있는 규칙이 정해져 있어요 |
| `sealed` + `switch` | 종류는 고정, 할 일이 늘어남 | 종류를 더하면 여러 곳을 고쳐요(컴파일러가 알려 줘요) |

![A와 C의 한 대까지라는 규칙을 하나로 합쳤다가 A만 두 대로 바뀌면 다시 떼어야 하는 그림](assets/cs09_우연히_같은_두_규칙.svg)

**같은 코드가 두 번 나왔다고 바로 합치지 마세요.** 합친 것을 도로 떼는 일은 처음부터 두 벌인 것보다 어려워요. 글자가 같은 것이 아니라 **바뀌는 이유가 같은 것**을 합쳐요.

**상태가 없는 계산은 함수가 더 간단해요.** 입력을 받아 출력만 내는 요금이나 통계가 그래요. 시험하기도 쉬워요. 상태와 규칙이 함께 움직이는 것(자전거, 승인)은 객체가 잘 맞아요. 한 프로그램 안에서 섞어 써도 돼요.

<a id="^p09-s08"></a>

## 08 코드와 실습 ^p09-s08

**준비.** JDK 25가 필요해요. `labs/09` 폴더에서 실행해요.

### 실습 1. 정책 하나를 더하며 바뀐 파일을 세요 (완료 과제)

**가설.** 분리한 버전이 고치는 파일도 적고, 빠뜨렸을 때 더 일찍 알려 줄 거예요.

```bash
bash change.sh
```

결과는 [변경 추적](#^p09-s05-2)에 있어요. 원본은 임시 폴더에 복사해서 고치니 바뀌지 않아요. **바꿔 보기.** C 지역을 직접 손으로 더해 보세요. 스크립트를 보지 말고 `scattered`에서 고칠 곳을 찾아보면, **찾는 것 자체가 일**이라는 걸 알게 돼요. `grep '"B"'`로 찾을 수 있지만, 누군가 `!region.equals("A")`라고 써 뒀다면 놓쳐요.

### 실습 2. 상속, 불변, 디스패치, 패턴을 직접 돌려요

```bash
java Inherit.java; java Immutable.java; java Dispatch.java; java Patterns.java
```

**바꿔 보기.**

- `CountingSet`에서 `addAll`의 재정의를 지우면 3번이 돼요. 고쳐진 것일까요? 부모가 `addAll`에서 `add`를 부른다는 사실에 여전히 기대고 있어요. 운 좋게 맞은 거예요.
- `Patterns`의 옵서버에서 듣는 쪽마다 `try-catch`로 감싸 보세요. 알림이 가고 부른 쪽도 성공해요. 대신 통계의 실패는 누가 알게 될까요?

<a id="^p09-s09"></a>

## 09 실무 적용 ^p09-s09

- **변경 기록이 설계를 평가해 줘요.** `git log --name-only`로 늘 함께 바뀌는 파일을 찾아보세요. 폴더는 떨어져 있는데 언제나 같이 바뀐다면 한곳에 있어야 할 것들이에요.
- **업무 규칙과 기술을 나눠요.** 요금 계산이 HTTP나 SQL을 모르면, DB 없이 1,000개의 요금 시험을 1초에 돌릴 수 있어요.
- **인터페이스는 구현이 둘이 될 때, 또는 바깥 세상과의 경계에서** 만들어요. 문자 업체, 결제, 시계(`Clock`)가 경계예요. `RentalService`와 `RentalServiceImpl`처럼 하나뿐인 짝은 대개 파일만 늘려요.
- **이름이 어려우면 덩어리가 잘못된 거예요.** `RentalManagerHelperUtil`은 여러 가지 일을 한다는 고백이에요.

**구조를 바꿔야 하는 신호.** 한 가지 이유로 세 곳 이상을 고친 일이 두 번 생겼을 때예요. 한 번은 우연일 수 있어요. 미리 짐작해서 나누면 대개 엉뚱한 곳을 나눠요.

<a id="^p09-s10"></a>

## 10 장애와 해결: 자전거는 잡혔는데 승인 기록이 없어요 ^p09-s10

**증상.** 한 번에 여러 대를 빌리는 기능(`approveAll`)을 배포한 뒤, 자전거는 `HELD`인데 승인 기록이 없는 것이 하루 두세 건 나와요. 한 대씩 빌리는 쪽은 멀쩡해요. `approve`에는 `@Transactional`이 분명히 붙어 있어요.

| 원인 후보 | 그렇다면 보여야 할 것 | 구분하는 관측값 |
|---|---|---|
| **틀린 순서나 SQL** | 한 대씩 빌릴 때도 생겨야 해요 | 한 대는 멀쩡해요. **제거** |
| **삼킨 예외** | 로그에 오류가 있는데 커밋됨 | `catch`가 있는지 |
| **안에서 불러 안 열린 트랜잭션** | `approveAll`로 들어온 것만 생기고, SQL마다 따로 커밋 | 트랜잭션 로그에 시작이 없음 |

**확인.** `org.springframework.transaction`의 로그를 자세히 켜고 시험 환경에서 두 경로를 불러 봐요. `approve`를 밖에서 부르면 트랜잭션 시작이 찍히고, `approveAll`을 거치면 안 찍혀요. 안에서 불러 대리인을 건너뛴 거예요([옵서버와 프록시](#^p09-s06-3)).

![한 대씩 빌리면 자전거와 승인이 한 트랜잭션이라 함께 되돌아가고, 여러 대 빌리기에서는 자전거가 바로 커밋되어 승인이 실패해도 HELD로 남는 비교](assets/cs09_앞의_것만_남아요.svg)

**긴급 완화.** 여러 대 빌리기를 잠시 끄고, [07번의 점검 쿼리](07-databases.md#^p07-s08)로 어긋난 것을 찾아 담당자가 확인하고 고쳐요.

**근본 해결.** 먼저 **무엇이 함께 성공해야 하는지** 정해요. "세 대 모두 아니면 전무"라면 `approveAll`에 트랜잭션을 붙이고, "되는 것만"이라면 한 대를 처리하는 일을 다른 클래스로 떼어 밖에서 부르게 해요. 앞의 선택에서는 자전거를 번호순으로 잠가야 [교착](07-databases.md#^p07-s06-2)을 피해요.

**재검증.** 두 번째 자전거에서 일부러 예외를 내고 DB를 봐요. 고른 규칙대로 전무이거나, 첫 대만 **승인 기록과 함께** 남아야 해요. 어노테이션이 붙었는지가 아니라 **결과**를 시험해요.

<a id="^p09-s11"></a>

## 11 다른 CS 분야와의 연결 ^p09-s11

- **[04번 자료구조](04-data-structures.md#^p04-s03-1)**: 추상 자료형은 "약속과 구현을 나눈다"는 이 파트의 생각과 같아요.
- **[08번 언어론](08-programming-languages.md#^p08-s03-3)**: 다형성은 동적 디스패치라는 실행기의 일 위에 서 있어요.
- **[10번 소프트웨어 공학](10-software-engineering.md#^p10-s06-1)**: 설계가 좋은지는 다음 변경의 시험이 말해 줘요.
- **[11번 동시성](11-concurrency.md#^p11-s03-2)**: 불변 객체는 잠그지 않아도 여러 스레드가 함께 볼 수 있어요.
- **[14번 아키텍처](14-architecture.md#^p14-s03-1)**: 응집도와 결합도는 클래스에서 서비스로 크기만 커져요. 대가는 훨씬 커져요.

"B17이 확보됐다"를 두 층에서 보면, 업무의 눈으로는 **지역의 규칙을 지킨 대여**이고, 설계의 눈으로는 **`RegionA.check`가 "가능"이라고 답한 뒤에 일어난 일**이에요.

<a id="^p09-s12"></a>

## 12 흔한 오해 ^p09-s12

**"클래스를 잘게 나눌수록 좋은 설계예요."**

- 그럴듯한 이유: 단일 책임 원칙을 그렇게 배워서요.
- 반례: 조건문 한 줄이면 되는 것을 정책으로 분리하면 파일이 네 개예요. 읽는 사람은 네 곳을 오가야 해요.
- 정확한 표현: "함께 바뀌는 것은 모으고, 따로 바뀌는 것은 나눠요. 크기가 아니라 이유가 기준이에요."

**"`private` 필드와 getter, setter면 캡슐화예요."**

- 그럴듯한 이유: 교과서의 첫 예제가 그래서요.
- 반례: `setStatus("HELD")`로 버전을 안 올리고 상태만 바꿀 수 있어요.
- 정확한 표현: "규칙을 어길 길을 막는 것이 캡슐화예요. 필드를 숨기는 것은 그 수단 하나예요."

**"객체지향은 현실 세계를 그대로 옮기는 거예요."**

- 그럴듯한 이유: "자전거 객체, 사용자 객체"로 배우니까요.
- 반례: 현실의 자전거는 스스로 승인하지 않지만 `bike.hold()`는 규칙을 스스로 지켜요. 현실에 없는 `RentalPolicy`가 가장 유용한 객체예요.
- 정확한 표현: "현실에서 이름을 빌리되, 규칙과 변경을 기준으로 나눠요."

**"의존성 주입은 Spring의 기능이에요."**

- 그럴듯한 이유: `@Autowired`로 처음 만나서요.
- 반례: 프레임워크 없이 쓴 `new Rental(new SmsAdapter())`도 주입이에요([의존성 역전·주입·제어의 역전](#^p09-s04-2)).
- 정확한 표현: "필요한 것을 밖에서 넣어 주는 방법이고, Spring은 그 조립을 자동으로 해 줘요."

**"옵서버로 바꿨으니 서로 영향을 안 줘요."**

- 그럴듯한 이유: 코드에서 서로를 `import`하지 않아서요.
- 반례: [옵서버 실험](#^p09-s06-3)에서 통계의 실패가 승인 응답을 실패로 만들었어요.
- 정확한 표현: "코드의 결합은 줄지만, 같은 흐름에서 부르면 실패와 시간의 결합은 남아요."

<a id="^p09-s13"></a>

## 13 면접과 꼬리 질문 ^p09-s13

### Q09-01 상속과 합성을 고르는 기준 (개념형)

"상속보다 합성을 쓰라"고 하는데, 상속도 코드를 다시 쓰는 좋은 방법 아닌가요? 어떤 기준으로 고르겠어요?

> [!success]- 30초 답변
> 상속은 부모의 공개된 약속뿐 아니라 안에서 어떻게 일하는지에도 기대게 됩니다. 예를 들어 `HashSet`을 물려받아 `add`와 `addAll`에서 횟수를 세면, `addAll`이 안에서 `add`를 부르기 때문에 두 번 세집니다. 합성은 다른 객체를 안에 두고 공개된 메서드만 부르므로 이런 일이 없습니다. 그래서 진짜 한 종류이고 부모가 확장을 위해 설계됐을 때만 상속하고, 기능을 다시 쓰는 것이 목적이면 합성을 쓰겠습니다.

이어서 물을 만한 질문이에요.

- `addAll`의 재정의만 빼면 되지 않나요?
- 인터페이스의 기본 메서드는 상속인가요?
- 추상 클래스는 언제 쓰나요?

심화 설명과 채점 기준은 [문제집의 Q09-01](../INTERVIEW.md#^q09-01)에 있어요.

### Q09-02 어떤 메서드가 불릴까 (추적형)

Spring에서 아래 서비스의 `rentAll`을 컨트롤러가 불렀어요. 두 번째 자전거의 `saveApproval`에서 `RuntimeException`이 났어요. DB에는 무엇이 남나요? 이유를 호출이 지나간 길로 설명하세요.

```java
@Service
class RentalService {
    void rentAll(List<String> bikes) { for (String b : bikes) rent(b); }

    @Transactional
    void rent(String bike) { holdBike(bike); saveApproval(bike); }
}
```

> [!success]- 30초 답변
> 첫 자전거는 자전거와 승인이 모두 남고, 두 번째 자전거는 HELD로 바뀐 것만 남습니다. 컨트롤러가 부른 것은 프록시지만, `rentAll` 안의 `rent(b)`는 `this.rent(b)`라서 프록시를 거치지 않습니다. 그래서 트랜잭션이 열리지 않고 SQL마다 바로 커밋됩니다. 트랜잭션이 필요한 일을 다른 빈으로 떼거나, 전부 묶어야 한다면 `rentAll`에 트랜잭션을 붙이겠습니다.

이어서 물을 만한 질문이에요.

- `rentAll`에도 붙이면 안의 `rent`는 어떻게 되나요?
- 이 문제를 시험으로 잡으려면요?

심화 설명과 채점 기준은 [문제집의 Q09-02](../INTERVIEW.md#^q09-02)에 있어요.

### Q09-03 지역이 늘 때마다 버그가 나요 (장애·설계형)

지역마다 요금, 이용 시간, 안내문이 달라요. 새 지역을 열 때마다 한두 곳을 빠뜨려 사고가 나요. 지금 세 곳이고 내년에 스무 곳이 돼요. 어떻게 바꾸겠어요? 반대로 바꾸지 않는 게 나은 경우는요?

> [!success]- 30초 답변
> 먼저 지역마다 다른 것이 숫자뿐인지, 계산 방법까지인지 나누겠습니다. 숫자와 문구만 다르면 정책을 데이터로 빼서 배포 없이 더하게 하고, 방법이 다르면 요금, 이용 시간, 안내를 한 인터페이스로 모아 지역별 구현을 둡니다. 그러면 하나를 빠뜨렸을 때 컴파일이 안 되고, 정책이 없는 지역은 기본값으로 조용히 흐르지 않고 바로 실패합니다. 지역이 둘이고 다른 것이 하나뿐이라면 조건문 하나로 두겠습니다.

이어서 물을 만한 질문이에요.

- 정책을 DB에 두면 위험은 없나요?
- "환불"이라는 기능을 새로 더하면요?
- 지역과 요금제가 서로 따로 바뀌면요?

심화 설명과 채점 기준은 [문제집의 Q09-03](../INTERVIEW.md#^q09-03)에 있어요.

<a id="^p09-s14"></a>

## 14 복습 문제와 해설 ^p09-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 개념 설명.** 의존성 역전, 의존성 주입, 제어의 역전을 알림을 예로 한 문장씩 구분하세요.

> [!success]- 풀이
> 역전은 승인 코드가 `SmsAdapter`가 아니라 자기가 정한 `Notifier`를 바라보게 하는 **방향**의 이야기예요. 주입은 그 `Notifier`를 스스로 만들지 않고 생성자로 **받는** 것이에요. 제어의 역전은 내가 라이브러리를 부르는 대신 Spring이 내 객체를 만들고 **부르는** 것이에요.

**2. 결과 예측.** `Patterns`에서 `new Retry(new Retry(flaky, 2), 2)`로 감싸면, 늘 실패하는 알림은 모두 몇 번 시도될까요?

> [!success]- 풀이
> **4번이에요.** 안쪽이 두 번 시도하고 실패를 던지면 바깥이 그것을 다시 해요. 재시도를 여러 층에서 하면 곱해져요. 세 층이 세 번씩이면 27번이에요. [13번 4.5 재시도·백오프·지터와 멱등성](13-distributed-systems.md#^p13-s04-5)에서 이것이 장애를 키우는 과정을 봐요.

**3. 설계 고치기.** 아래 메서드의 문제를 "바뀌는 이유"의 관점에서 짚고 나눠 보세요.

```java
void rent(String region, String user, String bike) {
    if (region.equals("B") && LocalTime.now().getHour() < 5) throw new IllegalStateException();
    jdbc.update("update bike set status='HELD' where bike_id=?", bike);
    new VendorSms().transmit(("확보 " + bike).getBytes(), phoneOf(user));
}
```

> [!success]- 풀이
> 바뀌는 이유가 넷이에요. B 지역의 규칙(사업), SQL(저장 방식), 문자 업체(외부 계약), 그리고 시각을 읽는 방법이에요. 특히 `LocalTime.now()` 때문에 **새벽 규칙은 새벽에만 시험할 수 있어요.** 정책과 `Clock`을 받고, 저장과 알림을 약속 뒤로 옮겨요. 덤으로 버그도 셋 보여요. `where`에 지역과 `AVAILABLE` 조건이 없고, 바뀐 행 수를 안 보고, 문자가 실패하면 이미 바뀐 자전거를 두고 예외가 나가요.

**4. 설계 선택.** 결제 수단이 카드, 계좌이체, 포인트 셋으로 고정이고, 앞으로 "취소", "영수증", "정산" 기능을 더할 예정이에요. 전략 패턴과 `sealed` + `switch` 중 무엇이 어울릴까요?

> [!success]- 풀이
> **`sealed` + `switch`예요.** 종류가 고정이고 할 일이 늘어나니, 할 일마다 메서드 하나를 새로 쓰면 돼요. 전략으로 하면 기능을 더할 때마다 세 클래스와 약속을 고쳐요. 반대로 결제 수단이 자주 는다면 전략이 나아요. 규모가 작다는 것도 이유예요. 다만 결제 수단마다 외부 업체와 통신하는 부분은 어차피 어댑터로 나뉘어요.

<a id="^p09-s15"></a>

## 15 핵심 요약과 근거 ^p09-s15

**내 말로 설명할 수 있어야 할 문장**

- 설계는 실행이 아니라 변경을 위한 거예요.
- 같은 이유로 바뀌는 것을 모으고, 다른 이유로 바뀌는 것을 나눠요.
- 캡슐화는 규칙을 어길 길을 막는 거예요.
- 상속은 부모의 내부에, 합성은 공개된 약속에 기대요.
- 역전은 방향, 주입은 넣어 주는 방법, 제어의 역전은 흐름의 주인이에요.
- 종류가 느는지 할 일이 느는지에 따라 좋은 구조가 달라요.
- 패턴은 문제가 있을 때 꺼내고, 더 단순한 대안을 먼저 봐요.
- 프록시 방식의 기능은 안에서 자기를 부르면 동작하지 않아요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [Spring Framework, IoC 컨테이너 소개](https://docs.spring.io/spring-framework/reference/core/beans/introduction.html) | 의존성 주입이 제어의 역전의 특수한 형태라는 설명 |
| [Spring Framework, 프록시 이해하기](https://docs.spring.io/spring-framework/reference/core/aop/proxying.html) | 안에서 부르면 프록시를 건너뛴다는 설명과 권하는 해결 |
| [Java 25 API, AbstractCollection](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/AbstractCollection.html) | `addAll`이 원소를 하나씩 더하는 구현이라는 설명 |

SOLID와 패턴의 이름은 널리 쓰이는 용어라 특정 표준 문서가 없어요. 이 파트의 정의는 저자마다 조금씩 다른 설명에서 공통된 뜻을 풀어 쓴 거예요.

**직접 확인한 것.** 모든 출력은 JDK 25에서 실행했고, 정책 추가의 파일 수와 오류도 스크립트가 센 값이에요. **확인하지 않은 것.** Spring의 `@Transactional`은 문서와 JDK 프록시로만 확인했어요. 실제 Spring Boot에서의 확인은 [18번 8.6 Spring Boot로 옮기기](18-integration.md#^p18-s08-6)에서 해요.

**다음 파트로 이어지는 질문.** 고친 코드가 맞는지는 누가 말해 줄까요? "중복 대여를 막는다"는 한 줄을 어떻게 컴퓨터가 판정할 수 있는 약속으로 바꿀까요? [10번 소프트웨어 공학](10-software-engineering.md#^p10-s01)으로 이어져요.

**이동** [← 08 프로그래밍 언어론](08-programming-languages.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [10 소프트웨어 공학 →](10-software-engineering.md)
