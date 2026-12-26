"""대시보드를 코드로 만들어요: board.py > grafana/boards/pebble.json. 위에서 아래로 이용자 → 앱 → 일꾼과 DB → 기록"""
import json
REL = {'r1': 'blue', 'r2': 'orange'}
P, L = {'type': 'prometheus', 'uid': 'prom'}, {'type': 'loki', 'uid': 'loki'}; panels = []
def panel(kind, title, x, y, w, h, *targets, unit='short', ds=P, steps=None, **more):
    d = {'unit': unit, 'min': 0}
    paint = [{'matcher': {'id': 'byName', 'options': n}, 'properties': [{'id': 'color', 'value': {'mode': 'fixed', 'fixedColor': c}}]} for n, c in more.get('paint', {}).items()]
    if steps: d['thresholds'] = {'mode': 'absolute', 'steps': [{'color': c, 'value': v} for c, v in steps]}
    panels.append({'id': len(panels) + 1, 'type': kind, 'title': title, 'datasource': ds, 'gridPos': {'x': x, 'y': y, 'w': w, 'h': h}, 'fieldConfig': {'defaults': d, 'overrides': paint}, 'options': more.get('options', {}),
                   'targets': [{'refId': 'ABCD'[i], 'expr': e, 'legendFormat': n, 'datasource': ds} for i, (e, n) in enumerate(targets)]})
def row(title, y): panels.append({'id': len(panels) + 1, 'type': 'row', 'title': title, 'gridPos': {'x': 0, 'y': y, 'w': 24, 'h': 1}, 'collapsed': False, 'panels': []})
#region board
M = 'pebble_requests_total{what="map"}'
row('1. 이용자가 되나', 0)
panel('stat', '지도 성공률 (1분)', 0, 1, 6, 5,
      (f'(sum(rate({M[:-1]},outcome="ok"}}[1m])) or vector(0)) / sum(rate({M}[1m]))', ''),
      unit='percentunit', steps=(('red', None), ('orange', .95), ('green', .999)))
panel('timeseries', '버전마다 받은 요청 (어느 버전이 받고 있나)', 6, 1, 9, 5,
      (f'sum by (release) (rate({M}[1m]))', '{{release}}'), unit='reqps', paint=REL)
panel('timeseries', '결과마다', 15, 1, 9, 5,
      (f'sum by (outcome) (rate({M}[1m]))', '{{outcome}}'), unit='reqps',
      paint={'ok': 'green', 'off': 'red', 'none': 'gray'})
row('2. 앱이 버티나', 6)
panel('timeseries', '느린 5%의 응답 시간', 0, 7, 8, 5, ('histogram_quantile(0.95, sum by (release, le) (rate(http_server_requests_seconds_bucket{job="api"}[1m])))', '{{release}}'), unit='s', paint=REL)
panel('timeseries', 'DB 연결: 쓰는 중과 기다림', 8, 7, 8, 5, ('sum by (release) (hikaricp_connections_active{job="api"})', '{{release}} 쓰는 중'), ('sum by (release) (hikaricp_connections_pending{job="api"})', '{{release}} 기다림'))
panel('timeseries', 'CPU', 16, 7, 8, 5, ('process_cpu_usage', '{{job}} {{release}}'), unit='percentunit')
row('3. 뒤에서 밀리나', 12)
panel('timeseries', '가장 오래된 명령의 나이', 0, 13, 12, 4, ('pebble_commands_oldest_seconds', '초'), unit='s')
panel('stat', '재고 있나 (up)', 12, 13, 12, 4, ('up', '{{job}} {{release}}'), steps=(('red', None), ('green', 1)))
row('4. 무슨 말을 남겼나', 17)
panel('logs', '경고 이상의 기록', 0, 18, 24, 6, ('{service_name=~".+"} | severity_text=~"WARN|ERROR"', ''), ds=L)
#endregion board
print(json.dumps({'uid': 'pebble', 'title': '돌멩이 서비스: 이용자부터', 'timezone': 'utc', 'schemaVersion': 41, 'refresh': '5s', 'time': {'from': 'now-10m', 'to': 'now'}, 'panels': panels}, ensure_ascii=False, indent=1))
