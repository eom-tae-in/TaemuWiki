---
id: "07-01"
title: String 기초와 불변성
part: "[[07-00_핵심_클래스_지도]]"
level: 1
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[04-20_불변_객체]]", "[[03-14_자바는_항상_값으로_전달한다]]"]
aliases: [String, 문자열, 불변, immutable, 문자열 불변성, String immutability, 왜 String은 불변인가, TOCTOU, 문자열 키, 결과 무시, result ignored, final vs 불변, 비밀번호 char 배열, substring 메모리 누수, String.value, hashIsZero]
tags: [java/core-classes, java/string, level/1]
---

# 07-01. String 기초와 불변성 — 왜 바꿀 수 없게 만들었을까

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 불변 객체를 설계하는 법을 배웠고(04-20), 자바는 항상 값(참조값)을 복사해 넘긴다는 것도 봤어요(03-14).
> **이 노트**에서는 자바에서 가장 많이 쓰는 불변 객체 `String`을 정면으로 봐요. "바꾸는 것처럼 보이는" 메서드들이 실제로 무엇을 하는지, **왜** 자바 설계자들이 `String`을 바꿀 수 없게 만들었는지(공유, 해시, 보안, 스레드)를 실험으로 확인해요. 그리고 리플렉션으로 억지로 바꾸면 무슨 재앙이 생기는지도 봐요.
> **다음**은 불변이라서 가능한 최적화, 문자열 풀이에요: [[07-02_String_Pool과_intern|07-02 String Pool과 intern]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **`String`은 글자들의 순서를 담은 객체이고, 한 번 만들어지면 내용이 절대 바뀌지 않아요(불변). `toUpperCase()`, `replace()`, `+` 같은 "바꾸는" 연산은 모두 원본은 그대로 두고 새 `String`을 만들어 돌려줘요.**

> [!tip] 🏭 자바 공장 비유 — 인쇄된 명함 vs 화이트보드
> `String`은 **인쇄된 명함**이에요. 오타를 고치려면 명함에 덧칠하는 게 아니라 **새로 인쇄**해요. 그래서 명함을 여러 사람에게 나눠 줘도(공유) 누군가 몰래 내용을 바꿀 걱정이 없어요. 반대로 `StringBuilder`는 **화이트보드**예요. 계속 지우고 고칠 수 있지만, 여럿이 같이 보면 누가 언제 바꿨는지 신경 써야 해요.
>
> **비유가 깨지는 지점**: 진짜 명함은 인쇄가 비싸지만, 자바에서 새 `String`을 만드는 건 대부분 아주 싸요(04-02의 TLAB). 비용이 문제 되는 건 반복문에서 **수천 번** 새로 인쇄할 때예요(5절).

## 2. 왜 필요할까 — 문자열은 모든 곳에서 공유된다

문자열은 프로그램의 거의 모든 곳에 있어요. `HashMap`의 키, 파일 경로, URL, 클래스 이름, SQL, 설정값, 로그 메시지… 그리고 이 값들은 **여러 곳에서 동시에** 참조돼요. 같은 `"admin"`을 권한 검사 코드도, 로그 코드도, 캐시도 들고 있어요.

만약 누군가 그 `"admin"`을 `"guest"`로 바꿀 수 있다면? 권한 검사를 통과한 뒤에 경로가 바뀌고, 캐시의 키가 바뀌어 다시는 못 찾고, 다른 스레드는 반쯤 바뀐 문자열을 보게 될 거예요. 자바는 이 모든 걱정을 **"아무도 못 바꾼다"** 는 한 가지 규칙으로 없앴어요.

## 3. 불변이란 정확히 무엇인가

실습 `Immutable.java`의 결과부터 볼게요.

```java
String name = "java";
String upper = name.toUpperCase();
name.concat(" 25");                       // 결과를 버림
// ① name=java, upper=JAVA

String s = "a";
String alias = s;
s = s + "b";
// ② s=ab, alias=a, 같은 객체? false
```

- ① `toUpperCase()`는 `name`을 바꾸지 않고 **새 객체** `"JAVA"`를 돌려줘요. `concat`의 결과는 받지 않았으니 그냥 사라졌어요. `name`은 끝까지 `"java"`예요.
- ② `s = s + "b"`는 객체를 바꾼 게 아니라 **변수 `s`가 새 객체를 가리키게** 한 거예요. 원래 `"a"` 객체는 그대로라서 `alias`는 여전히 `"a"`예요. **"변수에 다시 대입"과 "객체를 변경"은 전혀 다른 일**이에요.

```text
③ toLowerCase:true replace:true substring(0):true strip:true concat(""):true | 바뀌면 → false
```

- ③ 재미있는 사실: 결과가 원본과 **똑같다면**, 많은 메서드가 새 객체를 만들지 않고 **자기 자신**을 돌려줘요(`==`가 `true`). 명세가 보장하는 건 아니고 구현의 최적화라, 이 동작에 기대는 코드는 쓰면 안 돼요. 어차피 아무도 못 바꾸니 같은 객체를 줘도 안전하거든요. 불변이라서 가능한 공짜 최적화예요. 대문자로 실제로 바뀌면(`toUpperCase`) 새 객체예요.

> [!warning] ⚠️ 함정: 결과를 버리는 실수
> `input.trim();`, `name.toLowerCase();`처럼 결과를 받지 않으면 **아무 일도 일어나지 않아요.** 문법은 맞으니 컴파일도 되고요. 반드시 `input = input.trim();`처럼 받아야 해요. IntelliJ는 "Result of 'String.trim()' is ignored", Error Prone은 `ReturnValueIgnored`로 경고해 줘요. 경고를 꺼 두지 마세요.

> [!example]- 🔮 예측해 보기: 메서드 안에서 바꾸면? (클릭해서 정답 확인)
> ```java
> static void shout(String s) { s = s.toUpperCase() + "!"; }
>
> String msg = "hello";
> shout(msg);
> System.out.println(msg);
> ```
> **정답**: `hello`
> **해설**: 두 가지 이유가 겹쳐요. ① 자바는 참조값을 **복사해서** 넘기니, 메서드 안의 `s = …`는 복사본 변수만 바꿔요(03-14). ② 설령 같은 객체를 가리키더라도 `String`에는 내용을 바꾸는 메서드가 **하나도 없어요.** 바뀐 문자열이 필요하면 `return`으로 돌려받아야 해요: `msg = shout(msg);`

**핵심 정리** — `String`의 모든 메서드는 원본을 그대로 두고 결과를 **새 객체**로 돌려줘요(바뀔 게 없으면 자기 자신). 변수 재대입은 객체 변경이 아니에요. 결과는 반드시 받으세요.

## 4. 왜 불변으로 만들었을까 — 네 가지 이유

### ① 마음 놓고 공유할 수 있다 — 문자열 풀

불변이니 같은 내용의 리터럴은 **객체 하나를 모두가 같이 써도** 돼요. 그래서 자바는 `"java"`라는 리터럴이 프로그램에 천 번 나와도 객체 하나만 만들어요(03-03). 이게 다음 노트의 **문자열 풀**이에요. `String`이 바뀔 수 있었다면, 한 곳에서 바꾸는 순간 천 곳이 같이 바뀌는 재앙이 됐을 거예요(🔎 더 깊이에서 실제로 해 봐요).

### ② 해시를 한 번만 계산하고, 키로 안전하다

```text
④ String 키: 1
   List 키: get(같은 객체)=null, containsKey=false, size=1
```

`HashMap`은 키의 `hashCode()`로 칸을 정해요(04-17). `String`은 내용이 안 바뀌니 해시도 안 바뀌어서, **처음 한 번만 계산해 저장(캐시)** 해 두고 계속 써요. 반면 `List`를 키로 넣고 내용을 바꾸면 해시가 달라져서, **같은 객체로 찾아도 못 찾아요**(`size=1`인데 `get`은 `null`). 맵 안에 "유령 항목"이 생긴 거예요. 그래서 `HashMap`·`HashSet`의 키로는 `String`·`Integer`·`record`처럼 **불변 객체**를 써요.

### ③ 보안 — "검사한 뒤에 바뀌면" 큰일

```java
static String secureOpen(CharSequence path, Runnable between) {
    if (!allowed(path)) return "거부: " + path;   // ① 검사: /public/으로 시작하나?
    between.run();                                // 사이에 다른 코드가 끼어들면?
    return open(path);                            // ② 사용
}
```

```text
가변 StringBuilder를 넘기면 → 열기: /etc/passwd
불변 String을 넘기면       → 열기: /public/readme.txt
```

실습 `Toctou.java`예요. 검사할 때는 `/public/readme.txt`였는데, 검사와 사용 **사이에** 내용이 `/etc/passwd`로 바뀌었어요. 보안에서는 이걸 **TOCTOU**(Time Of Check to Time Of Use) 공격이라고 해요. 파일 경로, 네트워크 주소, 클래스 이름, 권한 이름이 모두 `String`인 이유예요. `String`을 받으면 "검사한 그 값 그대로 쓰인다"는 게 보장돼요. 가변 문자열을 받는 API라면 받자마자 `toString()`으로 **불변 사본**을 만들어 그것만 써야 해요(04-20의 방어적 복사).

### ④ 스레드 안전 — 동기화 없이 공유

불변 객체는 여러 스레드가 동시에 읽어도 **절대 반쯤 바뀐 상태를 볼 수 없어요**(04-20). 수많은 스레드가 같은 설정값·키·메시지를 락 없이 공유할 수 있는 이유예요 → [[13-09_자바_메모리_모델(JMM)|13-09 자바 메모리 모델(JMM)]]

그리고 이 모든 걸 지키기 위해 `String` 클래스는 **`final`** 이에요. 누군가 `String`을 상속해 내용을 바꾸는 하위 클래스를 만들 수 없게요(04-15).

**핵심 정리** — 불변이라서 ① 문자열 풀로 공유하고 ② 해시를 캐시하며 안전한 키가 되고 ③ 검사한 값이 그대로 쓰여 보안이 지켜지고 ④ 스레드끼리 락 없이 나눠 써요. `final` 클래스라 상속으로도 깰 수 없어요.

## 5. 불변의 비용과 가변 짝꿍

```text
⑤ final StringBuilder: ab
⑥ acc=01234, 서로 다른 객체 수=5
```

- ⑥ `acc += i`를 다섯 번 하면 **새 객체가 다섯 개** 생겨요. 반복이 10만 번이고 문자열이 길어지면, 매번 지금까지의 내용을 통째로 복사하니 느려져요(길이에 비례한 복사 × 반복 횟수). 이럴 땐 화이트보드인 **`StringBuilder`** 로 모은 뒤 마지막에 `toString()`으로 한 번 굳혀요 → [[07-06_StringBuilder와_StringBuffer|07-06 StringBuilder와 StringBuffer]]
- ⑤ **`final` 변수 ≠ 불변 객체**예요. `final`은 "이 변수가 **다른 객체를 가리키지 못한다**"는 뜻이지, 가리키는 객체의 내용을 지켜 주지 않아요. `final StringBuilder`는 얼마든지 `append`돼요. `String`은 `final` 변수에 담든 아니든 **객체 자체가** 불변이에요(04-20).

> [!warning] ⚠️ 함정: 비밀번호를 `String`으로 들고 다니면
> 불변이라서 생기는 단점도 있어요. 비밀번호를 `String`에 담으면 다 쓴 뒤에 **지울 방법이 없어요.** GC가 치울 때까지 메모리(그리고 힙 덤프!)에 그대로 남아요. 그래서 `Console.readPassword()`, Swing의 `JPasswordField.getPassword()`는 `char[]`를 돌려줘요. 자바 암호화 문서(JCA 가이드)는 `String`은 덮어쓰거나 지울 수 없으니 비밀번호를 `char[]`에 받으라고 하고, `readPassword` Javadoc은 다 쓴 배열을 직접 지우라고(예: `Arrays.fill(pw, ' ')`) 권해요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `String`은 불변: "변경" 메서드는 원본을 두고 결과를 반환(새 객체, 바뀔 게 없으면 `this`인 경우가 많음)
> 2. 결과를 받지 않으면 아무 일도 안 일어남 — `s = s.trim();`
> 3. 변수 재대입(`s = s + "b"`) ≠ 객체 변경. 다른 변수(`alias`)는 원래 객체 그대로
> 4. 불변인 이유: 공유(문자열 풀), 해시 캐싱·안전한 키, 보안(TOCTOU 방지), 스레드 안전. 그래서 `String`은 `final` 클래스
> 5. 가변 객체를 `HashMap` 키로 넣고 바꾸면 "유령 항목"
> 6. 반복 연결은 `StringBuilder`로. `final` 변수 ≠ 불변 객체
> 7. 비밀번호는 `char[]`에 받아 쓰고 지우기

## 7. ✅ 스스로 설명해 보기

- [ ] `s.toUpperCase();`만 쓰면 왜 아무 일도 안 일어나는지 말할 수 있다
- [ ] `String`이 불변이어서 얻는 이점 네 가지를 말할 수 있다
- [ ] 가변 객체를 `HashMap`의 키로 쓰면 생기는 문제를 설명할 수 있다
- [ ] `final String`과 "불변 객체"의 차이를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> String s = "Java";
> s.toLowerCase();
> s.replace("J", "L");
> String t = s.concat("!");
> s += "?";
> System.out.println(s + " " + t);
> ```
> **정답**: `Java? Java!`
> **해설**: 둘째·셋째 줄은 결과를 버려서 아무 효과가 없어요. `t`는 그 시점의 `s`(`"Java"`)에 `!`를 붙인 새 객체예요. 마지막 `s += "?"`는 `s`가 새 객체 `"Java?"`를 가리키게 해요. `t`는 이미 만들어진 별개의 객체라 영향이 없어요.

> [!example]- 🧩 퀴즈 2: `StringBuilder`를 맵의 키로 쓰면? (클릭해서 정답 확인)
> ```java
> Map<StringBuilder, Integer> m = new HashMap<>();
> StringBuilder k = new StringBuilder("key");
> m.put(k, 1);
> System.out.println(m.get(new StringBuilder("key")));
> k.append("2");
> System.out.println(m.get(k));
> ```
> **정답**: `null` 그리고 `1`
> **해설**: `StringBuilder`는 `equals`·`hashCode`를 **재정의하지 않아서** `Object`의 것, 즉 "같은 객체인가"를 써요(04-17). 그래서 내용이 같은 다른 빌더로는 못 찾고(`null`), 내용을 바꿔도 같은 객체로는 찾아져요(`1`). 어느 쪽이든 "내용으로 찾는 키"로는 쓸모가 없어요. 내용을 키로 쓰려면 `k.toString()`으로 **불변 `String`** 을 만들어 넣으세요.

> [!success] ➡️ 다음 노트
> [[07-02_String_Pool과_intern|07-02 String Pool과 intern]] — 불변이라 가능한 공유, 문자열 풀이에요. 리터럴과 `new String()`은 무엇이 다르고, 왜 `==`가 "가끔" 맞는지 애니메이션으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(JDK 25 `String`의 필드, 불변을 지키는 장치들, 리플렉션으로 억지로 바꾸면 생기는 일, JDK 6 `substring`의 메모리 누수) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/07-01/` (`Immutable.java`, `Toctou.java`, `Tamper.java`)

> [!todo] 🛠️ 실습 1 — 불변 확인과 TOCTOU
> ```bash
> cd _examples/07-01
> javac -d out *.java
> java -cp out Immutable
> java -cp out Toctou
> ```

> [!todo] 🛠️ 실습 2 — 억지로 바꿔 보기(절대 실무에서 하지 마세요)
> ```bash
> java -cp out Tamper                                            # 막힘
> java --add-opens java.base/java.lang=ALL-UNNAMED -cp out Tamper  # 바뀜 → 재앙
> ```

### 🔬 내부 동작

#### JDK 25의 `String`은 무엇으로 이루어졌나

```java
public final class String implements java.io.Serializable, Comparable<String>, CharSequence,
                                     Constable, ConstantDesc {
    @Stable private final byte[] value;   // 글자들(라틴-1이면 1바이트씩, 아니면 UTF-16 2바이트씩)
    private final byte coder;             // 0 = LATIN1, 1 = UTF16
    @Stable private int hash;             // hashCode() 캐시(처음 부를 때 계산)
    private boolean hashIsZero;           // 해시가 진짜 0인 경우를 구분
    ...
}
```

글자는 `char[]`가 아니라 **`byte[]`** 에 들어 있어요(JDK 9의 Compact Strings, 07-03). `hash`와 `hashIsZero`만 `final`이 아니지만, 계산 결과가 항상 같아서 바깥에서 보면 불변이에요(04-20 🔬). `@Stable`은 JDK 내부 어노테이션으로, "한 번 기본값이 아닌 값이 들어가면 다시 안 바뀐다"고 JIT에게 알려 상수처럼 최적화하게 해요.

#### 불변을 지키는 장치들

불변 객체 설계 원칙(04-20)이 그대로 적용돼 있어요.

- **클래스가 `final`**: 하위 클래스가 메서드를 재정의해 가변처럼 동작할 수 없어요.
- **배열을 받을 때 복사**: `new String(char[])`, `new String(byte[], …)`은 받은 배열을 **복사**해요. 넘긴 쪽이 나중에 원본 배열을 바꿔도 `String`은 영향이 없어요.
- **배열을 줄 때도 복사**: `toCharArray()`, `getBytes()`는 매번 **새 배열**을 돌려줘요. 내부 `value`를 밖으로 내보내는 공개 메서드는 없어요.

#### 리플렉션으로 억지로 바꾸면 — 실습 `Tamper.java`

```text
=== 그냥 실행
막힘: InaccessibleObjectException
   Unable to make field private final byte[] java.lang.String.value accessible:
   module java.base does not "opens java.lang" to unnamed module @…

=== --add-opens java.base/java.lang=ALL-UNNAMED
greeting = jello
Other의 "hello"(미리 공유됨, 같은 객체? true) = jello
Late의 "hello"(바꾼 뒤 처음 사용) = hello, greeting과 같은 객체? false
"hello".equals("jello") = true
hashCode 전/후 = 99162322 / 99162322 (진짜 "jello"의 해시 101009364)
```

JDK 16·17부터 JDK 내부는 **강한 캡슐화**(JEP 396, 403)로 보호돼서, 리플렉션으로 `String.value`에 접근하는 것 자체가 막혀요. 일부러 문을 열고(`--add-opens`) 내부 배열의 첫 글자를 바꾸면 이런 일이 생겨요.

- 이미 같은 리터럴 객체를 **공유하던** `Other` 클래스의 `"hello"`도 `jello`가 됐어요. 문자열 풀의 공유가 독이 된 거예요.
- 바꾼 **뒤에 처음** `"hello"` 리터럴을 쓴 `Late` 클래스는 **다른 새 객체** `hello`를 받았어요. JVM의 문자열 표(StringTable)가 "hello"로 찾아갔는데, 그 자리의 객체 내용이 이제 "jello"라 일치하지 않으니 새로 만든 거예요. 이제 "hello" 리터럴이 **두 개** 존재해요.
- 소스에 `"hello".equals("jello")`라고 쓴 줄이 `true`를 출력해요.
- 해시는 이미 캐시돼 있어서 **옛날 값**(hello의 해시) 그대로예요. 이 문자열을 `HashMap`에 넣었다면 영영 못 찾아요.

불변이라는 **약속을 전제로** 쌓아 올린 최적화들(공유, 해시 캐시, JIT 상수 취급)이 한꺼번에 무너지는 걸 볼 수 있어요. 강한 캡슐화가 왜 필요한지도요 → [[19-02_리플렉션_API|19-02 리플렉션 API]]

#### JDK 6의 `substring`이 메모리를 잡아먹던 이유

JDK 6까지 `String`은 `char[] value` + `offset` + `count`로 이루어져 있었어요. `substring`은 **원본 배열을 공유**하고 시작 위치와 길이만 바꾼 새 `String`을 만들었어요. 불변이라 공유해도 안전했고 복사가 없어서 빨랐죠. 문제는 10MB짜리 로그 한 줄에서 8글자 ID만 `substring`으로 떼어 캐시에 넣으면, 그 작은 ID가 **10MB 배열 전체를 붙잡고** 있다는 거였어요. 그래서 `new String(line.substring(…))`으로 복사하는 관용구가 있었죠. JDK 7u6부터 `offset`·`count`가 없어지고 `substring`은 **항상 필요한 부분만 복사**해요. 공유가 늘 이득은 아니라는 교훈이에요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `String`은 `final` 클래스, 불변 | JDK 1.0 |
| 5 | 가변 짝꿍 `StringBuilder`(동기화 없음) 추가, `String`이 `CharSequence` 구현(1.4부터) | JDK 5 |
| 7u6 | `offset`·`count` 제거, `substring`이 배열을 공유하지 않고 복사 | JDK 7u6 |
| 9 | Compact Strings: 내부가 `char[]` → `byte[]` + `coder` | JEP 254 |
| 12 | `Constable`, `ConstantDesc` 구현(상수 API) | JEP 334 |
| 13 | `hashIsZero` 추가: 해시가 0인 문자열도 다시 계산하지 않음 | JDK-8221836 |
| 16 · 17 | JDK 내부 강한 캡슐화 기본 → 리플렉션으로 `String.value` 접근 불가 | JEP 396, JEP 403 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`String`이 불변이면 `s += "x"`는 왜 되나요?"
> **사실**: `s += "x"`는 `s = s + "x"`예요. **새 객체**를 만들어 변수 `s`에 다시 대입하는 거라, 원래 객체는 그대로예요. 불변은 "객체"의 성질이고, 변수에 무엇을 담을지는 별개예요(변수를 못 바꾸게 하는 건 `final`).

> [!bug] 🙅 흔한 오해: "불변이라 `String`은 느리다"
> **사실**: 대부분의 문자열 작업은 오히려 불변 덕분에 빨라요(공유, 해시 캐시, 바뀔 게 없으면 `this` 반환, JIT 최적화). 느린 건 **반복 연결**처럼 매번 큰 문자열을 새로 만드는 패턴뿐이고, 그건 `StringBuilder`로 해결해요. 반복문 밖의 단순 `+`는 원래부터 javac가 `StringBuilder` 코드로 바꿔 줬고, JDK 9부터는 `invokedynamic`으로 더 효율적으로 처리해요 → [[07-05_문자열_연결의_진화|07-05 문자열 연결의 진화]]

### 🏭 20년차 실무 노트

- **입력은 받자마자 정규화해서 새 변수에 담으세요.** `String email = raw.strip().toLowerCase(Locale.ROOT);`처럼 한 번 만든 정규화 값을 끝까지 쓰면 "trim을 했던가?"를 고민할 일이 없어요(05-03의 간결 생성자가 같은 아이디어).
- **API 경계에서 `CharSequence`를 받는다면 바로 `toString()`.** `CharSequence`는 `StringBuilder`일 수도 있어요. 검사하고 저장할 값은 불변 사본으로 고정하세요(Toctou 실습).
- **캐시 키는 불변으로.** 여러 값을 묶은 키가 필요하면 `"a:" + b` 같은 문자열 이어 붙이기보다 `record Key(String a, int b)`가 안전해요(구분자 충돌이 없어요).

> [!danger] 🔥 실무 사고 — "같은 사람이 회원으로 두 번 가입됐어요"
> **증상**: 고객 데이터에 같은 이메일의 회원이 두 명씩 생겼어요. 중복 검사 코드는 분명히 있었어요.
> **원인**: 중복 검사가 이랬어요.
> ```java
> email.trim();
> email.toLowerCase();
> if (repo.findByEmail(email) == null) repo.save(new Member(email));
> ```
> 두 줄 모두 결과를 버리고 있었어요. `" Taein@shop.com"`과 `"taein@shop.com"`이 서로 다른 값으로 조회돼 중복 검사를 통과했어요. 코드 리뷰에서도 "정규화하고 있네" 하고 지나갔어요.
> **해결**: `String normalized = email.strip().toLowerCase(Locale.ROOT);`로 바꾸고, 정적 분석(`ReturnValueIgnored`)을 빌드 실패 수준으로 올렸어요. DB에도 정규화된 이메일에 유니크 제약을 걸었어요.
> **교훈**: `String` 메서드는 **절대 원본을 바꾸지 않는다**는 사실을 눈이 아니라 도구로 지키세요. 그리고 마지막 방어선(유니크 제약)은 DB에 두세요.

### 🎤 면접 포인트

> [!question]- Q. 자바의 `String`은 왜 불변인가요?
> **답변 뼈대**: 문자열은 키, 경로, 클래스 이름처럼 프로그램 곳곳에서 공유되기 때문입니다. 불변이면 첫째, 같은 리터럴을 문자열 풀에서 하나의 객체로 공유해 메모리를 아낄 수 있고, 둘째, 해시코드를 한 번 계산해 캐시할 수 있어 `HashMap` 키로 효율적이고 안전합니다. 셋째, 검사한 뒤 값이 바뀌는 TOCTOU 문제가 없어 파일 경로나 권한 검사 같은 보안에 필요하고, 넷째, 동기화 없이 여러 스레드가 공유할 수 있습니다. 이를 위해 `String`은 `final` 클래스이고, 내부 배열을 받을 때와 줄 때 모두 복사합니다.
> **꼬리 질문** → "그럼 단점은?" → 바꿀 때마다 새 객체가 생겨 반복 연결은 비효율적이라 `StringBuilder`를 쓰고, 내용을 지울 수 없어 비밀번호는 `char[]`로 다룹니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Immutable.java`(①~⑥), `Toctou.java`(가변 `StringBuilder`는 `/etc/passwd`, `String`은 원래 경로), `Tamper.java`(기본: `InaccessibleObjectException`, `--add-opens`: 공유 리터럴 변조·늦게 해석된 리터럴은 새 객체·해시 캐시 불일치)
- JDK 25 `java.lang.String` 소스(필드 선언, `replace`·`substring`의 `return this`, 클래스 Javadoc "Strings are constant; their values cannot be changed after they are created")
- JLS 25 §4.3.3 (The Class `String`), §3.10.5 (String Literals)
- Java Cryptography Architecture Reference Guide(비밀번호를 `char[]`로 받는 이유) · `java.io.Console#readPassword` Javadoc
- JEP 254, JEP 334, JEP 396, JEP 403 · JDK-8221836
