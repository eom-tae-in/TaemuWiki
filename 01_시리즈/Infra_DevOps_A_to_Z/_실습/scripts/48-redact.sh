# 48장: 앱이 실수로 남긴 전화번호와 토큰을 모으는 길목에서 지워요. 진짜 Collector와 Loki를 지나가요
. "$(dirname "$0")/../common.sh"; . "$LAB/scripts/inside/observe.sh"
cat > "$TMP/send.py" <<'EOF'
import json, sys, time, urllib.request
lines = ['ride=R1 user phone 010-1234-5678 called', 'Authorization: Bearer lab-only-abc123 rejected', 'login failed password=lab-only-pw ride=R1', 'ride=R1 receiver=홍길동 address=가상로 12']
now = time.time_ns(); body = {'resourceLogs': [{'resource': {'attributes': [{'key': 'service.name', 'value': {'stringValue': 'careless'}}]}, 'scopeLogs': [{'logRecords': [{'timeUnixNano': str(now + i), 'severityText': 'INFO', 'body': {'stringValue': l}} for i, l in enumerate(lines)]}]}]}
urllib.request.urlopen(urllib.request.Request('http://otel:4318/v1/logs', json.dumps(body).encode(), {'Content-Type': 'application/json'})); print(*lines, sep='\n')
EOF
head_ "앱이 내보낸 줄"; $CAP dc exec -T inbox python - < "$TMP/send.py"
until_ok 60 "$PY $LAB/scripts/inside/tel.py logs '{service_name=\"careless\"}' | grep -q address"
head_ "Loki에 남은 줄"; $PY - <<EOF
import sys; sys.path.insert(0, '$LAB/scripts/inside'); import tel
print(*[r[4] for r in tel.logs('{service_name="careless"}')][-4:], sep='\n')
EOF
