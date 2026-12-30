// 33-07: 자전거의 위치를 1초에 50번 보내는 서버. TCP 443에서 HTTP/2와 WebSocket을, UDP 443에서 HTTP/3와 WebTransport를 받아요.
//
//	/hello         한 줄 답 (Java 클라이언트가 어느 버전으로 왔는지 적어 줘요)
//	/ws            WebSocket. 줄 하나에 차례로
//	/wt?by=stream  WebTransport. 소식마다 스트림 하나
//	/wt?by=data    WebTransport. 데이터그램
package main

import (
	"crypto/ecdsa"
	"crypto/elliptic"
	"crypto/rand"
	"crypto/sha256"
	"crypto/tls"
	"crypto/x509"
	"crypto/x509/pkix"
	"encoding/base64"
	"encoding/pem"
	"fmt"
	"log"
	"math/big"
	"net/http"
	"os"
	"strconv"
	"time"

	"github.com/quic-go/quic-go/http3"
	"github.com/quic-go/webtransport-go"
	"golang.org/x/net/websocket"
)

const name = "bike.example.com"

// 브라우저가 해시만 보고 믿어 주는 인증서는 ECDSA이고 14일을 넘지 않아야 해요
func cert() (tls.Certificate, []byte) {
	key, _ := ecdsa.GenerateKey(elliptic.P256(), rand.Reader)
	t := &x509.Certificate{SerialNumber: big.NewInt(time.Now().Unix()), Subject: pkix.Name{CommonName: name}, DNSNames: []string{name},
		NotBefore: time.Now().Add(-time.Hour), NotAfter: time.Now().Add(10 * 24 * time.Hour), IsCA: true, BasicConstraintsValid: true}
	der, err := x509.CreateCertificate(rand.Reader, t, t, &key.PublicKey, key)
	if err != nil {
		log.Fatal(err)
	}
	return tls.Certificate{Certificate: [][]byte{der}, PrivateKey: key}, der
}

// 소식 하나: 번호, 보낸 때(ms), 100바이트를 채우는 위치
func note(i int) []byte {
	return []byte(fmt.Sprintf("%-100s", fmt.Sprintf("%d %.3f 37.5665,126.9780", i, float64(time.Now().UnixMicro())/1000)))
}

func feed(r *http.Request, send func([]byte)) {
	n, _ := strconv.Atoi(r.URL.Query().Get("n"))
	tick := time.NewTicker(20 * time.Millisecond)
	defer tick.Stop()
	for i := 0; i < n; i++ {
		<-tick.C
		send(note(i))
	}
}

func main() {
	c, der := cert()
	sum := sha256.Sum256(der)
	os.WriteFile("/srv/ca.pem", pem.EncodeToMemory(&pem.Block{Type: "CERTIFICATE", Bytes: der}), 0o644)
	os.WriteFile("/srv/hash", []byte(base64.StdEncoding.EncodeToString(sum[:])), 0o644)
	conf := &tls.Config{Certificates: []tls.Certificate{c}}
	mux := http.NewServeMux()
	h3 := &http3.Server{Addr: ":443", TLSConfig: http3.ConfigureTLSConfig(conf.Clone()), Handler: mux}
	webtransport.ConfigureHTTP3Server(h3)
	wt := webtransport.Server{H3: h3, CheckOrigin: func(*http.Request) bool { return true }}

	mux.HandleFunc("/hello", func(w http.ResponseWriter, r *http.Request) {
		if r.ProtoMajor < 3 && !r.URL.Query().Has("quiet") {
			w.Header().Set("Alt-Svc", `h3=":443"; ma=3600`) // "다음에는 UDP 443으로 와도 돼요"
		}
		fmt.Fprintf(w, "%s로 받았어요\n", r.Proto)
	})
	mux.Handle("/ws", websocket.Server{Handler: func(s *websocket.Conn) {
		feed(s.Request(), func(b []byte) { websocket.Message.Send(s, string(b)) })
	}})
	mux.HandleFunc("/wt", func(w http.ResponseWriter, r *http.Request) {
		s, err := wt.Upgrade(w, r)
		if err != nil {
			log.Print("WebTransport를 열지 못했어요: ", err)
			return
		}
		if r.URL.Query().Get("by") == "data" {
			feed(r, func(b []byte) { s.SendDatagram(b) })
		} else {
			feed(r, func(b []byte) {
				if one, err := s.OpenUniStream(); err == nil {
					one.Write(b)
					one.Close()
				}
			})
		}
		time.Sleep(2 * time.Second)
		s.CloseWithError(0, "")
	})
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) { fmt.Fprint(w, "<!doctype html><title>bike</title>") })
	go func() { log.Fatal(wt.ListenAndServe()) }()
	web := &http.Server{Addr: ":443", TLSConfig: conf.Clone(), Handler: mux}
	log.Fatal(web.ListenAndServeTLS("", ""))
}
