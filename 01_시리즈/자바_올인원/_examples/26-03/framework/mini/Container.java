package mini;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import mini.Annotations.Bean;
import mini.Annotations.Component;
import mini.Annotations.ConditionalOnClass;
import mini.Annotations.ConditionalOnMissingBean;
import mini.Annotations.ConditionalOnProperty;
import mini.Annotations.Configuration;
import mini.Annotations.Primary;
import mini.Annotations.Prototype;
import mini.Annotations.Transactional;
import mini.Annotations.Value;

/**
 * 연습용 미니 IoC 컨테이너. 스프링이 쓰는 자바 기능만으로 만들었어요:
 * 클래스 파일 읽기(스캔) · 리플렉션(생성자 주입) · 애너테이션 · 동적 프록시(AOP) · 클래스 경로 자원(자동 설정 목록).
 */
public final class Container {

    public static final class BeanException extends RuntimeException {
        BeanException(String message) { super(message); }
    }

    record Definition(String name, Class<?> type, Class<?> declaring, Method factory, boolean prototype, boolean primary, String origin) { }

    private final Properties props;
    private final ClassLoader cl;
    private final List<Definition> defs = new ArrayList<>();
    private final Map<Definition, Object> singletons = new LinkedHashMap<>();
    private final Deque<String> creating = new ArrayDeque<>();
    public final List<String> conditionReport = new ArrayList<>();
    public final List<String> txLog = Collections.synchronizedList(new ArrayList<>());
    public int scannedFiles, candidates;
    /** 시작이 실패해도 조건 보고서를 보여 주려고 마지막 컨테이너를 기억해요. */
    public static Container last;
    public long scanNanos, registerNanos, createNanos;

    private Container(Properties props, ClassLoader cl) {
        this.props = props;
        this.cl = cl;
    }

    /** 스캔 → 사용자 빈 등록 → 자동 설정 등록(조건 평가) → 싱글톤 미리 만들기. */
    public static Container run(List<Path> packageDirs, String pkg, ClassLoader cl, Properties props) throws Exception {
        Container c = new Container(props, cl);
        last = c;
        long t0 = System.nanoTime();
        List<String> names = new ArrayList<>();
        for (Path dir : packageDirs) names.addAll(c.scan(dir, pkg));
        long t1 = System.nanoTime();
        for (String n : names) c.register(Class.forName(n, false, cl), "스캔");
        for (String n : c.autoConfigNames()) c.register(Class.forName(n, false, cl), "자동 설정");
        long t2 = System.nanoTime();
        for (Definition d : List.copyOf(c.defs)) if (!d.prototype()) c.instance(d);
        long t3 = System.nanoTime();
        c.scanNanos = t1 - t0;
        c.registerNanos = t2 - t1;
        c.createNanos = t3 - t2;
        return c;
    }

    // ---------- 스캔: 클래스를 불러오지 않고 클래스 파일만 읽어요(스프링은 ASM으로 같은 일을 해요) ----------

    private List<String> scan(Path dir, String pkg) throws IOException {
        List<String> found = new ArrayList<>();
        boolean byLoading = "load".equals(System.getProperty("mini.scan"));   // 비교용: 클래스를 전부 로딩해서 확인
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
                scannedFiles++;
                if (byLoading) {
                    String rel = dir.relativize(p).toString().replace('\\', '.').replace('/', '.');
                    String name = pkg + "." + rel.substring(0, rel.length() - ".class".length());
                    try {
                        Class<?> k = Class.forName(name, false, cl);
                        if (k.isAnnotationPresent(Component.class) || k.isAnnotationPresent(Configuration.class)) found.add(name);
                    } catch (ClassNotFoundException e) {
                        throw new IOException(e);
                    }
                    continue;
                }
                ClassModel cm = ClassFile.of().parse(Files.readAllBytes(p));
                boolean hit = cm.findAttribute(Attributes.runtimeVisibleAnnotations()).map(a -> a.annotations().stream()
                        .map(an -> an.className().stringValue())
                        .anyMatch(n -> n.equals("Lmini/Annotations$Component;") || n.equals("Lmini/Annotations$Configuration;")))
                        .orElse(false);
                if (hit) found.add(cm.thisClass().asInternalName().replace('/', '.'));
            }
        }
        candidates += found.size();
        return found;
    }

    private List<String> autoConfigNames() throws IOException {
        List<String> names = new ArrayList<>();
        Enumeration<URL> urls = cl.getResources("META-INF/mini/auto-config.imports");
        while (urls.hasMoreElements()) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(urls.nextElement().openStream(), StandardCharsets.UTF_8))) {
                r.lines().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).forEach(names::add);
            }
        }
        return names;
    }

    // ---------- 등록과 조건 ----------

    private void register(Class<?> c, String origin) {
        String why = conditionsFail(c, c.getSimpleName());
        if (why != null) {
            if (origin.equals("자동 설정")) conditionReport.add(c.getSimpleName() + " 건너뜀: " + why);
            return;
        }
        if (c.isAnnotationPresent(Component.class) || c.isAnnotationPresent(Configuration.class)) {
            defs.add(new Definition(decap(c.getSimpleName()), c, null, null, c.isAnnotationPresent(Prototype.class),
                    c.isAnnotationPresent(Primary.class), origin));
        }
        if (c.isAnnotationPresent(Configuration.class)) {
            for (Method m : Arrays.stream(c.getDeclaredMethods()).filter(m -> m.isAnnotationPresent(Bean.class))
                    .sorted((a, b) -> a.getName().compareTo(b.getName())).toList()) {
                String mwhy = conditionsFail(m, c.getSimpleName() + "." + m.getName());
                if (mwhy != null) {
                    if (origin.equals("자동 설정")) conditionReport.add(c.getSimpleName() + "." + m.getName() + "() 건너뜀: " + mwhy);
                    continue;
                }
                defs.add(new Definition(m.getName(), m.getReturnType(), c, m, false, m.isAnnotationPresent(Primary.class), origin));
                if (origin.equals("자동 설정")) conditionReport.add(c.getSimpleName() + "." + m.getName() + "() 등록 → " + m.getReturnType().getSimpleName());
            }
        }
    }

    private String conditionsFail(java.lang.reflect.AnnotatedElement e, String where) {
        ConditionalOnClass oc = e.getAnnotation(ConditionalOnClass.class);
        if (oc != null) for (String n : oc.value()) {
            try { Class.forName(n, false, cl); } catch (ClassNotFoundException x) { return "@ConditionalOnClass(" + n + ") 클래스 경로에 없음"; }
        }
        ConditionalOnProperty op = e.getAnnotation(ConditionalOnProperty.class);
        if (op != null) {
            String v = property(op.name());
            boolean ok = v == null ? op.matchIfMissing() : v.equals(op.havingValue());
            if (!ok) return "@ConditionalOnProperty(" + op.name() + "=" + op.havingValue() + ") 현재 값 " + v;
        }
        ConditionalOnMissingBean mb = e.getAnnotation(ConditionalOnMissingBean.class);
        if (mb != null) for (Class<?> t : mb.value()) {
            List<Definition> existing = defs.stream().filter(d -> t.isAssignableFrom(d.type())).toList();
            if (!existing.isEmpty()) return "@ConditionalOnMissingBean(" + t.getSimpleName() + ") 이미 있음: " + existing.getFirst().name() + "(" + existing.getFirst().origin() + ")";
        }
        return null;
    }

    // ---------- 꺼내기와 만들기 ----------

    public <T> T getBean(Class<T> type) {
        return type.cast(instance(find(type)));
    }

    public boolean has(Class<?> type) {
        return defs.stream().anyMatch(d -> type.isAssignableFrom(d.type()));
    }

    public Class<?> typeOf(String name) {
        return defs.stream().filter(d -> d.name().equals(name)).map(Definition::type).findFirst().orElse(null);
    }

    public List<String> beanNames() {
        return defs.stream().map(d -> d.name() + (d.origin().equals("자동 설정") ? "*" : "")).toList();
    }

    private Definition find(Class<?> type) {
        List<Definition> cands = defs.stream().filter(d -> type.isAssignableFrom(d.type())).toList();
        if (cands.isEmpty()) throw new BeanException("빈 없음: " + type.getName() + chain());
        if (cands.size() > 1) {
            List<Definition> primary = cands.stream().filter(Definition::primary).toList();
            if (primary.size() == 1) return primary.getFirst();
            throw new BeanException("후보가 " + cands.size() + "개: " + type.getSimpleName() + " " + cands.stream().map(Definition::name).toList() + chain());
        }
        return cands.getFirst();
    }

    private String chain() {
        if (creating.isEmpty()) return "";
        List<String> c = new ArrayList<>(creating);
        Collections.reverse(c);
        return " (만드는 중: " + String.join(" → ", c) + ")";
    }

    private Object instance(Definition d) {
        if (!d.prototype() && singletons.containsKey(d)) return singletons.get(d);
        if (creating.contains(d.name())) {
            List<String> c = new ArrayList<>(creating);
            Collections.reverse(c);
            c.add(d.name());
            throw new BeanException("순환 참조: " + String.join(" → ", c));
        }
        creating.push(d.name());
        try {
            Object obj;
            if (d.factory() != null) {
                Object config = instance(find(d.declaring()));
                Method m = d.factory();
                m.setAccessible(true);
                obj = m.invoke(config, args(m.getParameters()));
            } else {
                Constructor<?>[] ctors = d.type().getDeclaredConstructors();
                if (ctors.length != 1) throw new BeanException(d.type().getSimpleName() + ": 생성자가 하나여야 해요");
                Constructor<?> ctor = ctors[0];
                ctor.setAccessible(true);
                obj = ctor.newInstance(args(ctor.getParameters()));
            }
            obj = maybeProxy(d, obj);
            if (!d.prototype()) singletons.put(d, obj);
            return obj;
        } catch (InvocationTargetException e) {
            throw new BeanException(d.name() + " 생성 중 예외: " + e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new BeanException(d.name() + " 생성 실패: " + e);
        } finally {
            creating.pop();
        }
    }

    private Object[] args(Parameter[] params) {
        Object[] a = new Object[params.length];
        for (int i = 0; i < params.length; i++) {
            Value v = params[i].getAnnotation(Value.class);
            a[i] = v != null ? convert(placeholder(v.value()), params[i].getType()) : instance(find(params[i].getType()));
        }
        return a;
    }

    private String property(String key) {
        String sys = System.getProperty(key);
        return sys != null ? sys : props.getProperty(key);
    }

    private String placeholder(String expr) {
        if (!expr.startsWith("${") || !expr.endsWith("}")) return expr;
        String body = expr.substring(2, expr.length() - 1);
        int colon = body.indexOf(':');
        String key = colon < 0 ? body : body.substring(0, colon);
        String v = property(key);
        if (v != null) return v;
        if (colon >= 0) return body.substring(colon + 1);
        throw new BeanException("설정 값 없음: " + key + chain());
    }

    private static Object convert(String s, Class<?> t) {
        if (t == String.class) return s;
        if (t == int.class || t == Integer.class) return Integer.parseInt(s);
        if (t == long.class || t == Long.class) return Long.parseLong(s);
        if (t == boolean.class || t == Boolean.class) return Boolean.parseBoolean(s);
        if (t == double.class || t == Double.class) return Double.parseDouble(s);
        throw new BeanException("바꿀 수 없는 타입: " + t);
    }

    // ---------- AOP: @Transactional 메서드가 있으면 인터페이스 프록시로 감싸요 ----------

    private Object maybeProxy(Definition d, Object target) {
        boolean tx = Arrays.stream(target.getClass().getMethods()).anyMatch(m -> m.isAnnotationPresent(Transactional.class));
        Class<?>[] ifaces = target.getClass().getInterfaces();
        if (!tx || ifaces.length == 0) return target;
        InvocationHandler h = (proxy, m, a) -> {
            Method impl = target.getClass().getMethod(m.getName(), m.getParameterTypes());
            if (!impl.isAnnotationPresent(Transactional.class)) return invoke(m, target, a);
            txLog.add("BEGIN " + d.name() + "." + m.getName());
            try {
                Object r = invoke(m, target, a);
                txLog.add("COMMIT " + d.name() + "." + m.getName());
                return r;
            } catch (Throwable e) {
                // 스프링의 기본 규칙을 흉내: 언체크 예외(RuntimeException·Error)는 롤백, 체크 예외는 커밋
                boolean rollback = e instanceof RuntimeException || e instanceof Error;
                txLog.add((rollback ? "ROLLBACK " : "COMMIT(체크 예외) ") + d.name() + "." + m.getName() + " (" + e.getClass().getSimpleName() + ")");
                throw e;
            }
        };
        return Proxy.newProxyInstance(cl, ifaces, h);
    }

    private static Object invoke(Method m, Object target, Object[] a) throws Throwable {
        try {
            return m.invoke(target, a);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static String decap(String s) {
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }
}
