# 25-01의 상자에 방화벽 도구 ufw를 더한 것
FROM netlab-d:1
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends ufw && rm -rf /var/lib/apt/lists/* && sed -i 's/^IPV6=yes/IPV6=no/' /etc/default/ufw
