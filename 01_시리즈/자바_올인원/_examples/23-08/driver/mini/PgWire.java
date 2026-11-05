package mini;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.*;

/**
 * PostgreSQL 프론트엔드/백엔드 프로토콜 3.0의 아주 작은 부분: 시작(trust 인증), 단순 질의(Q), 확장 질의(Parse·Bind·Execute·Sync), 종료.
 * 23-06에서 더한 것: 배치 파이프라이닝(Bind·Execute 여러 번 + Sync 한 번), 행 수 제한 Execute로 조금씩 가져오기(포털), COPY FROM STDIN.
 * 23-08에서 더한 것: 질의 취소(CancelRequest — 새 연결로 pid와 비밀 키를 보내요), 소켓 읽기 시간 한도(setSoTimeout).
 * 실제 드라이버(pgjdbc)가 하는 일의 뼈대만 보여 주려는 실습용이에요. TLS·암호 인증·이진 형식·COPY는 없어요.
 */
public final class PgWire implements Closeable {
    public record Result(List<String> columns, List<Integer> typeOids, List<String[]> rows, String tag) {}
    public record BatchResult(List<String> tags, SQLException error) {}

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    public final List<String> trace = new ArrayList<>();      // 오간 메시지 기록(종류·크기)
    public boolean tracing;
    public char txStatus = 'I';                                // I 유휴, T 트랜잭션 중, E 실패한 트랜잭션
    public final Map<String, String> params = new LinkedHashMap<>();
    public int backendPid, secretKey;
    private final String host;
    private final int port;
    public boolean suspended;                                  // 마지막 Execute가 행 수 제한에 걸려 멈췄는지(PortalSuspended)
    public long roundTrips;                                    // 응답을 기다린 횟수(왕복)

    public PgWire(String host, int port, String user, String db, boolean tracing) throws IOException, SQLException {
        this.tracing = tracing;
        this.host = host;
        this.port = port;
        socket = new Socket(host, port);
        socket.setTcpNoDelay(true);
        in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        DataOutputStream b = new DataOutputStream(body);
        b.writeInt(196608);                                    // 프로토콜 3.0 = 3 << 16
        for (String s : new String[] { "user", user, "database", db, "client_encoding", "UTF8" }) cstr(b, s);
        b.write(0);
        out.writeInt(body.size() + 4);                         // 시작 메시지는 종류 바이트 없이 길이부터
        out.write(body.toByteArray());
        out.flush();
        note("→ StartupMessage", body.size() + 4);
        readUntilReady(null, null);
    }

    public Result simpleQuery(String sql) throws IOException, SQLException {
        byte[] q = (sql + "\0").getBytes(StandardCharsets.UTF_8);
        out.write('Q');
        out.writeInt(q.length + 4);
        out.write(q);
        out.flush();
        note("→ Query(Q) \"" + sql + "\"", q.length + 5);
        Result[] last = new Result[1];
        readUntilReady(last, null);
        return last[0];
    }

    /** 확장 질의: SQL 문장과 매개변수 값이 따로따로 가요. 값은 글자 형식으로 보내요. */
    public Result extendedQuery(String sql, List<String> values) throws IOException, SQLException { return openCursor(sql, values, 0); }

    /** 확장 질의를 보내되 Execute에 최대 행 수(fetch)를 줘요. 0이면 전부. 다 못 가져오면 suspended = true. */
    public Result openCursor(String sql, List<String> values, int fetch) throws IOException, SQLException {
        parse(sql);
        bind(values);
        msg('D', new byte[] { 'P', 0 }, "→ Describe(D) 포털");
        execute(fetch);
        msg('S', new byte[0], "→ Sync(S)");
        out.flush();
        Result[] last = new Result[1];
        readUntilReady(last, null);
        return last[0];
    }

    /** 멈춘 포털에서 다음 fetch개를 더 가져와요. 명시적 트랜잭션(BEGIN) 안에서만 포털이 Sync 뒤에도 살아 있어요. */
    public Result fetchMore(int fetch) throws IOException, SQLException {
        execute(fetch);
        msg('S', new byte[0], "→ Sync(S)");
        out.flush();
        Result[] last = new Result[1];
        readUntilReady(last, null);
        return last[0];
    }

    /** 배치: Parse 한 번, 값 묶음마다 Bind·Execute, Sync는 맨 끝에 한 번 — 응답을 기다리지 않고 이어 보내요(파이프라이닝). */
    public BatchResult pipeline(String sql, List<List<String>> batch) throws IOException, SQLException {
        parse(sql);
        for (List<String> values : batch) { bind(values); execute(0); }
        msg('S', new byte[0], "→ Sync(S)");
        out.flush();
        List<String> tags = new ArrayList<>();
        try { readUntilReady(null, tags); return new BatchResult(tags, null); }
        catch (SQLException e) { return new BatchResult(tags, e); }   // 오류 뒤의 메시지는 서버가 Sync까지 건너뛰어요
    }

    /** COPY … FROM STDIN: 질의 → CopyInResponse(G) → CopyData(d) 여러 개 → CopyDone(c) → CommandComplete "COPY n". */
    public String copyIn(String sql, InputStream data) throws IOException, SQLException {
        byte[] q = (sql + "\0").getBytes(StandardCharsets.UTF_8);
        out.write('Q'); out.writeInt(q.length + 4); out.write(q); out.flush();
        roundTrips++;
        SQLException error = null;
        while (true) {
            int type = in.read();
            if (type < 0) throw new EOFException("서버가 연결을 닫음");
            byte[] body = in.readNBytes(in.readInt() - 4);
            if (type == 'G') break;
            if (type == 'E') error = errorOf(body);
            if (type == 'Z') { txStatus = (char) body[0]; throw error != null ? error : new SQLException("COPY를 시작하지 못했어요", "08P01"); }
        }
        byte[] buf = new byte[64 * 1024];
        for (int n; (n = data.read(buf)) > 0; ) { out.write('d'); out.writeInt(n + 4); out.write(buf, 0, n); }
        out.write('c'); out.writeInt(4); out.flush();
        Result[] last = new Result[1];
        readUntilReady(last, null);
        return last[0].tag();
    }

    private void parse(String sql) throws IOException {
        ByteArrayOutputStream p = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(p);
        cstr(d, "");                                           // 이름 없는 준비된 문장
        cstr(d, sql);
        d.writeShort(0);                                       // 매개변수 타입은 서버가 추론
        msg('P', p.toByteArray(), "→ Parse(P) \"" + sql + "\"");
    }

    private void execute(int maxRows) throws IOException {
        msg('E', new byte[] { 0, (byte) (maxRows >>> 24), (byte) (maxRows >>> 16), (byte) (maxRows >>> 8), (byte) maxRows }, "→ Execute(E) " + (maxRows == 0 ? "행 제한 없음" : "최대 " + maxRows + "행"));
    }

    private void bind(List<String> values) throws IOException {
        ByteArrayOutputStream bnd = new ByteArrayOutputStream();
        DataOutputStream e = new DataOutputStream(bnd);
        cstr(e, "");                                           // 포털 이름
        cstr(e, "");                                           // 문장 이름
        e.writeShort(0);                                       // 매개변수 형식: 모두 글자
        e.writeShort(values.size());
        List<String> shown = new ArrayList<>();
        for (String v : values) {
            if (v == null) { e.writeInt(-1); shown.add("NULL"); continue; }
            byte[] vb = v.getBytes(StandardCharsets.UTF_8);
            e.writeInt(vb.length);
            e.write(vb);
            if (tracing) shown.add("'" + v + "'(" + vb.length + "바이트)");
        }
        e.writeShort(0);                                       // 결과 형식: 모두 글자
        msg('B', bnd.toByteArray(), tracing ? "→ Bind(B) 값 " + shown : "→ Bind(B)");
    }

    private void msg(char type, byte[] body, String label) throws IOException {
        out.write(type);
        out.writeInt(body.length + 4);
        out.write(body);
        note(label, body.length + 5);
    }

    /** ReadyForQuery(Z)까지 읽어요. last: 마지막 결과, tags: CommandComplete 태그를 모두 모을 목록(배치용). */
    private void readUntilReady(Result[] last, List<String> tags) throws IOException, SQLException {
        roundTrips++;
        suspended = false;
        List<String> cols = new ArrayList<>();
        List<Integer> oids = new ArrayList<>();
        List<String[]> rows = new ArrayList<>();
        SQLException error = null;
        while (true) {
            int type = in.read();
            if (type < 0) { if (error != null) throw error; throw new EOFException("서버가 연결을 닫음"); }   // 닫기 직전에 온 오류가 있으면 그걸 알려요
            int len = in.readInt();
            byte[] body = in.readNBytes(len - 4);
            DataInputStream b = new DataInputStream(new ByteArrayInputStream(body));
            switch (type) {
                case 'R' -> { int code = b.readInt(); note("← Authentication(R) " + (code == 0 ? "Ok" : "요구 " + code), len + 1); if (code != 0) throw new SQLException("trust 인증만 지원해요(코드 " + code + ")", "28000"); }
                case 'S' -> { String k = cstr(b), v = cstr(b); params.put(k, v); note("← ParameterStatus(S) " + k, len + 1); }
                case 'K' -> { backendPid = b.readInt(); secretKey = b.readInt(); note("← BackendKeyData(K) pid·비밀 키", len + 1); }
                case 'T' -> {
                    cols = new ArrayList<>(); oids = new ArrayList<>(); rows = new ArrayList<>();
                    int n = b.readShort();
                    for (int i = 0; i < n; i++) { cols.add(cstr(b)); b.readInt(); b.readShort(); oids.add(b.readInt()); b.readShort(); b.readInt(); b.readShort(); }
                    if (tracing) note("← RowDescription(T) 열 " + n + "개 " + cols, len + 1);
                }
                case 'D' -> {
                    int n = b.readShort();
                    String[] row = new String[n];
                    for (int i = 0; i < n; i++) { int l = b.readInt(); row[i] = l < 0 ? null : new String(b.readNBytes(l), StandardCharsets.UTF_8); }
                    rows.add(row);
                    if (tracing) note("← DataRow(D) " + Arrays.toString(row), len + 1);
                }
                case 'C' -> {
                    String tag = cstr(b);
                    if (tracing) note("← CommandComplete(C) \"" + tag + "\"", len + 1);
                    if (tags != null) tags.add(tag);
                    if (last != null) last[0] = new Result(cols, oids, rows, tag);
                }
                case 's' -> { suspended = true; note("← PortalSuspended(s)", len + 1); if (last != null) last[0] = new Result(cols, oids, rows, ""); }
                case '1' -> note("← ParseComplete(1)", len + 1);
                case '2' -> note("← BindComplete(2)", len + 1);
                case 'n' -> note("← NoData(n)", len + 1);
                case 'I' -> { note("← EmptyQueryResponse(I)", len + 1); if (last != null) last[0] = new Result(List.of(), List.of(), List.of(), ""); }
                case 'N' -> note("← NoticeResponse(N)", len + 1);
                case 'E' -> { error = errorOf(body); note("← ErrorResponse(E) " + error.getSQLState() + " " + error.getMessage(), len + 1); }
                case 'Z' -> {
                    txStatus = (char) body[0];
                    note("← ReadyForQuery(Z) 상태 " + txStatus, len + 1);
                    if (error != null) throw error;
                    return;
                }
                default -> note("← 메시지 '" + (char) type + "'", len + 1);
            }
        }
    }

    private static SQLException errorOf(byte[] body) throws IOException {
        DataInputStream b = new DataInputStream(new ByteArrayInputStream(body));
        Map<Character, String> f = new HashMap<>();
        for (int code; (code = b.read()) > 0; ) f.put((char) code, cstr(b));
        return new SQLException(f.get('M'), f.get('C'));
    }

    private void note(String s, int bytes) { if (tracing) trace.add(String.format("%-60s %4d바이트", s, bytes)); }   // 많이 불리는 곳은 tracing일 때만 글자를 만들어요

    private static void cstr(DataOutputStream d, String s) throws IOException { d.write(s.getBytes(StandardCharsets.UTF_8)); d.write(0); }

    private static String cstr(DataInputStream d) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int c;
        while ((c = d.read()) > 0) o.write(c);
        return o.toString(StandardCharsets.UTF_8);
    }

    /** 실행 중인 질의 취소: 새 TCP 연결로 CancelRequest(길이 16, 코드 80877102, pid, 비밀 키)를 보내고 바로 닫아요. 결과는 원래 연결에 오류(57014)로 와요. */
    public void cancel() throws IOException {
        try (Socket s = new Socket(host, port); DataOutputStream o = new DataOutputStream(s.getOutputStream())) {
            o.writeInt(16);
            o.writeInt(80877102);
            o.writeInt(backendPid);
            o.writeInt(secretKey);
            o.flush();
        }
    }

    /** 0이면 무한히 기다려요. 넘으면 SocketTimeoutException — 그 뒤 이 연결의 메시지 경계는 알 수 없어서 버려야 해요. */
    public void setSoTimeout(int ms) throws IOException { socket.setSoTimeout(ms); }

    @Override
    public void close() throws IOException {
        try { out.write('X'); out.writeInt(4); out.flush(); } catch (IOException ignored) { }
        socket.close();
    }
}
