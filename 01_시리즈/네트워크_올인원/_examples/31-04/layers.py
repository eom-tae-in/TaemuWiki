"""layers.py [초]    빌리기 요청을 층마다 잰 시간과, 앱 안의 줄(풀, 스레드)이 얼마나 찼는지를 적어요"""
import json, sys, urllib.parse, urllib.request
W = f"[{sys.argv[1] if len(sys.argv) > 1 else 15}s]"


def q(text):
    r = json.load(urllib.request.urlopen("http://prom:9090/api/v1/query?" + urllib.parse.urlencode({"query": text})))["data"]["result"]
    return float(r[0]["value"][1]) if r else 0.0


def p95(name, which): return f"{1000 * q(f'histogram_quantile(0.95, sum by (le) (rate({name}_bucket{{{which}}}{W})))'):6,.0f}ms"
def mean(name): return f"{1000 * q(f'sum(rate({name}_sum{{application=\"rental\"}}{W})) / sum(rate({name}_count{{application=\"rental\"}}{W}))'):6,.0f}ms"
def top(name, more=""): return f"{q(f'max(max_over_time({name}{{application=\"rental\"{more}}}{W}))'):4.0f}"


print("대여 앱 전체     P95 ", p95("http_server_requests_seconds", 'application="rental",uri=~"/rentals.*"'))
print("결제: 부르는 쪽  P95 ", p95("http_client_requests_seconds", 'application="rental"'))
print("결제: 받는 쪽    P95 ", p95("http_server_requests_seconds", 'application="pay",uri=~"/payments.*"'))
print("DB 연결: 기다림  평균", mean("hikaricp_connections_acquire_seconds"), "  쥐고 있음  평균", mean("hikaricp_connections_usage_seconds"))
print("DB 풀          쓰는 중", top("hikaricp_connections_active"), "/ 10    기다림", top("hikaricp_connections_pending"))
print("결제 풀        쓰는 중", top("httpcomponents_httpclient_pool_total_connections", ',state="leased"'), "/ 20    기다림", top("httpcomponents_httpclient_pool_total_pending"))
print("톰캣 스레드    일하는 중", top("tomcat_threads_busy_threads"), "/ 200")
