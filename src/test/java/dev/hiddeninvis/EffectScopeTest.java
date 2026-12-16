package dev.hiddeninvis;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Guards the promise that this mod only ever touches the invisibility effect.
 *
 * <p>Reported symptom to rule out: night vision stops having any effect. Night vision and the
 * lightmap are outside this mod's scope, so this test walks the compiled client/server classes and
 * fails if any of them ever refers to another effect or to the light map.</p>
 */
class EffectScopeTest {

    private static final String MOB_EFFECTS = "net/minecraft/world/effect/MobEffects";
    private static final String LIGHT_TEXTURE = "net/minecraft/client/renderer/LightTexture";

    /** Every class in our own package tree that the build produced. */
    private static List<String> ourClasses() throws Exception {
        List<String> names = new ArrayList<>();
        String[] known = {
                "dev.hiddeninvis.HiddenInvis",
                "dev.hiddeninvis.RenderMode",
                "dev.hiddeninvis.server.InvisibilityServerHandler",
                "dev.hiddeninvis.ModConfigEventHandler",
                "dev.hiddeninvis.config.HiddenInvisConfig",
                "dev.hiddeninvis.config.HiddenInvisConfig$Snapshot",
                "dev.hiddeninvis.network.NetworkHandler",
                "dev.hiddeninvis.network.SyncConfigPacket",
                "dev.hiddeninvis.client.ClientEventHandler",
                "dev.hiddeninvis.client.ClientModSetup",
                "dev.hiddeninvis.client.ClientSettings",
                "dev.hiddeninvis.client.CamoCapture",
                "dev.hiddeninvis.client.CamoCapture$Sink",
                "dev.hiddeninvis.client.CamoContext",
                "dev.hiddeninvis.client.CamoMaskTarget",
                "dev.hiddeninvis.client.CamoMaskTarget$RenderSystemViewport",
                "dev.hiddeninvis.client.InvisiblePlayerCache",
                "dev.hiddeninvis.client.KineticCompat",
                "dev.hiddeninvis.client.OpticalCamoRenderer",
                "dev.hiddeninvis.client.ScreenCopyTexture",
                "dev.hiddeninvis.mixin.LivingEntityRendererMixin",
                "dev.hiddeninvis.mixin.MixinTargets",
                "dev.hiddeninvis.mixin.ParticleEngineMixin",
                "dev.hiddeninvis.mixin.GameRendererMixin",
                "dev.hiddeninvis.mixin.HiddenInvisMixinPlugin",
                "dev.hiddeninvis.mixin.compat.KineticRendererMixin",
        };
        for (String klass : known) {
            names.add(klass);
        }
        return names;
    }

    @Test
    void noClassTouchesNightVisionOrTheLightMap() throws Exception {
        for (String name : ourClasses()) {
            String path = "/" + name.replace('.', '/') + ".class";
            try (InputStream in = EffectScopeTest.class.getResourceAsStream(path)) {
                if (in == null) {
                    fail("compiled class missing from test runtime: " + name);
                }
                ClassReader reader = new ClassReader(in.readAllBytes());
                List<String> effectFields = new ArrayList<>();
                boolean lightTexture = false;
                boolean[] otherEffect = {false};
                boolean[] light = {false};
                reader.accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public FieldVisitor visitField(int access, String fieldName, String desc, String sig, Object value) {
                        if (desc.contains("MobEffect") && !fieldName.equals("INVISIBILITY")) {
                            effectFields.add(fieldName);
                        }
                        return null;
                    }
                }, 0);
                ClassScope scope = new ClassScope(name);
                reader.accept(scope, 0);
                if (scope.lightTexture) {
                    fail(name + " references LightTexture; night vision brightness is out of our scope");
                }
                for (String field : scope.effectFields) {
                    if (!field.equals("INVISIBILITY")) {
                        fail(name + " references MobEffects." + field + "; the mod must only touch invisibility");
                    }
                }
            }
        }
    }

    @Test
    void serverHandlerRemovesOnlyInvisibility() throws Exception {
        String name = "dev.hiddeninvis.server.InvisibilityServerHandler";
        try (InputStream in = EffectScopeTest.class.getResourceAsStream("/" + name.replace('.', '/') + ".class")) {
            if (in == null) {
                fail("server handler class missing");
                return;
            }
            ClassReader reader = new ClassReader(in.readAllBytes());
            ClassScope scope = new ClassScope(name);
            reader.accept(scope, 0);
            assertTrue(scope.effectFields.contains("INVISIBILITY"),
                    "the handler should compare against MobEffects.INVISIBILITY");
            for (String field : scope.effectFields) {
                if (!field.equals("INVISIBILITY")) {
                    fail("handler touches MobEffects." + field);
                }
            }
            assertTrue(scope.removeEffectCalls > 0, "handler removes invisibility on damage");
        }
    }

    private static final class ClassScope extends ClassVisitor {
        final String className;
        final List<String> effectFields = new ArrayList<>();
        boolean lightTexture;
        int removeEffectCalls;

        ClassScope(String className) {
            super(Opcodes.ASM9);
            this.className = className;
        }

        @Override
        public FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
            if (desc.contains("MobEffect")) {
                effectFields.add(name);
            }
            return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public void visitFieldInsn(int opcode, String owner, String fieldName, String fieldDesc) {
                    if (owner.equals(MOB_EFFECTS) || owner.startsWith("net/minecraft/world/effect/MobEffects")) {
                        effectFields.add(fieldName);
                    }
                    if (owner.equals(LIGHT_TEXTURE)) {
                        lightTexture = true;
                    }
                }

                @Override
                public void visitTypeInsn(int opcode, String type) {
                    if (type.equals(LIGHT_TEXTURE)) {
                        lightTexture = true;
                    }
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String methodName, String methodDesc, boolean itf) {
                    if (methodName.equals("removeEffect") || methodName.equals("removeEffectNoUpdate")) {
                        removeEffectCalls++;
                    }
                }
            };
        }
    }
}
