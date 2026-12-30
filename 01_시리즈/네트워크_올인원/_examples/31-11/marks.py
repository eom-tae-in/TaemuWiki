"""marks 이름    최근 12초의 지표 여덟 개를 한 줄로 적어요. marks만 치면 머리줄이에요"""
import json, sys, urllib.parse, urllib.request

W = "[12s]"
P95 = 'histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{application="%s",uri=~"%s"}' + W + '))) * 1000'
N = 'sum(rate(http_server_requests_seconds_count{application="rental",uri=~"/(rentals|bikes).*"%s}' + W + '))'
ASK = {
    "빌리기P95": P95 % ("rental", "/rentals.*"),
    "실패%": "100 * (" + N % ',status=~"5.."' + " or vector(0)) / " + N % "",
    "요청/초": N % "",
    "결제P95": P95 % ("pay", "/payments.*"),
    "결제줄": 'max_over_time(httpcomponents_httpclient_pool_total_pending{application="rental"}' + W + ")",
    "DB줄": 'max_over_time(hikaricp_connections_pending{application="rental"}' + W + ")",
    "재전송%": "100 * rate(node_netstat_Tcp_RetransSegs" + W + ") / rate(node_netstat_Tcp_OutSegs" + W + ")",
    "CPU%": 'max_over_time(process_cpu_usage{application="rental"}' + W + ") * 100",
}

def ask(query):
    rows = json.load(urllib.request.urlopen("http://prom:9090/api/v1/query?" + urllib.parse.urlencode({"query": query})))["data"]["result"]
    return float(rows[0]["value"][1]) if rows else float("nan")

if len(sys.argv) < 2: print("\t".join(["고장".ljust(8), *ASK])); sys.exit()
print("\t".join([sys.argv[1].ljust(8), *(f"{ask(q):.1f}" if k in ("실패%", "재전송%") else f"{ask(q):.0f}" for k, q in ASK.items())]))
