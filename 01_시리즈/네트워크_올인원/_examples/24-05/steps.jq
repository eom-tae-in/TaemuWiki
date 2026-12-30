# curl -w '%{json}'의 누적 시간을 단계마다의 시간(ms)으로 나눠요.  curl … -w '%{json}' 주소 | jq -rf steps.jq
def ms(a; b): ((a - b) * 1000 | round | if . < 0 then 0 else . end);
([.time_connect, .time_appconnect] | max) as $ready
| "이름 \(ms(.time_namelookup; 0)) | TCP \(ms(.time_connect; .time_namelookup)) | TLS \(ms(.time_appconnect; .time_connect)) | 앱 \(ms(.time_starttransfer; $ready)) | 받기 \(ms(.time_total; .time_starttransfer)) | 합계 \(ms(.time_total; 0))ms, 상태 \(.response_code)"
