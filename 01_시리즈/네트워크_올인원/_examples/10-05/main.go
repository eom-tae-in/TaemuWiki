// QUIC과 TCP를 같은 회선에서 비교하는 실습 프로그램이에요. (PART 10의 10-05~10-09)
//
//	q serve <포트>                     TCP(TLS 1.3)와 QUIC으로 함께 기다려요
//	q ask   tcp|quic <주소:포트> [횟수]    연결하고 한 번 묻는 데 걸린 시간을 재요. 횟수가 2면 다시 연결해 봐요
//	q race  <주소:포트>                  QUIC을 먼저 시도하고, 0.3초 안에 안 되면 TCP도 시작해서 먼저 된 쪽을 써요
//	q pics  tcp|quic <주소:포트>          사진 세 장을 한 연결로 동시에 보내요. 하나가 사라지면 누가 멈추는지 봐요
//	q move  <주소:포트> <내 주소> <새 주소>    연결을 끊지 않고 내 IP 주소를 바꿔요
//	q send  <주소:포트> <KB>              한꺼번에 보내고 다 받았다는 답까지 재요
//	q late  <주소:포트>                  1.5초 쉬었다가 짧게 한 번 물어요. 그 사이 회선에 "버려라"를 부탁해요
//	q early <주소:포트>                  다시 연결하면서 조회와 주문을 기다리지 않고 보내요(0-RTT)
//	q stall <주소:포트>                  서버가 읽지 않는 스트림이 다른 스트림까지 막는지 봐요
//
// 환경 변수 LOG=1이면 주고받은 QUIC 패킷을, LOG=2면 혼잡 창의 변화를 한 줄씩 보여 줘요.
package main

import (
	"bufio"
	"context"
	"crypto/ed25519"
	"crypto/rand"
	"crypto/tls"
	"crypto/x509"
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"log"
	"math/big"
	"net"
	"os"
	"strconv"
	"time"

	"github.com/quic-go/quic-go"
)

func main() {
	log.SetFlags(0)
	if len(os.Args) < 3 {
		log.Fatal("사용법은 main.go 맨 위에 있어요")
	}
	switch a := os.Args; a[1] {
	case "serve":
		serve(a[2])
	case "ask":
		times := 1
		if len(a) > 4 {
			times, _ = strconv.Atoi(a[4])
		}
		ask(a[2], a[3], times)
	case "race":
		race(a[2])
	case "pics":
		pictures(a[2], a[3])
	case "send":
		size, _ := strconv.Atoi(a[3])
		send(a[2], size*1024)
	case "late":
		late(a[2])
	case "early":
		early(a[2])
	case "stall":
		stall(a[2])
	case "move":
		move(a[2], a[3], a[4])
	}
}

func must[T any](v T, err error) T {
	if err != nil {
		log.Fatal("실패: ", err)
	}
	return v
}

func ms(from time.Time) string {
	return fmt.Sprintf("%6.0fms", float64(time.Since(from).Microseconds())/1000)
}

// ---- 서버 ----

func serve(port string) {
	// 실습용 인증서예요. 켤 때마다 새로 만들고, 클라이언트는 검사하지 않아요
	pub, key, _ := ed25519.GenerateKey(rand.Reader)
	template := &x509.Certificate{SerialNumber: big.NewInt(1), DNSNames: []string{"lab"}, NotAfter: time.Now().Add(24 * time.Hour)}
	der := must(x509.CreateCertificate(rand.Reader, template, template, pub, key))
	conf := &tls.Config{Certificates: []tls.Certificate{{Certificate: [][]byte{der}, PrivateKey: key}}, NextProtos: []string{"lab"}}

	tcp := must(tls.Listen("tcp", ":"+port, conf))
	go func() {
		for {
			c := must(tcp.Accept())
			go handle(c, c.RemoteAddr, nil)
		}
	}()
	q := must(quic.ListenAddrEarly(":"+port, conf, &quic.Config{Allow0RTT: true, Tracer: tracer(), DisablePathMTUDiscovery: true}))
	fmt.Println("기다려요:", port)
	for {
		c := must(q.Accept(context.Background()))
		go func() {
			for {
				s, err := c.AcceptStream(context.Background())
				if err != nil {
					return
				}
				go handle(s, c.RemoteAddr, c.HandshakeComplete())
			}
		}()
	}
}

// 스트림 하나, 또는 TCP 연결 하나를 맡아요. 첫 바이트가 'A'면 조회, 'O'면 주문, 'P'면 사진 조각, 'B'면 큰 덩어리, 'S'면 읽지 않고 둬요
func handle(s io.ReadWriteCloser, from func() net.Addr, verified <-chan struct{}) {
	defer s.Close()
	in := bufio.NewReader(s)
	for {
		kind, err := in.ReadByte()
		if err != nil {
			return
		}
		if kind == 'B' { // 큰 덩어리: 길이(4바이트)만큼 읽고 답해요
			var size uint32
			binary.Read(in, binary.BigEndian, &size)
			io.CopyN(io.Discard, in, int64(size))
			fmt.Fprintln(s, "다 받음")
			continue
		}
		if kind == 'S' { // 바빠서 읽지 못하는 처리기 흉내예요
			time.Sleep(time.Minute)
			return
		}
		if kind == 'O' { // 주문은 두 번 하면 안 돼요. 상대가 확인된 뒤에만 처리해요
			start := time.Now()
			<-verified
			text, _ := in.ReadString('\n')
			fmt.Printf("주문 처리: %s, 상대 확인을 기다린 시간%s\n", text[:len(text)-1], ms(start))
			fmt.Fprintf(s, "답: %s", text)
			continue
		}
		if kind == 'A' {
			text, _ := in.ReadString('\n')
			fmt.Printf("%v에서 물음: %s", from(), text)
			fmt.Fprintf(s, "답: %s", text)
			continue
		}
		var h struct {
			Picture, Piece uint8
			Sent           int64
		}
		binary.Read(in, binary.BigEndian, &h)
		io.CopyN(io.Discard, in, pieceSize)
		fmt.Printf("사진 %d의 조각 %d: %3.0fms 만에 전달\n", h.Picture, h.Piece, float64(time.Now().UnixNano()-h.Sent)/1e6)
	}
}

// ---- 클라이언트 ----

var clientTLS = &tls.Config{InsecureSkipVerify: true, ServerName: "lab", NextProtos: []string{"lab"}, ClientSessionCache: tls.NewLRUClientSessionCache(4)}

// 길에 맞는 패킷 크기를 재는 패킷(DPLPMTUD)은 꺼요. 실제로는 켜 두는 것이 좋지만, 실습에서는 몇 번째 패킷인지 세기 어려워져요
var clientQUIC = &quic.Config{Tracer: tracer(), TokenStore: quic.NewLRUTokenStore(4, 4), DisablePathMTUDiscovery: true}

func ask(how, to string, times int) {
	for i := 1; i <= times; i++ {
		start := time.Now()
		var s io.ReadWriteCloser
		var note string
		if how == "tcp" {
			raw := must(net.Dial("tcp", to))
			note = "TCP 연결" + ms(start)
			c := tls.Client(raw, clientTLS)
			must(0, c.Handshake())
			note += ", TLS 끝" + ms(start)
			if c.ConnectionState().DidResume {
				note += " (이어서)"
			}
			s = c
		} else {
			c := must(quic.DialAddrEarly(context.Background(), to, clientTLS, clientQUIC))
			s = must(c.OpenStream())
			if i == 1 { // 처음에는 핸드셰이크를 기다렸다가 보내요. 다시 연결할 때는 기다리지 않고 0-RTT로 보내요
				<-c.HandshakeComplete()
				note = "핸드셰이크 끝" + ms(start)
			} else {
				note = "기다리지 않고 보냄" + ms(start)
				defer func() { fmt.Println("0-RTT를 서버가 받아 줬나요?", c.ConnectionState().Used0RTT) }()
			}
		}
		fmt.Fprintf(s, "A자전거 %d번 상태\n", i)
		must(bufio.NewReader(s).ReadString('\n'))
		fmt.Printf("%d번째 연결: %s, 답 도착%s\n", i, note, ms(start))
		time.Sleep(200 * time.Millisecond) // 다음 연결에 쓸 표(티켓)를 받을 시간이에요
	}
}

// 한 번 연결해서 표(티켓)를 받아 두고, 1.5초 뒤에 다시 연결하면서 조회와 주문을 곧바로 보내요
func early(to string) {
	ctx := context.Background()
	c := must(quic.DialAddr(ctx, to, clientTLS, clientQUIC))
	time.Sleep(200 * time.Millisecond)
	c.CloseWithError(0, "끝")
	time.Sleep(1300 * time.Millisecond) // 그 사이 서버를 다시 시작해 볼 수 있어요

	start := time.Now()
	c = must(quic.DialAddrEarly(ctx, to, clientTLS, clientQUIC))
	ask := func(c *quic.Conn, text string) error {
		s, err := c.OpenStream()
		if err != nil {
			return err
		}
		fmt.Fprintln(s, text)
		_, err = bufio.NewReader(s).ReadString('\n')
		if err == nil {
			fmt.Printf("%s의 답 도착%s\n", text[1:], ms(start))
		}
		return err
	}
	done := make(chan error, 2)
	both := func(c *quic.Conn) error {
		go func() { done <- ask(c, "A자전거 조회") }()
		go func() { done <- ask(c, "O자전거 주문") }()
		return errors.Join(<-done, <-done)
	}
	if err := both(c); errors.Is(err, quic.Err0RTTRejected) { // 거절되면 보낸 것이 모두 없던 일이 돼요. 직접 다시 보내요
		fmt.Println("서버가 0-RTT를 거절했어요. 다시 보내요" + ms(start))
		c = must(c.NextConnection(ctx))
		must(0, both(c))
	}
	fmt.Println("0-RTT를 서버가 받아 줬나요?", c.ConnectionState().Used0RTT)
}

// UDP가 막힌 곳에서도 쓸 수 있게, 조금 뒤에 TCP도 출발시켜요
func race(to string) {
	start := time.Now()
	ctx, stop := context.WithCancel(context.Background())
	defer stop() // 이긴 쪽을 쓰면 나머지는 그만둬요
	winner := make(chan string, 2)
	go func() {
		if _, err := quic.DialAddr(ctx, to, clientTLS, clientQUIC); err == nil {
			winner <- "QUIC"
		} else {
			fmt.Printf("QUIC 실패%s: %v\n", ms(start), err)
		}
	}()
	go func() {
		time.Sleep(300 * time.Millisecond)
		d := &tls.Dialer{Config: clientTLS}
		if _, err := d.DialContext(ctx, "tcp", to); err == nil {
			winner <- "TCP"
		}
	}()
	fmt.Printf("%s로 연결됨%s\n", <-winner, ms(start))
}

const pieceSize = 1000

func pictures(how, to string) {
	var streams [3]io.Writer
	if how == "tcp" {
		c := must(tls.Dial("tcp", to, clientTLS))
		c.NetConn().(*net.TCPConn).SetNoDelay(true)
		streams = [3]io.Writer{c, c, c} // 한 줄에 섞어 보내요
	} else {
		c := must(quic.DialAddr(context.Background(), to, clientTLS, clientQUIC))
		for i := range streams {
			streams[i] = must(c.OpenStream()) // 사진마다 줄이 따로예요
		}
	}
	time.Sleep(2 * time.Second) // 그 사이 회선에 "몇 번째를 버려라"를 부탁해요
	for piece := 1; piece <= 4; piece++ {
		for i, s := range streams {
			b := binary.BigEndian.AppendUint64([]byte{'P', byte(i + 1), byte(piece)}, uint64(time.Now().UnixNano()))
			s.Write(append(b, make([]byte, pieceSize)...))
			time.Sleep(10 * time.Millisecond)
		}
	}
	time.Sleep(time.Second)
}

func send(to string, size int) {
	c := must(quic.DialAddr(context.Background(), to, clientTLS, clientQUIC))
	time.Sleep(300 * time.Millisecond) // 연결 뒤의 뒷정리가 끝나길 기다려요
	s := must(c.OpenStream())
	start := time.Now()
	s.Write(append(binary.BigEndian.AppendUint32([]byte("B"), uint32(size)), make([]byte, size)...))
	must(bufio.NewReader(s).ReadString('\n'))
	fmt.Printf("%dKB를 다 받았다는 답까지%s\n", size/1024, ms(start))
}

func late(to string) {
	c := must(quic.DialAddr(context.Background(), to, clientTLS, clientQUIC))
	s := must(c.OpenStream())
	in := bufio.NewReader(s)
	question := func() string {
		start := time.Now()
		fmt.Fprint(s, "A안녕\n")
		must(in.ReadString('\n'))
		return ms(start)
	}
	for i := 0; i < 10; i++ {
		question() // 왕복 시간을 충분히 재 둬요
	}
	time.Sleep(1500 * time.Millisecond)
	fmt.Println("쉬었다가 한 물음의 답까지" + question())
}

// 서버가 읽지 않는 스트림에 계속 보내면서, 다른 스트림으로 물어봐요
func stall(to string) {
	c := must(quic.DialAddr(context.Background(), to, clientTLS, clientQUIC))
	question := func() {
		start := time.Now()
		s := must(c.OpenStream())
		s.SetDeadline(start.Add(2 * time.Second))
		fmt.Fprint(s, "A안녕\n")
		if _, err := bufio.NewReader(s).ReadString('\n'); err != nil {
			fmt.Printf("  물음: 2초 동안 답 없음 (%v)\n", err)
			return
		}
		fmt.Printf("  물음: 답까지%s\n", ms(start))
	}
	question()
	for i := 1; i <= 2; i++ {
		s := must(c.OpenStream())
		s.SetWriteDeadline(time.Now().Add(time.Second))
		n, _ := s.Write(append([]byte("S"), make([]byte, 1<<20)...)) // 1MB를 보내 봐요
		fmt.Printf("읽지 않는 스트림 %d: %dKB를 보내고 막힘\n", i, n/1024)
		question()
	}
}

// 휴대폰이 와이파이에서 LTE로 옮겨 가는 것처럼, 연결을 그대로 두고 내 주소를 바꿔요
func move(to, wifi, lte string) {
	ctx := context.Background()
	server := must(net.ResolveUDPAddr("udp", to))
	// quic.DialAddr로 연결하면 소켓 하나에 연결 하나라고 보고 내 연결 이름을 비워 둬요. 옮겨 다니려면 Transport를 직접 만들어요
	c := must(from(wifi).Dial(ctx, server, clientTLS, clientQUIC))
	s := must(c.OpenStream())
	in := bufio.NewReader(s)
	talk := func(text string) {
		start := time.Now()
		fmt.Fprintf(s, "A%s\n", text)
		must(in.ReadString('\n'))
		fmt.Printf("%s에서 물음, 답까지%s\n", text, ms(start))
	}
	talk(wifi)
	time.Sleep(300 * time.Millisecond)
	start := time.Now()
	path := must(c.AddPath(from(lte)))
	must(0, path.Probe(ctx)) // 새 길로 정말 오갈 수 있는지 확인해요
	fmt.Println("새 길 확인" + ms(start))
	must(0, path.Switch())
	talk(lte)
	c.CloseWithError(0, "끝")
	time.Sleep(50 * time.Millisecond)
}

func from(ip string) *quic.Transport {
	return &quic.Transport{Conn: must(net.ListenUDP("udp", &net.UDPAddr{IP: net.ParseIP(ip)}))}
}
