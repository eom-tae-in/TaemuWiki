# 실습용 Argo CD 3.2.0. quay.io에 못 닿을 때만 써요. 공식 릴리스의 실행 파일과 도구 버전을 그대로 넣고, 화면(UI)만 없어요
FROM ubuntu:24.04
RUN groupadd -g 999 argocd && useradd -r -u 999 -g argocd -m argocd && apt-get update -qq \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends git tini gpg gpg-agent ca-certificates tzdata > /dev/null && rm -rf /var/lib/apt/lists/*
COPY --chmod=755 argocd kustomize gpg-wrapper.sh git-verify-wrapper.sh entrypoint.sh /usr/local/bin/
RUN cd /usr/local/bin && for n in server repo-server cmp-server application-controller dex notifications applicationset-controller k8s-auth commit-server; do ln -s argocd argocd-$n; done \
 && mkdir -p /app/config/ssh /app/config/tls /app/config/gpg/source /app/config/gpg/keys && touch /app/config/ssh/ssh_known_hosts && chown argocd /app/config/gpg/keys && chmod 700 /app/config/gpg/keys
USER 999
WORKDIR /home/argocd
ENTRYPOINT ["/usr/bin/tini", "--"]
