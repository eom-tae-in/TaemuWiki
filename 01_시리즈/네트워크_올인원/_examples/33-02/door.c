// door.c    받지 않을 UDP 포트를 커널의 문턱에서 버려요. 포트의 목록은 돌아가는 중에도 바꿀 수 있어요
#include <linux/bpf.h>
#include <linux/if_ether.h>
#include <linux/ip.h>
#include <linux/in.h>
#include <linux/udp.h>
#include <bpf/bpf_helpers.h>
#include <bpf/bpf_endian.h>

struct {                                  // 커널과 우리가 함께 보는 표. 포트 → 버린 수
    __uint(type, BPF_MAP_TYPE_HASH);
    __uint(max_entries, 64);
    __type(key, __u16);
    __type(value, __u64);
} blocked SEC(".maps");

SEC("xdp")
int door(struct xdp_md *ctx) {
    void *end = (void *)(long)ctx->data_end;
    struct ethhdr *eth = (void *)(long)ctx->data;
    struct iphdr *ip = (void *)(eth + 1);
    struct udphdr *udp = (void *)(ip + 1);
#ifndef CARELESS
    if ((void *)(udp + 1) > end) return XDP_PASS;      // 끝을 넘어 읽지 않아요. 빼면 커널이 안 받아 줘요
#endif
    if (eth->h_proto != bpf_htons(ETH_P_IP) || ip->ihl != 5 || ip->protocol != IPPROTO_UDP) return XDP_PASS;
    __u16 port = bpf_ntohs(udp->dest);
    __u64 *count = bpf_map_lookup_elem(&blocked, &port);
    if (!count) return XDP_PASS;                       // 목록에 없으면 평소대로
    __sync_fetch_and_add(count, 1);
    return XDP_DROP;
}
char LICENSE[] SEC("license") = "GPL";
