# 같은 요청을 두 번씩 보내서, 두 번째에 원본이 또 일했는지 봐요
twice() { local name=$1; shift; made >/dev/null; for i in 1 2; do cu -o /dev/null -D - "$@" | tr -d '\r' | sed -n 's/^x-cache: //p'; done | paste -sd' ' | { read a b; printf '원본 %s번  %-5s %s\n' "$(made | grep -c .)" "$b" "$name"; }; }
twice 'GET, max-age=60'               "$W/s1?cc=max-age=60"
twice 'GET, 404, max-age=60'          "$W/s2?cc=max-age=60&status=404"
twice 'GET, 500, max-age=60'          "$W/s3?cc=max-age=60&status=500"
twice 'POST, max-age=60'              -X POST -d a=1 "$W/s4?cc=max-age=60"
twice 'GET, Cache-Control 없음'       "$W/s5"
twice 'GET, private, max-age=60'      "$W/s6?cc=private,max-age=60"
twice 'GET, Set-Cookie, max-age=60'   "$W/s7?cc=max-age=60&cookie=1"
twice 'GET, Authorization, max-age'   -H 'Authorization: Bearer x' "$W/s8?cc=max-age=60"
twice 'GET, Cookie, max-age=60'       -b SESSION=x "$W/s9?cc=max-age=60"
