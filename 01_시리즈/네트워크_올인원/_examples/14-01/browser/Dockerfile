# PART 14에서 함께 쓰는 브라우저 상자: 크로미움과 파이어폭스, 그것을 움직이는 Playwright
FROM mcr.microsoft.com/playwright:v1.66.1-noble
RUN apt-get update -q && apt-get install -yq --no-install-recommends libnss3-tools tshark tcpdump procps iproute2 socat \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /lab
RUN npm init -y > /dev/null && PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD=1 npm i --no-fund --no-audit playwright@1.66.1
CMD ["sleep", "infinity"]
