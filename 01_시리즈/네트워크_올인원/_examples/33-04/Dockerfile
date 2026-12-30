# 27-01의 도구 상자에 엣지의 엔진(workerd, Cloudflare가 자기 엣지에서 쓰는 것을 공개한 프로그램)을 더해요
FROM netlab-v:1
ARG CHIP=64
ADD https://registry.npmjs.org/@cloudflare/workerd-linux-${CHIP}/-/workerd-linux-${CHIP}-1.20261223.1.tgz /tmp/w.tgz
RUN tar -xzf /tmp/w.tgz -C /tmp && mv /tmp/package/bin/workerd /usr/local/bin/workerd && chmod 755 /usr/local/bin/workerd && rm -rf /tmp/w.tgz /tmp/package
