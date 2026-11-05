---
id: "11-08"
title: Stream API 개요
part: "[[11-00_람다와_스트림_지도]]"
level: 2
since: "8"
checked_jdk: 25
status: review
prereq: ["[[11-01_함수형_프로그래밍이란]]", "[[11-03_함수형_인터페이스]]", "[[10-03_Iterable·Iterator]]"]
aliases: [스트림, Stream, Stream API, java.util.stream, 스트림 파이프라인, stream pipeline, 중간 연산, intermediate operation, 최종 연산, terminal operation, 내부 반복, internal iteration, 지연 평가, lazy evaluation, 게으른 스트림, 한 번만 쓰는 스트림, "stream has already been operated upon or closed", 간섭 금지, non-interference, 늦은 바인딩, late-binding, Files.lines 닫기, onClose, 스트림 vs 컬렉션, 스트림 vs for문]
tags: [java/stream, level/2, interview]
---

# 11-08. Stream API 개요 — 데이터가 흐르는 조립 라인

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 람다·메서드 참조·함수형 인터페이스·함수 합성까지, "동작을 값으로 넘기는" 도구를 모두 모았어요(11-01~11-07). 반복을 라이브러리에 맡기는 **내부 반복**이 왜 필요했는지도 봤죠(11-01).
> **이 노트**는 그 도구들이 한꺼번에 쓰이는 **스트림**의 큰 그림이에요. 스트림은 **소스 → 중간 연산 → 최종 연산**의 3단 조립 라인이에요. for문과 같은 일을 나란히 놓고, 스트림의 다섯 가지 성질(게으름, 원소 하나씩 끝까지, 한 번만, 원본 불변, 무한 가능)을 실험으로 확인해요. 그리고 꼭 지켜야 할 규칙(소스를 건드리지 않기, 파일 스트림 닫기)과 "스트림이냐 for문이냐"의 기준까지 정리해요.
> **다음**은 스트림의 첫 단계, 소스를 만드는 여러 방법이에요: [[11-09_스트림_만들기|11-09 스트림 만들기]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심 노트

## 1. 한 문장으로, 그리고 비유

> **스트림은 데이터를 담는 그릇이 아니라, 소스에서 원소를 하나씩 꺼내 "거르고 바꾸고 모으는" 연산의 파이프라인이에요. 중간 연산으로 라인을 조립하고, 최종 연산을 부르는 순간 비로소 원소가 흐르기 시작해요.**

> [!tip] 🏭 자바 공장 비유 — 출하 주문이 들어와야 도는 조립 라인
> 원자재 창고(**소스**: 리스트, 배열, 파일) 옆에 조립 라인을 깔아요. "불량 거르기", "도색", "정렬" 같은 공정 스테이션(**중간 연산**)을 차례로 붙이고, 끝에 "상자에 담아 출하"(**최종 연산**)를 붙여요. 이 라인은 **출하 주문(최종 연산)이 들어오기 전까지는 전원이 꺼져 있어요**. 주문이 들어오면 창고에서 부품을 하나씩 꺼내 라인에 올려요. 창고의 원자재는 그대로 두고, 라인에서 나온 결과만 새 상자에 담아요. 그리고 이 라인은 **일회용**이라 한 번 출하하면 해체돼요.
>
> **비유가 깨지는 지점**: 진짜 공장이라면 부품 100개가 모두 1번 공정을 마치고 2번 공정으로 넘어갈 것 같지만, 스트림은 **부품 하나가 라인 끝까지 내려간 뒤에야** 다음 부품을 꺼내요(4절 ②). 그래서 "처음 3개만"(`limit(3)`)이면 정말 3개만 꺼내고 멈출 수 있어요.

## 2. for문과 나란히 — "어떻게"가 아니라 "무엇을"

"서울에 사는 성인의 이름을 나이순으로" 뽑는 같은 일을 두 방식으로 써 봤어요(실습 ①).

```java
// for문: 어떻게 할지를 한 단계씩 지시
List<Person> adults = new ArrayList<>();
for (Person p : people)
    if (p.city().equals("서울") && p.age() >= 20) adults.add(p);
adults.sort(Comparator.comparingInt(Person::age));
List<String> byLoop = new ArrayList<>();
for (Person p : adults) byLoop.add(p.name());

// 스트림: 무엇을 원하는지를 문장처럼
List<String> byStream = people.stream()
        .filter(p -> p.city().equals("서울"))
        .filter(p -> p.age() >= 20)
        .sorted(Comparator.comparingInt(Person::age))
        .map(Person::name)
        .toList();
```

```text
① for문 [서연, 민지] · 스트림 [서연, 민지]
```

for문은 중간 결과를 담을 리스트를 두 개 만들고, 반복문 두 개와 정렬을 손으로 이어요. 독자는 코드를 따라가며 "아, 결국 이걸 하는구나"를 재구성해야 해요. 스트림은 위에서 아래로 **"사람들 중 서울에 살고 20살 이상인 사람을 나이순으로 정렬해 이름만"** 이라고 읽혀요. 반복을 누가 도는지도 달라요. for문은 내가 반복자를 직접 돌리는 **외부 반복**이고(10-03), 스트림은 "각 원소에 할 일"만 넘기고 반복은 라이브러리가 도는 **내부 반복**이에요(11-01). 반복을 라이브러리가 쥐고 있으니 원소를 하나씩 끝까지 보내거나(4절), 일찍 멈추거나, 여러 스레드로 나누는(11-15) 최적화를 라이브러리가 할 수 있어요.

**핵심 정리** — for문 = 외부 반복, "어떻게"를 지시. 스트림 = 내부 반복, "무엇을"을 선언. 반복의 주도권이 라이브러리에 있어서 지연·단락·병렬 같은 최적화가 가능하다.

## 3. 스트림의 3단 구조

```text
 소스                 중간 연산 (0개 이상, 스트림을 돌려줌)          최종 연산 (딱 1개, 결과를 돌려줌)
people.stream() ──▶ filter ──▶ filter ──▶ sorted ──▶ map ──▶ toList()
```

| 단계 | 하는 일 | 대표 메서드 | 자세히 |
|---|---|---|---|
| **소스** | 원소를 공급할 스트림을 만듦 | `collection.stream()`, `Arrays.stream`, `Stream.of`, `Stream.iterate`, `Files.lines`, `String.chars` | 11-09 |
| **중간 연산** | 스트림을 받아 **새 스트림**을 돌려줌. 조립만 하고 실행은 안 함 | `filter`, `map`, `flatMap`, `distinct`, `sorted`, `limit`, `skip`, `peek`, `takeWhile` | 11-10 |
| **최종 연산** | 파이프라인을 **실행**하고 결과(값·컬렉션·부수 효과)를 냄 | `toList`, `collect`, `forEach`, `reduce`, `count`, `min`, `anyMatch`, `findFirst` | 11-11 |

중간 연산은 두 부류로 나뉘어요. `filter`·`map`처럼 원소 하나만 보고 결정하는 **무상태**(stateless) 연산과, `sorted`·`distinct`처럼 앞서 본 원소들을 기억해야 하는 **상태 있는**(stateful) 연산이에요. `sorted`는 전부 받아야 첫 원소를 내보낼 수 있어서 "하나씩 끝까지"가 그 자리에서 끊겨요(11-12). `findFirst`·`anyMatch`(최종)나 `limit`(중간) 같은 **단락**(short-circuit) 연산은 답이 정해지면 나머지 원소를 보지 않아요.

스트림 타입은 넷이에요. 객체용 `Stream<T>`와, 박싱 없이 숫자를 다루는 `IntStream`·`LongStream`·`DoubleStream`이에요(11-14). 넷 모두 `BaseStream`을 확장(상속)하고, `BaseStream`은 `AutoCloseable`이에요(5절).

**핵심 정리** — 소스 1개 → 중간 연산 0개 이상(새 스트림을 돌려주며 조립만) → 최종 연산 1개(실행). 중간 연산은 무상태(`filter`·`map`)와 상태 있음(`sorted`·`distinct`). 스트림 타입은 `Stream<T>` + 기본형 3종.

## 4. 스트림의 다섯 가지 성질

**① 게으르다 — 최종 연산이 없으면 아무 일도 안 해요**(실습 ②).

```java
Stream<String> lazy = people.stream().map(p -> { System.out.print("[map " + p.name() + "] "); return p.name(); });
// 여기까지 출력 없음
lazy.toList();
```

```text
② 최종 연산 전: (아무 출력 없음)
   최종 연산 toList() → [map 민지] [map 준호] [map 서연] [map 도윤] [map 하은] 5개
   최종 연산 count() → 5개 (map이 한 번도 안 불림)
```

중간 연산은 "이런 공정을 붙여라"라는 **설계만** 쌓아요. 셋째 줄은 더 놀라워요. `count()`는 소스의 크기를 이미 알고 그 크기가 `map`으로 바뀌지 않으면 **파이프라인을 아예 돌리지 않고** 크기만 돌려줘요(자바 9부터). 게으름의 극단적인 모습이에요(🔬).

**② 원소 하나씩 끝까지 — 수직으로 흘러요**(실습 ③).

> [!example]- 🔮 예측해 보기: `filter`·`map`·`forEach`에 각각 출력을 넣으면 어떤 순서로 찍힐까? (클릭해서 정답 확인)
> ```java
> people.stream()
>       .filter(p -> { print("F(" + p.name() + ")"); return p.age() >= 20; })
>       .map(p -> { print("M(" + p.name() + ")"); return p.name(); })
>       .forEach(n -> print("E(" + n + ")"));
> ```
> **정답**:
> ```text
> ③ F(민지) M(민지) E(민지) F(준호) F(서연) M(서연) E(서연) F(도윤) M(도윤) E(도윤) F(하은)
> ```
> **해설**: "모두 F → 모두 M → 모두 E"(단계별)가 아니라 **원소 하나가 F → M → E를 끝까지** 내려간 뒤 다음 원소로 가요. 17살 준호와 19살 하은은 `filter`에서 떨어져 `M`·`E`가 없어요. 이 수직 처리 덕분에 중간 리스트가 필요 없고, `limit`·`findFirst`가 일찍 멈출 수 있어요. 어떻게 이렇게 동작하는지는 11-12에서 열어 봐요.

**③ 한 번만 쓸 수 있어요**(실습 ④).

```text
④ 두 번째 사용 → stream has already been operated upon or closed
```

스트림은 소스를 한 번 흘려보내는 **일회용 통로**예요. 최종 연산을 한 번 하면(또는 중간 연산을 붙여 다음 단계로 넘기면) 그 스트림 객체는 다시 쓸 수 없어요. 같은 데이터를 두 번 처리하려면 소스에서 스트림을 **새로** 만들어요(`list.stream()`을 다시 부르기). 스트림을 필드에 저장하거나 메서드에서 돌려줘 여러 곳에서 쓰게 하면 이 오류를 만나요.

**④ 원본을 바꾸지 않아요**(실습 ⑤).

```text
⑤ 원본 [3, 1, 2] · 결과 [10, 20, 30]
```

`sorted()`는 원본 리스트를 정렬하지 않아요. 정렬된 순서로 원소를 **흘려보낼** 뿐이고, 결과는 최종 연산이 만든 새 리스트에 담겨요. 원본을 정렬하고 싶다면 `list.sort(…)`예요(10-07).

**⑤ 끝이 없어도 돼요**(실습 ⑥).

```text
⑥ 2의 거듭제곱 10개 [1, 2, 4, 8, …, 512] · 1000보다 큰 첫 3의 거듭제곱 2187
```

`Stream.iterate(1, x -> x * 2)`는 끝없이 원소를 만드는 **무한 스트림**이에요. 게으르고 하나씩 흐르니까, `limit(10)`이나 `findFirst()` 같은 단락 연산을 붙이면 필요한 만큼만 만들고 멈춰요. 반대로 무한 스트림에 `sorted()`나 `toList()`만 붙이면 영원히 끝나지 않아요(11-09).

**핵심 정리** — ① 게으름: 최종 연산 전엔 실행 안 함(`count`는 아예 건너뛰기도). ② 수직 처리: 원소 하나가 끝까지 간 뒤 다음 원소. ③ 일회용: 다시 쓰면 `IllegalStateException`. ④ 원본 불변: 결과는 새 컬렉션. ⑤ 무한 가능: 단락 연산으로 멈춤.

> [!warning] ⚠️ 함정: `peek`·`map`의 부수 효과에 기대지 마세요
> 실습 ②의 셋째 줄처럼, 최종 연산이 결과를 다른 방법으로 알 수 있으면 중간 연산은 **불리지 않을 수 있어요**. `list.stream().peek(this::audit).count()`는 자바 8에서는 감사 기록을 남겼지만 자바 9부터는 하나도 남기지 않아요(`count` Javadoc: "소스에서 바로 셀 수 있으면 파이프라인을 실행하지 않을 수 있다"). `peek`은 디버깅용이고(11-18), 반드시 일어나야 하는 일은 `forEach` 같은 최종 연산이나 반복문으로 하세요.

## 5. 지켜야 할 규칙 — 간섭 금지, 부수 효과 최소, 자원 닫기

**스트림이 도는 동안 소스를 바꾸면 안 돼요**(간섭 금지, non-interference). 실습 ⑦은 순회 중에 소스 리스트에 원소를 넣었어요.

```text
⑦ 순회 중 소스에 add → ConcurrentModificationException, 리스트는 [1, 2, 3, 99]
```

`ArrayList`의 스트림은 원래 크기(3개)까지 다 돈 **뒤에** 수정 횟수를 비교해 `ConcurrentModificationException`을 던져요(10-04). 예외가 났지만 리스트에는 이미 `99`가 들어가 있어요. 소스가 `ConcurrentHashMap` 같은 동시성 컬렉션이면 예외 대신 "보일 수도, 안 보일 수도 있는" 결과가 나와요. 어느 쪽이든 결과를 믿을 수 없으니, 스트림 안에서 소스는 읽기만 하세요. 다만 **최종 연산을 부르기 전**의 변경은 괜찮아요. 많은 소스가 실제로 돌기 시작할 때 크기를 정하거든요(늦은 바인딩, 퀴즈 2).

**바깥 상태를 바꾸는 부수 효과도 피하세요.** `forEach(x -> result.add(x))`처럼 바깥 리스트에 모으는 코드는 순차일 땐 돌지만 병렬로 바꾸면 깨지고(11-04 ④, 11-15), 의도도 흐려져요. 모으는 건 `toList()`·`collect`가 할 일이에요(11-11·11-13).

**파일·디렉터리에서 만든 스트림은 닫아야 해요.** `Files.lines`·`Files.list`·`Files.walk`는 열린 파일을 붙잡고 있는 스트림이에요(실습 ⑧).

```text
⑧ 열린 파일 수: 처음 8 → 닫지 않고 200번 208 → try로 200번 더 208 → GC 뒤 8
   글자 수 합 6
   onClose 실행됨
```

닫지 않고 200번 열자 열린 파일이 200개 늘었고, `try`로 연 200번은 하나도 늘지 않았어요. 닫지 않은 파일은 **GC가 돌아 그 객체를 치울 때에야** 닫혔어요. 힙이 넉넉해 GC가 드문 서버에서는 그 전에 운영체제의 파일 개수 한도를 넘길 수 있어요(🔥). `BaseStream`이 `AutoCloseable`이라 `try`-with-resources로 닫을 수 있고(06-06), `onClose`로 닫힐 때 할 일을 붙일 수도 있어요. 컬렉션이나 배열에서 만든 스트림은 붙잡은 자원이 없어 닫지 않아도 돼요.

```java
try (Stream<String> lines = Files.lines(path)) {
    return lines.filter(l -> l.startsWith("ERROR")).count();
}
```

> [!warning] ⚠️ 함정: `Files.lines`·`Files.list`·`Files.walk`는 반드시 `try`로
> 이 세 메서드의 Javadoc에는 "열린 파일(디렉터리)이 제때 닫히도록 `try`-with-resources 같은 구조 안에서 **써야 한다**(must)"는 문장이 있어요. 스트림을 돌려주는 메서드라 결과만 보고 지나치기 쉬운데, 파일 핸들 누수는 테스트에선 안 보이다가 운영에서 `Too many open files`로 터져요. 리뷰할 때 `Files.`로 시작하는 스트림이 `try (` 안에 있는지 꼭 보세요.

**핵심 정리** — 스트림이 도는 동안 소스 수정 금지(`ArrayList`는 다 돈 뒤 CME). 바깥 상태에 모으지 말고 `toList`·`collect`로 돌려받기. `Files.lines`·`list`·`walk`는 `try`-with-resources로 닫기 — 안 닫으면 GC 전까지 파일이 열려 있다.

## 6. 스트림을 쓸까, for문을 쓸까

속도부터 볼게요. 정수 1천만 개에서 짝수만 골라 3배 해 더하는 같은 일을 세 방식으로 재 봤어요(실습 ⑨).

```text
⑨ 첫 번째: for 45.0 ms · IntStream 136.0 ms · List<Integer>.stream() 48.3 ms
   다섯 번째: for 14.7 ms · IntStream 16.1 ms · List<Integer>.stream() 13.1 ms
   (여러 번 실행: 첫 번째는 29~137 ms로 들쭉날쭉, 다섯 번째는 셋 다 13~23 ms)
```

JIT가 데워지기 전 첫 실행은 들쭉날쭉했고(대개 `IntStream`이 가장 느렸어요), 데워진 뒤에는 셋이 거의 같았어요. 이렇게 단순한 반복에서는 JIT가 스트림의 람다를 끼워 넣어 for문과 비슷한 기계어를 만들어요. "스트림은 느리다"도 "스트림이 빠르다"도 일반론으로는 틀려요. 원소가 아주 적고(수십 개) 아주 자주 부르는 코드에서는 파이프라인 객체를 만드는 고정 비용이 보일 수 있고, 박싱이 섞이면 느려질 수 있어요(11-14). 성능이 정말 중요하면 JMH로 재세요(17-09).

그래서 고르는 기준은 대개 **읽기 쉬움**이에요.

| 스트림이 잘 맞는 일 | for문이 더 나은 일 |
|---|---|
| 거르기 → 바꾸기 → 모으기·집계하는 데이터 변환 | 인덱스가 필요하거나, 이웃 원소를 함께 봐야 할 때 |
| 그룹 짓기·통계(`groupingBy`, `summaryStatistics`) | 여러 변수를 동시에 갱신하는 복잡한 상태 |
| 단계마다 이름 붙은 메서드로 읽히는 파이프라인 | 중간에 `break`·`continue`·`return`이 여러 갈래로 나뉠 때 |
| 일찍 멈추는 검색(`anyMatch`, `findFirst`) | checked 예외를 던지는 작업(11-18) |
| 나중에 병렬로 바꿀 여지가 있는 계산 | 디버거로 한 줄씩 따라가야 하는 까다로운 로직 |

**핵심 정리** — 데워진 단순 반복에서 for·`IntStream`·`Stream<Integer>`는 비슷했다(첫 실행은 들쭉날쭉). 고르는 기준은 성능보다 읽기 쉬움: 변환·집계 파이프라인은 스트림, 인덱스·복잡한 상태·여러 갈래 탈출·checked 예외는 for문.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 스트림 = 데이터 그릇이 아니라 "거르고 바꾸고 모으는" 연산의 파이프라인, 내부 반복
> 2. 3단 구조: 소스 → 중간 연산(새 스트림, 조립만) → 최종 연산(실행, 딱 1개)
> 3. 게으름: 최종 연산 전엔 아무것도 안 함. `count()`는 파이프라인을 건너뛸 수도(9+) → `peek`에 기대지 말 것
> 4. 수직 처리: 원소 하나가 끝까지 간 뒤 다음 원소 → 단락 연산이 일찍 멈출 수 있음, 무한 스트림 가능
> 5. 일회용: 다시 쓰면 `IllegalStateException` → 소스에서 새로 만들기
> 6. 원본 불변·간섭 금지: 결과는 새 컬렉션, 도는 동안 소스 수정 금지
> 7. `Files.lines`·`list`·`walk`는 `try`-with-resources로 닫기

## 8. ✅ 스스로 설명해 보기

- [ ] 외부 반복과 내부 반복의 차이를 for문과 스트림으로 설명할 수 있다
- [ ] 소스·중간 연산·최종 연산을 예를 들어 구분하고, 각각이 무엇을 돌려주는지 말할 수 있다
- [ ] "스트림은 게으르다"를 실험 결과로 설명하고, `count()`에서 생기는 일을 말할 수 있다
- [ ] 스트림의 원소가 단계별이 아니라 하나씩 끝까지 흐른다는 걸 출력 순서로 보일 수 있다
- [ ] 스트림을 두 번 쓰면 어떻게 되는지, 같은 데이터를 두 번 처리하려면 어떻게 하는지 말할 수 있다
- [ ] `Files.lines`를 닫아야 하는 이유와 닫지 않았을 때 생기는 일을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> Stream<String> s = Stream.of("a", "b", "c").filter(x -> { System.out.print(x); return true; });
> System.out.print("|");
> s.findFirst();
> ```
> **정답**: `|a`
> **해설**: 둘째 줄까지는 라인을 조립만 해서 아무것도 찍히지 않아요. 그래서 `|`가 먼저 나와요. `findFirst()`가 실행되면 `"a"`가 `filter`를 통과하는 순간 답이 정해져서 `"b"`·`"c"`는 꺼내지도 않아요(단락 평가). 게으름과 수직 처리가 함께 보이는 예예요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> List<String> list = new ArrayList<>(List.of("x", "y"));
> Stream<String> st = list.stream();
> list.add("z");
> System.out.println(st.map(String::toUpperCase).toList());
> ```
> **정답**: `[X, Y, Z]`
> **해설**: `list.stream()`을 부른 순간이 아니라 **최종 연산이 실제로 돌기 시작할 때** 리스트의 크기를 정해요(늦은 바인딩, 🔬). 그래서 스트림을 만든 뒤, 최종 연산 전에 넣은 `"z"`도 흘러가요. 간섭 금지 규칙은 "최종 연산이 도는 **동안**" 소스를 바꾸지 말라는 거예요. 그래도 스트림을 만들어 두고 소스를 바꾸는 코드는 읽는 사람을 헷갈리게 하니 피하세요.

> [!success] ➡️ 다음 노트
> [[11-09_스트림_만들기|11-09 스트림 만들기]] — 3단 구조의 첫 단계, 소스예요. 컬렉션·배열·`Stream.of` 말고도 `iterate`·`generate`로 무한 스트림을, `Files.lines`·`String.chars`·`Pattern.splitAsStream`으로 텍스트에서, `Stream.ofNullable`로 `null`에서 스트림을 만드는 법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(스트림 객체의 정체, 일회용 검사, 늦은 바인딩과 fail-fast, `count()`가 파이프라인을 건너뛰는 조건) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/11-08/` (`StreamDemo.java`, 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/11-08
> javac -d out StreamDemo.java && java -cp out StreamDemo     # ①~⑨ (⑧은 리눅스의 /proc/self/fd로 열린 파일을 세요, ⑨의 시간은 실행마다 달라요)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz   # 퀴즈 1·2
> ```
> **변형 과제**
> 1. ②의 `count()` 앞에 `.filter(x -> true)`를 넣어 보세요. 이번엔 `map`이 불리나요? `.sorted()`를 넣으면요? (🔬의 SIZED 이야기)
> 2. ③에 `.limit(2)`를 `filter` 뒤에 넣고 출력 순서를 예측해 보세요. 몇 명의 `F`가 찍힐까요?
> 3. ⑦의 `ArrayList`를 `CopyOnWriteArrayList`로 바꿔 보세요. 예외가 나나요? `99`는 스트림에 흘러가나요? (14-11)

### 🔬 내부 동작

#### 스트림 객체의 정체 — 단계마다 하나씩 이어진 파이프라인

`people.stream()`이 돌려주는 건 `ReferencePipeline.Head`라는 객체예요. 여기에 `filter`를 부르면 앞 단계를 가리키는 `StatelessOp` 객체가, `sorted`를 부르면 `StatefulOp` 객체가 새로 생겨요. 중간 연산은 이렇게 **단계 객체를 하나씩 이어 붙인 연결 리스트**를 만들 뿐이에요(그래서 게을러요). 최종 연산을 부르면 그 리스트를 거꾸로 따라가며 각 단계의 일을 `Sink`라는 객체로 감싸 하나로 엮고, 소스의 `Spliterator`가 원소를 하나씩 그 `Sink` 사슬에 밀어 넣어요. 원소가 하나씩 끝까지 흐르는 이유가 이 구조예요. 단계 객체, `Sink`, 스트림 플래그는 11-12에서 그림으로 열어 봐요.

#### 일회용 검사

각 단계 객체(`AbstractPipeline`)에는 `linkedOrConsumed`라는 표시가 있어요. 다음 단계를 붙이거나 최종 연산을 실행하면 `true`가 되고, 그 뒤에 다시 쓰려 하면 이 메시지로 막아요.

```java
private static final String MSG_STREAM_LINKED = "stream has already been operated upon or closed";
```

중간 연산을 붙인 **앞 단계**도 다시 못 써요. `Stream<String> s = list.stream(); Stream<String> f = s.filter(…); s.map(…);`의 셋째 줄도 같은 예외예요.

#### 늦은 바인딩과 fail-fast

`ArrayList`의 `Spliterator`는 만들 때가 아니라 **처음 쓰일 때**(크기를 묻거나, 나누거나, 원소를 꺼낼 때) 크기와 수정 횟수를 기록해요(late-binding). 최종 연산이 시작되면 `begin(크기)`를 위해 크기부터 묻기 때문에 대개 그 순간이에요(11-12). 그래서 퀴즈 2의 `"z"`가 보여요. 그리고 원소를 다 흘려보낸 **뒤에** 수정 횟수를 비교해요(JDK 25 소스).

```java
private int getFence() {                              // 처음 쓰일 때 크기를 정함
    if ((hi = fence) < 0) { expectedModCount = modCount; hi = fence = size; }
    return hi;
}
... (forEachRemaining)
for (; i < hi; ++i) action.accept((E) a[i]);          // 정한 크기까지 다 흘려보내고
if (modCount == mc) return;
throw new ConcurrentModificationException();          // 끝난 뒤에 검사
```

실습 ⑦에서 예외가 났는데도 `1, 2, 3`이 모두 처리되고 `99`가 리스트에 남은 이유예요. 원소마다 검사하지 않고 끝에 한 번만 검사해 반복을 빠르게 한 설계예요. fail-fast는 "최선을 다해 알려 주는" 장치일 뿐 보장이 아니라는 점도 10-04와 같아요.

#### `count()`가 파이프라인을 건너뛰는 조건

스트림의 각 단계는 "크기를 정확히 안다(`SIZED`)", "순서가 있다(`ORDERED`)" 같은 **플래그**를 주고받아요. `ArrayList`에서 만든 스트림은 `SIZED`이고, `map`·`peek`·`sorted`는 원소 수를 바꾸지 않으니 이 플래그를 유지해요. `filter`·`flatMap`처럼 몇 개가 남을지 미리 알 수 없게 되는 연산은 플래그를 지워요. `limit`·`skip`은 개수가 바뀌어도 "몇 개가 될지"를 계산할 수 있어서 자바 17부터 순차 스트림에서도 `SIZED`를 유지해요(JDK-8265029). 그래서 `list.stream().peek(…).limit(2).count()`도 `peek`을 부르지 않아요. 자바 9부터 `count()`는 마지막 단계까지 `SIZED`가 살아 있으면 원소를 하나도 흘려보내지 않고 크기만 돌려줘요(JDK-8067969, `ReduceOps`의 `exactOutputSizeIfKnown`). 직접 세 보니 `peek` → `count`는 0번, `sorted` → `peek` → `count`도 0번, `map` → `filter` → `count`는 3번 불렸어요. 같은 코드가 앞에 `filter`가 있느냐에 따라 부수 효과가 생기기도 하고 안 생기기도 하는 거예요(4절 ⚠️).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 8 | `java.util.stream` 등장: `Stream`·`IntStream`·`LongStream`·`DoubleStream`, `Collection.stream()`·`parallelStream()`, `Collectors` | JSR 335 |
| 9 | `takeWhile`·`dropWhile`, `Stream.ofNullable`, 세 인자 `Stream.iterate`. `count()`가 크기를 아는 스트림의 파이프라인을 건너뜀 | JDK-8067969 |
| 10 | `Collectors.toUnmodifiableList` 등 불변 컬렉터 | — |
| 12 | `Collectors.teeing` | — |
| 16 | `Stream.toList()`, `mapMulti` | — |
| 17 | 순차 스트림에서 `limit`·`skip` 뒤에도 `SIZED` 유지 | JDK-8265029 |
| 22·23 | Stream Gatherers 미리보기(나만의 중간 연산) | JEP 461, JEP 473 |
| 24 | Stream Gatherers 정식(11-16) | JEP 485 |

### 🔁 다른 언어로 치면

- **C# LINQ**: 가장 닮은 친척이에요. `Where`·`Select`도 게으르게(지연 실행) 돌아요. 다른 점은 `IEnumerable`은 **여러 번 열거**할 수 있다는 거예요. 대신 열거할 때마다 처음부터 다시 계산해요.
- **Kotlin**: `list.filter { }.map { }`는 **즉시** 실행돼 단계마다 중간 리스트를 만들어요. 자바 스트림처럼 게으르게 하려면 `asSequence()`로 `Sequence`를 써요.
- **Scala**: 기본 컬렉션 연산은 즉시 실행이고, `view`나 `LazyList`가 게으른 버전이에요.
- **JavaScript**: 배열의 `filter`·`map`은 즉시 실행돼 중간 배열을 만들어요. ES2025의 Iterator Helpers(`iterator.filter(…).map(…).take(…)`)가 게으른 쪽이에요.
- **Python**: 제너레이터 식 `(x * 2 for x in xs if x > 0)`이 게으르고, 자바 스트림처럼 **한 번 쓰면 소진돼요**. 리스트 내포 `[…]`는 즉시 실행이에요.
- **Rust**: 반복자 어댑터(`iter().filter().map()`)가 게으르고 `collect()`·`sum()` 같은 소비자가 실행해요. 컴파일러가 반복문과 같은 기계어로 만드는 "비용 없는 추상화"로 유명해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "스트림은 컬렉션의 한 종류다"
> **사실**: 스트림은 원소를 **저장하지 않아요**. 소스에서 원소를 꺼내 연산에 흘려보내는 통로예요. 그래서 크기(`size()`)도, 인덱스 접근도 없고, 한 번 흘려보내면 끝이에요. 저장하려면 최종 연산으로 컬렉션을 만들어요.

> [!bug] 🙅 흔한 오해: "`filter`를 부르면 그 자리에서 걸러진다"
> **사실**: 중간 연산은 부르는 순간 아무것도 하지 않고 **단계만 붙여요**(실습 ②). 실제 실행은 최종 연산이 시작해요. 그래서 중간 연산만 쓰고 최종 연산을 빠뜨린 코드는 컴파일은 되지만 아무 일도 하지 않아요.

> [!bug] 🙅 흔한 오해: "스트림은 for문보다 느리다(또는 빠르다)"
> **사실**: 데워진 단순 반복에서는 거의 같았어요(⑨). 차이를 만드는 건 스트림이냐 아니냐보다 박싱, 원소 수, 파이프라인 모양, JIT 상태예요. `parallel()`도 공짜로 빨라지는 버튼이 아니에요(11-15).

### 🏭 20년차 실무 노트

- **한 줄에 연산 하나.** `.filter(…)`, `.map(…)`을 줄마다 나누면 diff가 깔끔하고 스택 트레이스의 줄 번호가 정확해져요. 람다가 두 줄을 넘으면 이름 있는 메서드로 빼서 메서드 참조로 넘기세요(11-05).
- **스트림을 들고 다니지 마세요.** 필드에 `Stream`을 저장하거나 여러 번 쓰일 메서드가 `Stream`을 돌려주면 "이미 사용됨" 오류의 씨앗이 돼요. 결과는 `List`로 돌려주고, 정말 지연이 필요하면 `Supplier<Stream<T>>`를 넘겨 매번 새로 만들게 하세요.
- **파이프라인이 길어지면 끊으세요.** 단계가 다섯을 넘거나 `collect` 안에 `collect`가 겹치면, 중간 결과에 이름을 붙인 지역 변수나 메서드로 나누는 게 읽기 쉬워요. 디버깅 요령은 11-18에서 모아요.
- **`Files.` 스트림은 `try`.** 리뷰 체크리스트에 넣을 만큼 자주 새요(🔥).

> [!danger] 🔥 실무 사고 — "매일 새벽 정산 배치가 'Too many open files'로 죽었어요"
> **증상**: 업로드 폴더의 CSV 수천 개를 읽어 합계를 내는 정산 배치가 파일 수가 늘어난 어느 날부터 `java.nio.file.FileSystemException: …: Too many open files`로 중간에 죽었어요. 개발 환경에서는 한 번도 재현되지 않았어요.
> **원인**: 의사 코드로 쓰면 `for (Path f : Files.list(dir).toList()) total += Files.lines(f).mapToLong(…).sum();`처럼 `Files.list`와 `Files.lines` 모두 `try` 없이 쓰고 있었어요. 파일마다 연 핸들이 GC가 돌 때까지 남아 있었는데(실습 ⑧), 배치 서버는 힙이 커서 GC가 거의 돌지 않았고, 프로세스의 열린 파일 한도를 먼저 넘었어요. 개발 환경은 파일이 수십 개라 한도에 닿지 않았던 거예요.
> **해결**: 두 스트림을 모두 `try`-with-resources로 감쌌어요. 열린 파일 수가 파일 개수와 상관없이 몇 개로 유지됐어요. 파일 한도를 올리는 건 증상만 늦출 뿐이라 하지 않았어요.
> **교훈**: 자원을 붙잡는 스트림은 "다 쓰면 알아서 닫히겠지"가 아니에요. GC는 메모리를 위해 돌지 파일 핸들을 위해 돌지 않아요.

### 🎤 면접 포인트

> [!question]- Q. 스트림과 컬렉션은 어떻게 다른가요? 중간 연산과 최종 연산은요?
> **답변 뼈대**: 컬렉션은 원소를 저장하는 자료구조이고, 스트림은 소스에서 원소를 꺼내 연산을 적용하는 파이프라인으로 원소를 저장하지 않습니다. 컬렉션은 여러 번 순회할 수 있지만 스트림은 한 번만 쓸 수 있고, 컬렉션 순회는 for문으로 직접 도는 외부 반복이지만 스트림은 라이브러리가 도는 내부 반복입니다. 중간 연산은 `filter`·`map`처럼 새 스트림을 돌려주며 파이프라인을 조립만 하고, 최종 연산은 `collect`·`count`처럼 파이프라인을 실행해 결과를 냅니다. 최종 연산이 없으면 아무것도 실행되지 않는 게으른 구조이고, 원소가 단계별이 아니라 하나씩 파이프라인 끝까지 흐르기 때문에 `limit`·`findFirst` 같은 단락 연산이 일찍 멈출 수 있고 무한 스트림도 다룰 수 있습니다.
> **꼬리 질문** → "`peek`에 로그를 넣었는데 안 찍힐 수 있나요?" → 네, 최종 연산이 `count()`이고 소스 크기를 알며 중간에 원소 수를 바꾸는 연산이 없으면 자바 9부터 파이프라인을 실행하지 않아 `peek`이 불리지 않습니다. 반드시 일어나야 하는 동작은 `peek`에 두면 안 됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `StreamDemo.java`(①~⑨, ⑧은 `/proc/self/fd` 기준, ⑨는 세 번 실행), `count()`와 `SIZED` 확인(`peek`→`count` 0번, `sorted`→`peek`→`count` 0번, `map`→`filter`→`count` 3번), 🔮(③의 출력 순서), 퀴즈 1(`|a`), 퀴즈 2(`[X, Y, Z]`)
- JDK 25 소스: `java/util/stream/AbstractPipeline.java`(`MSG_STREAM_LINKED`, `linkedOrConsumed`), `ReduceOps.java`(`makeRefCounting`의 `exactOutputSizeIfKnown`), `java/util/ArrayList.java`(`ArrayListSpliterator.forEachRemaining`의 늦은 바인딩과 끝에서의 `modCount` 검사), `BaseStream.java`(`AutoCloseable`)
- `java.util.stream` 패키지 문서(Stream operations and pipelines, Non-interference, Stateless behaviors) · `Stream.count` Javadoc의 API Note · `Files.lines`·`Files.list`·`Files.walk` Javadoc(try-with-resources 권고)
- [JDK-8067969](https://bugs.openjdk.org/browse/JDK-8067969)(Optimize Stream.count for SIZED Streams, 9) · JEP 461·473·485(Stream Gatherers) · JSR 335
