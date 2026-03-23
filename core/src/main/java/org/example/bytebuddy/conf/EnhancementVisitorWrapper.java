package org.example.bytebuddy.conf;

import lombok.SneakyThrows;
import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.description.field.FieldDescription;
import net.bytebuddy.description.field.FieldList;
import net.bytebuddy.description.method.MethodList;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.implementation.Implementation;
import net.bytebuddy.jar.asm.ClassVisitor;
import net.bytebuddy.jar.asm.Opcodes;
import net.bytebuddy.pool.TypePool;

/**
 * AsmVisitorWrapper that applies custom ClassVisitor transformations.
 * Loads the visitor class dynamically and instantiates it via reflection.
 */
public class EnhancementVisitorWrapper implements AsmVisitorWrapper {

    private final String visitorClassName;

    public EnhancementVisitorWrapper(String visitorClassName) {
        this.visitorClassName = visitorClassName;
    }

    @Override
    public int mergeWriter(int flags) {
        return 0;
    }

    @Override
    public int mergeReader(int flags) {
        return 0;
    }

    @Override
    @SneakyThrows
    public ClassVisitor wrap(TypeDescription instrumentedType, ClassVisitor classVisitor,
                             Implementation.Context implementationContext, TypePool typePool,
                             FieldList<FieldDescription.InDefinedShape> fields,
                             MethodList<?> methods, int writerFlags, int readerFlags) {
        return (ClassVisitor) Class.forName(visitorClassName)
            .getConstructor(int.class, ClassVisitor.class)
            .newInstance(Opcodes.ASM9, classVisitor);
    }
}
