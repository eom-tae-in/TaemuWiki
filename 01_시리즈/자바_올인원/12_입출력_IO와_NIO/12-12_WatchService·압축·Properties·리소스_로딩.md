---
id: "12-12"
title: WatchService·압축·Properties·리소스 로딩
part: "[[12-00_입출력_IO와_NIO_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[12-05_File에서_Path·Files로]]", "[[12-03_문자_스트림과_인코딩]]", "[[12-04_데코레이터로_읽는_IO_클래스]]"]
aliases: [WatchService, WatchKey, WatchEvent, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE, OVERFLOW, inotify, 파일 감시, 폴더 감시, 압축, GZIP, GZIPOutputStream, GZIPInputStream, Deflater, 압축 레벨, ZIP, ZipFile, ZipInputStream, ZipOutputStream, Zip Slip, 압축 폭탄, zip bomb, Unexpected end of ZLIB input stream, Properties, .properties, Properties 한글 깨짐, load Reader, store, 리소스, getResource, getResourceAsStream, ClassLoader.getResource, 클래스패스 리소스, jar 안의 파일, FileSystemNotFoundException, does not reside in the file system]
tags: [java/io, java/nio, level/2, interview]
---

# 12-12. WatchService·압축·Properties·리소스 로딩 — I/O 실전 도구 상자

> [!abstract] 🧭 이 노트의 자리
> **앞에서** I/O의 원리와 모델을 끝까지 봤어요(12-01~12-11).
> **이 노트**는 실무에서 자주 꺼내는 네 가지 도구를 실험과 함께 정리해요. 폴더 감시 `WatchService`는 파일 2,000개가 한꺼번에 생기자 이벤트를 **하나도** 주지 않고 `OVERFLOW` 하나만 줬어요. GZIP은 로그를 11%로 줄였지만, 무작위 바이트는 오히려 조금 커졌고 시간도 더 걸렸어요. `close()`를 빼먹은 GZIP은 10바이트짜리 머리말만 남았어요. 설정 파일 `Properties`는 한글을 `InputStream`으로 읽으면 깨지고, `C:\temp\new`를 탭과 줄바꿈으로 읽어요. 그리고 IDE에선 되던 `new File(getResource(...).getFile())`이 JAR 안에서는 왜 안 되는지 봐요.
> **다음**은 표준 입출력과 콘솔, 그리고 자바에서 다른 프로그램을 실행하는 프로세스 API예요: [[12-13_콘솔과_프로세스|12-13 콘솔과 프로세스]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`WatchService`는 운영체제에 "이 폴더가 바뀌면 알려 줘"라고 부탁하는 도구이고, `java.util.zip`은 바이트를 줄이고(GZIP) 여러 파일을 묶는(ZIP) 도구예요. `Properties`는 `키=값` 줄로 된 설정 파일을 읽고 쓰는 도구이고, 리소스 로딩은 파일 경로 대신 **클래스패스**에서 프로그램과 함께 배포된 파일을 찾는 방법이에요.**

> [!tip] 🏭 자바 공장 비유 — 공장 도구함의 네 가지
> - **WatchService = 창고 출입 기록부**: 관리사무소(커널)가 창고 문이 열릴 때마다 기록부에 적어 줘요. 단, 기록부는 **그 창고의 문만** 봐요(하위 창고는 따로 등록). 한꺼번에 너무 많이 드나들면 "넘침"이라고만 적어요.
> - **압축 = 진공 포장기**: 공기(반복)가 많은 짐은 확 줄지만, 이미 꽉 찬 짐(무작위 바이트, 이미 압축된 사진)은 포장재만큼 오히려 커져요. 포장을 끝까지 봉하지(`close`) 않으면 아무도 못 열어요.
> - **Properties = 공장 게시판의 공지 쪽지**: `키=값` 한 줄씩. 오래된 규칙(ISO-8859-1)으로 쓰인 게시판이라 한글 쪽지는 읽는 방법을 지정해야 해요.
> - **리소스 = 기계와 함께 배송된 설명서**: 공장 주소(파일 경로)로 찾지 말고 "기계 상자 안의 설명서"(클래스패스)로 찾아야 공장을 옮겨도(JAR로 배포해도) 찾을 수 있어요.
>
> **비유가 깨지는 지점**: 진짜 출입 기록부는 모든 출입을 남기지만, `WatchService`는 같은 파일의 연속된 수정을 **하나로 합쳐** 세기만 해요(`count`). 그리고 운영체제마다 기록부를 쓰는 방식이 달라서, 맥에서는 관리사무소가 아니라 직원이 **2초마다 창고를 둘러보는** 방식이에요.

## 2. WatchService — 폴더 지켜보기

```java
try (WatchService ws = FileSystems.getDefault().newWatchService()) {
    dir.register(ws, ENTRY_CREATE, ENTRY_MODIFY, ENTRY_DELETE);
    while (true) {
        WatchKey key = ws.take();                         // 바뀐 게 생길 때까지 기다림
        for (WatchEvent<?> e : key.pollEvents()) {
            if (e.kind() == OVERFLOW) { /* 놓쳤음 → 폴더를 다시 훑기 */ continue; }
            Path name = (Path) e.context();               // 폴더 기준 상대 경로(파일 이름)
            System.out.println(e.kind() + " " + name + " ×" + e.count());
        }
        if (!key.reset()) break;                          // ★ 다시 받으려면 reset, false면 폴더가 사라짐
    }
}
```

리눅스에서 실제로 어떤 이벤트가 오는지 봤어요(실습 ①).

| 한 일 | 받은 이벤트 |
|---|---|
| `Files.writeString(a.txt)` | `CREATE a.txt`, `MODIFY a.txt` (첫 이벤트까지 2.0~2.5 ms) |
| 덧붙이기 100번 | `MODIFY a.txt ×42`, `MODIFY a.txt ×2` — 이벤트 2개로 **합쳐짐**(실행마다 수가 달라요) |
| 임시 파일에 쓰고 `ATOMIC_MOVE`로 덮기(편집기식 저장) | `CREATE a.txt.tmp`, `MODIFY a.txt.tmp`, `DELETE a.txt.tmp`, `CREATE a.txt` |
| 하위 폴더 `sub` 만들기 | `CREATE sub` |
| `sub/deep.txt` 만들기 | **없음** |
| `reset()`을 빼먹고 `c.txt` 만들기 | 0.5초 동안 키가 **안 옴** → `reset()` 하자마자 `CREATE c.txt`, `MODIFY c.txt` |
| `a.txt` 지우기 | `DELETE a.txt` |

표에서 실무 규칙 다섯 가지가 나와요.

1. **파일 하나 쓰는 데 이벤트가 여러 개** 와요. 만들기와 쓰기가 따로 오고, 편집기는 임시 파일을 거쳐 저장하므로 "a.txt가 바뀌었다"가 `CREATE a.txt`로 오기도 해요. 이벤트 종류에 기대지 말고 **"이 파일이 바뀌었을 수 있다"는 신호**로만 쓰고, 처리할 때 파일을 다시 확인하세요.
2. **같은 파일의 연속된 수정은 합쳐져요.** `count()`가 몇 번인지 알려 줄 뿐, 100번 썼다고 이벤트가 100개 오지 않아요. 쓰는 도중에 이벤트를 받아 읽으면 **반쯤 쓴 파일**을 볼 수도 있어요(12-06). 잠깐 기다렸다 처리하거나(디바운스), 쓰는 쪽이 원자적 이동을 쓰게 하세요.
3. **하위 폴더는 감시하지 않아요.** 트리 전체를 보려면 `Files.walkFileTree`로 폴더마다 `register`하고, 새 폴더가 생기면(`CREATE`) 그것도 등록해야 해요.
4. **`reset()`을 잊으면 그 키는 다시 오지 않아요.** 이벤트는 키에 계속 쌓이지만 키가 큐로 돌아가지 않아요. `reset()`이 `false`면 폴더가 지워졌거나 감시가 취소된 거예요.
5. **한꺼번에 많이 바뀌면 `OVERFLOW`예요.** 파일 2,000개를 만든 뒤 키를 꺼내자 `CREATE`는 **0개**, `OVERFLOW` 1개(count 1,488)가 왔어요(실습 ②). JDK는 키 하나에 이벤트를 512개까지 모으고, 넘치는 순간 **쌓여 있던 512개까지 버리고** `OVERFLOW` 하나로 바꿔요(🔬). `OVERFLOW`를 받으면 폴더를 처음부터 다시 훑어야 해요.

**자원도 써요.** 리눅스에서 `WatchService` 하나는 inotify 인스턴스 하나와 감시 스레드 하나예요. 닫지 않고 계속 만들었더니 127개째까지 만들고(스레드 127개 증가) 다음에 `IOException: User limit of inotify instances reached or too many open files`가 났어요(실습 ③). 이 기계의 한도(`max_user_instances`)가 128이고 다른 프로그램이 하나를 쓰고 있었어요. **`WatchService`는 프로그램에 하나만 만들어 여러 폴더를 등록하고, 다 쓰면 닫으세요.**

**운영체제마다 달라요.** JDK 25 기준으로 리눅스는 inotify(즉시), 윈도우는 `ReadDirectoryChangesW`(즉시), **맥(macOS)은 2초마다 폴더를 훑어 비교하는 폴링**이에요(🔬). 맥에서 개발할 때는 이벤트가 최대 2초 늦게 오고, 2초 안에 생겼다 지워진 파일은 아예 안 보일 수 있어요. 네트워크 파일 시스템(NFS·SMB)에서는 다른 컴퓨터가 바꾼 내용을 inotify가 보지 못해요.

**핵심 정리** — `register` → `take` → `pollEvents` → **`reset`**. 이벤트는 "바뀌었을 수 있다"는 신호로만 쓰고(쓰기 하나에 여러 이벤트, 연속 수정은 합쳐짐), 하위 폴더는 따로 등록하고, `OVERFLOW`(키당 512개 초과 시 전부 버림)면 다시 훑는다. 리눅스는 인스턴스마다 inotify + 스레드 하나(한도 128), 맥은 2초 폴링이다.

## 3. 압축 — GZIP과 ZIP

`java.util.zip`에는 두 종류가 있어요. **GZIP**은 바이트 흐름 하나를 압축하고(`.gz`, HTTP `Content-Encoding: gzip`), **ZIP**은 여러 파일을 이름과 함께 묶어 각각 압축해요(`.zip`, `.jar`).

```java
// GZIP — 데코레이터 하나(12-04)
try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(Path.of("app.log.gz")))) {
    Files.copy(Path.of("app.log"), out);
}
try (InputStream in = new GZIPInputStream(Files.newInputStream(Path.of("app.log.gz")))) {
    in.transferTo(System.out);
}

// ZIP — 항목(Entry)마다 putNextEntry → write → closeEntry
try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(Path.of("report.zip")))) {
    zip.putNextEntry(new ZipEntry("2026/10/summary.csv"));
    zip.write(csvBytes);
    zip.closeEntry();
}
```

#### 무엇이 얼마나 줄어드나

16 MiB를 압축 레벨별로 줄여 봤어요(실습 ④, 두 번 실행). `GZIPOutputStream`에는 레벨을 정하는 생성자가 없어서 `new GZIPOutputStream(out) {{ def.setLevel(1); }}`처럼 익명 하위 클래스에서 보호된 `def`(`Deflater`)를 바꿔요.

| 입력 | 레벨 1 (빠르게) | 레벨 6 (기본) | 레벨 9 (최대로) |
|---|---|---|---|
| 로그 텍스트 | 13.4% · 86\~89 ms | 11.2% · 184\~224 ms | 10.8% · 797\~912 ms |
| 무작위 바이트 | **100.0%(5 KB 늘어남)** · 478\~488 ms | 100.0% · 460\~464 ms | 100.0% · 437\~501 ms |

- **반복이 많은 데이터만 줄어요.** 로그는 9분의 1이 됐지만, 무작위 바이트는 오히려 5 KB쯤 커졌어요. JPEG·MP4·이미 압축된 파일·암호문도 무작위 바이트처럼 안 줄어요. 그런데 압축 시도 시간은 텍스트보다 **더 걸렸어요**. 이미 압축된 파일은 압축하지 말고 그냥 저장(`ZipEntry.STORED`)하세요.
- **레벨 9는 거의 이득이 없어요.** 6 → 9로 크기는 0.4%p 줄고 시간은 4배가 됐어요. 실시간 응답이면 1~6, 한 번 만들어 오래 보관할 파일이면 9를 고려해요.
- 풀기는 빨라요. 레벨 6 로그를 푸는 데 24~31 ms였어요.

#### `close()`를 빼먹으면

`GZIPOutputStream`에 10만 바이트를 쓰고 `flush()`만 한 뒤 읽어 봤어요(실습 ⑤).

```
flush()만 한 GZIP 10바이트 → EOFException: Unexpected end of ZLIB input stream · close() 뒤 11,466바이트 → 정상
```

`flush()`했는데 10바이트, GZIP **머리말**뿐이에요. 압축기는 더 좋은 압축을 위해 데이터를 모아 두는데, 기본 생성자의 `flush()`는 압축기 안에 모인 걸 밀어내지 않아요. `close()`(또는 `finish()`)가 남은 데이터와 **꼬리말**(CRC32 + 원래 길이)을 써야 완전한 파일이 돼요. 스트리밍 중에 받는 쪽이 그때까지의 내용을 풀 수 있어야 하면 `new GZIPOutputStream(out, true)`(syncFlush, 자바 7)로 만들어 `flush()`가 압축기까지 비우게 해요. 압축률은 조금 손해예요.

#### ZipFile vs ZipInputStream

항목 10,000개짜리 ZIP에서 마지막 항목 하나를 읽었어요(실습 ⑧).

| 방법 | 걸린 시간 | 하는 일 |
|---|---|---|
| `ZipFile.getEntry` | 2.9~4.2 ms | 파일 끝의 **중앙 디렉터리**(목차)를 읽고 바로 그 위치로 |
| `ZipInputStream` | 62.7~88.9 ms | 앞에서부터 항목 10,000개를 **차례로 훑음** |

파일로 있는 ZIP은 `ZipFile`(또는 12-05의 zipfs `FileSystem`)로 여세요. `ZipInputStream`은 네트워크에서 흘러들어오는 ZIP처럼 **처음부터 차례로만** 읽을 수 있을 때 써요.

#### 보안 두 가지 — Zip Slip과 압축 폭탄

남이 올린 ZIP을 풀 때 두 가지를 꼭 막아야 해요.

**Zip Slip**: ZIP 항목 이름은 그냥 문자열이라 `../escaped.txt`도 될 수 있어요. 항목 이름을 그대로 `target.resolve(name)`하면 대상 폴더 **밖에** 파일이 생겨요(실습 ⑥에서 `out` 밖에 `escaped.txt`가 생겼어요). 서버 설정 파일이나 실행 파일을 덮어쓰는 공격으로 이어질 수 있어서 2018년에 이름까지 붙었어요. `ZipInputStream`은 이름을 검사해 주지 않으니 직접 막아요.

```java
Path p = target.resolve(entry.getName()).normalize();
if (!p.startsWith(target.normalize()))                  // ../ 로 밖으로 나가면 거부
    throw new IOException("잘못된 항목 이름: " + entry.getName());
```

**압축 폭탄**: 0으로 된 1 GiB를 GZIP하면 1 MB, **1,029분의 1**이 됐어요(실습 ⑦). 1 MB 업로드를 풀었더니 디스크·메모리를 1 GiB 쓰는 거예요. 압축된 크기가 아니라 **풀린 크기를 세면서** 한도를 넘으면 멈춰요. ZIP 항목의 `getSize()`(머리말에 적힌 원래 크기)는 올린 사람이 마음대로 적을 수 있으니 믿지 말고, 실제로 읽은 바이트를 세세요. 실습에서는 64 MiB를 넘는 순간 중단했어요.

**핵심 정리** — GZIP은 흐름 하나, ZIP은 이름 붙은 항목 묶음이다. 반복 많은 데이터만 줄고(로그 11%, 무작위는 오히려 커짐), 레벨 9는 4배 느린데 거의 안 준다. `close`/`finish`를 해야 완전한 파일(flush만 하면 머리말 10바이트). 파일 ZIP은 `ZipFile`(목차로 바로 접근). 남의 ZIP은 Zip Slip(`normalize`+`startsWith`)과 압축 폭탄(풀린 크기 세기)을 막는다.

## 4. Properties — 설정 파일

```properties
# 주석은 # 또는 !
server.port=8080
greeting = 안녕하세요
path : /var/app
long.message = 첫 줄 \
               이어지는 줄
```

`키=값`, `키:값`, `키 값` 모두 돼요. 구분자 앞뒤 공백은 무시하지만 값 **뒤의 공백은 남아요**. 줄 끝의 `\`는 다음 줄로 이어 붙이고(이어지는 줄의 앞 공백은 무시), `\t`·`\n`·`\uXXXX` 같은 이스케이프를 해석해요.

#### 한글이 깨져요 — `load(InputStream)`은 ISO-8859-1

UTF-8로 저장한 위 파일을 두 방법으로 읽었어요(실습 ⑨).

```
load(InputStream) → greeting=ìëíì¸ì
load(Reader)      → greeting=안녕하세요
```

`Properties.load(InputStream)`은 자바 1.0 시절 규칙대로 바이트를 **ISO-8859-1**로 읽어요(한글은 `\uC548` 같은 이스케이프로 써야 했어요). 자바 6부터 있는 `load(Reader)`에 `Files.newBufferedReader(path)`(UTF-8)를 넘기면 그대로 읽혀요. 반대로 `store(OutputStream)`은 한글을 `\uC548\uB155…`으로 바꿔 쓰고, `store(Writer)`는 그대로 써요. 둘 다 첫 줄에 날짜 주석을 쓰고, 자바 18부터는 키를 **정렬해서** 써요.

> [!info] 리소스 번들은 자바 9부터 UTF-8
> 다국어 메시지 파일(`messages_ko.properties`)을 읽는 `ResourceBundle`은 자바 9(JEP 226)부터 UTF-8로 읽어요. 그래서 "메시지 파일은 한글이 되는데 내가 `Properties`로 읽은 설정은 깨진다"는 일이 생겨요. 둘은 다른 코드예요.

#### Properties의 함정들 (실습 ⑩)

```
dir=C:\temp\new          → "C:<TAB>emp<LF>ew" (길이 9) — \t는 탭, \n은 줄바꿈
name=kim                 → "kim   " (뒤 공백이 그대로)
put("port", 8080)        → getProperty("port") = null, get("port") = 8080
new Properties(defaults) → getProperty("timeout") = 30, get("timeout") = null, size() = 0
```

- **윈도우 경로의 `\`는 이스케이프예요.** `C:\\temp\\new`나 `C:/temp/new`로 써야 해요.
- **값 뒤 공백이 남아요.** `"kim   ".equals("kim")`이 `false`라 "설정이 안 먹는다"는 문의의 단골 원인이에요. 읽은 값을 `strip()`하세요.
- **`Properties`는 `Hashtable<Object,Object>`를 상속해요.** 그래서 `put("port", 8080)`처럼 문자열이 아닌 값을 넣을 수 있는데, `getProperty`는 문자열이 아니면 `null`을 돌려줘요. 늘 `setProperty`·`getProperty`만 쓰세요. 상속을 잘못 쓴 대표 사례로 『이펙티브 자바』에도 나와요([[04-21_상속보다_합성|04-21 상속보다 합성]]).
- **기본값 `Properties`는 `get`·`size`에 안 보여요.** `new Properties(defaults)`의 기본값은 `getProperty`와 `stringPropertyNames()`에서만 보여요.

**핵심 정리** — `키=값` 줄, 값 뒤 공백 유지, `\`는 이스케이프. 한글은 `load(Reader)`로(`load(InputStream)`은 ISO-8859-1). `Hashtable` 상속 탓에 `put`/`get` 대신 `setProperty`/`getProperty`만 쓰고, 기본값은 `getProperty`에서만 보인다.

## 5. 리소스 로딩 — JAR 안의 파일

프로그램과 함께 배포하는 파일(설정 기본값, 템플릿, SQL, 이미지)은 파일 경로가 아니라 **클래스패스**에서 찾아요. 개발할 땐 `target/classes` 폴더에, 배포하면 **JAR 안에** 있기 때문이에요.

`app.Anchor` 클래스와 리소스 두 개(`app/config.properties`, `banner.txt`)를 담은 JAR로 실험했어요(실습 ⑪).

| 호출 | 이름 해석 | 결과 |
|---|---|---|
| `Anchor.class.getResource("config.properties")` | 클래스의 **패키지 기준** → `app/config.properties` | 찾음 |
| `Anchor.class.getResource("/banner.txt")` | `/`로 시작하면 **루트 기준** → `banner.txt` | 찾음 |
| `Anchor.class.getResource("banner.txt")` | 패키지 기준 → `app/banner.txt` | `null` |
| `loader.getResource("app/config.properties")` | `ClassLoader`는 **늘 루트 기준** | 찾음 |
| `loader.getResource("/app/config.properties")` | `ClassLoader`에 `/`를 붙이면 | **`null`** |

`Class.getResource`와 `ClassLoader.getResource`의 `/` 규칙이 반대라는 게 첫 번째 함정이에요. 그리고 찾은 URL은 `jar:file:…/my%20app/app.jar!/app/config.properties`처럼 생겼어요. 이걸 파일로 바꾸려 하면 실패해요.

```
new File(url.getFile()).exists()          → false   (getFile() = …/my%20app/app.jar!/app/config.properties)
Path.of(url.toURI())                      → FileSystemNotFoundException
FileSystems.newFileSystem(uri) 뒤 Path.of → mode=jar   (zipfs로 JAR를 열면 돼요)
getResourceAsStream("config.properties")  → mode=jar   ← 어디서든 동작
```

JAR 안의 항목은 **운영체제의 파일이 아니에요**. `getFile()`은 URL의 경로 부분 문자열일 뿐이고(공백은 `%20`으로 인코딩까지 돼 있어요), 기본 파일 시스템에는 `jar:` 경로가 없어요. 그래서 리소스는 **`getResourceAsStream`으로 스트림을 받아** 읽는 게 정답이에요. 꼭 `Path`가 필요하면 12-05의 zipfs로 JAR를 `FileSystem`으로 열어요.

> [!example]- 🔮 예측해 보기: IDE에서 실행하면 `new File(getClass().getResource("/templates/mail.html").getFile())`이 잘 읽혀요. `java -jar app.jar`로 실행하면? (클릭해서 정답 확인)
> **정답**: 파일을 못 찾아요(`FileNotFoundException` 등).
> **해설**: IDE에서는 리소스가 `target/classes/templates/mail.html`이라는 **진짜 파일**이라 `file:` URL이 나오고 `getFile()`이 실제 경로가 돼요. JAR로 묶으면 `jar:file:/…/app.jar!/templates/mail.html`이 되고, `getFile()`은 `/…/app.jar!/templates/mail.html`이라는 존재하지 않는 경로를 줘요. 스프링에서는 `ClassPathResource.getFile()`이 "class path resource … cannot be resolved to absolute file path because it does not reside in the file system" 예외를 내요. `getInputStream()`을 쓰세요.

**핵심 정리** — 배포물 안의 파일은 클래스패스 리소스다. `Class.getResource`는 패키지 기준(`/`면 루트), `ClassLoader.getResource`는 늘 루트 기준(`/` 붙이면 `null`). JAR 안의 리소스는 파일이 아니므로 `File`·`Path.of(uri)`는 실패하고, `getResourceAsStream`으로 읽는다.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `WatchService`: `register` → `take` → `pollEvents` → `reset`. 이벤트는 "바뀌었을 수 있음" 신호(여러 개, 합쳐짐)
> 2. 하위 폴더는 따로 등록, 키당 512개 넘으면 전부 버리고 `OVERFLOW` → 다시 훑기
> 3. 리눅스 inotify(인스턴스 + 스레드, 한도 128), 맥은 2초 폴링 — 하나만 만들고 닫기
> 4. GZIP = 흐름 하나, ZIP = 항목 묶음. 반복 많은 데이터만 줄고, 레벨 9는 느린데 이득 작음
> 5. `close`/`finish` 필수(flush만 하면 머리말 10바이트), 파일 ZIP은 `ZipFile`
> 6. 남의 ZIP: Zip Slip(`normalize`+`startsWith`) · 압축 폭탄(풀린 크기 세기)
> 7. `Properties`: 한글은 `load(Reader)`, `\`는 이스케이프, 값 뒤 공백 유지, `setProperty`/`getProperty`만
> 8. 리소스: `Class`는 패키지 기준·`ClassLoader`는 루트 기준, JAR 안은 파일이 아님 → `getResourceAsStream`

## 7. ✅ 스스로 설명해 보기

- [ ] `WatchService`의 기본 루프를 쓰고, `reset()`을 빼먹으면 생기는 일을 말할 수 있다
- [ ] 이벤트를 "신호"로만 써야 하는 이유를 실험 결과(여러 이벤트, 합쳐짐, OVERFLOW)로 설명할 수 있다
- [ ] 압축이 잘 되는 데이터와 안 되는 데이터를 구분하고, 레벨 선택 기준을 말할 수 있다
- [ ] Zip Slip과 압축 폭탄을 막는 코드를 쓸 수 있다
- [ ] `Properties`에서 한글이 깨지는 이유와 해결법을 말할 수 있다
- [ ] JAR 안의 리소스를 `File`로 읽으면 안 되는 이유를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 폴더를 `register`하면 그 아래 모든 하위 폴더의 변화도 이벤트로 온다
> B. 같은 파일을 빠르게 100번 수정하면 `ENTRY_MODIFY` 이벤트가 100개 온다
> C. `GZIPOutputStream`에 다 쓰고 `flush()`만 하면, 받는 쪽은 그때까지 쓴 내용을 모두 풀 수 있다
> D. 이미 압축된 JPEG 파일을 ZIP에 넣을 때는 압축하지 않고 저장(`STORED`)하는 편이 낫다
> E. `ClassLoader.getResource("/config.properties")`는 클래스패스 루트의 `config.properties`를 찾는다
> **정답**: D
> **해설**: 하위 폴더는 따로 등록해야 해요(A, 실습 ①). 연속 수정은 합쳐져 `count`만 늘어요(B, 100번에 이벤트 2개). 기본 `GZIPOutputStream`의 `flush()`는 압축기 안의 데이터를 밀어내지 않아 머리말 10바이트만 나갔어요(C, 실습 ⑤). 무작위에 가까운 데이터는 압축해도 안 줄고 시간만 들어요(D, 실습 ④). `ClassLoader`에 `/`를 붙이면 `null`이에요(E, 실습 ⑪).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> Properties p = new Properties();
> p.load(new StringReader("a = 1 \nb=C:\\new\nc\n"));    // 자바 문자열이라 실제 내용은 b=C:\new
> p.put("d", 4);
> System.out.println("[" + p.getProperty("a") + "] " + p.getProperty("b").length() + " ["
>         + p.getProperty("c") + "] " + p.getProperty("d") + " " + p.size());
> ```
> **정답**: `[1 ] 5 [] null 4`
> **해설**: `a = 1 `은 구분자 앞뒤 공백을 버리지만 값 뒤 공백은 남아 `"1 "`이에요. `b=C:\new`의 `\n`은 줄바꿈 이스케이프라 `C`, `:`, 줄바꿈, `e`, `w`로 길이 5예요. `c`처럼 값 없이 키만 있으면 빈 문자열이에요. `put("d", 4)`는 문자열이 아니라 `getProperty`가 `null`이지만, `Hashtable`에는 들어 있어 `size()`는 4예요.

> [!success] ➡️ 다음 노트
> [[12-13_콘솔과_프로세스|12-13 콘솔과 프로세스]] — `System.in`·`out`·`err`의 정체와 버퍼링, 자바 25의 `IO` 클래스, 그리고 `ProcessBuilder`로 다른 프로그램을 실행할 때 출력을 안 읽어서 멈추는 교착까지, 12장의 마지막 노트예요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(JDK의 inotify 감시 스레드, 이벤트 합치기와 512, 맥의 폴링 감시, GZIP·ZIP 파일 구조, `Properties`의 속, 리소스를 찾는 길, 덤: `/proc` 파일과 `readString`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/12-12/` (`ToolsDemo.java`, `app/Anchor.java`, 퀴즈 확인 `quiz/Quiz.java`). 리눅스 기준이고, ④는 16 MiB 두 개, ⑧은 4.6 MB ZIP을 `data/`에 만들어요.

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/12-12
> javac -d out app/Anchor.java ToolsDemo.java && java -cp out ToolsDemo     # ①~⑪ 전부
> java -cp out ToolsDemo 1 2                                                 # 감시만
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ②에서 `-Djdk.nio.file.WatchService.maxEventsPerPoll=5000`을 주고 다시 돌려 보세요. `CREATE`가 몇 개 오나요?
> 2. ①에 하위 폴더까지 감시하는 `registerAll(Path)`(`walkFileTree`로 폴더마다 `register`, `CREATE`된 폴더도 등록)을 만들어 `sub/deep.txt`가 잡히는지 보세요.
> 3. ④의 로그 텍스트를 `ZipOutputStream`으로 `STORED`와 `DEFLATED` 두 번 저장해 크기와 시간을 비교해 보세요(`STORED`는 `setSize`·`setCrc`를 미리 정해야 해요).

### 🔬 내부 동작

#### JDK의 inotify 감시 스레드

`LinuxWatchService`는 만들 때 `inotify_init`으로 inotify 인스턴스를 하나 만들고, **백그라운드 스레드**(`AbstractPoller`)를 하나 띄워요. 스레드는 inotify fd와 내부 소켓 쌍을 `poll`로 기다리다가, 이벤트를 읽어 해당 `WatchKey`에 넣고 키를 큐에 올려요. `register`는 `inotify_add_watch`이고, `ENTRY_CREATE`는 `IN_CREATE | IN_MOVED_TO`, `ENTRY_DELETE`는 `IN_DELETE | IN_MOVED_FROM`, `ENTRY_MODIFY`는 `IN_MODIFY | IN_ATTRIB`(권한·시간 같은 속성 변경 포함)로 바꿔 등록해요. 그래서 다른 폴더에서 **이동해 온** 파일은 `CREATE`로, 이 폴더에서 **이동해 나간** 파일은 `DELETE`로 보여요. 편집기식 저장에서 `CREATE a.txt`가 온 이유예요. 실습 ③에서 인스턴스마다 스레드가 하나씩 늘어난 것도 이 구조 때문이에요.

#### 이벤트 합치기와 512

`AbstractWatchKey.signalEvent`는 새 이벤트를 넣기 전에 세 가지를 봐요. 마지막 이벤트가 `OVERFLOW`이거나 **같은 종류·같은 파일**이면 `count`만 올려요. `MODIFY`라면 같은 파일의 마지막 `MODIFY`를 찾아 그 `count`를 올려요. 쌓인 이벤트가 512개(`jdk.nio.file.WatchService.maxEventsPerPoll`, 기본 512)에 이르면 새 이벤트를 `OVERFLOW`로 바꾸고 **쌓인 목록을 비워요**. 실습 ②의 `OVERFLOW` count 1,488은 2,000 − 512예요. 리눅스 커널도 같은 이벤트가 연달아 오면 합치고, 커널 큐(`max_queued_events`, 보통 16,384)가 넘치면 `IN_Q_OVERFLOW`를 보내는데, JDK는 그것도 `OVERFLOW`로 바꿔요.

#### 맥의 폴링 감시

JDK 25 소스에서 맥(`BsdFileSystem`)의 `newWatchService()`는 `PollingWatchService`를 돌려줘요. 등록한 폴더마다 **2초**(`POLLING_INTERVAL`)마다 목록을 읽고, 파일마다 마지막 수정 시각을 이전 목록과 비교해 이벤트를 만들어요. 그래서 이벤트가 늦고, 같은 2초 안의 여러 변화는 하나로 보이거나 사라지며, 폴더가 크면 2초마다 `stat`을 파일 수만큼 해요. 맥에서 즉시 감시가 필요하면 FSEvents를 쓰는 라이브러리(예: `directory-watcher`)를 쓰기도 해요.

#### GZIP·ZIP 파일 구조

GZIP은 **머리말 10바이트**(매직 `1F 8B`, 압축 방식 8=deflate, 플래그, 수정 시각 4바이트, 추가 플래그, OS) + deflate 데이터 + **꼬리말 8바이트**(CRC32, 원래 길이 mod 2³²)예요. 실습 ⑤의 10바이트가 머리말이고, `GZIPInputStream`은 꼬리말의 CRC32로 손상을 확인해요. deflate는 앞의 32 KiB 안에서 반복을 찾아 "몇 바이트 뒤로 가서 몇 바이트 복사"로 바꾸고(LZ77), 자주 나오는 기호를 짧은 비트로 적어요(허프만). 반복이 없으면 줄일 게 없어 "그대로 저장" 블록이 되고 머리말만큼 커져요.

ZIP은 항목마다 **로컬 머리말 + 데이터**가 이어지고, 파일 맨 끝에 모든 항목의 이름·위치·크기를 적은 **중앙 디렉터리**와 그 위치를 가리키는 끝 레코드가 있어요. `ZipFile`은 끝 레코드를 찾아 목차를 읽으니 원하는 항목으로 바로 가고, `ZipInputStream`은 로컬 머리말을 따라 차례로 읽어요. 그래서 둘이 보는 정보가 다를 수 있어요(로컬 머리말과 목차가 다르게 조작된 ZIP). `.jar`도 ZIP이에요.

#### `Properties`의 속

`Properties`는 `Hashtable<Object,Object>`를 상속하지만, JDK 25 소스에서 실제 데이터는 내부의 `ConcurrentHashMap` 필드(`map`)에 있고 `Hashtable` 메서드들을 그쪽으로 넘겨요. 상속 구조는 호환성 때문에 남았어요. `store`는 자바 18부터 키를 정렬해 쓰고, `-Djava.properties.date=…`를 주면 날짜 주석 대신 그 값을 써서 빌드할 때마다 같은 파일이 나오게(재현 가능한 빌드) 할 수 있어요(JDK-8231640).

#### 리소스를 찾는 길

`Class.getResource(name)`은 이름을 패키지 기준으로 바꾼 뒤(`/`로 시작하면 떼고) 그 클래스를 읽은 클래스 로더에게 물어요. 클래스 로더는 **부모 먼저**(위임) 찾고, 없으면 자기 클래스패스의 폴더·JAR를 차례로 봐요. 같은 이름의 리소스가 여러 JAR에 있으면 **클래스패스 앞쪽 것**이 이겨요. 전부 받으려면 `getResources(name)`(복수)를 써요. 서비스 로더와 스프링의 `META-INF/spring.factories` 같은 장치가 이렇게 여러 JAR의 같은 이름 파일을 모아요. 자바 9 모듈에서는 **이름 있는 모듈의 패키지 안 리소스**가 캡슐화돼서, 그 패키지를 `opens`하지 않으면 다른 모듈에서 `getResourceAsStream`이 `null`을 돌려줘요([[20-03_모듈_시스템_JPMS|20-03 모듈 시스템 JPMS]]).

#### 덤: `/proc` 파일과 `Files.readString`

실습 ③을 만들다 발견한 함정이에요. 리눅스의 `/proc/sys/fs/inotify/max_user_instances`를 `Files.readAllLines`로 읽으면 `[128]`인데, `Files.readString`으로 읽으면 **`"1"`이었어요**. `/proc` 파일은 크기가 0으로 보여요. `Files.readAllBytes`는 크기(0)만큼 버퍼를 잡고 읽은 뒤, 혹시 더 있나 **1바이트를 더 읽어 보고**(`'1'`) 나머지를 이어서 읽어요. 그런데 리눅스의 sysctl 파일은 **0이 아닌 위치에서 읽으면 끝(EOF)을** 돌려줘요. 그래서 첫 1바이트만 남았어요. `/proc`·`/sys`처럼 크기가 0인 특수 파일은 버퍼를 넉넉히 잡고 한 번에 읽는 `readAllLines`나 `BufferedReader`로 읽으세요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Properties` | |
| 1.1 | `java.util.zip`(GZIP·ZIP), `Class.getResource`·`getResourceAsStream` | |
| 6 | `Properties.load(Reader)`·`store(Writer)` | |
| 7 | `WatchService`(NIO.2), `GZIPOutputStream(out, syncFlush)`, ZIP 파일 이름 UTF-8·`ZipFile(File, Charset)`, ZIP64 | JSR 203 |
| 9 | `ResourceBundle`의 `.properties`를 UTF-8로, 모듈의 리소스 캡슐화 | JEP 226, JEP 261 |
| 18 | `Properties.store`가 키를 정렬, `java.properties.date` | JDK-8231640 |

### 🔁 다른 언어로 치면

- **파일 감시**: Node.js `fs.watch`(운영체제 이벤트, 플랫폼마다 동작이 달라 `chokidar` 같은 라이브러리를 많이 씀), Python `watchdog`, Go `fsnotify`, Rust `notify`. 모두 "이벤트는 신호일 뿐, 하위 폴더·넘침·플랫폼 차이를 조심"이라는 같은 주의를 달고 있어요.
- **압축**: Python `gzip`·`zipfile`(`extractall`은 오랫동안 Zip Slip 경고가 붙어 있었어요), Go `compress/gzip`·`archive/zip`, Node.js `zlib`.
- **설정 파일**: 자바 생태계도 요즘은 YAML(스프링 `application.yml`)·TOML·HOCON을 많이 쓰고, `.properties`는 단순한 설정과 메시지 번들에 남아 있어요.
- **리소스**: Go는 `embed` 패키지로 파일을 실행 파일에 넣고 `embed.FS`로 읽어요. Rust는 `include_str!`. 자바의 클래스패스 리소스와 같은 발상이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`ENTRY_MODIFY`가 오면 파일 쓰기가 끝난 것이다"
> **사실**: 쓰는 도중에도 `MODIFY`가 오고, 연속 수정은 합쳐져요(100번 덧붙이기에 이벤트 2개). 이벤트를 받은 순간 읽으면 반쯤 쓴 파일일 수 있어요. 쓰는 쪽이 임시 파일 + 원자적 이동을 쓰게 하거나, 받은 뒤 잠깐 조용해질 때까지 기다렸다 처리하세요.

> [!bug] 🙅 흔한 오해: "압축하면 무조건 작아진다"
> **사실**: 무작위 바이트 16 MiB는 GZIP 뒤 5 KB 커졌고 시간은 텍스트보다 더 걸렸어요(실습 ④). 이미 압축된 데이터(JPEG·MP4·ZIP)와 암호문은 다시 압축하지 마세요.

> [!bug] 🙅 흔한 오해: "`getResource`로 찾은 URL은 파일 경로로 바꿔 쓰면 된다"
> **사실**: JAR 안의 리소스는 파일이 아니라서 `new File(url.getFile())`은 없는 경로가 되고, `Path.of(url.toURI())`는 `FileSystemNotFoundException`이에요(실습 ⑪). `getResourceAsStream`으로 읽으세요.

### 🏭 20년차 실무 노트

- **설정 자동 재적재는 감시보다 "버전 확인"으로.** `WatchService`로 설정 파일을 지켜보다 다시 읽는 기능은 맥(2초 지연)·NFS(이벤트 없음)·쿠버네티스 ConfigMap(심볼릭 링크를 바꿔 끼우는 방식이라 원래 파일의 `MODIFY`가 안 옴)에서 자주 깨져요. 이벤트는 "빨리 알아채는 힌트"로만 쓰고, 주기적으로 수정 시각·내용 해시를 확인하는 장치를 함께 두세요.
- **업로드된 압축 파일은 세 가지를 제한하세요.** 풀린 총 크기, 항목 수, 항목 이름(Zip Slip). 그리고 압축 비율이 비정상적으로 높으면(예: 100배 이상) 의심하세요.
- **HTTP 응답 압축은 서버·프록시에 맡기세요.** 직접 `GZIPOutputStream`으로 응답을 감싸면 `Content-Length`, 부분 응답, 이미 압축된 콘텐츠 처리까지 신경 써야 해요. 톰캣·Nginx의 압축 설정이 이걸 다 해요.
- **리소스는 늘 스트림으로, 경로가 필요하면 임시 파일로.** 외부 라이브러리가 꼭 `File`을 요구하면 `getResourceAsStream`으로 임시 파일(12-06)에 복사해 넘기세요.

> [!danger] 🔥 실무 사고 — "로컬에선 되는데 배포하면 메일 템플릿을 못 찾아요"
> **증상**: 메일 발송 기능이 개발자 PC와 테스트 서버(IDE·Gradle 실행)에서는 잘 되는데, 운영에 `java -jar`로 배포하자 `FileNotFoundException: /app/service.jar!/templates/welcome.html`을 냈어요.
> **원인**: 템플릿을 `new File(getClass().getResource("/templates/welcome.html").getFile())`로 읽고 있었어요. 개발 환경에선 리소스가 `build/resources/main/templates/welcome.html`이라는 진짜 파일이었지만, JAR로 묶이자 URL이 `jar:file:/app/service.jar!/templates/welcome.html`이 되었고 `getFile()`이 존재하지 않는 경로를 줬어요(실습 ⑪, 🔮).
> **해결**: `getResourceAsStream("/templates/welcome.html")`(스프링이면 `ClassPathResource.getInputStream()`)으로 읽게 바꿨어요. 그리고 CI에서 **실제 JAR로 실행하는 통합 테스트**를 하나 추가해 "IDE에서만 되는" 코드를 배포 전에 잡게 했어요.
> **교훈**: 클래스패스 리소스는 "어딘가에 있는 바이트"이지 파일이 아니에요. 개발 환경과 배포 형태가 다르면 테스트도 배포 형태로 한 번은 돌려야 해요.

### 🎤 면접 포인트

> [!question]- Q. JAR 안의 리소스 파일은 어떻게 읽어야 하나요? `File`로 읽으면 왜 안 되나요?
> **답변 뼈대**: 리소스는 클래스패스에서 찾으므로 `Class.getResourceAsStream`이나 `ClassLoader.getResourceAsStream`으로 스트림을 받아 읽어야 합니다. `Class` 쪽은 이름이 클래스의 패키지 기준이고 `/`로 시작하면 루트 기준이며, `ClassLoader` 쪽은 늘 루트 기준이라 `/`를 붙이면 `null`이 나옵니다. JAR 안의 리소스는 운영체제의 파일이 아니라 ZIP의 한 항목이라서, `getResource`가 주는 URL은 `jar:file:…!/경로` 형태입니다. 여기서 `getFile()`로 만든 `File`은 존재하지 않는 경로이고, `Path.of(uri)`는 `FileSystemNotFoundException`이 납니다. IDE에서는 리소스가 진짜 파일이라 동작하기 때문에 배포 뒤에야 발견되는 경우가 많습니다. 꼭 `Path`가 필요하면 zipfs로 JAR를 `FileSystem`으로 열거나 임시 파일로 복사합니다.
> **꼬리 질문** → "`Properties` 파일의 한글이 깨지는 이유는요?" → `Properties.load(InputStream)`은 바이트를 ISO-8859-1로 해석하기 때문입니다. UTF-8 파일이라면 `load(Reader)`에 UTF-8 리더를 넘겨야 합니다. 반면 `ResourceBundle`은 자바 9부터 `.properties`를 UTF-8로 읽어서, 둘의 동작이 다릅니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `ToolsDemo.java`(①~⑪, ①②④⑧은 두 번 이상), 퀴즈 2(`[1 ] 5 [] null 4`), `/proc/sys/fs/inotify/max_user_instances` = 128, 다른 프로세스의 inotify fd 1개
- JDK 25 소스: `sun/nio/fs/LinuxWatchService.java`(inotify 마스크 대응, `IN_Q_OVERFLOW`), `sun/nio/fs/AbstractWatchKey.java`(`signalEvent`의 합치기, `maxEventsPerPoll` 기본 512, 넘치면 목록 비우고 `OVERFLOW`), `sun/nio/fs/PollingWatchService.java`(`POLLING_INTERVAL = 2`초), jdk25u `src/java.base/macosx/classes/sun/nio/fs/BsdFileSystem.java`(`newWatchService()` → `PollingWatchService`), `java/util/zip/GZIPOutputStream.java`(syncFlush @since 1.7), `java/util/Properties.java`(내부 `ConcurrentHashMap`, `store`의 정렬 @implSpec, `java.properties.date`), `java/nio/file/Files.java`(`readAllBytes`의 1바이트 추가 읽기)
- API 문서: `java.nio.file.WatchService`·`WatchKey.reset`, `java.util.Properties.load(InputStream)`(ISO 8859-1), `java.lang.Class.getResource`(이름 해석 규칙), `java.lang.ClassLoader.getResource`
- RFC 1952(GZIP 형식) · PKWARE APPNOTE(ZIP 형식) · 리눅스 매뉴얼 `inotify(7)`(`max_user_instances`·`max_queued_events`·이벤트 합치기)
- JEP 226 · JEP 261 · [JDK-8231640 — Canonical property storage](https://bugs.openjdk.org/browse/JDK-8231640) · Snyk, "Zip Slip Vulnerability"(2018)
