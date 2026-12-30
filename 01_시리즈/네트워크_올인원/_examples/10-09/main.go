// 같은 파일을 HTTP/2(TCP)와 HTTP/3(QUIC)로 받아 비교해요. (PART 10의 10-09)
//
//	web serve <포트>                       HTTP/2와 HTTP/3로 함께 기다려요
//	web page  h2|h3 <주소:포트> <횟수>       새로 연결해 첫 문서를 받고, 이어서 30KB 파일 10개를 한꺼번에 받아요
//	web big   h2|h3 <주소:포트> <MB>        큰 파일 하나를 받고, 서버가 쓴 CPU 시간을 봐요
//	web visit <주소:포트> <KB>               브라우저처럼 처음에는 TCP로 가고, 안내를 받으면 HTTP/3로 가요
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
	"net/http"
	"os"
	"slices"
	"strconv"
	"sync"
	"syscall"
	"time"

	"github.com/quic-go/quic-go/http3"
)

func main() {
	log.SetFlags(0)
	a := os.Args
	if len(a) < 3 {
		log.Fatal("사용법은 main.go 맨 위에 있어요")
	}
	switch a[1] {
	case "serve":
		serve(":" + a[2])
	case "page":
		page(a[2], "https://"+a[3], number(a[4]))
	case "big":
		download(a[2], "https://"+a[3], number(a[4]))
	case "visit":
		visit(fmt.Sprintf("https://%s/file?kb=%s", a[2], a[3]))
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

	mux := http.NewServeMux()
	h3 := &http3.Server{Addr: addr, Handler: mux, TLSConfig: http3.ConfigureTLSConfig(conf)}
	mux.HandleFunc("/file", func(w http.ResponseWriter, r *http.Request) {
		h3.SetQUICHeaders(w.Header()) // Alt-Svc: "나는 HTTP/3도 해요"라는 안내예요
		kb, _ := strconv.Atoi(r.URL.Query().Get("kb"))
		w.Header().Set("Content-Length", strconv.Itoa(kb*1024))
		for block := make([]byte, 32*1024); kb > 0; kb -= 32 {
			w.Write(block[:min(kb, 32)*1024])
		}
	})
	mux.HandleFunc("/cpu", func(w http.ResponseWriter, r *http.Request) {
		var u syscall.Rusage
		syscall.Getrusage(syscall.RUSAGE_SELF, &u)
		fmt.Fprint(w, time.Duration(u.Utime.Nano()+u.Stime.Nano()).Milliseconds())
	})
	go func() { log.Fatal(h3.ListenAndServe()) }()
	h2 := &http.Server{Addr: addr, Handler: mux, TLSConfig: conf}
	log.Fatal(h2.ListenAndServeTLS("", ""))
}

// ---- 클라이언트 ----

// 부를 때마다 새로 연결하는 클라이언트를 만들어요
func client(how string) (*http.Client, func()) {
	conf := &tls.Config{InsecureSkipVerify: true, ServerName: "lab"}
	if how == "h3" {
		t := &http3.Transport{TLSClientConfig: conf}
		return &http.Client{Transport: t}, func() { t.Close() }
	}
	t := &http.Transport{TLSClientConfig: conf, ForceAttemptHTTP2: true}
	return &http.Client{Transport: t}, t.CloseIdleConnections
}

func get(c *http.Client, url string) (*http.Response, string) {
	r := must(c.Get(url))
	defer r.Body.Close()
	if r.ContentLength < 100 { // 짧은 답만 글로 돌려줘요
		return r, string(must(io.ReadAll(r.Body)))
	}
	must(io.Copy(io.Discard, r.Body))
	return r, ""
}

func ms(d time.Duration) float64 { return float64(d.Microseconds()) / 1000 }

func page(how, to string, times int) {
	var all, each []time.Duration
	for range times {
		c, bye := client(how)
		start := time.Now()
		get(c, to+"/file?kb=10") // 첫 문서예요. 먼저 하나만 보내야 연결도 하나만 생겨요
		var wait sync.WaitGroup
		var mu sync.Mutex
		for range 10 {
			wait.Go(func() {
				get(c, to+"/file?kb=30")
				mu.Lock()
				each = append(each, time.Since(start))
				mu.Unlock()
			})
		}
		wait.Wait()
		all = append(all, time.Since(start))
		bye()
	}
	slices.Sort(all)
	slices.Sort(each)
	fmt.Printf("%s  다 받기까지 가운데값 %4.0fms, 느린 10%% %4.0fms | 파일 하나 가운데값 %4.0fms\n",
		how, ms(all[len(all)/2]), ms(all[len(all)*9/10]), ms(each[len(each)/2]))
}

func download(how, to string, mb int) {
	c, bye := client(how)
	defer bye()
	cpu := func() int { _, text := get(c, to+"/cpu"); return number(text) }
	before, start := cpu(), time.Now()
	get(c, fmt.Sprintf("%s/file?kb=%d", to, mb*1024))
	took := time.Since(start)
	fmt.Printf("%s  %dMB를 %4.0fms에 받음, 서버가 쓴 CPU 시간 %4dms\n", how, mb, ms(took), cpu()-before)
}

func visit(url string) {
	c, bye := client("h2")
	start := time.Now()
	r, _ := get(c, url)
	fmt.Printf("처음: %s, %3.0fms, 안내 %s\n", r.Proto, ms(time.Since(start)), r.Header.Get("Alt-Svc"))
	bye()
	c, bye = client("h3")
	defer bye()
	start = time.Now()
	r, _ = get(c, url)
	fmt.Printf("다음: %s, %3.0fms\n", r.Proto, ms(time.Since(start)))
}
