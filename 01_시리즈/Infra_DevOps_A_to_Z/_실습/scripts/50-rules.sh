# 50장: 경보 규칙을 시계열로 시험해요. 지시서의 규칙(I02, I03), 규칙이 놓치는 것(I04), 몇 분에 울리고 몇 분에 그치나
. "$(dirname "$0")/../common.sh"; cd "$LAB08"
show() { printf '$ %s\n' "$*"; eval "$*" 2>&1 | grep . | sed 's/^/  /'; }
head_ "규칙과 시험"
show promtool check rules rules.yml; show promtool test rules rule-test.yml
cat > "$TMP/when.py" <<'EOF'
import json, re, subprocess, sys      # 분마다 "안 울린다"고 적고 돌려, 틀렸다고 나온 분이 곧 울린 분이에요
rules, tmp = sys.argv[1:3]; END = 30
def fires(series, name='MapFailureRatioHigh'):
    t = {'rule_files': [rules], 'evaluation_interval': '1m', 'tests': [{'interval': '1m', 'input_series': [{'series': s, 'values': v} for s, v in series], 'alert_rule_test': [{'eval_time': f'{m}m', 'alertname': name, 'exp_alerts': []} for m in range(END + 1)]}]}
    open(f'{tmp}/t.yml', 'w').write(json.dumps(t)); out = subprocess.run(['promtool', 'test', 'rules', f'{tmp}/t.yml'], capture_output=True, text=True); return sorted(int(m) for m in re.findall(r'time: (\d+)m', out.stdout + out.stderr))
def steps(*parts):      # (분, 1분에 느는 수) 토막을 이어 누적값으로
    v, out = 0, ['0']
    for n, d in parts:
        for _ in range(n): v += d; out.append(str(v))
    return ' '.join(out)
R = lambda o: f'lab_map_requests_total{{job="ride",outcome="{o}"}}'
span = lambda m: f'{m[0]}분부터 {m[-1]}분까지' if m and m[-1] < END else f'{m[0]}분부터 계속' if m else '안 울려요'
print('보낸 숫자\t울린 때')
for n, ok, bad in (('처음부터 실패 10%, 1초에 2번', ((30, 108),), ((30, 12),)), ('처음부터 실패 0.83%, 1초에 2번', ((30, 119),), ((30, 1),)), ('모두 실패, 1분에 1번', None, ((30, 1),)), ('10분부터 10분 동안만 실패 10%', ((10, 120), (10, 108), (10, 120)), ((10, 0), (10, 12), (10, 0))), ('10분부터 2분 동안만 모두 실패', ((10, 120), (2, 0), (18, 120)), ((10, 0), (2, 120), (18, 0)))):
    print(n, span(fires([(R('failed'), steps(*bad))] + ([(R('ok'), steps(*ok))] if ok else []))), sep='\t')
EOF
head_ "몇 분에 울리고 몇 분에 그치나"; $PY "$TMP/when.py" "$LAB08/rules.yml" "$TMP" | table
head_ "놓치는 것을 메우는 규칙 둘"
cd "$LAB/observe"; show promtool test rules rules-extra-test.yml
