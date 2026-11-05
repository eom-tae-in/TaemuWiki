import java.lang.classfile.*;
import java.lang.constant.*;
import java.lang.invoke.*;

import static java.lang.constant.ConstantDescs.*;

public class Quiz {
    public static void main(String[] args) throws Throwable {
        ClassFile cf = ClassFile.of();
        byte[] v1 = cf.build(ClassDesc.of("Calc"), cb -> cb.withMethodBody("f", MethodTypeDesc.of(CD_int, CD_int),
                ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                b -> b.iload(0).iconst_2().imul().iconst_1().iadd().ireturn()));
        byte[] v2 = cf.transformClass(cf.parse(v1), ClassTransform.transformingMethodBodies((b, e) -> {
            if (e instanceof Instruction i && i.opcode() == Opcode.IMUL) b.iadd();
            else if (e instanceof Instruction i && i.opcode() == Opcode.IADD) b.imul();
            else b.with(e);
        }));
        for (byte[] bytes : new byte[][] { v1, v2 }) {
            MethodHandles.Lookup h = MethodHandles.lookup().defineHiddenClass(bytes, true);
            MethodHandle f = h.findStatic(h.lookupClass(), "f", MethodType.methodType(int.class, int.class));
            System.out.print((int) f.invokeExact(5) + " ");
        }
        System.out.println(cf.parse(v2).thisClass().asInternalName());
    }
}
