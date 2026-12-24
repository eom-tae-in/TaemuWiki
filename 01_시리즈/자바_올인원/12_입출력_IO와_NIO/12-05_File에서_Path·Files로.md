---
id: "12-05"
title: File에서 Path·Files로
part: "[[12-00_입출력_IO와_NIO_지도]]"
level: 2
since: "7"
checked_jdk: 25
status: review
prereq: ["[[12-02_바이트_스트림]]", "[[12-03_문자_스트림과_인코딩]]", "[[06-01_예외란]]"]
aliases: [Path, Paths, Path.of, Files, java.io.File, NIO.2, JSR 203, resolve, relativize, normalize, toRealPath, 경로 정규화, 경로 탈출, path traversal, 디렉터리 탐색 공격, Zip Slip, NoSuchFileException, DirectoryNotEmptyException, FileAlreadyExistsException, createFile, 심볼릭 링크, symbolic link, NOFOLLOW_LINKS, PosixFilePermissions, BasicFileAttributes, FileSystem, zipfs, zip 파일 시스템, jrt 파일 시스템, File.delete false]
tags: [java/io, java/nio, level/2, interview]
---

# 12-05. File에서 Path·Files로 — 실패를 말해 주는 파일 API

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 파일의 **내용**을 바이트(12-02)와 글자(12-03)로 읽고 쓰는 법, 그리고 층을 쌓는 법(12-04)을 봤어요. 그런데 "이 파일이 있나?", "폴더를 만들어라", "지워라", "경로를 이어 붙여라" 같은 **파일 시스템** 일은 아직 다루지 않았죠.
> **이 노트**는 그 일을 맡는 두 세대의 API를 비교해요. 자바 1.0의 `java.io.File`은 실패하면 `false`만 돌려줬어요. 없는 파일 지우기, 비어 있지 않은 폴더 지우기, 부모가 없는 폴더 만들기가 모두 똑같이 `false`였어요. 자바 7의 `Path`·`Files`(NIO.2)는 각각 `NoSuchFileException`·`DirectoryNotEmptyException`처럼 **이유를 담은 예외**를 던졌어요. 그리고 경로를 "이름 조각"으로 다루는 `Path`로 사용자 입력이 폴더 밖으로 나가는 걸 막고, `createFile` 한 번으로 8스레드 경쟁을 해결하고, zip 파일과 JDK 자신까지 같은 API로 열어 봐요.
> **다음**은 이 API로 큰 파일과 폴더 트리를 실제로 다루는 법이에요: [[12-06_파일_다루기_실전|12-06 파일 다루기 실전]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Path`는 "파일이 있는 위치"를 나타내는 불변 값이고, `Files`는 그 위치에 대해 실제 일(읽기·쓰기·만들기·지우기·속성)을 하는 정적 메서드 모음이에요. 옛 `File`과 달리 실패하면 이유가 담긴 예외를 던지고, 링크·권한·다른 파일 시스템(zip 등)까지 다뤄요.**

> [!tip] 🏭 자바 공장 비유 — 주소표와 관리사무소 창구
> `Path`는 창고 선반의 **주소표**예요. "3동 2층 7번 선반"처럼 조각으로 나뉘어 있어서, "여기서 한 칸 위"(`getParent`), "여기서 '상자 A'로"(`resolve`) 같은 계산을 종이 위에서 할 수 있어요. 주소표를 만든다고 선반이 생기지는 않아요. 실제로 선반을 만들고 치우는 건 관리사무소 **창구**(`Files`)에 주소표를 내밀어 부탁하는 일이에요.
> 옛 창구(`File`)는 부탁이 안 되면 "안 됐어요"(`false`)라고만 했어요. 없는 선반인지, 물건이 남아 있어서인지, 권한이 없어서인지 말해 주지 않았어요. 새 창구(`Files`)는 **사유서**(예외)를 줘요.
>
> **비유가 깨지는 지점**: 종이 위 주소 계산(`normalize`)은 실제 창고를 보지 않아요. 선반 중 하나가 **다른 동으로 가는 통로**(심볼릭 링크)라면 종이 위 계산과 실제 위치가 달라져요. 실제 위치는 창구에 물어봐야 알아요(`toRealPath`, 5절).

## 2. `File`은 왜 바뀌었나 — 같은 실패, 다른 보고

세 가지 실패를 두 API로 일으켜 봤어요(실습 ①).

```text
① 같은 실패, 다른 보고:
   없는 파일 지우기            File → false · Files → NoSuchFileException: data/missing.txt
   비어 있지 않은 폴더 지우기  File → false · Files → DirectoryNotEmptyException: data/full
   없는 부모 아래 폴더 만들기  File → false · Files → NoSuchFileException: data/no/such/dir
```

`File`은 세 경우 모두 `false`였어요. 이유를 알 수 없으니 로그에 "삭제 실패"만 남고, 많은 코드가 이 `boolean`을 아예 확인하지 않아요(06-01 실무 노트). `Files`는 실패 종류마다 `IOException`의 하위 예외(`NoSuchFileException`, `DirectoryNotEmptyException`, `AccessDeniedException`, `FileAlreadyExistsException` …)를 던지고, 메시지에 경로도 담아요. `File`의 다른 오래된 버릇도 있어요(실습 ⑨).

```text
⑨ 없는 폴더 listFiles() → null (null!) · Files.list → NoSuchFileException
   new File("data/../data/x").equals(new File("data/x")) false · getCanonicalFile로 비교 true · lastModified(없는 파일) → 0 · length(없는 파일) → 0
```

`listFiles()`는 폴더가 없거나 읽을 수 없으면 **`null`** 을 돌려줘 NPE를 부르고, `lastModified()`·`length()`는 없는 파일에도 0을 줘서 "0바이트 파일"과 구별이 안 돼요. 그 밖에도 심볼릭 링크를 모르고, 권한·소유자 같은 속성을 거의 못 다루고, 이름 바꾸기(`renameTo`)가 운영체제마다 다르게 동작했어요. 그래서 자바 7이 **NIO.2**(JSR 203)로 `Path`·`Files`·`FileSystem`을 새로 만들었어요.

| 하고 싶은 일 | `File`(1.0) | `Path`·`Files`(7) |
|---|---|---|
| 경로 만들기 | `new File("a", "b")` | `Path.of("a", "b")`(11) · `Paths.get`(7) |
| 있나? | `f.exists()` | `Files.exists(p)` |
| 만들기 | `createNewFile()` → `boolean` | `Files.createFile(p)` → 있으면 예외 |
| 폴더 만들기 | `mkdir()`·`mkdirs()` → `boolean` | `createDirectory`·`createDirectories` |
| 지우기 | `delete()` → `boolean` | `Files.delete`(예외) · `deleteIfExists` |
| 이름 바꾸기·옮기기 | `renameTo()` → `boolean` | `Files.move(src, dst, 옵션)`(12-06) |
| 목록 | `listFiles()` → 배열 또는 **`null`** | `Files.list`·`walk`·`find`(12-06) |
| 내용 읽기 | 스트림을 직접 | `readString`·`readAllLines`·`newBufferedReader` |
| 서로 바꾸기 | `file.toPath()` | `path.toFile()` |

옛 API를 받는 라이브러리가 있으면 `toPath()`·`toFile()`로 오가면 돼요. 새 코드는 `Path`·`Files`로 쓰세요. `Paths.get`보다 `Path.of`(11)가 권장이에요. `Paths`의 Javadoc도 "앞으로 deprecated될 수 있다"고 적고 있어요.

**핵심 정리** — `File`은 실패를 `false`·`null`·0으로 뭉개고, 링크·속성·다른 파일 시스템을 모른다. `Path`(위치 값) + `Files`(일하는 창구)는 실패 이유를 예외로 알려 준다. 새 코드는 `Path.of` + `Files`.

## 3. `Path` 연산 — 문자열이 아니라 이름 조각

`Path`는 문자열처럼 보이지만 안에서는 **이름 조각의 목록**이에요(`/srv/app/logs` = `srv`, `app`, `logs`). 그래서 연산도 조각 단위예요(실습 ②).

```text
② base = /srv/app/logs · 이름 조각 3개 · getFileName logs · getParent /srv/app · getRoot /
   resolve("2026/10.log") → /srv/app/logs/2026/10.log · resolve("/etc") → /etc · resolveSibling("conf") → /srv/app/conf
   relativize(/srv/app/conf/a.yml) → ../conf/a.yml · Path.of("/srv/./app/../app/logs/").normalize() → /srv/app/logs · subpath(1, 3) → app/logs
   Path.startsWith("/srv/ap") false · String.startsWith("/srv/ap") true · Path.endsWith("app/logs") true · Path.of("a").equals(Path.of("a/")) true
```

| 메서드 | 하는 일 | 주의 |
|---|---|---|
| `resolve(x)` | 뒤에 이어 붙이기 | **`x`가 절대 경로면 `x`를 그대로** 돌려줌(`resolve("/etc")` → `/etc`) |
| `resolveSibling(x)` | 형제로 바꾸기 | |
| `relativize(other)` | 나에게서 `other`로 가는 상대 경로 | 둘 다 절대이거나 둘 다 상대여야 함 |
| `normalize()` | `.`과 `..`을 글자로 정리 | 파일 시스템을 보지 않음(링크 무시) |
| `startsWith`·`endsWith` | **조각 단위** 비교 | `/srv/app`은 `/srv/ap`으로 시작하지 **않음** |
| `toAbsolutePath()` | 현재 폴더 기준 절대 경로 | `..`은 그대로 남음 |
| `toRealPath()` | 실제 파일을 찾아 링크까지 풀어 줌 | 파일이 없으면 예외 |

`String.startsWith("/srv/ap")`는 `true`인데 `Path.startsWith`는 `false`였어요. 경로를 문자열로 비교하면 `/srv/app`과 `/srv/app-backup`을 같은 줄기로 착각해요. 경로 비교는 언제나 `Path`로 하세요.

> [!example]- 🔮 예측해 보기: `config.yml`의 부모 폴더는? (클릭해서 정답 확인)
> ```java
> Path p = Path.of("config.yml");
> System.out.println(p.getParent());
> System.out.println(p.toAbsolutePath().getParent() != null);
> System.out.println(Path.of("/").getParent() + " " + Path.of("/").getFileName());
> Files.createDirectories(p.getParent());
> ```
> **정답**:
> ```text
> null
> true
> null null
> NullPointerException
> ```
> **해설**: `getParent()`는 디스크를 보지 않고 **이름 조각만** 봐요. `config.yml`은 조각이 하나뿐이라 "한 칸 위"가 없어서 현재 폴더가 아니라 `null`이에요. 루트 `/`는 조각이 0개라 부모도 파일 이름도 `null`이고요.
> **흔한 오해**: "상대 경로의 부모는 현재 폴더(`.`)다." 사람은 그렇게 읽지만 `Path`는 글자에 없는 것을 지어내지 않아요.
> **더 생각해 보기**: "저장하기 전에 부모 폴더를 만든다"는 흔한 코드가 `out/config.yml`에서는 잘 되다가 사용자가 `config.yml`만 넘긴 날 터지는 이유예요. `Path parent = p.toAbsolutePath().getParent();`로 먼저 절대 경로로 바꾸세요.

**핵심 정리** — `Path`는 이름 조각의 목록이라 `startsWith`·`endsWith`도 조각 단위다. `resolve`에 절대 경로를 주면 그 경로가 그대로 나온다. `normalize`는 글자만 정리하고, 실제 위치는 `toRealPath`가 알려 준다.

## 4. 사용자 입력으로 경로를 만들 때 — 폴더 밖으로 나가지 못하게

다운로드 API에 `?name=photo.png`처럼 파일 이름을 받아 `uploads.resolve(name)`으로 파일을 찾는다고 해 봐요. 사용자가 `../../etc/passwd`를 보내면 어떻게 될까요(실습 ③)?

```text
③ 기준 폴더 /srv/uploads 에 사용자 입력을 resolve하면:
   "photo.png"              → /srv/uploads/photo.png             정규화 /srv/uploads/photo.png   안쪽인가 true
   "../../etc/passwd"       → /srv/uploads/../../etc/passwd      정규화 /etc/passwd              안쪽인가 false
   "a/../../uploads-old/x"  → /srv/uploads/a/../../uploads-old/x 정규화 /srv/uploads-old/x       안쪽인가 false
   "/etc/shadow"            → /etc/shadow                        정규화 /etc/shadow              안쪽인가 false
   "./b/./c.txt"            → /srv/uploads/./b/./c.txt           정규화 /srv/uploads/b/c.txt     안쪽인가 true
```

`resolve`만 하면 `..`이 그대로 남아 운영체제가 폴더 밖 파일을 열어 줘요. 절대 경로(`/etc/shadow`)는 `resolve`가 기준 폴더를 아예 버려요. 이게 **경로 탈출**(path traversal, CWE-22) 공격이에요. 막는 법은 정해져 있어요.

```java
Path target = uploads.resolve(name).normalize();          // ① ..을 정리하고
if (!target.startsWith(uploads)) throw new SecurityException("폴더 밖 경로");   // ② 조각 단위로 안쪽인지 확인
```

`/srv/uploads-old/x`가 걸러진 게 조각 단위 비교 덕분이에요. 문자열 `startsWith`였다면 `/srv/uploads`로 시작하니 통과했을 거예요. 기준 폴더 안에 **다른 곳을 가리키는 심볼릭 링크**가 있을 수 있다면 `normalize` 대신 `toRealPath()`로 실제 위치를 확인해야 해요(5절). 압축 파일을 풀 때 항목 이름(`../../evil.sh`)으로 같은 공격을 하는 **Zip Slip**도 똑같이 막아요(12-12).

> [!warning] ⚠️ 함정: `normalize` 없이 `startsWith`만 하면 뚫려요
> `Path.of("/home/user/../admin").startsWith("/home/user")`는 **`true`** 예요(퀴즈 2). `..`이 남은 채로는 조각 `home`, `user`로 시작하니까요. 확인 전에 반드시 `normalize()`(링크가 있으면 `toRealPath()`)를 하세요.

**핵심 정리** — 사용자 입력을 `resolve`만 하면 `..`·절대 경로로 폴더 밖이 열린다. `resolve` → `normalize`(또는 `toRealPath`) → 조각 단위 `startsWith(기준)` 확인. 문자열 비교는 `/srv/uploads-old`에 뚫린다.

## 5. 확인 후 행동은 경쟁에 진다 — 원자적 연산과 링크

### `exists()` 확인 후 만들기 vs `createFile`

"잠금 파일이 없으면 만들고, 만든 스레드만 일을 한다"를 8스레드가 동시에 했어요(실습 ④, 200판).

```text
④ 8스레드가 동시에 "잠금 파일이 없으면 만들기" 200판: exists() 후 write → 이긴 스레드가 둘 이상인 판 115~133 · Files.createFile → 0
   이미 있는 파일에 다시 createFile → FileAlreadyExistsException · File.createNewFile → false
```

`if (!Files.exists(p)) write(p)`는 확인과 만들기 **사이에** 다른 스레드가 끼어들 수 있어서, 200판 중 115~133판에서 둘 이상이 "내가 만들었다"고 믿었어요(13-05의 경쟁 조건과 같은 구조예요, 확인 시점과 사용 시점이 달라서 TOCTOU라고 불러요). `Files.createFile`은 운영체제에 "**없을 때만** 만들어라"(`O_CREAT | O_EXCL`)를 한 번에 부탁해서, 정확히 한 스레드만 성공하고 나머지는 `FileAlreadyExistsException`을 받아요. 파일 시스템 일은 "확인하고 하기"보다 **"해 보고 예외 처리하기"** 가 맞아요. `Files.exists`의 Javadoc도 "결과는 곧바로 낡는다"고 경고해요.

### 심볼릭 링크

심볼릭 링크는 **다른 경로를 가리키는 작은 파일**이에요(실습 ⑤).

```text
⑤ current.yml → data/real/config.yml · isSymbolicLink true · isRegularFile true (NOFOLLOW false)
   size: 따라가면 11 · 링크 자체 65 · toRealPath → data/real/config.yml · toAbsolutePath → data/current.yml
   링크를 지운 뒤 원본 존재 true · 끊어진 링크: exists false · notExists true (NOFOLLOW로 보면 exists true)
```

`Files`의 메서드는 대부분 **링크를 따라가요**. 그래서 `isRegularFile`이 `true`이고 `size`도 원본 크기(11)예요. 링크 자체를 보려면 `LinkOption.NOFOLLOW_LINKS`를 줘요. 링크 자체의 크기 65는 링크 안에 든 **대상 경로 글자 수**예요. 대상이 없는 끊어진 링크는 `exists`가 `false`인데 `NOFOLLOW`로 보면 `true`예요. "없다고 해서 만들려 했더니 이미 있다고 실패"하는 일이 여기서 생겨요. `toAbsolutePath`는 링크를 풀지 않고, `toRealPath`가 실제 위치를 알려 줘요. 배포 도구가 `current → releases/2026-10-23` 같은 링크로 버전을 바꾸는 일이 많아서, 실무에서 자주 만나요.

**핵심 정리** — "있는지 확인하고 만들기"는 경쟁에 진다(200판 중 115~133판에서 여러 승자). `createFile`처럼 원자적인 연산을 하고 예외를 처리한다. `Files`는 링크를 따라가니 링크 자체는 `NOFOLLOW_LINKS`로, 실제 위치는 `toRealPath`로.

## 6. 속성과 다른 파일 시스템

### 속성 읽고 쓰기

`Files.readAttributes`는 속성을 **한 번의 시스템 콜로** 묶어 읽어요(실습 ⑥).

```text
⑥ 권한 rw-r--r-- → rw------- · 소유자 root · 크기 6 · 일반 파일 true
   readAttributes("posix:size,permissions,owner") → [owner, permissions, size] · 지원 뷰 [basic, dos, owner, posix, unix, user]
```

비밀 키 파일을 "나만 읽고 쓰기"(`rw-------`)로 바꿨어요. 속성은 **뷰**(view)로 나뉘어요. `basic`(크기·시간·종류)은 어디서나, `posix`(권한·그룹)는 리눅스·맥, `dos`(숨김·읽기 전용)는 윈도 쪽이에요. 지원하지 않는 뷰를 요청하면 `UnsupportedOperationException`이에요. `size`·`getLastModifiedTime`을 하나씩 부르면 시스템 콜이 여러 번이니, 여러 속성이 필요하면 `readAttributes`로 한 번에 읽어요(12-06에서 폴더를 훑을 때 차이가 커요).

### zip 파일도, JDK도 파일 시스템

`Path`는 `FileSystem`에 속해요. 기본은 운영체제의 파일 시스템이지만, **zip 파일**을 파일 시스템으로 열면 같은 `Files` 메서드로 안을 다룰 수 있어요(실습 ⑦).

```text
⑦ Files API로 만든 zip 444바이트 · 항목 [docs/, docs/readme.txt, x.txt] · 다시 읽기 "zip 안의 파일이에요" · 경로 클래스 ZipPath
```

```java
try (FileSystem zfs = FileSystems.newFileSystem(zipPath, Map.of("create", "true"))) {
    Files.writeString(zfs.getPath("/docs/readme.txt"), "…");           // zip 안에 쓰기
    Files.copy(Path.of("x.txt"), zfs.getPath("/x.txt"));               // 바깥 파일을 zip 안으로
}
```

JDK 자신의 클래스들도 `jrt:/` 파일 시스템으로 열려요(실습 ⑧).

```text
⑧ jrt:/ — 모듈 69개 · /modules/java.base/java/lang/String.class 50116바이트 · 첫 4바이트 CAFEBABE
```

JDK 9부터 클래스들은 `lib/modules`라는 이미지 파일에 들어 있는데(15장), `jrt:/`로 열면 모듈별 폴더처럼 보여요. 클래스 파일의 첫 4바이트 `CAFEBABE`(15-03)도 확인돼요. 한 API로 디스크·zip·JDK 이미지를 똑같이 다루는 것, 이게 NIO.2가 `FileSystem`을 추상화한 이유예요.

**핵심 정리** — 속성은 뷰(`basic`·`posix`·`dos`)로 나뉘고 `readAttributes`로 한 번에 읽는다. `FileSystem` 추상화 덕분에 zip(`newFileSystem`)과 JDK 이미지(`jrt:/`)도 같은 `Path`·`Files`로 다룬다.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `File`은 실패를 `false`·`null`·0으로 뭉갬 → `Path`(위치 값) + `Files`(일하는 창구)는 이유를 예외로
> 2. 새 코드는 `Path.of` + `Files`. 옛 API와는 `toPath()`·`toFile()`
> 3. `Path`는 이름 조각: `startsWith`는 조각 단위, `resolve(절대 경로)`는 그 경로 그대로, `normalize`는 글자만 정리
> 4. 사용자 입력 경로: `resolve` → `normalize`(링크 있으면 `toRealPath`) → `startsWith(기준)`
> 5. "확인 후 만들기"는 경쟁에 짐 → `createFile`처럼 원자적으로 하고 예외 처리
> 6. `Files`는 링크를 따라감 — 링크 자체는 `NOFOLLOW_LINKS`, 실제 위치는 `toRealPath`
> 7. 속성은 `readAttributes`로 한 번에. zip·`jrt:/`도 같은 API로

## 8. ✅ 스스로 설명해 보기

- [ ] `File.delete()`의 `false`와 `Files.delete()`의 예외가 무엇이 다른지 말할 수 있다
- [ ] `resolve`·`relativize`·`normalize`·`toRealPath`의 차이를 예로 설명할 수 있다
- [ ] `Path.startsWith`와 `String.startsWith`가 다르게 답하는 경우를 들 수 있다
- [ ] 사용자 입력으로 경로를 만들 때 폴더 밖으로 나가지 못하게 하는 코드를 쓸 수 있다
- [ ] "없으면 만들기"를 `exists()`로 하면 안 되는 이유와 대안을 말할 수 있다
- [ ] zip 파일을 `Files` API로 다루는 방법을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> Path base = Path.of("/a/b");
> System.out.println(base.resolve("/c") + " " + base.resolve("c/../d").normalize() + " " + Path.of("/a/b/c").relativize(Path.of("/a/x")));
> ```
> **정답**: `/c /a/b/d ../../x`
> **해설**: `resolve`에 절대 경로를 주면 기준을 버리고 그 경로를 돌려줘요. `c/../d`는 `/a/b/c/../d`가 되고 `normalize`로 `/a/b/d`예요. `/a/b/c`에서 `/a/x`로 가려면 두 번 올라가(`../..`) `x`로 가야 해요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> System.out.println(Path.of("/home/user").startsWith("/home/us") + " " + "/home/user".startsWith("/home/us")
>         + " " + Path.of("/home/user/../admin").startsWith("/home/user"));
> ```
> **정답**: `false true true`
> **해설**: `Path.startsWith`는 이름 조각 단위라 `user`와 `us`는 다른 조각이에요. 문자열은 글자 단위라 `true`예요. 마지막은 `..`이 정리되지 않은 채 조각 `home`, `user`로 시작하니 `true`인데, 실제로는 `/home/admin`이에요. 보안 확인 전에 `normalize()`를 빼먹으면 이렇게 뚫려요.

> [!success] ➡️ 다음 노트
> [[12-06_파일_다루기_실전|12-06 파일 다루기 실전]] — 수 GB 파일을 메모리에 다 올리지 않고 처리하기, 폴더 트리를 훑는 `walk`·`walkFileTree`, 그리고 "반쯤 쓰다 죽어도 망가지지 않는" 임시 파일 + 원자적 이동 패턴을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Path`의 바이트 표현과 `sun.jnu.encoding`, `createFile`의 `O_EXCL`, `FileSystemProvider` 구조, `exists`의 세 가지 답) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/12-05/` (`PathDemo.java`, 퀴즈 확인 `quiz/Quiz.java`). 리눅스·맥 기준이고, ⑥은 POSIX 권한이 있는 파일 시스템에서 돌아가요.

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/12-05
> javac -d out PathDemo.java && java -cp out PathDemo          # ①~⑨ (data/ 폴더를 매번 새로 만들어요)
> java -cp out PathDemo 4                                       # 경쟁 실험만
> strace -f -e trace=openat java -cp out PathDemo 4 2>&1 | grep "lock-1-0" | head -3   # createFile의 O_EXCL 확인(리눅스)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz # 퀴즈 1·2
> ```
> **변형 과제**
> 1. ③의 검사 함수를 만들고, 기준 폴더 안에 `/etc`를 가리키는 링크 `evil`을 만든 뒤 `"evil/passwd"`를 넣어 보세요. `normalize` 검사는 통과하나요? `toRealPath`로 바꾸면요?
> 2. ④에서 스레드를 2개, 32개로 바꿔 보세요. "여러 승자" 판의 비율이 어떻게 변하나요?
> 3. ⑦의 zip 파일 시스템에서 `Files.walk(zfs.getPath("/"))`로 항목을 훑고, `Files.move`로 zip 안의 파일 이름을 바꿔 보세요.

### 🔬 내부 동작

#### `Path`는 안에서 바이트예요 — 그리고 `sun.jnu.encoding`

리눅스의 `UnixPath`는 경로를 `String`이 아니라 **`byte[]`** 로 들고 있어요. `Path.of("한글.txt")`를 만드는 순간 `sun.jnu.encoding`으로 바이트로 바꾸고, 바꿀 수 없으면 `InvalidPathException`이에요. 12-03 ④에서 로캘이 없는 환경에서 한글 파일 이름이 실패한 바로 그 자리예요. 운영체제는 파일 이름을 그냥 바이트 배열로 다루기 때문에, 다른 인코딩으로 만들어진 이름(예: 윈도에서 MS949로 압축한 zip을 리눅스에서 풀어 생긴 이름)은 자바에서 `?`로 보이거나 열리지 않을 수 있어요.

#### `createFile`은 `O_EXCL`이에요

`Files.createFile`은 리눅스에서 `open(path, O_CREAT | O_EXCL | O_WRONLY)`로 열어요. `O_EXCL`은 "이미 있으면 실패"를 **커널이 한 번에** 검사하고 만드는 플래그라서 경쟁이 없어요. 실습 ④에서 0판이었던 이유예요. `File.createNewFile()`도 같은 플래그를 쓰지만 결과를 `boolean`으로만 알려 줘요. `Files.newOutputStream(p, CREATE_NEW)`·`Files.writeString(p, s, CREATE_NEW)`도 같은 원자성을 줘요. 반면 기본 옵션(`CREATE`, `TRUNCATE_EXISTING`)은 있으면 덮어써요.

#### 파일 시스템은 끼워 넣을 수 있어요 — `FileSystemProvider`

`Path`·`Files`의 일은 실제로 `FileSystemProvider`가 해요. 운영체제용(`sun.nio.fs.LinuxFileSystemProvider` 등), zip용(`jdk.zipfs` 모듈의 `ZipFileSystemProvider`), JDK 이미지용(`jrt`)이 들어 있고, 서비스 로더(19-09)로 **직접 만든 제공자**도 끼울 수 있어요. 테스트에서 메모리 파일 시스템(구글의 Jimfs)을 쓰거나, 클라우드 저장소를 `Path`로 다루는 라이브러리가 이 구조를 이용해요. 그래서 `File`(운영체제 경로 전용) 대신 `Path`를 받는 메서드를 만들면 테스트하기도 쉬워져요.

#### `exists`는 답이 셋이에요

`Files.exists(p)`가 `false`라고 해서 `Files.notExists(p)`가 `true`인 건 아니에요. 권한이 없어서 **확인할 수 없으면** 둘 다 `false`예요(Javadoc). "있다·없다·모른다" 세 가지 답이 있는 셈이에요. 실습 ⑤의 끊어진 링크처럼, 링크를 따라갈지 말지에 따라서도 답이 달라져요. 이 점에서도 "확인하고 하기"보다 "해 보고 예외 처리하기"가 안전해요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `java.io.File` | |
| 1.2 | `File.createNewFile`·`listFiles`·`getCanonicalFile` | |
| 7 | **NIO.2** — `Path`·`Paths`·`Files`·`FileSystem`·속성 뷰·`WatchService`(12-12)·zip 파일 시스템, `File.toPath()` | JSR 203 |
| 8 | `Files.lines`·`list`·`walk`·`find` → `Stream`(12-06) | |
| 9 | `jrt:/` 파일 시스템(모듈 이미지) | JEP 220 |
| 11 | `Path.of`, `Files.readString`·`writeString` | |
| 12 | `Files.mismatch`(두 파일의 첫 다른 위치) | |
| 13 | `FileSystems.newFileSystem(Path)` — zip 열기가 간단해짐 | |

### 🔁 다른 언어로 치면

- **Python**: 옛 `os.path` 문자열 함수에서 `pathlib.Path`(3.4)로 넘어간 흐름이 자바의 `File` → `Path`와 똑같아요. `Path.resolve()`는 자바의 `toRealPath`에 가깝고(링크를 풂), 이어 붙이기는 `/` 연산자예요. `is_relative_to`(3.9)가 자바의 `startsWith`(조각 단위)예요.
- **Go**: `path/filepath`의 `Join`·`Clean`·`Rel`이 `resolve`·`normalize`·`relativize`예요. Go 1.24의 `os.Root`는 "이 폴더 밖으로 못 나가는" 파일 접근을 제공해서 경로 탈출을 API 차원에서 막아요.
- **Rust**: `std::path::Path`·`PathBuf`가 바이트(OS 문자열) 기반이라 인코딩 문제가 없고, `canonicalize`가 `toRealPath`예요. `starts_with`도 조각 단위예요.
- **Node.js**: `path.resolve`·`path.normalize`·`path.relative`가 문자열 함수라, 경로 탈출 검사에서 `startsWith` 문자열 비교 실수가 흔해요(`path.relative` 결과가 `..`로 시작하는지 보는 게 정석이에요).

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`normalize()`하면 실제 경로가 나온다"
> **사실**: `normalize`는 글자만 정리하고 파일 시스템을 보지 않아요. 중간에 심볼릭 링크가 있으면 실제 위치와 달라요. 실제 위치는 `toRealPath()`예요(실습 ⑤).

> [!bug] 🙅 흔한 오해: "`Files.exists`로 확인했으니 만들어도 안전하다"
> **사실**: 확인과 만들기 사이에 다른 스레드·프로세스가 끼어들어요. 200판 중 115~133판에서 여러 승자가 나왔어요(실습 ④). `createFile`처럼 원자적인 연산을 쓰세요.

> [!bug] 🙅 흔한 오해: "경로가 기준 폴더로 시작하는지 문자열로 보면 된다"
> **사실**: `"/srv/uploads-old/x".startsWith("/srv/uploads")`는 `true`예요. `Path.startsWith`(조각 단위)를, `normalize` 뒤에 써야 해요(실습 ③, 퀴즈 2).

### 🏭 20년차 실무 노트

- **`File`을 받는 메서드를 새로 만들지 마세요.** `Path`를 받으면 zip·메모리 파일 시스템(Jimfs)으로 테스트할 수 있고, 실패 이유도 예외로 받아요. 레거시와 만나는 경계에서만 `toFile()`을 쓰세요.
- **사용자 입력이 경로에 닿는 곳은 모두 검사하세요.** 다운로드·업로드·템플릿 이름·압축 풀기·로그 파일 이름까지요. 입력을 아예 파일 이름으로 쓰지 않고, 서버가 만든 ID(UUID)로 저장한 뒤 원래 이름은 DB에 두는 게 가장 안전해요.
- **예외 이름을 그대로 활용하세요.** `NoSuchFileException`은 404, `AccessDeniedException`은 403처럼 매핑하면 장애 분석이 쉬워져요. `File.delete()`처럼 `boolean`을 버리는 코드는 정적 분석(SpotBugs `RV_RETURN_VALUE_IGNORED_BAD_PRACTICE`)으로 찾아요.
- **링크를 쓰는 배포 구조를 의식하세요.** `current → releases/v42`로 버전을 바꾸는 구조에서는 프로세스가 연 파일이 옛 버전을 계속 가리킬 수 있어요. 설정을 다시 읽을 때 `toRealPath`로 실제 경로를 로그에 남기세요.

> [!danger] 🔥 실무 사고 — "첨부 파일 다운로드로 서버 설정 파일이 새 나갔어요"
> **증상**: 보안 점검에서 첨부 파일 다운로드 API `GET /files?name=…`에 `name=../../app/config/application.yml`을 넣자 DB 비밀번호가 든 설정 파일이 그대로 내려왔어요.
> **원인**: 코드가 `Path file = uploadDir.resolve(name); return Files.readAllBytes(file);`였어요. 개발자는 `name`이 화면에서 고른 파일 이름이라고 믿었지만, 요청은 누구나 조작할 수 있었어요. `resolve`는 `..`을 그대로 두니 운영체제가 폴더 밖 파일을 열었어요(실습 ③). 처음에 붙인 수정은 `file.toString().startsWith(uploadDir.toString())`였는데, `normalize` 없이 문자열로 비교해서 같은 공격이 여전히 통했어요.
> **해결**: `Path file = uploadDir.resolve(name).normalize(); if (!file.startsWith(uploadDir)) return 400;`으로 고치고, 업로드 폴더 안의 링크를 금지했어요. 근본적으로는 파일을 UUID 이름으로 저장하고 다운로드도 ID로만 받도록 바꿨어요. 같은 패턴을 쓰던 압축 풀기 코드(Zip Slip)도 함께 고쳤어요.
> **교훈**: 사용자가 준 문자열이 경로가 되는 순간 공격 표면이에요. `normalize` + `Path.startsWith`가 최소한이고, 가장 좋은 건 사용자 입력을 경로로 쓰지 않는 거예요.

### 🎤 면접 포인트

> [!question]- Q. `java.io.File`과 `java.nio.file.Path`·`Files`의 차이는 무엇인가요?
> **답변 뼈대**: `File`은 자바 1.0부터 있던 클래스로, 경로 표현과 파일 조작을 한 클래스가 맡고 실패하면 대부분 `false`나 `null`만 돌려줘 원인을 알 수 없습니다. 심볼릭 링크와 파일 속성도 제대로 다루지 못합니다. 자바 7의 NIO.2는 경로를 불변 값 `Path`로, 조작을 `Files` 정적 메서드로 나눴고, 실패하면 `NoSuchFileException`, `DirectoryNotEmptyException`처럼 원인을 담은 예외를 던집니다. 링크를 따라갈지 고르는 옵션, `readAttributes`로 속성을 한 번에 읽는 기능, `createFile` 같은 원자적 연산, 그리고 `FileSystem` 추상화로 zip 파일이나 메모리 파일 시스템도 같은 API로 다룰 수 있다는 장점이 있습니다.
> **꼬리 질문** → "사용자 입력으로 파일 경로를 만들 때 주의할 점은?" → `resolve`만 하면 `..`이나 절대 경로로 기준 폴더 밖 파일에 접근하는 경로 탈출 공격이 가능합니다. `resolve` 후 `normalize`(링크가 있으면 `toRealPath`)하고, `Path.startsWith`로 기준 폴더 안인지 조각 단위로 확인해야 합니다. 문자열 `startsWith`는 `/uploads-old` 같은 경로에 뚫립니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스): `PathDemo.java`(①~⑨, ④는 세 번 실행 — 115·133·122판), 퀴즈 1(`/c /a/b/d ../../x`)·퀴즈 2(`false true true`)
- JDK 25 API 문서: `java.nio.file.Path`(`resolve`·`relativize`·`normalize`·`startsWith` 조각 단위), `java.nio.file.Paths`("may be deprecated in a future release"), `java.nio.file.Files`(`exists`·`notExists`의 "result is immediately outdated"·둘 다 `false`일 수 있음, `createFile`의 원자성), `java.io.File`(`delete`·`mkdir`·`listFiles`의 반환값), `jdk.zipfs` 모듈의 zip 파일 시스템 속성(`create`)
- JSR 203 · JEP 220(모듈 이미지와 `jrt:/`) · [CWE-22: Path Traversal](https://cwe.mitre.org/data/definitions/22.html) · [Snyk, Zip Slip Vulnerability (2018)](https://security.snyk.io/research/zip-slip-vulnerability) · 리눅스 매뉴얼 `open(2)`(`O_CREAT | O_EXCL`), `symlink(7)`
