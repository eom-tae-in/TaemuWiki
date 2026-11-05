---
id: "12-00"
title: 입출력 IO와 NIO 지도
level: "Lv2~5"
status: map
tags: [java/map, moc]
---

# 12. 입출력 IO와 NIO — 지도

> [!abstract] 이 파트를 마치면
> - 바이트·문자 스트림과 인코딩으로 파일을 정확하게 다뤄요
> - 직렬화의 위험과 대안을 알아요
> - NIO 버퍼·채널·셀렉터와 I/O 모델 네 가지를 설명할 수 있어요
>
> **난이도** Lv2~5 · **노트** 13개 · **진행** ▓▓▓▓▓▓▓▓▓▓ 13/13 (완료 0)

## 왜 이 파트가 필요할까

파일·네트워크·DB는 결국 I/O예요. 블로킹/논블로킹을 이해해야 서버(22)와 가상 스레드(14)가 보여요.

⬅️ 이전 파트: [[11-00_람다와_스트림_지도]] · ➡️ 다음 파트: [[13-00_동시성_기초_지도]] · 🏠 [[00-00_자바_올인원_홈]]

## 노트 순서

> [!info] 표시 읽는 법
> ⭐ 핵심 · 🎬 애니메이션 · 🔬 로우레벨 · 🧪 Preview 기능 — 그림에서 노란 칸은 ⭐ 핵심 노트, 초록 칸은 써진 노트예요. 아직 쓰지 않은 노트는 링크 없이 글자로만 보여요.

```mermaid
flowchart TB
    subgraph R0[" "]
        direction LR
        N12_01["12-01<br>I/O의 기초"] --> N12_02["12-02<br>바이트 스트림"] --> N12_03["12-03<br>문자 스트림과 인코딩"] --> N12_04["12-04<br>데코레이터로 읽는 I/O 클래스"] --> N12_05["12-05<br>File에서 Path·Files로"] --> N12_06["12-06<br>파일 다루기 실전"]
    end
    subgraph R1[" "]
        direction LR
        N12_07["12-07<br>직렬화"] --> N12_08["12-08<br>NIO 핵심: Buffer와 Channel"] --> N12_09["12-09<br>메모리 맵 파일과 제로 카피"] --> N12_10["12-10<br>논블로킹 I/O와 Selector"] --> N12_11["12-11<br>I/O 모델 총정리"] --> N12_12["12-12<br>WatchService·압축·Properties·리소스 로딩"]
    end
    subgraph R2[" "]
        direction LR
        N12_13["12-13<br>콘솔과 프로세스"]
    end
    R0 --> R1
    R1 --> R2
    classDef star fill:#FFF3BF,stroke:#F59F00,color:#1F2328
    classDef done fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    classDef base fill:#FFFFFF,stroke:#D6D2C8,color:#1F2328
    style R0 fill:none,stroke:none
    style R1 fill:none,stroke:none
    style R2 fill:none,stroke:none
    class N12_01 done
    class N12_02 done
    class N12_03 done
    class N12_04 done
    class N12_05 done
    class N12_06 done
    class N12_07 done
    class N12_08 done
    class N12_09 done
    class N12_10 done
    class N12_11 done
    class N12_12 done
    class N12_13 done
```

| ID | 노트 | 무엇을 배우나 | 표시 | 상태 |
|---|---|---|---|---|
| `12-01` | [[12-01_IO의_기초\|I/O의 기초]] | 시스템 콜, 커널 버퍼, 블로킹 | 🎬 | 🔍 검토 중 |
| `12-02` | [[12-02_바이트_스트림\|바이트 스트림]] | InputStream·OutputStream |  | 🔍 검토 중 |
| `12-03` | [[12-03_문자_스트림과_인코딩\|문자 스트림과 인코딩]] | Reader·Writer, 기본 UTF-8(18) | ⭐ | 🔍 검토 중 |
| `12-04` | [[12-04_데코레이터로_읽는_IO_클래스\|데코레이터로 읽는 I/O 클래스]] | Buffered·Data·Object 스트림 조합 | 🎬 | 🔍 검토 중 |
| `12-05` | [[12-05_File에서_Path·Files로\|File에서 Path·Files로]] | NIO.2(7) |  | 🔍 검토 중 |
| `12-06` | [[12-06_파일_다루기_실전\|파일 다루기 실전]] | 대용량 파일, 디렉터리 순회, 원자적 이동 |  | 🔍 검토 중 |
| `12-07` | [[12-07_직렬화\|직렬화]] | Serializable, `serialVersionUID`, `transient`, 보안 위험과 대안 | ⭐ | 🔍 검토 중 |
| `12-08` | [[12-08_NIO_핵심_Buffer와_Channel\|NIO 핵심: Buffer와 Channel]] | `flip`, 다이렉트 버퍼 | 🎬 | 🔍 검토 중 |
| `12-09` | [[12-09_메모리_맵_파일과_제로_카피\|메모리 맵 파일과 제로 카피]] | mmap, `transferTo` | 🎬🔬 | 🔍 검토 중 |
| `12-10` | [[12-10_논블로킹_IO와_Selector\|논블로킹 I/O와 Selector]] | epoll·kqueue, 리액터 패턴 | ⭐🎬 | 🔍 검토 중 |
| `12-11` | [[12-11_IO_모델_총정리\|I/O 모델 총정리]] | 동기/비동기 × 블로킹/논블로킹, AIO | ⭐🎬 | 🔍 검토 중 |
| `12-12` | [[12-12_WatchService·압축·Properties·리소스_로딩\|WatchService·압축·Properties·리소스 로딩]] | I/O 실전 도구 상자 |  | 🔍 검토 중 |
| `12-13` | [[12-13_콘솔과_프로세스\|콘솔과 프로세스]] | 표준 스트림, `IO` 클래스(25), ProcessBuilder·ProcessHandle |  | 🔍 검토 중 |

## 🧩 파트 종합 문제

여러 노트를 엮어야 풀 수 있는 문제예요. 답을 펼치기 전에 어느 노트의 개념을 쓸지 먼저 떠올려 보세요. 모든 정답은 JDK 25에서 실행해 확인했어요.

> [!example]- 🧩 종합 1: 여섯 값은? (12-02 · 12-03 · 12-04)
> ```java
> byte[] data = "가A".getBytes(StandardCharsets.UTF_8);
> int b = new ByteArrayInputStream(data).read();
> int c = new InputStreamReader(new ByteArrayInputStream(data), StandardCharsets.UTF_8).read();
> short s = new DataInputStream(new ByteArrayInputStream(data)).readShort();
> System.out.println(b + " " + (byte) b + " " + c + " " + (char) c + " " + data.length + " " + s);
> ```
> **정답**: `234 -22 44032 가 4 -5456`
> **해설**: "가"는 UTF-8로 `EA B0 80` 세 바이트, "A"는 `41` 한 바이트라 길이 4예요(12-03). 바이트 스트림의 `read()`는 첫 바이트 `EA`를 0~255의 `int` 234로 돌려주고, 이를 `byte`로 바꾸면 부호가 붙어 -22예요(12-02의 부호 함정). 문자 스트림은 세 바이트를 모아 **글자 하나** '가'(코드 포인트 44032)를 돌려줘요(12-03). `DataInputStream`을 겹치면 같은 바이트를 "빅 엔디언 `short`"로 읽어 `EA B0` = 0xEAB0 = -5456이 돼요(12-04). 같은 바이트도 어떤 스트림으로 감싸 읽느냐에 따라 전혀 다른 값이에요.

> [!example]- 🧩 종합 2: 출력은? (12-05 · 12-12 · 12-06)
> ```java
> Path target = Path.of("/srv/upload/out");
> for (String n : new String[]{"a/b.txt", "../x.txt", "a/../../out/c.txt", "a/../../outside/d.txt"})
>     System.out.print(target.resolve(n).normalize().startsWith(target) + " ");
> System.out.println(target.relativize(target.resolve("../x.txt").normalize())
>         + " " + Path.of("/srv/upload/outside").startsWith("/srv/upload/out"));
> ```
> **정답**: `true false true false ../x.txt false`
> **해설**: Zip Slip 검사(12-12)를 여러 이름에 돌린 거예요. `resolve` 뒤 `normalize`로 `..`를 접으면(12-05) `a/b.txt`는 `out` 안, `../x.txt`는 `out` 밖, `a/../../out/c.txt`는 돌고 돌아 다시 `out` 안이에요. 네 번째 `/srv/upload/outside/d.txt`가 핵심이에요. **문자열**로 `startsWith("/srv/upload/out")`을 했다면 `true`가 나와 뚫렸겠지만, `Path.startsWith`는 이름 **요소 단위**로 비교해 `outside` ≠ `out`이라 `false`예요. 마지막 줄이 그걸 따로 보여 줘요. 업로드·압축 풀기·파일 내려받기처럼 바깥에서 온 이름으로 경로를 만들 때는(12-06) 꼭 `Path`로 정규화한 뒤 `Path.startsWith`로 검사하세요.

> [!example]- 🧩 종합 3: 출력은? (12-08 · 12-10)
> ```java
> ByteBuffer buf = ByteBuffer.allocate(8);
> buf.put("hello".getBytes());
> buf.flip();
> buf.get(new byte[2]);                 // 2바이트만 보냈다고 치면(부분 쓰기)
> buf.compact();
> System.out.print(buf.position() + " " + buf.limit() + " ");
> buf.put("!!!".getBytes());
> buf.flip();
> System.out.println(new String(buf.array(), 0, buf.limit()) + " " + buf.remaining());
> ```
> **정답**: `3 8 llo!!! 6`
> **해설**: 12-10 에코 서버의 "일부만 써졌을 때" 처리를 손으로 따라간 거예요. `flip`으로 읽기 모드(`position` 0, `limit` 5)가 된 뒤 2바이트를 꺼냈어요. `compact()`는 아직 안 나간 `llo`를 버퍼 앞으로 옮기고, 그 **뒤부터** 다시 채우도록 `position` 3, `limit` 8(용량)로 쓰기 모드를 만들어요(12-08). 여기에 새로 받은 `!!!`를 이어 붙이고 `flip`하면 `llo!!!` 6바이트가 보낼 차례예요. `clear()`를 썼다면 `llo`가 덮어써져 데이터가 사라졌을 거예요. 못 보낸 데이터가 남는 동안 `OP_WRITE`를 켜 두는 이유가 이 남은 바이트예요(12-10).

> [!example]- 🧩 종합 4: 다섯 값은? (12-07 · 12-04 · 12-12)
> ```java
> record Point(int x, int y) implements Serializable {}
> static class Box implements Serializable { Point p = new Point(1, 2); transient int cache = 99; Point same = p; }
>
> ByteArrayOutputStream bos = new ByteArrayOutputStream();
> try (ObjectOutputStream out = new ObjectOutputStream(new GZIPOutputStream(bos))) { out.writeObject(new Box()); }
> Box b;
> try (ObjectInputStream in = new ObjectInputStream(new GZIPInputStream(new ByteArrayInputStream(bos.toByteArray())))) {
>     b = (Box) in.readObject();
> }
> byte[] raw = bos.toByteArray();
> System.out.println(b.p + " " + b.cache + " " + (b.p == b.same) + " " + (raw[0] & 0xff) + " " + (raw[1] & 0xff));
> ```
> **정답**: `Point[x=1, y=2] 0 true 31 139`
> **해설**: `Point`는 레코드라 정식 생성자를 거쳐 복원돼요(12-07). `cache`는 `transient`라 저장되지 않았고, 역직렬화는 `Box`의 생성자와 필드 초기화(`= 99`)를 **실행하지 않으니** 기본값 0이에요(12-07). `p`와 `same`은 같은 객체를 가리켰고, 직렬화는 같은 객체를 두 번 쓰지 않고 "앞의 그것"이라는 역참조로 써서 복원 뒤에도 `==`가 `true`예요(12-07). 바깥 바이트의 첫 두 바이트는 직렬화의 `AC ED`가 아니라 GZIP 머리말 `1F 8B`(31, 139)예요. 데코레이터는 바깥쪽에서 안쪽으로 감싸니(12-04) `ObjectOutputStream`이 만든 바이트가 `GZIPOutputStream`에서 압축된 뒤 `bos`에 들어갔어요(12-12). `try`가 `ObjectOutputStream`을 닫으면서 GZIP 꼬리말까지 써 줘서 온전한 파일이 됐어요.

> [!example]- 🧩 종합 5: 네 값은? (12-13 · 12-01 · 12-02)
> ```java
> Process p = new ProcessBuilder("sh", "-c", "head -c 200000 /dev/zero; echo done >&2")
>         .redirectError(ProcessBuilder.Redirect.DISCARD).start();
> boolean early = p.waitFor(1, TimeUnit.SECONDS);
> long n = p.getInputStream().transferTo(OutputStream.nullOutputStream());
> System.out.println(early + " " + n + " " + p.waitFor() + " " + p.isAlive());
> ```
> **정답**: `false 200000 0 false`
> **해설**: 자식은 표준 출력으로 20만 바이트를 쓰려 하지만, 부모가 아직 안 읽으니 파이프(리눅스 64 KiB)가 차는 순간 `write`에서 **블로킹**돼요(12-01·12-13). 그래서 1초를 기다려도 끝나지 않아 `early`는 `false`예요. 오류 출력은 `DISCARD`로 버렸으니 `done`이 막을 일은 없어요. 부모가 `transferTo`로 읽기 시작하자(12-02) 자식이 다시 움직여 20만 바이트를 모두 보냈고, 정상 종료해 종료 코드 0, 이후 `isAlive()`는 `false`예요. 타임아웃이 없는 `waitFor()`를 먼저 불렀다면 영원히 멈췄을 거예요.
