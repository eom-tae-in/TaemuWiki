# Nginx를 임시 폴더에서 켜고 꺼요. edge 파일 → 켜기 또는 다시 읽기
export NO_PROXY='*' no_proxy='*'
edge() { { [ "$(id -u)" = 0 ] && echo "user root;"; echo "pid $TMP/n.pid; error_log $TMP/error.log info; events {}"; cat; } > "$TMP/n.conf"
  nginx -e stderr -t -q -p "$TMP/" -c "$TMP/n.conf" || return 1
  if [ -s "$TMP/n.pid" ]; then nginx -e stderr -p "$TMP/" -c "$TMP/n.conf" -s reload; sleep 0.4; else nginx -e stderr -p "$TMP/" -c "$TMP/n.conf"; undo 'kill $(cat "$TMP/n.pid"); sleep 0.3'; fi; }
temp='client_body_temp_path b; proxy_temp_path p; fastcgi_temp_path f; uwsgi_temp_path u; scgi_temp_path s;'
echo_app() { ( unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; exec java -Dstdout.encoding=UTF-8 "$LAB/java/Echo.java" "$1" "$2" ) > "$TMP/$1.log" 2>&1 & eval "PID_$1=$!"; undo "kill $!"; until_ok 60 "grep -q ready '$TMP/$1.log'"; }
