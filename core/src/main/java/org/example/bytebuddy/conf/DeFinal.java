package org.example.bytebuddy.conf;

import net.bytebuddy.jar.asm.ClassVisitor;
import net.bytebuddy.jar.asm.FieldVisitor;
import net.bytebuddy.jar.asm.Opcodes;

import java.util.Set;

/**
 * ASM ClassVisitor that removes the 'final' modifier from specified fields.
 * This allows runtime modification of fields that were declared as final.
 */
public class DeFinal extends ClassVisitor {

    private final Set<String> targetFields;

    protected DeFinal(String[] fields, ClassVisitor parent) {
        super(Opcodes.ASM9, parent);
        this.targetFields = Set.of(fields);
    }

    @Override
    public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
        if (targetFields.contains(name)) {
            access &= ~Opcodes.ACC_FINAL;
        }
        return super.visitField(access, name, descriptor, signature, value);
    }
}
