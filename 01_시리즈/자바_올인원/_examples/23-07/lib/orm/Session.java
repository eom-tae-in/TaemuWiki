package orm;

import java.lang.annotation.*;
import java.lang.reflect.*;
import java.sql.*;
import java.util.*;

/**
 * JPA·Hibernate의 영속성 컨텍스트(EntityManager / Session)를 아주 작게 줄인 것.
 *   식별자 지도: 같은 id는 같은 객체 하나 · 스냅숏 비교로 바뀐 열만 UPDATE(변경 감지) · persist는 flush 때 INSERT(쓰기 지연)
 *   @OneToMany 컬렉션은 처음 쓸 때 불러오기(지연 로딩) · batchSize > 1이면 여러 부모의 컬렉션을 IN으로 한 번에
 * 실제 Hibernate의 바이트코드 프록시, JPQL, 2차 캐시, 연관 관계 쓰기 같은 것은 없어요.
 */
public final class Session implements AutoCloseable {
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE) public @interface Table { String value(); }
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.FIELD) public @interface OneToMany { Class<?> target(); String joinColumn(); }

    public static final class LazyInitializationException extends RuntimeException { LazyInitializationException(String m) { super(m); } }

    private final Connection c;
    private final int batchSize;
    private final Map<String, Object> identity = new LinkedHashMap<>();                 // "Team#1" → 객체
    private final Map<Object, Object[]> snapshot = new IdentityHashMap<>();              // 불러온 순간의 열 값
    private final List<Object> pendingInserts = new ArrayList<>();
    private final List<LazyList> lazyLists = new ArrayList<>();
    private boolean open = true;

    public Session(Connection c, int batchSize) { this.c = c; this.batchSize = batchSize; }

    // ── 매핑 정보 ────────────────────────────────────────────────
    static String table(Class<?> t) { return t.getAnnotation(Table.class).value(); }
    static String column(Field f) { return f.getName().replaceAll("([A-Z])", "_$1").toLowerCase(); }
    static List<Field> columns(Class<?> t) {
        List<Field> fs = new ArrayList<>();
        for (Field f : t.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && f.getAnnotation(OneToMany.class) == null) { f.setAccessible(true); fs.add(f); }
        return fs;
    }
    static String camel(String col) {                                                // team_id → teamId
        StringBuilder sb = new StringBuilder();
        for (String part : col.split("_")) sb.append(sb.isEmpty() ? part : Character.toUpperCase(part.charAt(0)) + part.substring(1));
        return sb.toString();
    }
    static Object idOf(Object e) throws Exception { Field f = e.getClass().getDeclaredField("id"); f.setAccessible(true); return f.get(e); }

    // ── 읽기 ────────────────────────────────────────────────────
    public <T> T find(Class<T> type, long id) throws Exception {
        Object hit = identity.get(type.getSimpleName() + "#" + id);
        if (hit != null) return type.cast(hit);                                     // 1차 캐시: SQL 없이
        List<T> r = select(type, "SELECT * FROM " + table(type) + " WHERE id = ?", List.of(id), "");
        return r.isEmpty() ? null : r.get(0);
    }

    public <T> List<T> findAll(Class<T> type) throws Exception {
        return select(type, "SELECT * FROM " + table(type) + " ORDER BY id", List.of(), "");
    }

    /** 부모와 컬렉션을 JOIN 한 번으로(JPQL의 join fetch). */
    public <T> List<T> findAllFetch(Class<T> type, String collection) throws Exception {
        Field cf = type.getDeclaredField(collection);
        OneToMany rel = cf.getAnnotation(OneToMany.class);
        StringBuilder sql = new StringBuilder("SELECT ");
        for (Field f : columns(type)) sql.append("p.").append(column(f)).append(" AS p_").append(column(f)).append(", ");
        for (Field f : columns(rel.target())) sql.append("c.").append(column(f)).append(" AS c_").append(column(f)).append(", ");
        sql.setLength(sql.length() - 2);
        sql.append(" FROM ").append(table(type)).append(" p LEFT JOIN ").append(table(rel.target())).append(" c ON c.").append(rel.joinColumn())
           .append(" = p.id ORDER BY p.id, c.id");
        List<T> parents = new ArrayList<>();
        Map<Object, List<Object>> children = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql.toString()); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                T parent = materialize(type, rs, "p_");
                Object pid = idOf(parent);
                if (!children.containsKey(pid)) { children.put(pid, new ArrayList<>()); parents.add(parent); }
                if (rs.getString("c_id") != null) children.get(pid).add(materialize(rel.target(), rs, "c_"));
            }
        }
        for (T p : parents) { cf.setAccessible(true); ((LazyList) cf.get(p)).fill(children.get(idOf(p))); }
        return parents;
    }

    private <T> List<T> select(Class<T> type, String sql, List<Object> args, String prefix) throws Exception {
        List<T> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(materialize(type, rs, prefix)); }
        }
        return out;
    }

    private <T> T materialize(Class<T> type, ResultSet rs, String prefix) throws Exception {
        String key = type.getSimpleName() + "#" + rs.getString(prefix + "id");
        Object hit = identity.get(key);
        if (hit != null) return type.cast(hit);                                     // 같은 행 = 같은 객체
        T e = type.getDeclaredConstructor().newInstance();
        List<Field> cols = columns(type);
        Object[] snap = new Object[cols.size()];
        for (int i = 0; i < cols.size(); i++) {
            String s = rs.getString(prefix + column(cols.get(i)));
            Object v = s == null ? null : cols.get(i).getType() == Long.class ? Long.valueOf(s) : s;
            cols.get(i).set(e, v);
            snap[i] = v;
        }
        for (Field f : type.getDeclaredFields()) {
            OneToMany rel = f.getAnnotation(OneToMany.class);
            if (rel == null) continue;
            LazyList l = new LazyList(this, rel, idOf(e));
            lazyLists.add(l);
            f.setAccessible(true);
            f.set(e, l);
        }
        identity.put(key, e);
        snapshot.put(e, snap);
        return e;
    }

    /** 지연 컬렉션 불러오기. batchSize > 1이면 아직 안 불러온 같은 종류 컬렉션을 batchSize개까지 IN으로 한 번에. */
    void load(LazyList first) {
        if (!open) throw new LazyInitializationException("세션이 닫혀서 컬렉션을 불러올 수 없어요(부모 id " + first.ownerId + ")");
        try {
            List<LazyList> group = new ArrayList<>(List.of(first));
            if (batchSize > 1)
                for (LazyList l : lazyLists) if (group.size() < batchSize && l != first && !l.loaded && l.rel.equals(first.rel)) group.add(l);
            String in = String.join(", ", Collections.nCopies(group.size(), "?"));
            String sql = "SELECT * FROM " + table(first.rel.target()) + " WHERE " + first.rel.joinColumn() + (group.size() == 1 ? " = ?" : " IN (" + in + ")") + " ORDER BY id";
            List<Object> ids = new ArrayList<>();
            for (LazyList l : group) ids.add(l.ownerId);
            Map<Object, List<Object>> byOwner = new HashMap<>();
            for (Object child : select(first.rel.target(), sql, ids, "")) {
                Field fk = child.getClass().getDeclaredField(camel(first.rel.joinColumn()));
                fk.setAccessible(true);
                byOwner.computeIfAbsent(fk.get(child), k -> new ArrayList<>()).add(child);
            }
            for (LazyList l : group) l.fill(byOwner.getOrDefault(l.ownerId, List.of()));
        } catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    // ── 쓰기 ────────────────────────────────────────────────────
    public void persist(Object e) { pendingInserts.add(e); }                         // SQL은 flush 때

    /** 쓰기 지연된 INSERT를 보내고, 불러온 엔티티마다 스냅숏과 비교해 바뀐 열만 UPDATE. */
    public void flush() throws Exception {
        for (Object e : pendingInserts) {
            List<Field> cols = columns(e.getClass());
            String sql = "INSERT INTO " + table(e.getClass()) + " (" + String.join(", ", cols.stream().map(Session::column).toList()) + ") VALUES ("
                    + String.join(", ", Collections.nCopies(cols.size(), "?")) + ")";
            try (PreparedStatement ps = c.prepareStatement(sql)) { for (int i = 0; i < cols.size(); i++) ps.setObject(i + 1, cols.get(i).get(e)); ps.executeUpdate(); }
            Object[] snap = new Object[cols.size()];
            for (int i = 0; i < cols.size(); i++) snap[i] = cols.get(i).get(e);
            identity.put(e.getClass().getSimpleName() + "#" + idOf(e), e);
            snapshot.put(e, snap);
        }
        pendingInserts.clear();
        for (Map.Entry<Object, Object[]> en : snapshot.entrySet()) {
            Object e = en.getKey();
            List<Field> cols = columns(e.getClass());
            List<Field> changed = new ArrayList<>();
            for (int i = 0; i < cols.size(); i++) if (!Objects.equals(cols.get(i).get(e), en.getValue()[i])) changed.add(cols.get(i));
            if (changed.isEmpty()) continue;
            String sql = "UPDATE " + table(e.getClass()) + " SET " + String.join(", ", changed.stream().map(f -> column(f) + " = ?").toList()) + " WHERE id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                int i = 1;
                for (Field f : changed) ps.setObject(i++, f.get(e));
                ps.setObject(i, idOf(e));
                ps.executeUpdate();
            }
            for (int i = 0; i < cols.size(); i++) en.getValue()[i] = cols.get(i).get(e);
        }
    }

    public boolean contains(Object e) { return snapshot.containsKey(e); }

    @Override public void close() { open = false; }

    /** 처음 쓰는 순간 Session에게 불러 달라고 하는 리스트. */
    public static final class LazyList extends AbstractList<Object> {
        final Session session;
        final OneToMany rel;
        final Object ownerId;
        List<Object> data;
        boolean loaded;

        LazyList(Session s, OneToMany rel, Object ownerId) { this.session = s; this.rel = rel; this.ownerId = ownerId; }
        void fill(List<Object> rows) { data = new ArrayList<>(rows); loaded = true; }
        private List<Object> data() { if (!loaded) session.load(this); return data; }
        @Override public Object get(int i) { return data().get(i); }
        @Override public int size() { return data().size(); }
        public boolean isLoaded() { return loaded; }
    }
}
