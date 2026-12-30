"""signals.py [초]    대여 앱의 최근 15초(또는 적은 초)를 네 가지 신호로 적어요"""
import json, sys, urllib.parse, urllib.request
W = sys.argv[1] if len(sys.argv) > 1 else "15"
A = 'application="rental",uri=~"/(rentals|bikes).*"'


def q(text):
    r = json.load(urllib.request.urlopen("http://prom:9090/api/v1/query?" + urllib.parse.urlencode({"query": text.replace("[W]", f"[{W}s]")})))["data"]["result"]
    return float(r[0]["value"][1]) if r else 0.0


total = q(f"sum(rate(http_server_requests_seconds_count{{{A}}}[W]))")
print(f"지연 P95 {1000 * q(f'histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{{{A}}}[W])))'):.0f}ms"
      f"   트래픽 1초 {total:.0f}번   오류 {100 * q(f'sum(rate(http_server_requests_seconds_count{{{A},status=~\"5..\"}}[W]))') / (total or 1):.0f}%"
      f"   포화 DB 연결 {q('max_over_time(hikaricp_connections_active{application=\"rental\"}[W])'):.0f}/10, 기다림 {q('max_over_time(hikaricp_connections_pending{application=\"rental\"}[W])'):.0f}")
