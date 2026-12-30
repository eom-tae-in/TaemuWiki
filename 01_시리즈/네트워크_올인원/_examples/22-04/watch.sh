# watch.sh 초  대여를 0.5초마다 불러요. 한 줄이 10초이고, o는 성공, x는 실패예요
s=$(date +%s%3N); end=$((s + $1 * 1000)); n=0; row=-1
while now=$(date +%s%3N); [ $now -lt $end ]; do
  t=$(( (now - s) / 10000 ))
  [ $t != $row ] && { row=$t; printf '\n%4d초부터  ' $((t * 10)); }
  case "$(curl -s -m 3 http://rental:8080/rent/7)" in *답함) printf o ;; *) printf x ;; esac
  n=$((n+1)); next=$(( s + n * 500 - $(date +%s%3N) )); [ $next -gt 0 ] && sleep $(printf '0.%03d' $next)
done; echo
