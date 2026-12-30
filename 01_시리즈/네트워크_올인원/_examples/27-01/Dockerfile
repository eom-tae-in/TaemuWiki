# PART 27에서 함께 쓰는 상자. AWS의 명령을 받아 주는 흉내 서버(moto)와 네트워크 도구를 담아요
FROM ubuntu:24.04
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    iproute2 iputils-ping iputils-tracepath iputils-arping traceroute tcpdump dnsutils dnsmasq-base \
    curl openssl ca-certificates netcat-openbsd iperf3 nftables conntrack ethtool \
    python3 python3-venv procps jq less \
 && rm -rf /var/lib/apt/lists/*
RUN python3 -m venv /opt/aws && /opt/aws/bin/pip install -q --no-cache-dir \
    "moto[server,ec2,elbv2,route53,wafv2,acm]==5.2.7" "awscli==1.46.3"
ENV LANG=C.UTF-8 PATH=/opt/aws/bin:$PATH PYTHONDONTWRITEBYTECODE=1 \
    AWS_ACCESS_KEY_ID=practice AWS_SECRET_ACCESS_KEY=practice AWS_DEFAULT_REGION=ap-northeast-2 \
    AWS_ENDPOINT_URL=http://127.0.0.1:5000 AWS_PAGER=
CMD ["sleep", "infinity"]
