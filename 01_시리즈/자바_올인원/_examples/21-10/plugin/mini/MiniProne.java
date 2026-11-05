package mini;

import com.sun.source.tree.*;
import com.sun.source.util.*;

import javax.lang.model.type.*;
import javax.tools.Diagnostic;
import java.util.Set;

/**
 * 아주 작은 Error Prone: javac 플러그인으로 컴파일 중에 구문 나무(AST)와 타입을 보고 경고
 *   javac -processorpath mini-prone.jar -Xplugin:MiniProne …
 */
public class MiniProne implements Plugin {
    static final Set<String> MUST_USE = Set.of("java.lang.String", "java.math.BigDecimal", "java.math.BigInteger", "java.time.LocalDate");

    @Override public String getName() { return "MiniProne"; }

    @Override public void init(JavacTask task, String... args) {
        Trees trees = Trees.instance(task);
        task.addTaskListener(new TaskListener() {
            @Override public void finished(TaskEvent e) {
                if (e.getKind() != TaskEvent.Kind.ANALYZE) return;                 // 타입이 다 정해진 뒤
                new TreePathScanner<Void, Void>() {
                    void report(Tree t, String rule, String msg) {
                        trees.printMessage(Diagnostic.Kind.WARNING, "[" + rule + "] " + msg, t, e.getCompilationUnit());
                    }
                    String type(Tree t) {
                        TypeMirror m = trees.getTypeMirror(new TreePath(getCurrentPath(), t));
                        return m == null ? "" : m.toString();
                    }
                    @Override public Void visitBinary(BinaryTree b, Void v) {
                        if ((b.getKind() == Tree.Kind.EQUAL_TO || b.getKind() == Tree.Kind.NOT_EQUAL_TO)
                                && type(b.getLeftOperand()).equals("java.lang.String") && type(b.getRightOperand()).equals("java.lang.String"))
                            report(b, "StringEquality", "문자열을 ==로 비교해요. equals()를 쓰세요");
                        return super.visitBinary(b, v);
                    }
                    @Override public Void visitExpressionStatement(ExpressionStatementTree s, Void v) {
                        if (s.getExpression() instanceof MethodInvocationTree mi && mi.getMethodSelect() instanceof MemberSelectTree ms) {
                            String owner = type(ms.getExpression());
                            if (MUST_USE.contains(owner)) report(s, "ReturnValueIgnored", owner.replaceAll(".*\\.", "") + "." + ms.getIdentifier() + "()의 반환값을 버렸어요. 불변 객체라 원본은 그대로예요");
                        }
                        return super.visitExpressionStatement(s, v);
                    }
                    @Override public Void visitCatch(CatchTree c, Void v) {
                        String t = type(c.getParameter().getType());
                        if ((t.equals("java.lang.Throwable") || t.equals("java.lang.Exception")) && c.getBlock().getStatements().isEmpty())
                            report(c, "EmptyCatch", t.replaceAll(".*\\.", "") + "을 잡고 아무것도 안 해요. 오류가 사라져요");
                        return super.visitCatch(c, v);
                    }
                }.scan(e.getCompilationUnit(), null);
            }
        });
    }
}
