package dev.hiddeninvis;

import dev.hiddeninvis.mixin.MixinTargets;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Verifies, against the real Minecraft bytecode on the compile classpath, that every mixin
 * injection point still exists with the exact descriptor the mixin declares.
 *
 * <p>This is what keeps the mod from blowing up at launch after a Minecraft update: the build fails
 * first.</p>
 */
class MixinTargetTest {

    private static final String LIVING_ENTITY_RENDERER = "net/minecraft/client/renderer/entity/LivingEntityRenderer";
    private static final String PARTICLE_ENGINE = "net/minecraft/client/particle/ParticleEngine";
    private static final String LIVING_RENDER_DESC =
            "(" + "Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;"
                    + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Test
    void livingEntityRendererStillHasTheRenderMethodWeInjectInto() {
        ClassNode node = read(LIVING_ENTITY_RENDERER);
        assertNotNull(findMethod(node, "render", LIVING_RENDER_DESC),
                "LivingEntityRenderer.render descriptor changed; update MixinTargets");
        assertTrue(MixinTargets.LIVING_ENTITY_RENDER.equals("render" + LIVING_RENDER_DESC),
                "MixinTargets.LIVING_ENTITY_RENDER must stay in sync with this test");
    }

    @Test
    void renderCallsTheThreeInjectionPointsWePatch() {
        MethodNode render = findMethod(read(LIVING_ENTITY_RENDERER), "render", LIVING_RENDER_DESC);
        if (render == null) {
            fail("LivingEntityRenderer.render is missing");
            return;
        }
        List<String> calls = invokes(render);

        assertContains(calls, MixinTargets.GET_RENDER_TYPE, "ghost render type call site");
        assertContains(calls, MixinTargets.MODEL_RENDER_TO_BUFFER, "model submission call site");
        assertContains(calls, MixinTargets.RENDER_LAYER_RENDER, "render layer loop call site");
    }

    @Test
    void gameRendererStillCallsRenderLevelWithTheDescriptorWeHook() {
        ClassNode node = read("net/minecraft/client/renderer/GameRenderer");
        assertNotNull(findMethod(node, "render", "(FJZ)V"),
                "GameRenderer.render descriptor changed; the camouflage composite would never run");
        MethodNode render = findMethod(node, "render", "(FJZ)V");
        assertContains(invokes(render), MixinTargets.LEVEL_RENDER_LEVEL, "level rendering call site");
    }

    @Test
    void particleEngineStillHasTheSingleCreateParticleFunnel() {
        ClassNode node = read(PARTICLE_ENGINE);
        MethodNode method = findMethod(node, "createParticle", MixinTargets.PARTICLE_ENGINE_CREATE_PARTICLE
                .substring(MixinTargets.PARTICLE_ENGINE_CREATE_PARTICLE.indexOf('(')));
        assertNotNull(method, "ParticleEngine.createParticle descriptor changed; update MixinTargets");
    }

    private static void assertContains(List<String> calls, String expected, String what) {
        if (!calls.contains(expected)) {
            fail("Missing " + what + " (" + expected + "). Actual calls:\n  " + String.join("\n  ", calls));
        }
    }

    private static List<String> invokes(MethodNode method) {
        List<String> out = new ArrayList<>();
        for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null;
                instruction = instruction.getNext()) {
            if (instruction.getOpcode() == Opcodes.INVOKEVIRTUAL
                    || instruction.getOpcode() == Opcodes.INVOKEINTERFACE
                    || instruction.getOpcode() == Opcodes.INVOKESTATIC
                    || instruction.getOpcode() == Opcodes.INVOKESPECIAL) {
                MethodInsnNode call = (MethodInsnNode) instruction;
                out.add("L" + call.owner + ";" + call.name + call.desc);
            }
        }
        return out;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) {
                return method;
            }
        }
        return null;
    }

    private static ClassNode read(String className) {
        String resource = className + ".class";
        try (InputStream in = MixinTargetTest.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Not on the test classpath: " + resource);
            }
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + resource, e);
        }
    }
}
