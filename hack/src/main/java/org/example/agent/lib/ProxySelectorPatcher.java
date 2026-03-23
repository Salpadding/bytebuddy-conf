package org.example.agent.lib;

import net.bytebuddy.jar.asm.ClassVisitor;
import net.bytebuddy.jar.asm.Label;
import net.bytebuddy.jar.asm.MethodVisitor;
import net.bytebuddy.jar.asm.Opcodes;

public class ProxySelectorPatcher extends ClassVisitor {
    public ProxySelectorPatcher(int api) {
        super(api);
    }

    public ProxySelectorPatcher(int api, ClassVisitor classVisitor) {
        super(api, classVisitor);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        if (!name.equals("run")) {
            return super.visitMethod(access, name, descriptor, signature, exceptions);
        }
        return new PatchDefaultProxySelector(this.api, super.visitMethod(access, name, descriptor, signature, exceptions));
    }


    public static class PatchDefaultProxySelector extends MethodVisitor {
        private int line;

        protected PatchDefaultProxySelector(int api) {
            super(api);
        }

        protected PatchDefaultProxySelector(int api, MethodVisitor methodVisitor) {
            super(api, methodVisitor);
        }

        @Override
        public void visitLineNumber(int line, Label start) {
            super.visitLineNumber(line, start);
            this.line = line;
        }

        @Override
        public void visitJumpInsn(int opcode, Label label) {
            if (opcode == Opcodes.IFNE && line == 267) {
                super.visitJumpInsn(Opcodes.IFEQ, label);
                return;
            }
            super.visitJumpInsn(opcode, label);
        }
    }
}

