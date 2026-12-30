# web의 443에 nginx 앞문을 세우고 app의 가게로 넘겨요.  front.sh 설정이름    설정은 /ex/28-06/설정이름.conf
pkill -f 'serve.py web'; pkill -f 'serve.py app'; pkill -f origin.py; nginx -c /tmp/front/nginx.conf -s stop 2>/dev/null; sleep 0.3
mkdir -p /tmp/front; ip netns exec app python3 /ex/28-06/origin.py & 
cat > /tmp/front/nginx.conf <<C
pid /tmp/front/pid; error_log /tmp/front/error.log; worker_processes 1; events { worker_connections ${2:-1024}; }
http {
  access_log off; proxy_temp_path /tmp/front/t; client_body_temp_path /tmp/front/b; limit_req_status 429;
  include /ex/28-06/$1.conf;
}
C
ip netns exec web nginx -c /tmp/front/nginx.conf; sleep 0.5
