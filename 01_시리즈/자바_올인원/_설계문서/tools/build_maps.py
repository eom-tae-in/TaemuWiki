"""
홈 노트(00-00)와 파트 지도(NN-00) 29개를 notes.json + 실제 노트 파일 상태로부터 생성해요.
노트를 새로 쓰거나 status를 바꾼 뒤 다시 실행하면 진행 현황이 갱신돼요.
사용: python3 build_maps.py
"""
import json, re, pathlib, datetime

from escape_tilde import escape

ROOT = pathlib.Path(__file__).resolve().parents[2]
REG = json.loads((ROOT / "_설계문서" / "tools" / "notes.json").read_text(encoding="utf-8"))
NOTES, PARTS = REG["notes"], REG["parts"]

GOALS = {
    "01": (["컴퓨터가 프로그램을 실행하는 과정을 CPU·메모리 관점에서 설명할 수 있어요",
            "정수·실수·문자가 비트로 표현되는 방식과 그 한계(오버플로·오차)를 알아요",
            "프로세스·스레드·시간복잡도의 기본 감각을 갖춰요"],
           "자바의 '이상한 동작' 대부분(0.1 + 0.2, int 오버플로, 이모지 길이 2, 스레드 문제)은 자바가 아니라 컴퓨터 구조에서 와요. 여기서 바닥을 다져 두면 뒤에서 막히지 않아요."),
    "02": (["JDK·JRE·JVM을 구분하고 배포판과 LTS를 고를 수 있어요",
            "소스 코드가 실행되기까지의 전체 흐름(프로그램의 일생)을 그릴 수 있어요",
            "JDK 설치, JShell, IntelliJ, 디버거로 실습 환경을 갖춰요"],
           "문법보다 먼저 '자바가 어떻게 돌아가는 물건인지' 큰 그림을 머리에 넣어요. `02-08 자바 프로그램의 일생`은 이후 모든 파트의 지도예요."),
    "03": (["변수·타입·연산자·제어문·배열·메서드를 정확하게 쓸 수 있어요",
            "형변환·오버플로·값 전달 같은 함정을 이유와 함께 설명할 수 있어요",
            "코딩 테스트 수준의 코드를 막힘없이 짤 수 있어요"],
           "모든 자바 코드의 재료예요. 특히 `03-14 자바는 항상 값으로 전달한다`는 이후 객체·컬렉션·동시성을 이해하는 열쇠예요."),
    "04": (["클래스·객체·static·초기화 순서를 메모리 그림으로 설명할 수 있어요",
            "상속·다형성·인터페이스로 바뀌기 쉬운 설계를 할 수 있어요",
            "equals/hashCode 계약, 불변 객체, SOLID를 실무 기준으로 적용해요"],
           "자바는 객체지향 언어예요. 여기서 배우는 equals/hashCode는 컬렉션(10)의, 다형성은 JVM 메서드 호출(15-06)의 기초가 돼요."),
    "05": (["enum·record·sealed로 데이터를 정확하게 모델링할 수 있어요",
            "instanceof·switch·레코드 패턴 매칭을 자유롭게 써요",
            "'잘못된 상태를 만들 수 없는 타입'을 설계하는 데이터 지향 프로그래밍을 이해해요"],
           "모던 자바(16~25)의 가장 큰 흐름이에요. enum에서 시작해 패턴 매칭까지, 하나의 이야기로 이어져요."),
    "06": (["예외 계층과 checked/unchecked의 차이와 논쟁을 설명할 수 있어요",
            "try-with-resources, 예외 전파, 스택 트레이스 읽기를 익혀요",
            "실무 예외 처리 전략과 예외의 비용을 알아요"],
           "운영 장애는 결국 예외로 나타나요. 스택 트레이스를 읽고 예외를 설계할 줄 알아야 운영 코드를 맡을 수 있어요."),
    "07": (["String의 불변성·String Pool·내부 구조를 설명할 수 있어요",
            "오토박싱·Integer 캐시·BigDecimal의 함정을 피할 수 있어요",
            "자주 쓰는 java.lang·java.util 유틸을 정확하게 써요"],
           "하루에도 수백 번 쓰는 클래스들이에요. 실무 버그가 자주 나는 지점을 내부 동작으로 이해해요."),
    "08": (["UTC·시간대·오프셋·서머타임을 구분할 수 있어요",
            "상황에 맞는 java.time 타입을 고르고 계산·포맷할 수 있어요",
            "시간대 버그를 막는 저장·직렬화 전략을 세울 수 있어요"],
           "시간은 가장 쉬워 보이고 가장 자주 틀리는 영역이에요. 레거시 Date의 실수를 java.time이 어떻게 고쳤는지부터 봐요."),
    "09": (["제네릭 클래스·메서드·바운드를 직접 설계할 수 있어요",
            "와일드카드와 PECS로 유연한 API를 만들 수 있어요",
            "타입 소거와 그 한계, 우회법을 설명할 수 있어요"],
           "컬렉션(10)과 스트림(11)의 메서드 시그니처를 읽으려면 제네릭이 먼저예요."),
    "10": (["컬렉션 전체 지도를 그리고 상황에 맞는 자료구조를 고를 수 있어요",
            "ArrayList·HashMap·TreeMap 등의 내부 구조와 비용을 설명할 수 있어요",
            "불변 컬렉션·fail-fast·실무 함정을 피할 수 있어요"],
           "가장 많이 쓰고 면접에 가장 많이 나오는 영역이에요. 내부 구조를 알면 성능 문제를 미리 피할 수 있어요."),
    "11": (["람다·함수형 인터페이스·메서드 참조를 자유롭게 써요",
            "스트림 파이프라인의 지연 평가와 Collectors를 이해해요",
            "병렬 스트림·Optional을 언제 쓰고 언제 피할지 판단해요"],
           "자바 8 이후 코드의 절반은 람다와 스트림이에요. invokedynamic 같은 내부까지 보면 쓸 때와 피할 때를 판단할 수 있어요."),
    "12": (["바이트·문자 스트림과 인코딩으로 파일을 정확하게 다뤄요",
            "직렬화의 위험과 대안을 알아요",
            "NIO 버퍼·채널·셀렉터와 I/O 모델 네 가지를 설명할 수 있어요"],
           "파일·네트워크·DB는 결국 I/O예요. 블로킹/논블로킹을 이해해야 서버(22)와 가상 스레드(14)가 보여요."),
    "13": (["스레드 생명주기와 제어(인터럽트 규약 포함)를 익혀요",
            "경쟁 조건·synchronized·volatile·데드락을 원리로 설명할 수 있어요",
            "자바 메모리 모델(happens-before)로 코드의 안전성을 판단해요"],
           "동시성 버그는 재현이 어렵고 피해가 커요. 원리(JMM)를 알아야 도구(14)를 안전하게 쓸 수 있어요."),
    "14": (["ExecutorService·스레드 풀·CompletableFuture를 실무 수준으로 써요",
            "Lock·CAS·동시성 컬렉션의 내부 동작을 설명할 수 있어요",
            "가상 스레드·구조적 동시성·Scoped Values로 바뀐 판도를 이해해요"],
           "현대 서버 코드는 모두 동시성 위에서 돌아요. 가상 스레드(21) 이후 바뀐 선택 기준까지 정리해요."),
    "15": (["클래스 파일과 바이트코드를 읽을 수 있어요",
            "클래스 로딩과 런타임 데이터 영역을 그릴 수 있어요",
            "객체의 메모리 레이아웃과 생성 과정, invokedynamic을 이해해요"],
           "앞에서 배운 문법이 JVM 안에서 실제로 어떻게 실행되는지 확인하는 파트예요."),
    "16": (["도달 가능성과 세대별 GC 원리를 설명할 수 있어요",
            "G1·ZGC 등 GC를 고르고 기본 튜닝을 할 수 있어요",
            "메모리 누수와 OOM을 진단하고 힙 덤프를 분석할 수 있어요"],
           "운영 장애의 큰 몫이 메모리와 GC예요. 원리부터 진단 도구까지 한 번에 연결해요."),
    "17": (["JIT의 계층형 컴파일·최적화·탈최적화를 이해해요",
            "JMH로 성능을 올바르게 측정할 수 있어요",
            "시작 시간 최적화와 컨테이너 환경의 JVM 설정을 알아요"],
           "'자바는 느리다'는 오해를 넘어, 무엇이 왜 빠르고 느린지 측정과 원리로 말할 수 있게 돼요."),
    "18": (["jcmd·JFR·스레드 덤프로 증상을 진단할 수 있어요",
            "프로파일러와 플레임 그래프를 읽을 수 있어요",
            "CPU·메모리·지연·스레드 고갈 장애에 대응하는 순서를 알아요"],
           "원리를 알아도 도구가 없으면 운영 문제를 못 풀어요. 실제 장애 사례로 연습해요."),
    "19": (["리플렉션과 어노테이션을 안전하게 써요",
            "동적 프록시로 Spring AOP·@Transactional의 원리를 설명할 수 있어요",
            "바이트코드 조작·Java Agent·SPI가 어디에 쓰이는지 알아요"],
           "프레임워크가 '마법처럼' 동작하는 이유가 여기 있어요."),
    "20": (["JAR·클래스패스·모듈 시스템을 이해해요",
            "Maven·Gradle의 핵심과 의존성 충돌 해결을 알아요",
            "자바 애플리케이션을 컨테이너로 배포할 수 있어요"],
           "코드를 '돌아가는 제품'으로 만드는 단계예요. 의존성 지옥과 버전 호환 문제를 여기서 정리해요."),
    "21": (["로깅 구조를 이해하고 운영에 맞게 로그를 남겨요",
            "JUnit·Mockito·Testcontainers로 테스트를 설계해요",
            "커버리지·뮤테이션 테스트·정적 분석으로 품질을 지켜요"],
           "20년차의 코드는 '테스트로 증명된 코드'예요."),
    "22": (["TCP/UDP 소켓과 HttpClient를 써요",
            "논블로킹 서버와 Netty의 구조를 이해해요",
            "데이터 포맷과 원격 호출 방식을 비교할 수 있어요"],
           "서버 개발의 바탕이에요. I/O 모델(12)이 실제 서버에서 어떻게 쓰이는지 봐요."),
    "23": (["JDBC 구조와 PreparedStatement를 정확하게 써요",
            "트랜잭션과 격리 수준별 이상 현상을 설명할 수 있어요",
            "커넥션 풀과 ORM으로의 연결을 이해해요"],
           "대부분의 자바 서버는 DB와 이야기해요. ORM 아래에 있는 JDBC를 알아야 장애를 풀 수 있어요."),
    "24": (["시큐어 코딩 기본과 역직렬화 취약점(Log4Shell)을 이해해요",
            "해시·암호화·서명, 비밀번호 저장, TLS를 올바르게 써요",
            "최신 보안 API와 양자내성 암호의 흐름을 알아요"],
           "보안 사고는 한 번이면 끝이에요. 자바 생태계에서 실제로 터진 사례로 배워요."),
    "25": (["클린 코드와 이펙티브 자바의 원칙을 적용해요",
            "GoF 패턴을 JDK 예시와 모던 자바 문법으로 이해해요",
            "API 설계·리팩터링·아키텍처의 기본기를 갖춰요"],
           "언어를 아는 것과 좋은 코드를 쓰는 것은 다른 일이에요. 여기서 판단 기준을 세워요."),
    "26": (["서블릿과 Spring이 자바 기능을 어떻게 쓰는지 설명할 수 있어요",
            "리액티브와 가상 스레드를 비교해 선택할 수 있어요",
            "Kotlin 등 JVM 언어, GUI, Android와 자바의 관계를 알아요"],
           "자바 하나가 아니라 생태계 전체를 보는 눈을 길러요."),
    "27": (["1.0부터 27까지 버전별 핵심 변화를 말할 수 있어요",
            "Preview에서 정식까지의 기능 흐름과 제거된 기능을 알아요",
            "8 → 11 → 17 → 21 → 25 마이그레이션 계획을 세울 수 있어요"],
           "개념을 버전 축으로 다시 엮는 파트예요. 각 노트는 요약과 링크이고, 상세 설명은 기능의 집 노트에 있어요."),
    "28": (["프로덕션 체크리스트와 코드 리뷰 기준을 갖춰요",
            "주제별 면접 질문과 꼬리 질문에 답할 수 있어요",
            "트레이드오프로 판단하는 20년차의 사고방식을 익혀요"],
           "모든 파트를 실무와 면접의 언어로 다시 정리해요."),
    "99": (["용어·표·치트시트로 필요한 것을 빠르게 찾아요",
            "회독 체크표로 복습 주기를 관리해요"],
           "공부하다 막히면 언제든 돌아오는 곳이에요."),
}

TRACKS = [("🌱 A. 기초 다지기", ["00", "01", "02", "03"]), ("🧱 B. 객체지향", ["04", "05", "06"]),
          ("🧰 C. 핵심 API", ["07", "08", "09", "10", "11", "12"]), ("🧵 D. 동시성", ["13", "14"]),
          ("🔬 E. JVM 심층", ["15", "16", "17", "18", "19"]),
          ("🏭 F. 실무 엔지니어링", ["20", "21", "22", "23", "24", "25", "26"]),
          ("🕰️ G. 버전·커리어·부록", ["27", "28", "99"])]


def note_path(n):
    return ROOT / n["dir"] / f"{n['file']}.md" if n["dir"] else ROOT / f"{n['file']}.md"


def status(n):
    p = note_path(n)
    if not p.exists():
        return "todo"
    m = re.search(r"^status:\s*(\w+)", p.read_text(encoding="utf-8"), re.M)
    return m.group(1) if m else "draft"


ICON = {"done": "✅ 완료", "review": "🔍 검토 중", "draft": "✍️ 작성 중", "todo": "⏳ 예정"}


def marks(n):
    return "".join(s for s, k in (("⭐", "star"), ("🎬", "anim"), ("🔬", "deep"), ("🧪", "preview")) if n[k])


def ref(n):
    """써진 노트는 링크, 아직 없는 노트는 글자로 (빈 링크를 눌러 엉뚱한 곳에 빈 파일이 생기지 않게)"""
    return f"[[{n['file']}\\|{n['title']}]]" if status(n) != "todo" else n["title"]


def bar(done, total, width=10):
    k = round(width * done / total) if total else 0
    return "▓" * k + "░" * (width - k)


def map_name(pid):
    return f"{pid}-00_{PARTS[pid]['dir'][3:]}_지도"


def learn_desc(n):
    """'무엇을 배우나' 칸: 커리큘럼 설명이 있으면 그대로, 없고 노트가 써졌으면 노트 제목의 부제(— 뒤)를 써요"""
    if n["desc"].strip():
        return n["desc"]
    if status(n) == "todo":
        return ""
    m = re.search(r"^# [^\n]*? — (.+)$", note_path(n).read_text(encoding="utf-8"), re.M)
    return m.group(1).strip() if m else ""


def build_part(pid):
    p = PARTS[pid]
    ns = [n for n in NOTES if n["part"] == pid]
    goals, why = GOALS[pid]
    pids = [k for k in PARTS if k != "00"]
    i = pids.index(pid)
    prev_l = f"[[{map_name(pids[i - 1])}]]" if i > 0 else "[[00-00_자바_올인원_홈]]"
    next_l = f"[[{map_name(pids[i + 1])}]]" if i + 1 < len(pids) else "[[00-00_자바_올인원_홈]]"
    written = sum(status(n) != "todo" for n in ns)
    done = sum(status(n) == "done" for n in ns)
    all_written = written == len(ns)
    green = ("나머지는 초록 칸이에요." if all_written else
             "초록 칸은 써진 노트예요. 아직 쓰지 않은 노트는 링크 없이 글자로만 보여요.")

    # Mermaid: 6개씩 줄 바꿈
    lines = ["```mermaid", "flowchart TB"]
    rows = [ns[k:k + 6] for k in range(0, len(ns), 6)]
    for r, row in enumerate(rows):
        lines.append(f'    subgraph R{r}[" "]')
        lines.append("        direction LR")
        chain = " --> ".join(
            f'N{n["id"].replace("-", "_")}["{n["id"]}<br>{n["title"].replace(chr(34), "")}"]' for n in row)
        lines.append("        " + chain)
        lines.append("    end")
    for r in range(len(rows) - 1):
        lines.append(f"    R{r} --> R{r + 1}")
    lines += ["    classDef star fill:#FFF3BF,stroke:#F59F00,color:#1F2328",
              "    classDef done fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328",
              "    classDef base fill:#FFFFFF,stroke:#D6D2C8,color:#1F2328",
              ] + [f"    style R{r} fill:none,stroke:none" for r in range(len(rows))]
    for n in ns:
        # 다 써진 파트는 노란 칸으로 ⭐ 핵심을, 쓰는 중인 파트는 초록 칸으로 써진 노트를 보여 줘요
        if all_written:
            cls = "star" if n["star"] else "done"
        else:
            cls = "done" if status(n) in ("done", "review") else ("star" if n["star"] else "base")
        lines.append(f'    class N{n["id"].replace("-", "_")} {cls}')
    lines.append("```")

    table = ["| ID | 노트 | 무엇을 배우나 | 표시 | 상태 |", "|---|---|---|---|---|"]
    for n in ns:
        table.append(f"| `{n['id']}` | {ref(n)} | {learn_desc(n).replace('|', '·')} | {marks(n)} | {ICON[status(n)]} |")

    sub = f" — {p['subtitle']}" if p["subtitle"] else ""
    lv = p["levels"] or "—"
    return f"""---
id: "{pid}-00"
title: {p['name']} 지도
level: "{lv}"
status: map
tags: [java/map, moc]
---

# {pid}. {p['name']}{sub} — 지도

> [!abstract] 이 파트를 마치면
{chr(10).join('> - ' + g for g in goals)}
>
> **난이도** {lv} · **노트** {len(ns)}개 · **진행** {bar(written, len(ns))} {written}/{len(ns)} (완료 {done})

## 왜 이 파트가 필요할까

{why}

⬅️ 이전 파트: {prev_l} · ➡️ 다음 파트: {next_l} · 🏠 [[00-00_자바_올인원_홈]]

## 노트 순서

> [!info] 표시 읽는 법
> ⭐ 핵심 · 🎬 애니메이션 · 🔬 로우레벨 · 🧪 Preview 기능 — 그림에서 노란 칸은 ⭐ 핵심 노트, {green}

{chr(10).join(lines)}

{chr(10).join(table)}

## 🧩 파트 종합 문제

{part_quiz(pid)}
"""


def part_quiz(pid):
    """_설계문서/종합문제/NN.md가 있으면 그 내용을, 없으면 안내 문구를 넣어요"""
    f = ROOT / "_설계문서" / "종합문제" / f"{pid}.md"
    if f.exists():
        return relink_text(f.read_text(encoding="utf-8").strip())
    return ("> [!example]- 파트의 노트를 모두 쓴 뒤 채워요\n"
            "> 이 파트의 노트가 완성되면, 여러 노트를 엮어야 풀 수 있는 종합 문제를 여기에 둬요.")


def build_home():
    total = len(NOTES)
    st = {n["id"]: status(n) for n in NOTES}
    written = sum(s != "todo" for s in st.values())
    done = sum(s == "done" for s in st.values())
    readable = [n for n in NOTES if st[n["id"]] != "todo" and n["id"] not in ("00-00", "00-01", "00-02")]
    read_rows = ["| 순서 | 노트 | 무엇을 배우나 |", "|---|---|---|"]
    for i, n in enumerate(readable, start=1):
        tag = " · 🔍 검토 중" if st[n["id"]] == "review" else ""
        read_rows.append(f"| {i} | [[{n['file']}\\|{n['id']} {n['title']}]] | {learn_desc(n).replace('|', '·')}{tag} |")
    next_todo = next((n for n in NOTES if st[n["id"]] == "todo" and n["part"] != "00"), None)
    rows = ["> | 트랙 | 파트 | 무엇을 배우나 | 난이도 | 노트 | 진행 |", "> |---|---|---|---|---|---|"]
    for tname, pids in TRACKS:
        for pid in pids:
            if pid == "00":
                rows.append(f"> | {tname} | `00` 가이드 | 읽는 법 · 학습 경로 · 자바 공장 세계관 | Lv1 | 3 | "
                            f"{sum(st[i] != 'todo' for i in ('00-01', '00-02', '00-03'))}/3 |")
                tname = ""
                continue
            p = PARTS[pid]
            ns = [n for n in NOTES if n["part"] == pid]
            w = sum(st[n["id"]] != "todo" for n in ns)
            rows.append(f"> | {tname} | `{pid}` [[{map_name(pid)}\\|{p['name']}]] | {GOALS[pid][0][0]} | "
                        f"{p['levels'] or '—'} | {len(ns)} | {w}/{len(ns)} |")
            tname = ""
    today = datetime.date.today().isoformat()
    # 아직 없는 노트가 있을 때만 "준비 중" 안내를 넣어요
    if next_todo:
        heading = "지금 읽을 수 있는 노트"
        pending = "\n`[⏳ 번호 제목]`처럼 보이는 건 아직 준비 중인 노트예요. 써지면 자동으로 링크가 돼요.\n"
        progress = f"다음으로 쓸 노트: `{next_todo['id']}` {next_todo['title']}"
    else:
        heading, pending = "읽는 순서", ""
        progress = "✅ 모두 완료" if all(s in ("done", "map") for s in st.values()) else "모두 작성함"
    return f"""---
id: "00-00"
title: 자바 올인원 홈
status: map
updated: {today}
tags: [java/map, moc]
---

# ☕ 자바 올인원

> [!abstract] 이렇게 읽어요
> **① [[00-01_이_노트_사용법|읽는 법]]** (3분) → **② [[00-03_자바_공장_세계관|자바 공장 세계관]]** (15분) → **③ 아래 표를 위에서부터 차례로**
> 노트마다 **본편**(처음 읽을 때)과 **🔎 더 깊이**(두 번째 읽을 때)로 나뉘어 있어요. 본편 끝의 **➡️ 다음 노트**만 따라가면 돼요.

## 📖 {heading}

{chr(10).join(read_rows)}
{pending}
## 📈 진도

{bar(written, total, 20)} **{written} / {total}** 편 · {progress}

## 🗺️ 전체 지도

> [!abstract]- 7개 트랙 · 30개 파트 · {total}편 (펼쳐 보기)
{chr(10).join(rows)}

## 더 보기

- [[00-02_학습_경로와_나선형_회독법|학습 경로와 회독법]] — 면접·실무·마스터 코스, 오래 기억하는 습관
- 설계 문서: [[구조_설계서]] · [[작성_규칙]] · [[노트_템플릿]] · [[애니메이션_가이드]] · [[로드맵]]
"""


BY_ID = {n["id"]: n for n in NOTES}
STAR_START, STAR_END = "%% STAR_LIST:START — build_maps.py가 자동으로 채워요 %%", "%% STAR_LIST:END %%"


def star_list():
    out = []
    for pid, p in PARTS.items():
        ns = [n for n in NOTES if n["part"] == pid and n["star"]]
        if not ns:
            continue
        items = " · ".join(
            (f"[[{n['file']}|{n['id']} {n['title']}]]" if status(n) != "todo" else f"`{n['id']}` {n['title']}")
            for n in ns)
        out.append(f"- **{pid} {p['name']}** — {items}")
    total = sum(n["star"] for n in NOTES)
    return f"{STAR_START}\n총 **{total}편**이에요.\n\n" + "\n".join(out) + f"\n{STAR_END}"


def render_guides():
    """00_가이드 노트의 {{T:ID}} 자리표시자를 링크로 바꾸고, ⭐ 목록 구간을 다시 만들어요"""
    for path in (ROOT / "00_가이드").glob("*.md"):
        s = path.read_text(encoding="utf-8")
        s = re.sub(r"\{\{T:(\d\d-\d\d)\}\}",
                   lambda m: f"[[{BY_ID[m.group(1)]['file']}\\|{m.group(1)} {BY_ID[m.group(1)]['title']}]]", s)
        if "<<STAR_LIST>>" in s:
            s = s.replace("<<STAR_LIST>>", star_list())
        elif STAR_START in s:
            s = re.sub(re.escape(STAR_START) + r".*?" + re.escape(STAR_END), lambda m: star_list(), s, flags=re.S)
        path.write_text(s, encoding="utf-8")


PENDING = re.compile(r"\[⏳ (\d\d-\d\d) ([^\]]+)\]")
WIKI = re.compile(r"(?<!!)\[\[([^\]|#]+)(#[^\]|]*)?(\\?\|[^\]]*)?\]\]")
FILE2NOTE = {n["file"]: n for n in NOTES}


def relink_text(text):
    """본문에서: 아직 없는 노트로 가는 링크 → [⏳ 번호 제목], 이미 써진 노트의 [⏳ …] → 진짜 링크"""
    if text.startswith("---"):
        end = text.index("\n---", 3) + 4
        front, body = text[:end], text[end:]
    else:
        front, body = "", text
    out = []
    infence = False
    for line in body.split("\n"):
        if line.lstrip().startswith("```"):
            infence = not infence
        if not infence:
            def to_pending(m):
                n = FILE2NOTE.get(m.group(1).strip().rstrip("\\"))  # 표 안의 [[파일\|이름]]도 처리
                if n and status(n) == "todo":
                    return f"[⏳ {n['id']} {n['title']}]"
                return m.group(0)
            def to_link(m):
                n = BY_ID.get(m.group(1))
                if n and status(n) != "todo":
                    sep = "\\|" if line.lstrip().startswith("|") or line.lstrip().startswith("> |") else "|"
                    return f"[[{n['file']}{sep}{n['id']} {n['title']}]]"
                return m.group(0)
            line = WIKI.sub(to_pending, line)
            line = PENDING.sub(to_link, line)
        out.append(line)
    return front + "\n".join(out)


def relink_all():
    for path in ROOT.rglob("*.md"):
        rel = path.relative_to(ROOT).as_posix()
        if rel.startswith("_설계문서/") or rel == "00-00_자바_올인원_홈.md" or re.search(r"/\d\d-00_", "/" + rel):
            continue
        s = path.read_text(encoding="utf-8")
        t = relink_text(s)
        if t != s:
            path.write_text(t, encoding="utf-8")


def main():
    render_guides()
    relink_all()
    (ROOT / "00-00_자바_올인원_홈.md").write_text(escape(build_home()), encoding="utf-8")
    for pid in PARTS:
        if pid == "00":
            continue
        d = ROOT / PARTS[pid]["dir"]
        d.mkdir(parents=True, exist_ok=True)
        (d / f"{map_name(pid)}.md").write_text(escape(build_part(pid)), encoding="utf-8")
    (ROOT / "00_가이드").mkdir(exist_ok=True)
    print("home + part maps written")


if __name__ == "__main__":
    main()
