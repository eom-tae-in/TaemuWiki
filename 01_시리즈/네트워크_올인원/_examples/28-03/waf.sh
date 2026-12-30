# web에서 nginx + ModSecurity + CRS를 켜고 app으로 넘겨요.  waf.sh 민감도 On|DetectionOnly [예외 파일]
pkill -f 'serve.py web' ; nginx -c /tmp/waf/nginx.conf -s stop 2>/dev/null; sleep 0.3; rm -rf /tmp/waf; mkdir -p /tmp/waf
cat > /tmp/waf/main.conf <<C
Include /etc/nginx/modsecurity.conf
SecRuleEngine $2
SecAuditEngine Off
SecRequestBodyAccess On
Include /etc/modsecurity/crs/crs-setup.conf
SecAction "id:900000,phase:1,nolog,pass,t:none,setvar:tx.paranoia_level=$1"
${3:+Include $3}
Include /usr/share/modsecurity-crs/rules/*.conf
C
cat > /tmp/waf/nginx.conf <<'C'
load_module /usr/lib/nginx/modules/ngx_http_modsecurity_module.so;
pid /tmp/waf/pid; error_log /tmp/waf/error.log info; events {}
http {
  access_log /tmp/waf/access.log; client_body_temp_path /tmp/waf/body;
  server {
    listen 443;
    modsecurity on; modsecurity_rules_file /tmp/waf/main.conf;
    location / { proxy_pass http://10.0.10.87:8080; }
  }
}
C
ip netns exec web nginx -c /tmp/waf/nginx.conf 2>&1 | grep -v notice; true
