FROM ubuntu:24.04
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends iproute2 ethtool nftables kmod procps python3 rdma-core ibverbs-providers ibverbs-utils python3-pyverbs && rm -rf /var/lib/apt/lists/*
