"""지금 기억하는 시계열 수로, 15초마다 15일 동안 모을 때의 디스크를 어림해요."""
import json, urllib.request

data = json.load(urllib.request.urlopen("http://prom:9090/api/v1/status/tsdb"))["data"]
series = data["headStats"]["numSeries"]
samples = series / 15 * 86_400 * 15
print(f"시계열 {series:,}개, 15일 동안 샘플 {samples:,.0f}개, 2바이트씩 {samples * 2 / 1e6:,.0f}MB")
for top in data["seriesCountByMetricName"][:3]:
    print(f"  {top['value']:5}개  {top['name']}")
