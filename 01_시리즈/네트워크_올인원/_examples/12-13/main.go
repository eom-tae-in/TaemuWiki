// 같은 일을 HTTP/1.1, HTTP/2, HTTP/3로 해 보고 견줘요. (PART 12의 12-13)
//
//	race serve <포트>                             세 버전을 함께 기다려요
//	race wall  <주소:포트> <장수> [버릴 패킷]        이미 이어진 연결로 1KB 사진을 한꺼번에 달라고 하고, 언제 왔는지 세요
//	race page  <주소:포트> <횟수> <개수> <KB>        새로 연결해 문서 하나를 받고, 이어서 파일 여러 개를 한꺼번에 받아요
//	race one   <주소:포트> <횟수>                   이미 이어진 연결로 작은 요청 하나를 되풀이해요
package main

import (
	"crypto/ed25519"
	"crypto/rand"
	"crypto/tls"
	"crypto/x509"
	"fmt"
	"io"
	"log"
	"math/big"
	"net"
	"net/http"
	"os"
	"slices"
	"strconv"
	"sync"
	"time"

	"github.com/quic-go/quic-go/http3"
)

func main() {
	log.SetFlags(0)
	a := os.Args
	if len(a) < 3 {
		log.Fatal("사용법은 main.go 맨 위에 있어요")
	}
	if a[1] == "serve" {
		serve(":" + a[2])
	}
	for _, version := range []string{"1.1", "2", "3"} {
		run := map[string]func(string, string, []string){"wall": wall, "page": page, "one": one}[a[1]]
		run(version, "https://"+a[2], a[3:])
	}
}

func must[T any](v T, err error) T {
	if err != nil {
		log.Fatal("실패: ", err)
	}
	return v
}

func number(s string) int { return must(strconv.Atoi(s)) }

// ---- 서버 ----

func serve(addr string) {
	pub, key, _ := ed25519.GenerateKey(rand.Reader)
	t := &x509.Certificate{SerialNumber: big.NewInt(1), DNSNames: []string{"lab"},
		NotAfter: time.Now().Add(24 * time.Hour)}
	der := must(x509.CreateCertificate(rand.Reader, t, t, pub, key))
	conf := &tls.Config{Certificates: []tls.Certificate{{Certificate: [][]byte{der}, PrivateKey: key}}}

	http.HandleFunc("/file", func(w http.ResponseWriter, r *http.Request) {
		size := number(r.URL.Query().Get("bytes"))
		w.Header().Set("Content-Length", strconv.Itoa(size))
		w.Write(make([]byte, size))
	})
	h3 := &http3.Server{Addr: addr, TLSConfig: http3.ConfigureTLSConfig(conf)}
	go func() { log.Fatal(h3.ListenAndServe()) }()
	log.Fatal((&http.Server{Addr: addr, TLSConfig: conf}).ListenAndServeTLS("", ""))
}

// ---- 클라이언트 ----

// 버전마다 브라우저와 비슷하게 만들어요. HTTP/1.1은 연결을 여섯 개까지, 나머지는 하나만 써요
func client(version string) *http.Client {
	conf := &tls.Config{InsecureSkipVerify: true, ServerName: "lab"}
	if version == "3" {
		return &http.Client{Transport: &http3.Transport{TLSClientConfig: conf}}
	}
	t := &http.Transport{TLSClientConfig: conf, MaxConnsPerHost: 6, MaxIdleConnsPerHost: 6}
	t.Protocols = new(http.Protocols)
	t.Protocols.SetHTTP1(version == "1.1")
	t.Protocols.SetHTTP2(version == "2")
	return &http.Client{Transport: t}
}

func get(c *http.Client, to string, bytes int) string {
	r := must(c.Get(fmt.Sprintf("%s/file?bytes=%d", to, bytes)))
	must(io.Copy(io.Discard, r.Body))
	r.Body.Close()
	return r.Proto
}

// 한꺼번에 달라고 하고, 도착한 때를 순서대로 돌려줘요
func together(c *http.Client, to string, count, bytes int) []int {
	var wait sync.WaitGroup
	var mu sync.Mutex
	var when []int
	start := time.Now()
	for range count {
		wait.Go(func() {
			get(c, to, bytes)
			mu.Lock()
			when = append(when, int(time.Since(start).Milliseconds()))
			mu.Unlock()
		})
	}
	wait.Wait()
	slices.Sort(when)
	return when
}

func wall(version, to string, a []string) {
	c := client(version)
	proto := get(c, to, 1)     // HTTP/2와 3은 이 연결 하나를 그대로 써요
	together(c, to, 6, 60_000) // 처음부터 많이 보낼 수 있게 창을 키워 둬요
	if len(a) > 1 {
		line := must(net.Dial("tcp", "172.28.60.2:7777")) // 09-01의 회선에게 "몇 번째 큰 패킷을 버려요"라고 해요
		fmt.Fprintf(line, "dropbig %s\n", a[1])
		line.Close()
	}
	time.Sleep(100 * time.Millisecond)
	when := together(c, to, number(a[0]), 1000)
	fmt.Printf("%-8s", proto)
	for i, n := 0, 0; i < len(when); i += n { // 12ms 안에 온 것은 한 무리로 묶어요
		for n = 0; i+n < len(when) && when[i+n] <= when[i]+12; n++ {
		}
		fmt.Printf("  %dms %d장", when[i], n)
	}
	fmt.Println()
}

func page(version, to string, a []string) {
	var all []int
	for range number(a[0]) {
		c := client(version)
		start := time.Now()
		get(c, to, 10_000)
		together(c, to, number(a[1]), number(a[2])*1000)
		all = append(all, int(time.Since(start).Milliseconds()))
		c.CloseIdleConnections()
	}
	slices.Sort(all)
	fmt.Printf("HTTP/%-4s 가운데값 %4dms, 가장 느린 것 %4dms\n", version, all[len(all)/2], all[len(all)-1])
}

func one(version, to string, a []string) {
	c := client(version)
	get(c, to, 1)
	var all []float64
	for range number(a[0]) {
		start := time.Now()
		get(c, to, 200)
		all = append(all, float64(time.Since(start).Microseconds())/1000)
	}
	slices.Sort(all)
	fmt.Printf("HTTP/%-4s 가운데값 %5.1fms\n", version, all[len(all)/2])
}
