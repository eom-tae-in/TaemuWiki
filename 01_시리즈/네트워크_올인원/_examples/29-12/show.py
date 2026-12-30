"""장애의 모양을 주면 진짜 프로메테우스 규칙(rules.yml)이 언제 울리는지 promtool로 알아내요.
   python3 show.py 이름=시작분:길이분:실패율% …     예) python3 show.py 멈춤=60:10:100 새는중=60:7200:0.5
   1초에 100번 요청이 오는 서비스를 1분마다 잰 것으로 쳐요."""
import re, subprocess, sys, os
HERE = os.path.dirname(os.path.abspath(__file__))
ALERTS = ["문턱_1퍼센트", "지금_깨우기", "내일_보기"]


def series(start, length, percent, end):
    """1분마다 읽은 누적 개수. 1분에 6,000번 오고, 장애 동안만 500이 섞여요"""
    ok = err = 0; oks, errs = [], []
    for t in range(end):
        bad = round(6000 * percent / 100) if start <= t < start + length else 0
        ok += 6000 - bad; err += bad; oks.append(str(ok)); errs.append(str(err))
    return " ".join(oks), " ".join(errs)


def fired(ok, err, begin, end, step):
    """step분마다 물어서 울린 때를 모아요. 틀린 답을 기대한다고 적어 두면 promtool이 진짜 답을 알려 줘요"""
    test = f"rule_files: [/s/rules.yml]\nevaluation_interval: 1m\ntests:\n  - interval: 1m\n    input_series:\n"
    test += f"      - {{series: \"requests_total{{code='200'}}\", values: '{ok}'}}\n      - {{series: \"requests_total{{code='500'}}\", values: '{err}'}}\n    promql_expr_test:\n"
    for t in range(begin, end, step):
        test += f"      - {{expr: \"count by (alertname) (ALERTS)\", eval_time: {t}m, exp_samples: [{{labels: '{{t=\"{t}\"}}', value: 1}}]}}\n"
    run = subprocess.run(["docker", "run", "--rm", "-i", "-v", f"{HERE}:/s:ro", "--entrypoint", "sh", "prom/prometheus:v3.17.0", "-c",
                          "cat > /tmp/t.yml; promtool test rules /tmp/t.yml 2>&1"], input=test, capture_output=True, text=True).stdout
    on = {a: [] for a in ALERTS}
    for expr, t, got in re.findall(r'expr: "(.*?)", time: (\S+?),\s*exp:.*?\n\s*got:(.*?)(?=\n\s*expr:|\Z)', run, re.S):
        m = sum(int(n) * k for n, k in zip(re.match(r"(?:(\d+)d)?(?:(\d+)h)?(?:(\d+)m)?", t).groups(default="0"), (1440, 60, 1)))
        for a in ALERTS:
            if a in got: on[a].append(m)
    return on, run


def words(minutes):
    d, h, m = minutes // 1440, minutes % 1440 // 60, minutes % 60
    return " ".join(x for x in (f"{d}일" if d else "", f"{h}시간" if h else "", f"{m}분" if m or not (d or h) else "") if x)


if __name__ == "__main__":
    for arg in sys.argv[1:]:
        name, spec = arg.split("="); start, length, percent = spec.split(":"); start, length, percent = int(start), int(length), float(percent)
        end = start + length + 400; step = 1 if length <= 120 else 10
        on, run = fired(*series(start, length, percent, end), start, end, step)
        print(f"\n{name}: {words(length)} 동안 {percent:g}% 실패, 30일 예산의 {length * percent / 100 / 43.2 * 100:.1f}%를 씀", flush=True)
        if os.environ.get("RAW"): print(run[:3000])
        for a in ALERTS:
            got = on[a]
            print(f"  {a:8} " + (f"{words(got[0] - start)} 뒤에 울리고, 장애가 끝나고 {words(max(0, got[-1] - start - length + 1))} 뒤에 꺼짐" if got else "안 울림"), flush=True)
