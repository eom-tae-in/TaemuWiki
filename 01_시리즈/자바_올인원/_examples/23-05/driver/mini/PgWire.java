package mini;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.*;

/**
 * PostgreSQL 프론트엔드/백엔드 프로토콜 3.0의 아주 작은 부분: 시작(trust 인증), 단순 질의(Q), 확장 질의(Parse·Bind·Execute·Sync), 종료.
 * 실제 드라이버(pgjdbc)가 하는 일의 뼈대만 보여 주려는 실습용이에요. TLS·암호 인증·이진 형식·COPY는 없어요.
 */
public final class PgWire implements Closeable {
    public record Result(List<String> columns, List<Integer> typeOids, List<String[]> rows, String tag) {}

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    public final List<String> trace = new ArrayList<>();      // 오간 메시지 기록(종류·크기)
    public boolean tracing;
    public char txStatus = 'I';                                // I 유휴, T 트랜잭션 중, E 실패한 트랜잭션
    public final Map<String, String> params = new LinkedHashMap<>();
    public int backendPid;

    public PgWire(String host, int port, String user, String db, boolean tracing) throws IOException, SQLException {
        this.tracing = tracing;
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
        readUntilReady(null);
    }

    public Result simpleQuery(String sql) throws IOException, SQLException {
        byte[] q = (sql + "\0").getBytes(StandardCharsets.UTF_8);
        out.write('Q');
        out.writeInt(q.length + 4);
        out.write(q);
        out.flush();
        note("→ Query(Q) \"" + sql + "\"", q.length + 5);
        Result[] last = new Result[1];
        readUntilReady(last);
        return last[0];
    }

    /** 확장 질의: SQL 문장과 매개변수 값이 따로따로 가요. 값은 글자 형식으로 보내요. */
    public Result extendedQuery(String sql, List<String> values) throws IOException, SQLException {
        ByteArrayOutputStream p = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(p);
        cstr(d, "");                                           // 이름 없는 준비된 문장
        cstr(d, sql);
        d.writeShort(0);                                       // 매개변수 타입은 서버가 추론
        msg('P', p.toByteArray(), "→ Parse(P) \"" + sql + "\"");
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
            shown.add("'" + v + "'(" + vb.length + "바이트)");
        }
        e.writeShort(0);                                       // 결과 형식: 모두 글자
        msg('B', bnd.toByteArray(), "→ Bind(B) 값 " + shown);
        msg('D', new byte[] { 'P', 0 }, "→ Describe(D) 포털");
        msg('E', new byte[] { 0, 0, 0, 0, 0 }, "→ Execute(E) 행 제한 없음");
        msg('S', new byte[0], "→ Sync(S)");
        out.flush();
        Result[] last = new Result[1];
        readUntilReady(last);
        return last[0];
    }

    private void msg(char type, byte[] body, String label) throws IOException {
        out.write(type);
        out.writeInt(body.length + 4);
        out.write(body);
        note(label, body.length + 5);
    }

    private void readUntilReady(Result[] last) throws IOException, SQLException {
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
                case 'K' -> { backendPid = b.readInt(); note("← BackendKeyData(K) pid", len + 1); }
                case 'T' -> {
                    cols.clear(); oids.clear(); rows.clear();
                    int n = b.readShort();
                    for (int i = 0; i < n; i++) { cols.add(cstr(b)); b.readInt(); b.readShort(); oids.add(b.readInt()); b.readShort(); b.readInt(); b.readShort(); }
                    note("← RowDescription(T) 열 " + n + "개 " + cols, len + 1);
                }
                case 'D' -> {
                    int n = b.readShort();
                    String[] row = new String[n];
                    for (int i = 0; i < n; i++) { int l = b.readInt(); row[i] = l < 0 ? null : new String(b.readNBytes(l), StandardCharsets.UTF_8); }
                    rows.add(row);
                    note("← DataRow(D) " + Arrays.toString(row), len + 1);
                }
                case 'C' -> { String tag = cstr(b); note("← CommandComplete(C) \"" + tag + "\"", len + 1); if (last != null) last[0] = new Result(List.copyOf(cols), List.copyOf(oids), List.copyOf(rows), tag); }
                case '1' -> note("← ParseComplete(1)", len + 1);
                case '2' -> note("← BindComplete(2)", len + 1);
                case 'n' -> note("← NoData(n)", len + 1);
                case 'I' -> { note("← EmptyQueryResponse(I)", len + 1); if (last != null) last[0] = new Result(List.of(), List.of(), List.of(), ""); }
                case 'N' -> note("← NoticeResponse(N)", len + 1);
                case 'E' -> {
                    Map<Character, String> f = new HashMap<>();
                    int code;
                    while ((code = b.read()) > 0) f.put((char) code, cstr(b));
                    error = new SQLException(f.get('M'), f.get('C'));
                    note("← ErrorResponse(E) " + f.get('C') + " " + f.get('M'), len + 1);
                }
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

    private void note(String s, int bytes) { if (tracing) trace.add(String.format("%-60s %4d바이트", s, bytes)); }

    private static void cstr(DataOutputStream d, String s) throws IOException { d.write(s.getBytes(StandardCharsets.UTF_8)); d.write(0); }

    private static String cstr(DataInputStream d) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        int c;
        while ((c = d.read()) > 0) o.write(c);
        return o.toString(StandardCharsets.UTF_8);
    }

    @Override
    public void close() throws IOException {
        try { out.write('X'); out.writeInt(4); out.flush(); } catch (IOException ignored) { }
        socket.close();
    }
}
