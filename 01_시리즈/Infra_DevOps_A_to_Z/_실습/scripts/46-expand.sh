# 46장: 열을 바꾸는 배포를 걸음으로 나눠, 함께 도는 두 버전이 서로의 자료를 제대로 읽나 (H06). 진짜 PostgreSQL에 진짜 SQL로 물어요
. "$(dirname "$0")/../common.sh"; C=if-expand-$$; undo "docker rm -fv $C"
docker run -d --name $C -e POSTGRES_PASSWORD=lab-only postgres:17 > /dev/null; until_ok 100 "docker exec $C pg_isready -U postgres -h 127.0.0.1"
q() { docker exec -i $C psql -U postgres -h 127.0.0.1 -qAt -v ON_ERROR_STOP=1 -c "$1" 2> "$TMP/err"; }
# 배터리가 '87%'라는 글자에서 87이라는 숫자로 바뀌어요
#region versions
write() { local bike="where id = 'B17'"
  case $1 in
    v1)    q "update bikes set battery = '$2%' $bike";;   # 글자만 적어요
    v2|v3) q "update bikes set battery = '$2%', battery_pct = $2 $bike";; # 둘 다
    v4)    q "update bikes set battery_pct = $2 $bike";;   # 숫자만 적어요
  esac; }
read_() { local from="from bikes where id = '$2'"
  case $1 in
    v1|v2) q "select replace(battery, '%', '') $from";;   # 옛 열을 읽어요
    v3|v4) q "select battery_pct $from";;   # 새 열을 읽어요
  esac; }
#endregion versions
start() { q "drop table if exists bikes; create table bikes (id text primary key, battery text); insert into bikes values ('B17', '87%'), ('B18', '40%')"
  case $1 in 더함) q "alter table bikes add column battery_pct int";;
    채움) q "alter table bikes add column battery_pct int; update bikes set battery_pct = replace(battery, '%', '')::int";;
    지움) q "alter table bikes add column battery_pct int; update bikes set battery_pct = replace(battery, '%', '')::int; alter table bikes drop column battery";; esac; }
say_() { [ "$1" = "$2" ] && echo 맞음 || { [ -z "$1" ] && echo '빈 값' || echo '옛 값'; }; }
pair() { local a b; start $1; write $2 55 && { a=$(read_ $3 B17) && a=$(say_ "$a" 55) || a=오류; } || a=오류; start $1; write $3 66 && { b=$(read_ $2 B17) && b=$(say_ "$b" 66) || b=오류; } || b=오류; printf '%s\t%s\t' "$a" "$b"; }
old() { local r; start $1; r=$(read_ $2 B18) && say_ "$r" 40 || echo 오류; }                    # 아무도 안 고친 자전거를 새 앱이 읽으면
row() { printf '%s\t%s\t%s → %s\t%s%s\n' "$1" "$2" $3 $4 "$(pair $2 $3 $4)" "$(old $2 $4)"; }
{ printf '걸음\t열\t함께 도는 앱\t옛 앱 → 새 앱\t새 앱 → 옛 앱\t안 고친 자료\n'
  row "한 번에 바꿈" 지움 v1 v4
  row "1. 열을 더하고 둘 다 적기" 더함 v1 v2
  row "2. 옛 자료를 채운 뒤 새 열 읽기" 채움 v2 v3
  row "3. 옛 열에 그만 적기" 채움 v3 v4
  row "채우기를 잊음" 더함 v2 v3
  row "걸음 하나를 건너뜀" 채움 v1 v3; } | table
head_ "여기서 앱만 앞 버전으로 되돌리면"
{ printf '지금\t되돌릴 곳\t새 앱이 적은 55를 읽으면\t새로 적으면\n'
  for r in "채움 v2 v1" "채움 v3 v1" "채움 v4 v3" "채움 v4 v1" "지움 v4 v3"; do set -- $r; start $1; write $2 55; v=$(read_ $3 B17) && v=$(say_ "$v" 55) || v=오류; write $3 66 && w=돼요 || w=오류; printf '%s, 열을 %s\t%s\t%s\t%s\n' $2 "$([ $1 = 지움 ] && echo 지운 뒤 || echo 지우기 전)" $3 "$v" "$w"; done; } | table
