// HTTP/3 요청을 손으로 만들어 보내고, 오간 바이트를 그대로 보여 줘요. (PART 12의 12-12)
//
//	h3 hello <주소:포트>    GET /hi 하나를 보내고 답의 조각을 하나씩 풀어요
//	h3 wait  <주소:포트>    쿠키를 번호로만 쓴 요청을 먼저 보내고, 쿠키의 내용은 1초 뒤에 보내요
package main

import (
	"context"
	"crypto/tls"
	"fmt"
	"io"
	"log"
	"os"
	"sync"
	"time"

	"github.com/quic-go/quic-go"
	"github.com/quic-go/quic-go/quicvarint"
)

const host = "api.example.com"

func main() {
	log.SetFlags(0)
	if len(os.Args) != 3 {
		log.Fatal("사용법은 main.go 맨 위에 있어요")
	}
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	conn := must(quic.DialAddr(ctx, os.Args[2], &tls.Config{ServerName: host, NextProtos: []string{"h3"},
		InsecureSkipVerify: true}, nil)) // 연습용 인증서라 확인을 껐어요. 실제 서비스에서는 끄지 않아요
	defer conn.CloseWithError(0x100, "")

	control := must(conn.OpenUniStream()) // 제어 스트림(종류 0): 맨 처음에 SETTINGS를 보내요
	control.Write([]byte{0x00, 0x04, 0x00})
	encoder := must(conn.OpenUniStream()) // 표에 적을 내용을 보내는 스트림(종류 2)
	encoder.Write([]byte{0x02})

	switch os.Args[1] {
	case "hello":
		settings := serverSettings(ctx, conn)
		head := request("/hi", false)
		fmt.Printf("서버의 SETTINGS      % x\n", settings)
		fmt.Printf("보낸 HEADERS %2d바이트 % x\n", len(head), head)
		show(send(ctx, conn, head))
	case "wait":
		start := time.Now()
		at := func(name string, body []byte) {
			fmt.Printf("%.1f초  %s의 답: %s", time.Since(start).Seconds(), name, body)
		}
		var both sync.WaitGroup
		both.Go(func() { at("번호로만 쓴 요청", content(send(ctx, conn, request("/cookie", true)))) })
		both.Go(func() { at("쿠키 없는 요청", content(send(ctx, conn, request("/cookie", false)))) })
		time.Sleep(time.Second)
		fmt.Printf("%.1f초  표에 cookie: color=blue를 적으라고 보냄\n", time.Since(start).Seconds())
		encoder.Write([]byte{0x3f, 0xe1, 0x1f})                       // 표의 크기는 4,096바이트
		encoder.Write(append([]byte{0xc5, 0x0a}, "color=blue"...)) // 늘 있는 표의 5번(cookie) 이름으로 새 줄을 적어요
		both.Wait()
	}
}

// request는 HEADERS 조각 하나를 만들어요. dynamic이면 쿠키를 새 표의 번호로만 써요.
func request(path string, dynamic bool) []byte {
	b := []byte{0x00, 0x00} // 새로 적는 표를 쓰지 않는다는 표시
	if dynamic {
		b = []byte{0x02, 0x00} // "표에 한 줄은 적혀 있어야 읽을 수 있어요"
	}
	b = append(b, 0xd1, 0xd7)                            // 17번 :method GET, 23번 :scheme https
	b = append(append(b, 0x51, byte(len(path))), path...) // 1번 이름(:path)에 값을 붙여요
	b = append(append(b, 0x50, byte(len(host))), host...) // 0번 이름(:authority)에 값을 붙여요
	if dynamic {
		b = append(b, 0x80) // 새로 적는 표의 첫 줄
	}
	return append([]byte{0x01, byte(len(b))}, b...) // 종류 1(HEADERS), 길이
}

func send(ctx context.Context, conn *quic.Conn, head []byte) io.Reader {
	s := must(conn.OpenStreamSync(ctx))
	s.Write(head)
	s.Close() // 요청은 여기까지예요
	return s
}

// frame은 조각 하나를 읽어요. 앞에는 종류와 길이뿐이에요.
func frame(r io.Reader) (kind uint64, body []byte, err error) {
	q := quicvarint.NewReader(r)
	if kind, err = quicvarint.Read(q); err != nil {
		return
	}
	n := must(quicvarint.Read(q))
	body = make([]byte, n)
	_, err = io.ReadFull(r, body)
	return
}

func show(r io.Reader) {
	for {
		kind, body, err := frame(r)
		if err != nil {
			return
		}
		name := map[uint64]string{0: "DATA", 1: "HEADERS"}[kind]
		fmt.Printf("받은 %s %2d바이트 %02x %02x % x\n", name, len(body)+2, kind, len(body), body)
	}
}

func content(r io.Reader) (all []byte) {
	for {
		kind, body, err := frame(r)
		if err != nil {
			return
		}
		if kind == 0 {
			all = append(all, body...)
		}
	}
}

func serverSettings(ctx context.Context, conn *quic.Conn) []byte {
	for {
		s := must(conn.AcceptUniStream(ctx))
		if kind := must(quicvarint.Read(quicvarint.NewReader(s))); kind == 0 {
			_, body, _ := frame(s)
			return body
		}
	}
}

func must[T any](v T, err error) T {
	if err != nil {
		log.Fatal("실패: ", err)
	}
	return v
}
