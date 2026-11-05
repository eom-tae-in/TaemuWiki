import java.lang.classfile.Opcode;

public class Quiz {
    public static void main(String[] args) {
        System.out.println(Integer.toHexString(Opcode.IADD.bytecode()) + " " + Opcode.INVOKEDYNAMIC.bytecode()
                + " " + Integer.toHexString(Opcode.ILOAD_W.bytecode()) + " " + Opcode.ILOAD_W.isWide());
        System.out.println(Opcode.GOTO.sizeIfFixed() + " " + Opcode.GOTO_W.sizeIfFixed() + " " + Opcode.TABLESWITCH.sizeIfFixed()
                + " " + Opcode.INVOKEINTERFACE.sizeIfFixed() + " " + Opcode.INVOKEDYNAMIC.sizeIfFixed());
        System.out.println(Opcode.ICONST_M1.kind() + " " + Opcode.LCMP.kind() + " " + Opcode.CHECKCAST.kind() + " " + Opcode.JSR.kind());
        int ifs = 0;
        for (Opcode o : Opcode.values()) if (o.name().startsWith("IF")) ifs++;
        System.out.println(ifs + " " + Opcode.valueOf("ARETURN").bytecode() + " " + (Opcode.ARETURN.bytecode() - Opcode.IRETURN.bytecode()));
    }
}
