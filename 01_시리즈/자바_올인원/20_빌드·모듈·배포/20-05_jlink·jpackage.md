---
id: "20-05"
title: jlink·jpackage
part: "[[20-00_빌드·모듈·배포_지도]]"
level: 3
since: "9"
checked_jdk: 25
status: review
prereq: ["[[20-03_모듈_시스템_JPMS]]", "[[20-04_모듈_마이그레이션]]", "[[17-07_시작_시간_최적화]]"]
aliases: [jlink, jpackage, 맞춤 런타임, custom runtime image, 런타임 이미지, --add-modules, --strip-debug, --compress, --include-locales, --launcher, --add-options, --generate-cds-archive, --bind-services, --suggest-providers, jdk.localedata, jdk.charsets, MS949, CP949, 설치 파일, app-image, deb, rpm, msi, dmg, JRE 없는 배포, JEP 282, JEP 392, JEP 493]
tags: [java/build, java/module, level/3]
---

# 20-05. jlink·jpackage — 내 앱만을 위한 자바와 설치 파일

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(20-03·20-04) JDK가 모듈 69개로 나뉘어 있고, `jdeps`가 앱에 필요한 모듈 목록을 뽑아 준다는 걸 봤어요.
> **이 노트**에서는 그 목록으로 **맞춤 런타임**을 만들어요. 381 MB짜리 JDK에서 `java.base`만 담자 54 MB, 압축하면 41 MB가 됐어요. 그런데 그 런타임에서 클래스 경로 앱을 돌리자 `java.sql`이 없어 `NoClassDefFoundError`가 났어요. `jdeps`로 고친 런타임에서는 잘 돌았는데, 한국어 요일이 `Thu`로 나오고 윈도 한글 파일(MS949)을 못 읽었어요. 서비스로만 쓰이는 모듈(`jdk.localedata`·`jdk.charsets`)은 `jdeps`가 못 보거든요. CDS를 함께 구운 런타임은 시작이 91 → 61 ms였어요. `jpackage`는 0.4초 만에 실행 파일이 든 앱 폴더를 만들었고, `deb` 패키지는 `fakeroot`가 없어 실패했어요.
> **다음**은 빌드 자체를 맡는 도구, Maven이에요: [[20-06_Maven_핵심|20-06 Maven 핵심]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`jlink`는 JDK의 모듈 중 앱이 쓰는 것만 골라 그 앱 전용 자바 런타임(폴더)을 만드는 도구이고, `jpackage`는 그 런타임과 앱 JAR을 묶어 실행 파일·설치 파일(`deb`·`rpm`·`msi`·`dmg`)을 만드는 도구예요. 사용자 PC나 서버에 자바를 따로 설치하지 않아도 되고, 크기와 공격 면이 줄어요. 대신 리플렉션·서비스로만 쓰이는 모듈은 직접 챙겨야 해요.**

> [!tip] 🏭 자바 공장 비유 — 이동식 미니 공장
> JDK는 **모든 설비를 갖춘 본사 공장**이에요. 내 제품 하나를 만들려고 본사를 통째로 옮길 필요는 없죠.
> - `jlink`는 내 제품에 필요한 설비만 실은 **이동식 미니 공장**을 꾸려요. 용접기(`java.sql`)가 필요하면 싣고, 도장 설비(`java.desktop`)는 두고 가요.
> - `jpackage`는 그 미니 공장과 제품 설계도(JAR)를 **컨테이너 하나에 포장**해요. 받는 쪽은 열기만 하면 돼요.
>
> **비유가 깨지는 지점**: 미니 공장 목록은 설계도에 **이름이 적힌 설비**로만 짜여요(`jdeps`). 그런데 한국어 안내문 인쇄기(`jdk.localedata`)나 옛 윈도 문서 해독기(`jdk.charsets`)는 설계도에 이름 없이 "있으면 쓰는" 설비라 목록에서 빠져요. 공장은 멈추지 않고, 대신 **조용히 영어 안내문을 찍어요**(실측 `Thu`).

## 2. 얼마나 작아지나

```bash
jlink --add-modules java.base --strip-debug --no-header-files --no-man-pages --output rt-base-strip
```

```text
JDK 전체(java-25-openjdk-amd64) 380.8 MB · lib/modules 137.8 MB · jmods/ 85.5 MB
base             모듈  1개 · 전체 58.9 MB · lib/modules 28.7 MB · jlink 2385 ms  [java.base]
base-strip       모듈  1개 · 전체 54.2 MB · lib/modules 24.4 MB · jlink 3596 ms  [+ --strip-debug --no-header-files --no-man-pages]
base-strip-zip9  모듈  1개 · 전체 41.0 MB · lib/modules 11.3 MB · jlink 4367 ms  [+ --compress=zip-9]
web              모듈  7개 · 전체 66.9 MB · lib/modules 36.9 MB  [java.base,java.sql,java.net.http,jdk.httpserver,java.logging + 줄이기]
se               모듈 21개 · 전체 92.8 MB · lib/modules 60.0 MB  [java.se + 줄이기]

rt-base-strip에서 큰 파일: lib/server/libjvm.so 27.9 MB · lib/modules 24.4 MB · 나머지는 모두 0.3 MB 이하
```

- **JDK 전체의 7분의 1**(54 MB)로 `java.base`만 도는 런타임이 됐어요. JDK에는 `javac`·`jshell` 같은 개발 도구, 모든 모듈, 그리고 `jlink`의 재료인 `jmods/`(85.5 MB)까지 들어 있어요.
- 맞춤 런타임의 바닥은 **JVM 자체(`libjvm.so` 27.9 MB)와** **`lib/modules`**(모듈들의 클래스·리소스를 담은 이미지 파일)예요. 모듈을 줄이면 `lib/modules`가 줄고, JVM은 거의 그대로예요.
- `--strip-debug`는 클래스 파일의 줄 번호·지역 변수 표 같은 디버그 정보를 지워요(스택 트레이스의 줄 번호도 사라져요). `--compress=zip-9`는 `lib/modules`를 압축해 절반 이하로 줄였지만, 클래스를 읽을 때마다 풀어야 해서 시작이 조금 느려졌어요(`-Xshare:off`로 Hello 7번: 압축 없음 76\~102 ms, `zip-9` 85\~121 ms).
- `java.se`(자바 SE 표준 API 전체, 21개 모듈)도 93 MB예요. "표준만 쓰는 서버 앱용 JRE"를 만든다면 이 정도가 상한이에요.

**핵심 정리** — `jlink`로 JDK 381 MB → `java.base`만 54 MB(압축 41 MB)가 됐어요(실측). 바닥은 JVM(`libjvm.so` 28 MB)과 `lib/modules`이고, 압축은 크기와 시작 속도를 맞바꿔요.

## 3. 무엇을 넣어야 하나 — `jdeps`와 그 빈틈

**빠진 모듈은 실행 중에 터져요.**

```text
$ rt-base/bin/java -cp report.jar app.Report
  시작 · 런타임 모듈 1개
  Exception in thread "main" java.lang.NoClassDefFoundError: java/sql/Timestamp
jdeps --print-module-deps report.jar → java.base,java.sql
$ rt-report/bin/java -cp report.jar app.Report  (rt-report = 65.1 MB)
  시작 · 런타임 모듈 5개
  java.sql.Timestamp → 2026-10-29 09:00:00.0
  java.util.logging → app
```

- 앱은 **클래스 경로**에 그대로 두고 런타임만 줄였어요. 앱을 모듈로 바꾸지 않아도 `jlink`의 이득을 얻는, 실무에서 가장 흔한 방식이에요(20-03 실무 노트).
- `jdeps --print-module-deps`가 `java.base,java.sql`을 줬고, `jlink`가 `java.sql`이 `requires transitive`하는 `java.logging`·`java.xml`·`java.transaction.xa`까지 따라 넣어 모듈 5개가 됐어요. 앱이 쓰는 `java.util.logging`도 그 덕에 들어왔어요.

**`jdeps`가 못 보는 의존성**이 진짜 함정이에요.

```text
jdeps --print-module-deps → java.base           (한국어 날짜·MS949 앱)
$ JDK 전체
  날짜: 2026년 10월 29일 목요일 오전
  MS949 바이트 → 한글 · EUC-KR 지원? true · 문자 집합 173개 · 로캘 1158개
$ rt-base (java.base만)
  날짜: 2026년 10월 29일 Thu AM
  MS949 바이트 → UnsupportedCharsetException: MS949 · EUC-KR 지원? true · 문자 집합 60개 · 로캘 5개
$ rt-ko (+jdk.localedata --include-locales ko,en +jdk.charsets) = 56.8 MB
  날짜: 2026년 10월 29일 목요일 오전
  MS949 바이트 → 한글 · EUC-KR 지원? true · 문자 집합 173개 · 로캘 127개
```

- 앱 코드는 `Locale.KOREAN`과 `Charset.forName("MS949")`만 써요. 둘 다 `java.base`의 API라서 `jdeps`는 `java.base`면 된다고 했어요.
- 하지만 한국어 요일·오전/오후 같은 **로캘 데이터**는 `jdk.localedata` 모듈이, 윈도 한글(MS949/CP949) 같은 **확장 문자 집합**은 `jdk.charsets` 모듈이 **서비스 공급자**로 제공해요(19-09). 코드가 그 모듈을 이름으로 부르지 않으니 `jdeps`가 못 봐요.
- 없으면 **예외 없이 조용히** 기본값으로 돌아가요. 요일이 `Thu`, 오전이 `AM`이 됐어요. 문자 집합은 다행히 `UnsupportedCharsetException`으로 드러났지만, `Charset.isSupported`로 확인하고 다른 길로 가는 코드라면 조용히 깨진 글자가 나와요. EUC-KR은 `java.base`에 있었고 MS949는 없었다는 점도 실측으로만 알 수 있었어요.
- `--include-locales ko,en`으로 필요한 로캘만 넣으면 `jdk.localedata` 전체(수십 MB)를 넣지 않아도 돼요. 이 런타임은 56.8 MB였어요. `jlink --suggest-providers 서비스`가 어느 모듈이 그 서비스를 제공하는지 알려 줘요.

**"그럼 서비스 공급자를 전부 넣어 줘"도 있어요.** `--bind-services`예요. 고른 모듈이 쓰는(`uses`) 서비스의 공급자 모듈을 찾아 넣고, 그 모듈이 쓰는 서비스까지 따라가요. 빠뜨릴 걱정은 없지만 결과가 커요.

```text
jlink --add-modules java.base …                                  모듈  1개 ·  54.4 MB
jlink --add-modules java.base,jdk.localedata,jdk.charsets …      모듈  3개 ·  56.9 MB   (--include-locales ko,en)
jlink --add-modules java.base --bind-services …                  모듈 44개 · 155.7 MB   (모두 줄이기 옵션 포함)

$ jlink --suggest-providers java.nio.charset.spi.CharsetProvider
  jdk.charsets provides java.nio.charset.spi.CharsetProvider used by java.base
```

`java.base` 하나만 골랐는데 `javac`가 든 `jdk.compiler`, `jdk.jshell`, 화면용 `java.desktop`까지 44개가 딸려 왔어요. `java.base`가 도구를 찾는 서비스(`ToolProvider`)를 쓰고, 그 도구들이 또 다른 서비스를 쓰기 때문이에요.

그래서 `--bind-services`는 최종 런타임보다 **진단에** 어울려요. 줄인 런타임에서만 기능이 안 되면 이걸로 한 번 만들어 보세요. 되면 "서비스 모듈이 빠졌다"는 뜻이니, `--suggest-providers`로 그 모듈만 찾아 넣으면 돼요.

**자주 빠뜨리는 모듈**: `jdk.localedata`(영어 외 로캘), `jdk.charsets`(MS949 등), `jdk.crypto.cryptoki`(PKCS#11), `jdk.zipfs`(`jar:` 파일 시스템), `jdk.naming.dns`(JNDI DNS), `jdk.management.agent`(원격 JMX, 18-09), `jdk.jfr`(JFR, 18-05), `jdk.jcmd`·`jdk.jdwp.agent`(운영 진단·디버깅).

**핵심 정리** — 클래스 경로 앱도 `jdeps --print-module-deps`로 런타임을 줄일 수 있어요(실측). 하지만 로캘·문자 집합처럼 **서비스로만 쓰이는 모듈**은 `jdeps`가 못 봐서, 빠지면 한국어 요일이 `Thu`가 되는 식으로 조용히 바뀌어요(실측). `--bind-services`는 전부 넣어 주지만 44개·156 MB라 진단용이에요(실측). 테스트를 맞춤 런타임에서 돌려야 해요.

## 4. 모듈 앱과 런처, 그리고 거부되는 것

```bash
jlink --module-path mods/out --add-modules shop.app --launcher shop=shop.app/shop.app.Main \
      --add-options=-Dstdout.encoding=UTF-8 --strip-debug --no-header-files --no-man-pages --output rt-shop
```

```text
rt-shop/bin: [java, keytool, shop] · 크기 55.6 MB
rt-shop/bin/shop 내용(일부): [JLINK_VM_OPTIONS=, $DIR/java $JLINK_VM_OPTIONS -m shop.app/shop.app.Main "$@"]
$ rt-shop/bin/shop
  shop.app 실행 · 모듈 shop.app · java.home rt-shop · 모듈 수 3
rt-shop/release: [JAVA_VERSION="25.0.4.1", MODULES="java.base java.net.http shop.app"]
자동 모듈(acme.util)을 jlink에 넣으면 → 종료 코드 1 · Error: automatic module cannot be used with jlink: acme.util from file://work/automp/acme-util-1.0.jar
```

- **앱이 모듈이면 앱까지 런타임에 넣을 수 있어요.** `--launcher 이름=모듈/메인클래스`가 `bin/shop` 스크립트를 만들어 `-m shop.app/…`로 실행해요. 사용자는 `bin/shop`만 치면 돼요.
- `--add-options`는 JVM 옵션을 런타임 **안에 구워 넣어요**(런처 스크립트가 아니라 `lib/modules` 안). 그래서 런처의 `JLINK_VM_OPTIONS`는 비어 있는데도 UTF-8 출력이 적용됐어요. 운영 환경마다 다르게 줄 옵션(힙 크기)은 굽지 말고 `JAVA_TOOL_OPTIONS`나 런처 인자로 주세요.
- `release` 파일에 이 런타임의 버전과 **모듈 목록**이 적혀요. 보안 점검(이 런타임에 어떤 모듈이 있나)과 지원 문의에 써요.
- **자동 모듈은 거부돼요.** `jlink`는 `module-info`로 의존성이 확정된 모듈만 연결해요. 그래서 라이브러리 중 하나라도 진짜 모듈이 아니면 "앱 전체를 런타임에 넣기"는 못 하고, 앱은 클래스 경로에 두고 JDK 모듈만 `jlink`하는 3절 방식으로 가요.

**핵심 정리** — 모듈 앱은 `--launcher`로 실행 스크립트까지 든 런타임이 되고(실측), `--add-options`로 JVM 옵션을 구울 수 있어요. 자동 모듈은 `jlink`가 거부해서(실측) 대부분의 앱은 클래스 경로 + 줄인 JDK 런타임 방식을 써요.

## 5. 시작 시간과 CDS

```text
Hello 한 줄, 7번 중 가운데 값
JDK 전체                           61 ms (범위 48~66)
JDK 전체 -Xshare:off              105 ms (범위 89~134)
rt-base (CDS 없음)                 91 ms (범위 73~113)
rt-base + --generate-cds-archive   61 ms (범위 57~70)
lib/server/classes.jsa: JDK 14.9 MB · rt-base-strip 없음 · rt-base-cds 13.4 MB
jlink --generate-cds-archive: 경고 80줄(예: Preload Warning: Cannot find java/util/logging/Handler) · 마지막 줄 "Created CDS archive successfully"
```

- 맞춤 런타임이 오히려 **느렸어요**(61 → 91 ms). JDK에 들어 있던 **기본 CDS 아카이브**(`classes.jsa`, 미리 파싱해 둔 핵심 클래스들, 17-07)가 `jlink` 결과물엔 없었거든요. `-Xshare:off`로 끈 JDK(105 ms)와 비슷한 상태예요.
- `--generate-cds-archive`를 주자 런타임 안에 CDS를 구워 넣어 61 ms로 돌아왔어요. 이때 JDK의 기본 클래스 목록에 있는 `java.util.logging` 클래스들이 `java.base`만 든 런타임엔 없어서 경고가 80줄 찍혔지만, 아카이브는 정상으로 만들어졌어요.
- 앱 클래스까지 미리 담고 싶으면 앱용 CDS·AOT 캐시를 따로 만들어요(JDK 24+의 `-XX:AOTCacheOutput`, 17-07, 20-10).

**핵심 정리** — `jlink` 런타임엔 기본 CDS가 없어 시작이 느려질 수 있어요(실측 61 → 91 ms). `--generate-cds-archive`로 되찾아요(실측 61 ms).

## 6. `jpackage` — 설치 파일로 포장하기

```bash
jpackage --type app-image --name report --input input --main-jar report.jar --main-class app.Report \
         --runtime-image rt-report --dest pkg --java-options -Dstdout.encoding=UTF-8
```

```text
app-image 399 ms
pkg/report/ (2단계): [bin, bin/report, lib, lib/app, lib/libapplauncher.so, lib/report.png, lib/runtime]
크기 65.4 MB · lib/app/report.cfg: [[Application], app.classpath=$APPDIR/report.jar, app.mainclass=app.Report, [JavaOptions], java-options=-Djpackage.app-version=1.0, java-options=-Dstdout.encoding=UTF-8]
$ pkg/report/bin/report
  시작 · 런타임 모듈 5개
  java.sql.Timestamp → 2026-10-29 09:00:00.0
--type deb → 종료 코드 1 · Bundler DEB Bundle skipped because of a configuration problem: Can not find fakeroot. … Advice to fix: Please install required packages
```

- `--type app-image`는 어느 OS에서나 되는 기본형이에요. `bin/report`는 스크립트가 아니라 **네이티브 실행 파일**이고, `lib/app/report.cfg`에서 클래스 경로·메인 클래스·JVM 옵션을 읽어 `lib/runtime`(우리가 준 `rt-report`)으로 JVM을 띄워요. `--runtime-image`를 안 주면 `jpackage`가 알아서 `jlink`를 돌려요.
- **설치 파일**(`deb`·`rpm`·`msi`·`exe`·`dmg`·`pkg`)은 그 OS의 포장 도구를 빌려 만들어서, **그 OS에서만**, 그 도구가 있어야 돼요. 이 환경엔 `dpkg-deb`는 있었지만 `fakeroot`가 없어 `deb`가 실패했어요. 윈도는 WiX, 맥은 서명·공증 도구가 필요해요.
- 데스크톱 앱(사내 도구, 관리자 프로그램) 배포에 딱 맞고, 서버는 보통 `jpackage` 대신 컨테이너 이미지로 가요(20-10).

**핵심 정리** — `jpackage --type app-image`는 네이티브 실행 파일 + 설정 + 런타임이 든 앱 폴더를 만들고(실측 0.4초, 65 MB), 설치 파일은 각 OS의 포장 도구가 필요해요(실측 `fakeroot` 없음).

> [!example]- 🔮 예측해 보기: 사내 정산 서버를 `jlink`로 만든 60 MB 런타임에 올려 컨테이너 이미지를 줄였어요. 테스트는 모두 통과했는데, 운영에서 월말 정산 PDF의 날짜가 "2026년 10월 31일 Sat"로 찍혔고, 협력사가 보낸 CSV(윈도에서 저장)를 읽는 배치가 `UnsupportedCharsetException: MS949`로 멈췄어요. 왜일까요? (클릭해서 정답 확인)
> **정답**: 런타임 모듈 목록을 `jdeps --print-module-deps`로만 정했는데, 한국어 로캘 데이터(`jdk.localedata`)와 MS949 문자 집합(`jdk.charsets`)은 **서비스 공급자**라 `jdeps`가 못 봐요(3절 실측: `Thu AM`, `UnsupportedCharsetException: MS949`). 테스트는 개발자 PC의 **전체 JDK**로 돌아서 문제가 없었어요. `--add-modules …,jdk.localedata,jdk.charsets --include-locales ko,en`으로 런타임을 다시 만들고, 무엇보다 **CI 테스트를 운영과 같은 맞춤 런타임에서** 돌리게 바꿔요. 요일 같은 출력은 로캘 데이터가 없어도 예외가 아니라 기본값으로 바뀌니, "출력 문자열" 수준의 테스트가 있어야 잡혀요.
> **흔한 오해**: "`jdeps`가 말한 모듈이면 충분하다" — `jdeps`는 클래스 참조만 봐요. 서비스·리플렉션·`Class.forName`으로 쓰는 모듈은 빠져요(20-04 🔬).
> **더 생각해 보기**: 원격 JMX(`jdk.management.agent`), JFR(`jdk.jfr`), `jcmd`(`jdk.jcmd`)를 빼면 운영 중 진단 도구도 함께 사라져요(18장). 크기보다 진단 능력이 필요한 서버라면 진단 모듈은 넣어 두세요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `jlink --add-modules … --output 폴더` → 그 모듈만 든 런타임 · JDK 381 MB → `java.base` 54 MB → `zip-9` 41 MB(실측)
> 2. 줄이기 옵션: `--strip-debug`(줄 번호 사라짐)·`--no-header-files`·`--no-man-pages`·`--compress=zip-N`(작아지지만 시작 약간 느림, 실측)
> 3. 모듈 고르기: `jdeps --print-module-deps`(→ `requires transitive`까지 따라 넣음) · 앱은 클래스 경로에 두고 런타임만 줄이는 게 흔함(실측)
> 4. **서비스로만 쓰이는 모듈은 직접**: `jdk.localedata`(+`--include-locales ko,en`)·`jdk.charsets`(MS949) — 없으면 `Thu AM`처럼 조용히 바뀜(실측) · `--suggest-providers`
> 5. 모듈 앱: `--launcher 이름=모듈/메인` · `--add-options`로 JVM 옵션 굽기 · `release` 파일 · 자동 모듈은 거부(실측)
> 6. 맞춤 런타임엔 기본 CDS 없음 → 시작 61 → 91 ms → `--generate-cds-archive`로 61 ms(실측)
> 7. `jpackage --type app-image`(네이티브 실행 파일 + `.cfg` + 런타임, 실측 0.4초) · 설치 파일은 OS별 도구 필요(실측 `fakeroot` 없음)

## 8. ✅ 스스로 설명해 보기

- [ ] `jlink`가 무엇을 만들고 왜 작아지는지, 크기의 바닥이 무엇인지 설명할 수 있다
- [ ] 클래스 경로 앱으로 맞춤 런타임을 쓰는 방법과 모듈 고르는 순서를 말할 수 있다
- [ ] `jdeps`가 놓치는 모듈의 예와 증상, 대책을 말할 수 있다
- [ ] 맞춤 런타임에서 시작이 느려질 수 있는 이유와 해결법을 말할 수 있다
- [ ] `jpackage`의 `app-image`와 설치 파일의 차이를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `jlink`로 런타임을 줄이려면 앱이 반드시 이름 있는 모듈이어야 한다
> B. `jdeps --print-module-deps`가 알려 준 모듈만 넣으면 서비스 공급자 모듈이 빠질 수 있다
> C. `jlink`는 자동 모듈을 런타임에 넣을 수 없다
> D. `--compress=zip-9`는 런타임 크기를 줄이지만 클래스를 읽을 때 풀어야 한다
> E. `jpackage`는 리눅스에서 윈도용 `msi` 설치 파일도 만들 수 있다
> **정답**: B, C, D
> **해설**: 앱은 클래스 경로에 두고 JDK 모듈만 줄여도 돼요(A, 실측 `rt-report`). 설치 파일은 그 OS의 포장 도구가 필요해서 각 OS에서 만들어요(E).

> [!example]- 🧩 퀴즈 2: 전체 JDK 25로 실행했어요. 출력은? (클릭해서 정답 확인)
> ```java
> import java.nio.charset.StandardCharsets;
> import java.nio.file.*;
> import java.time.DayOfWeek;
> import java.time.format.TextStyle;
> import java.util.Locale;
> import java.util.spi.ToolProvider;
>
> public class Quiz {
>     public static void main(String[] args) throws Exception {
>         if (args.length > 0) {                                   // 자식 JVM에서 실행되는 부분
>             System.out.println(java.nio.charset.Charset.isSupported("MS949") + " "
>                     + ModuleLayer.boot().findModule("jdk.localedata").isPresent() + " "
>                     + DayOfWeek.THURSDAY.getDisplayName(TextStyle.FULL, Locale.KOREAN));
>             return;
>         }
>         Path rt = Files.createTempDirectory("rt").resolve("image");
>         ToolProvider.findFirst("jlink").orElseThrow().run(System.out, System.err, "--add-modules", "java.base", "--output", rt.toString());
>         String cp = System.getProperty("java.class.path");
>         for (Path java : new Path[] { Path.of(System.getProperty("java.home"), "bin", "java"), rt.resolve("bin/java") }) {
>             Process p = new ProcessBuilder(java.toString(), "-Dstdout.encoding=UTF-8", "-cp", cp, "Quiz", "child").redirectErrorStream(true).start();
>             new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
>                     .filter(l -> !l.startsWith("Picked up")).forEach(System.out::println);
>             p.waitFor();
>         }
>         try (var files = Files.walk(rt.getParent())) {           // 임시 런타임 지우기
>             files.sorted(java.util.Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
>         }
>     }
> }
> ```
> **정답**:
> ```text
> true true 목요일
> false false Thu
> ```
> **해설**: 같은 클래스를 두 런타임으로 실행했어요. 전체 JDK는 클래스 경로 앱을 위해 거의 모든 시스템 모듈을 올리고, 서비스 바인딩(19-09)으로 `jdk.localedata`·`jdk.charsets`도 들어와 MS949와 한국어 요일이 돼요. `java.base`만 든 런타임엔 두 모듈이 없어서 MS949는 지원하지 않고, 한국어 요일은 기본(루트) 로캘 데이터로 돌아가 `Thu`가 돼요. 예외는 하나도 없어요(3절). 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요(바깥 JVM에만 옵션을 줬어요).

> [!success] ➡️ 다음 노트
> [[20-06_Maven_핵심|20-06 Maven 핵심]] — 이런 빌드 단계를 매번 손으로 하지 않게, POM 하나로 의존성·컴파일·패키징을 정하는 도구예요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`jmods`와 `lib/modules`, 플러그인 파이프라인, 런타임 이미지의 구조) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/20-05/` (`JlinkLab.java` — ① 크기, ② 빠진 모듈과 `jdeps`, ③ 로캘·MS949, ④ 모듈 앱·런처·자동 모듈 거부, ⑤ 시작 시간·CDS, ⑥ `jpackage` / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/20-05
> java -Dstdout.encoding=UTF-8 JlinkLab.java        # work/에 런타임 여러 개(약 700 MB)를 만들어요 — 끝나면 지우세요
> cd work && rt-base/bin/java --list-modules && jimage list rt-base/lib/modules | head
> jlink --list-plugins | grep -- "--"                # 쓸 수 있는 플러그인
> jlink --add-modules java.base --bind-services --strip-debug --no-header-files --no-man-pages --output rt-bind
> rt-bind/bin/java --list-modules | wc -l            # java.base 하나를 골랐는데 몇 개가 들어왔나
> jlink --suggest-providers java.nio.charset.spi.CharsetProvider
> ```
> **변형 과제**
> 1. `--exclude-resources`·`--include-locales ko`만으로 `rt-ko`를 더 줄여 보고, 요일·오전 표시가 그대로인지 확인해 보세요.
> 2. `rt-report`에 `jdk.jfr`·`jdk.jcmd`를 더한 "진단 가능 런타임"을 만들고 크기가 얼마나 늘어나는지, `jcmd`로 붙을 수 있는지 보세요(18-02).
> 3. `--strip-debug` 유무로 런타임을 만들어 같은 예외의 스택 트레이스를 비교해 보세요(줄 번호가 `Unknown Source`로 바뀌는지).

### 🔬 내부 동작

#### `jmods`와 `lib/modules`

`jlink`의 재료는 JDK의 `jmods/*.jmod` 파일이에요. JMOD는 JAR과 비슷한 ZIP이지만 클래스뿐 아니라 **네이티브 라이브러리(`.so`), 실행 파일(`bin/`), 설정(`conf/`), 법적 고지**까지 섹션별로 담아요. 일반 모듈형 JAR은 클래스·리소스만 있어서, JDK 모듈은 JMOD로 배포돼요. `jlink`는 이 섹션들을 풀어 런타임 폴더에 배치하고, 모든 모듈의 클래스·리소스는 하나의 **`lib/modules`** 파일(jimage 형식)로 합쳐요. jimage는 이름으로 바로 찾을 수 있는 색인과 (선택적) 압축을 가진 읽기 전용 형식이라, JAR 수십 개를 여는 것보다 빨라요. JDK 24부터는 JMOD 없이 **이미 설치된 런타임에서** 링크하는 방식도 생겼어요(JEP 493). JDK를 빌드할 때 그 기능을 켜면 `jmods/`를 빼고 배포해 JDK 크기를 25% 정도 줄일 수 있어요. 이 노트의 우분투 패키지는 `jmods/`(85.5 MB)를 갖고 있어 기존 방식이었어요.

#### 플러그인 파이프라인

`jlink`는 모듈 그래프를 해석(20-03)한 뒤 **플러그인 사슬**을 통과시켜요. `--strip-debug`(클래스 파일 속성 지우기, 19-07의 변환과 같은 일), `--compress`, `--include-locales`(로캘 리소스 거르기), `--generate-cds-archive`(만든 런타임으로 자식 JVM을 띄워 CDS 덤프), `--add-options`(옵션 리소스 추가), `--system-modules`(모듈 기술자를 미리 클래스로 만들어 시작 시 해석 비용 줄이기) 같은 플러그인이 `lib/modules`의 리소스를 하나씩 고쳐요. `jlink --list-plugins`로 전체 목록을 볼 수 있어요. 실측의 CDS 경고 80줄은 `--generate-cds-archive`가 JDK의 기본 클래스 목록을 그대로 쓰면서, 이 런타임에 없는 `java.util.logging` 클래스들을 찾지 못해서 난 거예요.

#### 런타임 이미지의 구조

`bin/`(java·keytool·런처), `conf/`(보안 정책·`java.security`·로깅 설정), `lib/`(`modules`, `server/libjvm.so`, 네이티브 라이브러리, `security/cacerts`), `legal/`(라이선스), `release`(버전·모듈 목록)로 이뤄져요. JDK와 같은 구조라 `JAVA_HOME`으로 그대로 쓸 수 있어요. 보안 업데이트가 나오면 맞춤 런타임은 **다시 만들어야** 해요. 시스템 JDK를 업데이트해도 맞춤 런타임은 그대로라서, CI가 새 JDK로 런타임을 다시 굽는 절차가 필요해요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 9 | `jlink`, 모듈형 런타임 이미지, JMOD 형식 | JEP 282, 220 |
| 11 | 오라클이 별도 JRE 배포를 끝냄 — "JRE가 필요하면 `jlink`로 만들라" | |
| 14 | `jpackage` 인큐베이터 | JEP 343 |
| 16 | `jpackage` 정식 | JEP 392 |
| 17 | `jlink --generate-cds-archive` | |
| 21 | `--compress=zip-0`~`zip-9` 형식 | |
| 24 | JMOD 없이 런타임 링크(JDK 빌드 옵션) | JEP 493 |

### 🔁 다른 언어로 치면

- **.NET**: `PublishTrimmed`(쓰지 않는 코드 제거)와 자체 포함 배포(self-contained)가 `jlink`와 같은 목적이에요. 트리밍도 리플렉션으로 쓰는 코드를 놓치는 같은 문제가 있어서, 남길 대상을 표시하는 속성을 둬요.
- **Python**: PyInstaller·Nuitka가 인터프리터와 필요한 모듈을 묶어 실행 파일을 만들어요. 동적으로 `import`하는 모듈을 "숨은 import"로 직접 알려 줘야 하는 것까지 `jdeps`의 빈틈과 같아요.
- **Go·Rust**: 정적 링크된 단일 바이너리가 기본이라 런타임을 따로 들고 다닐 필요가 없어요. 자바에서 이에 가장 가까운 건 GraalVM 네이티브 이미지예요(17-08).

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`jlink`를 쓰려면 앱을 모듈로 바꿔야 한다"
> **사실**: 앱은 클래스 경로에 두고 JDK 모듈만 줄여도 돼요(실측 `rt-report`). 앱까지 넣으려면 모든 의존성이 진짜 모듈이어야 해요(자동 모듈 거부, 실측).

> [!bug] 🙅 흔한 오해: "필요한 모듈이 빠지면 바로 오류가 난다"
> **사실**: 클래스 참조는 `NoClassDefFoundError`로 드러나지만, 로캘 데이터 같은 서비스 모듈은 조용히 기본값으로 바뀌어요(실측 `Thu AM`).

> [!bug] 🙅 흔한 오해: "런타임이 작으면 시작도 빠르다"
> **사실**: 기본 CDS가 빠져 오히려 느렸어요(실측 61 → 91 ms). `--generate-cds-archive`가 필요해요.

### 🏭 20년차 실무 노트

- **맞춤 런타임의 모듈 목록은 코드처럼 관리하세요.** `jdeps` 결과 + 서비스 모듈 + 진단 모듈을 빌드 스크립트에 명시하고, 바꿀 때 이유를 남겨요. "왜 `jdk.charsets`가 들어 있지?"에 답할 수 있어야 누가 지우지 않아요.
- **CI는 운영과 같은 런타임으로 돌리세요.** 개발자 PC의 전체 JDK로 통과한 테스트는 맞춤 런타임의 빈틈을 못 잡아요. 컨테이너 기반 CI라면 운영 이미지 위에서 통합 테스트를 돌리는 게 가장 확실해요.
- **진단 능력을 크기와 맞바꾸지 마세요.** `jdk.jfr`·`jdk.jcmd`·`jdk.management`는 합쳐도 몇 MB예요. 장애 때 `jcmd`가 없어 스레드 덤프 하나 못 뜨는 것보다 훨씬 싸요(18장).
- **보안 업데이트 때 런타임을 다시 굽는 파이프라인을 두세요.** 맞춤 런타임은 OS 패키지 관리자의 JDK 업데이트를 받지 않아요. JDK 분기 업데이트(4·7·10·1월) 때 자동으로 다시 링크·배포되게 해 두세요.

> [!danger] 🔥 실무 사고 — 이미지를 줄였더니 HTTPS 호출만 실패했어요
> **증상**: JDK 17 시절, 컨테이너 이미지를 줄이려고 `jdeps`가 알려 준 모듈로 `jlink` 런타임을 만들었어요. 내부 API 호출은 다 됐는데, 외부 결제사 HTTPS 호출만 `javax.net.ssl.SSLHandshakeException: Received fatal alert: handshake_failure`로 실패했어요.
> **원인**: 결제사 서버는 타원 곡선 키 교환(ECDHE) 암호 조합만 허용했는데, 그 알고리즘을 제공하는 **보안 제공자 `SunEC`가 `jdk.crypto.ec` 모듈**에 있었어요. 보안 제공자는 서비스로 꽂히는 모듈이라(19-09) 코드가 `HttpClient`만 쓰면 `jdeps`는 `java.net.http`만 보고해요(3절과 같은 빈틈). 런타임에 EC가 없으니 양쪽이 합의할 암호 조합이 없어 핸드셰이크가 깨졌어요.
> **해결**: `--add-modules …,jdk.crypto.ec`로 다시 만들고, `-Djavax.net.debug=ssl:handshake`로 협상 과정을 확인했어요. 런타임 빌드 체크리스트에 `jlink --suggest-providers java.security.Provider`로 보안 제공자를 훑는 단계를 넣었어요. 참고로 JDK 22부터 `SunEC`가 `java.base`로 옮겨져서, JDK 25의 `jdk.crypto.ec`는 아무것도 담지 않은 빈 모듈이에요(`java -d jdk.crypto.ec` 실측). 같은 함정이 PKCS#11(`jdk.crypto.cryptoki`) 같은 다른 제공자에 남아 있어요.
> **교훈**: 맞춤 런타임에서 깨지는 건 대개 **이름으로 부르지 않는** 기능이에요. 서비스로 꽂히는 모듈 목록(`--suggest-providers`)을 런타임 설계 때 한 번은 훑어보세요.

### 🎤 면접 포인트

> [!question]- Q. `jlink`는 무엇이고, 쓸 때 주의할 점은?
> **답변 뼈대**: `jlink`는 자바 9 모듈 시스템 덕분에 생긴 도구로, JDK 모듈 중 앱이 필요한 것만 골라 그 앱 전용 런타임 이미지를 만듭니다. JDK 전체가 수백 MB라면 `java.base`만 든 런타임은 수십 MB가 되고, 컨테이너 이미지와 공격 면이 줄어듭니다. 앱이 모듈이면 앱까지 넣고 `--launcher`로 실행 스크립트를 만들 수 있지만, 의존성 중 자동 모듈이 있으면 안 되므로 실무에선 앱은 클래스 경로에 두고 JDK 모듈만 줄이는 방식이 흔합니다. 모듈 목록은 `jdeps --print-module-deps`로 뽑는데, 로캘 데이터·확장 문자 집합·보안 제공자처럼 서비스로만 쓰이는 모듈은 `jdeps`가 못 봐서 직접 추가해야 하고, 빠지면 예외 없이 동작이 바뀌기도 합니다. 또 기본 CDS 아카이브가 빠져 시작이 느려질 수 있어 `--generate-cds-archive`를 함께 쓰고, 보안 업데이트 때마다 다시 만들어야 합니다.
> **꼬리 질문** → "`jpackage`는 언제 쓰나요?" → 사용자 PC에 설치하는 데스크톱 앱처럼, 자바 설치 없이 실행 파일·설치 파일로 배포할 때입니다. 런타임과 앱을 묶은 앱 이미지를 만들고, OS별 포장 도구로 `msi`·`dmg`·`deb` 등을 만듭니다. 서버는 보통 컨테이너 이미지를 씁니다.

### 🔗 근거

- 실행 확인(2026-12-30, JDK 25.0.5.1): `--bind-services`(모듈 44개·155.7 MB)와 `--suggest-providers` 출력, 같은 옵션의 `java.base`만 54.4 MB·로캘과 문자 집합 추가 56.9 MB
- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64): `JlinkLab.java`(① JDK·`jmods`·런타임 다섯 가지의 크기·모듈 수·`jlink` 시간, 큰 파일 목록, 압축 유무 시작 시간, ② `NoClassDefFoundError`와 `jdeps` 결과·고친 런타임, ③ 세 런타임의 한국어 날짜·MS949·문자 집합 수·로캘 수·`--suggest-providers`, ④ 런처·`release`·자동 모듈 거부 문구, ⑤ 네 경우의 시작 시간 7번·`classes.jsa` 크기·CDS 경고 수, ⑥ `app-image` 구조·`.cfg`·실행·`deb` 실패 문구), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- `jlink`·`jpackage`·`jdeps`·`jimage` 도구 문서(JDK 25), JEP 220·282·343·392·493
