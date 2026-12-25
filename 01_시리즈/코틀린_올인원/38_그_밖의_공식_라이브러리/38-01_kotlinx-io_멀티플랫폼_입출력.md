---
id: "38-01"
title: kotlinx-io 멀티플랫폼 입출력
part: "[[38-00_그_밖의_공식_라이브러리_지도]]"
type: concept
level: 2
scope: platform
platforms: [common]
stability: alpha
prereq:
  - "[[35-04_표준_라이브러리의_입출력]]"
related:
  - "[[01-03_문자와_인코딩]]"
  - "[[36-06_JSON_외_직렬화_형식]]"
  - "[[44-01_멀티플랫폼을_쓰는_이유]]"
aliases: [kotlinx-io, RawSource, RawSink, ByteString, SystemFileSystem, SystemTemporaryDirectory]
examples:
  - _examples/libraries/src/commonMain/kotlin/libs/PhotoFiles.kt
  - _examples/libraries/src/commonTest/kotlin/libs/PhotoFilesTest.kt
sources:
  - repo:kotlinx-io
  - repo:kotlinx-io-source
  - repo:kotlinx-io-files
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/stdlib]
---

# 38-01. kotlinx-io 멀티플랫폼 입출력 — 바이트를 버퍼에 담아 앞에서부터 꺼내요

> **한 줄 요약**: `kotlinx-io`는 파일과 바이트를 **공통 코드에서** 읽고 쓰는 공식 라이브러리예요. 가운데에 바이트를 줄 세워 두는 버퍼가 있어요.

![[38-01_flow.svg]]

- 쓰는 쪽은 뒤에 넣고, 읽는 쪽은 앞에서 꺼내요.
- 버퍼는 원본마다 **한 번만** 붙여요.
- 다 쓰면 닫아요. 닫아야 파일에 남아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[35-04_표준_라이브러리의_입출력|표준 라이브러리의 입출력]]으로 JVM의 파일을 다뤘어요.
> **이 노트**는 같은 일을 어느 플랫폼에서나 하고, 글이 아닌 파일의 속까지 읽어요.
> **다음**은 [[38-02_atomicfu_라이브러리|atomicfu]]예요. 여러 스레드가 함께 쓰는 값으로 넘어가요.
>
> 이 노트의 목표
> 1. 버퍼에 넣고 꺼내는 순서를 설명할 수 있어요.
> 2. 사진 파일의 머리글에서 크기를 읽어요.
> 3. 닫지 않거나 버퍼를 두 번 붙여 생기는 문제를 알아봐요.
>
> 읽는 시간 약 14분 · 회독 레벨 2

## 1. 왜 필요할까

`kotlin.io.path`는 JVM에만 있어요. 안드로이드와 아이폰, 서버가 함께 쓰는 공통 코드에서는 파일 하나를 못 열어요.

또 하나, 파일이 다 글인 것은 아니에요. 사진 파일을 `readText()`로 읽으면 깨진 글자만 나와요. 사진의 너비는 글자가 아니라 **네 바이트짜리 숫자**로 적혀 있어요.

## 2. 직관

버퍼는 회전초밥집의 벨트와 비슷해요. 요리사는 한쪽 끝에 접시를 올리고, 손님은 다른 쪽 끝에서 집어요. 먼저 올린 것이 먼저 나와요.

주방에서 접시를 하나씩 나르면 느려요. 여러 개를 한꺼번에 벨트에 올려 두고, 손님은 벨트에서 하나씩 집어요. 파일은 주방처럼 멀고, 버퍼는 벨트처럼 가까워요.

> [!tip] 🧩 비유가 깨지는 지점
> 벨트의 접시는 한 바퀴 돌아 다시 와요. 버퍼에서 꺼낸 바이트는 돌아오지 않아요. 안 꺼내고 보기만 하려면 `peek()`을 써요(5절).

## 3. 정확한 정의

| 이름 | 하는 일 |
|---|---|
| `Buffer` | 바이트의 줄. 뒤에 넣고 앞에서 꺼내요 |
| `Source` | 읽는 쪽. `readInt()`, `readLine()` 같은 함수가 있어요 |
| `Sink` | 쓰는 쪽. `writeInt()`, `writeString()`이 있어요 |
| `RawSource`, `RawSink` | 파일이나 통신처럼 덩어리만 주고받는 원본이에요 |
| `ByteString` | 바뀌지 않는 바이트의 묶음 |
| `SystemFileSystem` | 이 컴퓨터의 파일 |

`Buffer`는 `Source`이면서 `Sink`예요. 그래서 파일이 없어도 시험해 볼 수 있어요.

> [!warning] 🧪 실험적 · kotlinx-io 0.9.3 — [kotlinx-io의 README](https://github.com/Kotlin/kotlinx-io)
> 0.9.3은 **알파**예요. README는 API가 바뀔 수 있다고 적고, 파일을 다루는 `kotlinx.io.files`는 그 안에서도 실험적이라고 따로 적어요.

## 4. 가장 작은 예제

```kotlin fragment
implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.9.3")
```

**코드: 숫자와 글을 넣고 같은 순서로 꺼내요.**

```kotlin title="PhotoFiles.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/PhotoFiles.kt#queue"
fun firstInFirstOut(): String {
    val buffer = Buffer()
    buffer.writeInt(258)
    buffer.writeString("산")
    val sizeBefore = buffer.size
    val number = buffer.readInt()
    val text = buffer.readString()
    return "$sizeBefore 바이트, $number, $text, 남은 것 ${buffer.size}"
}
```

**결과: 다 꺼내면 버퍼가 비어요.**

```text fragment
7 바이트, 258, 산, 남은 것 0
```

`Int`가 4바이트, '산'이 UTF-8로 3바이트예요. 버퍼는 무엇을 넣었는지 기억하지 않아요. 넣은 순서와 **같은 타입으로** 꺼내는 것은 우리 몫이에요.

## 5. 실행 과정 따라가기

사진첩 앱이 사진의 크기만 알고 싶어요. PNG 파일은 앞부분의 자리가 정해져 있어요.

![[38-01_png.svg]]

**코드: 필요한 24바이트만 읽어요.**

```kotlin title="PhotoFiles.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/PhotoFiles.kt#photo-size"
data class PhotoSize(val width: Int, val height: Int)

private val pngMark = ByteString(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
)

fun photoSize(source: Source): PhotoSize? {
    if (!source.request(24)) return null
    if (source.peek().readByteString(8) != pngMark) return null
    source.skip(16)
    return PhotoSize(source.readInt(), source.readInt())
}
```

1. `request(24)`가 24바이트를 채워 봐요. 모자라면 `false`예요.
2. `peek()`은 **꺼내지 않고 미리 보는** 창을 줘요. 표식이 아니면 바이트가 그대로 남아요.
3. `skip(16)`으로 표식과 조각 머리를 건너뛰어요.
4. `readInt()`를 두 번 불러 너비와 높이를 얻어요.

**코드: 사진과 글, 짧은 글을 넣어 봐요.**

```kotlin title="PhotoFilesTest.kt" snippet="_examples/libraries/src/commonTest/kotlin/libs/PhotoFilesTest.kt#sizes"
assertEquals(PhotoSize(1920, 1080), photoSize(pngHeader(1920, 1080)))
assertNull(photoSize(Buffer().apply { writeString("이건 사진이 아니라 글이에요") }))
assertNull(photoSize(Buffer().apply { writeString("짧은 글") }))
```

`photoSize`는 `Source`만 알아요. 파일인지 버퍼인지, 어느 플랫폼인지 몰라요.

**코드: 이제 진짜 파일에 이어요.**

```kotlin title="PhotoFiles.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/PhotoFiles.kt#files"
fun photoSizeOf(file: Path): PhotoSize? =
    SystemFileSystem.source(file).buffered().use { source -> photoSize(source) }

fun writeTitles(file: Path, titles: List<String>) {
    SystemFileSystem.sink(file).buffered().use { sink ->
        for (title in titles) sink.writeString("$title\n")
    }
}

fun readTitles(file: Path): List<String> =
    SystemFileSystem.source(file).buffered().use { source ->
        generateSequence { source.readLine() }.toList()
    }
```

`Path`를 넘기면 JVM, Node.js, Wasm에서 같은 코드가 돌아요. `use`는 [[35-04_표준_라이브러리의_입출력|앞에서 본]] 그 `use`예요.

## 6. 내부에서는

버퍼는 커다란 배열 하나가 아니에요. 작은 배열을 줄줄이 이은 모양이에요. 모자라면 뒤에 하나를 더 잇고, 다 읽은 것은 앞에서 떼어 내요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Segment pooling](https://github.com/Kotlin/kotlinx-io)
> 이 조각을 세그먼트라고 불러요. 0.9.3에서는 8,192바이트예요. 한 버퍼에서 다른 버퍼로 옮길 때는 바이트를 베끼는 대신 세그먼트를 넘겨줘요. JVM에서는 다 쓴 세그먼트를 모아 두었다가 다시 써요.

그래서 큰 파일을 옮길 때 `transferTo`가 직접 만든 반복문보다 나아요. 읽어서 배열에 담고 다시 쓰는 일을 줄여 줘요.

> [!info] 🖥️ 플랫폼: JS — [SystemFileSystem](https://github.com/Kotlin/kotlinx-io/blob/0.9.3/core/common/src/files/FileSystem.kt)
> 파일은 Node.js에서만 돼요. 브라우저에서 `SystemFileSystem`을 부르면 실행 중에 예외가 나요. `Buffer`는 브라우저에서도 써요.

## 7. 다른 개념과의 관계

- **[[01-03_문자와_인코딩|인코딩]]**: `writeString`과 `readString`은 UTF-8이에요. 다른 인코딩은 공통 코드에 없어요.
- **[[36-06_JSON_외_직렬화_형식|바이너리 직렬화]]**: 우리끼리 주고받는 데이터라면 형식을 손으로 짜지 말고 CBOR나 ProtoBuf를 써요. 여기의 방법은 **남이 정한 형식**을 읽을 때 필요해요.
- **Okio**: `kotlinx-io`의 뿌리예요. 이름이 비슷하지만 타입이 달라서, 둘을 이으려면 `kotlinx-io-okio`를 더해요.

## 8. 실전 판단 기준과 대안

| 상황 | 고를 것 |
|---|---|
| JVM에서만 돌고 글을 다뤄요 | `kotlin.io.path` |
| 공통 코드에서 파일을 열어요 | `kotlinx-io` |
| 남이 정한 바이너리 형식을 읽어요 | `Buffer`와 `Source` |
| 인터넷에서 받아 와요 | [[58-06_Ktor_클라이언트\|Ktor]] 같은 통신 라이브러리 |

알파라는 점이 부담이면 `kotlinx-io`를 부르는 곳을 파일 하나로 모아요. 바깥에는 `photoSizeOf(path: String)`처럼 우리 타입만 내놓아요. 이름이 바뀌어도 그 파일만 고치면 돼요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`writeString`을 불렀으니 파일에 적혔다."** 아직 버퍼에 있어요.

![[38-01_close.svg]]

**코드: 닫기 전과 뒤의 파일 크기를 재요.**

```kotlin title="PhotoFiles.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/PhotoFiles.kt#forgotten-close"
fun sizesAroundClose(file: Path): List<Long> {
    val sink = SystemFileSystem.sink(file).buffered()
    sink.writeString("제목 하나\n")
    val beforeClose = sizeOf(file)
    sink.close()
    return listOf(beforeClose, sizeOf(file))
}

private fun sizeOf(file: Path): Long = SystemFileSystem.metadataOrNull(file)?.size ?: 0
```

결과는 `[0, 14]`예요. 닫지 않고 끝난 프로그램은 빈 파일을 남겨요. 오래 열어 두고 조금씩 써야 한다면 `flush()`로 그때그때 내보내요.

> [!warning] ⚠️ 함정: 같은 원본에 버퍼를 두 번 붙여요
> 버퍼는 한 줄만 달라고 해도 넉넉히 미리 가져와요. 둘째 버퍼가 볼 때는 이미 없어요.

![[38-01_twice.svg]]

**코드: 둘째 줄이 사라져요.**

```kotlin title="PhotoFiles.kt" snippet="_examples/libraries/src/commonMain/kotlin/libs/PhotoFiles.kt#two-buffers"
fun bufferedTwice(file: Path): List<String?> =
    SystemFileSystem.source(file).use { raw ->
        listOf(raw.buffered().readLine(), raw.buffered().readLine())
    }
```

파일에는 두 줄이 있는데 결과는 `[바다, null]`이에요. 함수끼리 넘길 때는 `RawSource`가 아니라 **버퍼를 붙인 `Source`를** 넘겨요.

**오해 2 — "모자라면 있는 만큼 준다."** `readInt()`는 4바이트가 없으면 예외를 던지고, 있던 바이트는 그대로 둬요.

**코드: 3바이트에서 `Int`를 읽어요.**

```kotlin title="PhotoFilesTest.kt" snippet="_examples/libraries/src/commonTest/kotlin/libs/PhotoFilesTest.kt#too-short"
val three = Buffer().apply { write(byteArrayOf(1, 2, 3)) }
assertFailsWith<EOFException> { three.readInt() }
assertEquals(3, three.size)
```

이름에 `AtMost`가 있는 함수만 "있는 만큼"이에요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 읽기와 쓰기는 그 스레드를 붙잡아요. 코루틴에서는 `Dispatchers.IO`로 옮겨서 불러요.
- **안전성**: 파일에 적힌 길이를 믿고 메모리를 잡지 않아요. "길이 20억"이라고 적힌 파일도 올 수 있어요. 받아 줄 한계를 먼저 정해요.
- **유지보수**: 버퍼도 `Source`도 스레드 안전이 아니에요. 한 번에 한 곳에서만 써요.

## 11. 확인 문제

1. `writeInt(1)`과 `writeString("가")`를 넣은 버퍼에서 `readString()`을 먼저 부르면 어떻게 될까요?
2. `photoSize`에서 `peek()`을 빼면 무엇이 달라질까요?
3. 설정 파일을 저장하는 코드가 테스트에서는 잘되는데, 운영에서는 가끔 빈 파일을 남겨요. 어디를 볼까요?

> [!example]- 🧩 정답과 해설
> 1. 남은 바이트를 모두 글로 읽어요. 앞의 네 바이트가 보이지 않는 글자가 되어 '가' 앞에 붙어요. 오류는 나지 않아서 더 위험해요.
> 2. 사진이 아닐 때도 8바이트가 사라져요. 다른 형식인지 이어서 확인하려는 코드가 앞부분을 잃어요.
> 3. `use`나 `close()`가 빠진 길이 있는지 봐요. 중간에 예외가 나는 길이면 더 의심스러워요.

## 12. 핵심 정리

`kotlinx-io`의 가운데에는 앞에서 꺼내고 뒤에 넣는 버퍼가 있어요. 파일에는 버퍼를 한 번 붙여 `Source`나 `Sink`로 쓰고, `use`로 닫아요. 넣은 순서와 타입대로 꺼내고, 미리 볼 때는 `peek()`을 써요. 아직 알파라서 부르는 곳을 한 파일로 모아 둬요.

## 이 개념이 쓰이는 코틀린 노트

- [[38-07_공식_라이브러리_목록과_안정성]] — 알파 라이브러리를 들일 때의 기준
- [[36-06_JSON_외_직렬화_형식]] — 바이너리 형식을 손으로 짜지 않기
