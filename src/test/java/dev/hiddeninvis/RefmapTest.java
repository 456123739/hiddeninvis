package dev.hiddeninvis;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Guards the production remapping table.
 *
 * <p>The shipped refmap is a static resource, and a missing entry does not fail in the development
 * environment (which uses official names) - it fails only in a real installation, at class load,
 * with "could not find any targets". This test therefore checks that every mixin class which targets
 * a Minecraft member has an entry for every member it names.</p>
 */
class RefmapTest {

    @Test
    void refmapCoversEveryMixinThatTargetsMinecraftMembers() throws Exception {
        String refmap = resource("hiddeninvis.refmap.json");

        // Method descriptors referenced by the plugins, keyed by the mixin that uses them.
        assertMapped(refmap, "dev/hiddeninvis/mixin/GameRendererMixin", "render(FJZ)V");
        assertMapped(refmap, "dev/hiddeninvis/mixin/LivingEntityRendererMixin",
                "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;"
                        + "Lnet/minecraft/client/renderer/MultiBufferSource;I)V");
        assertMapped(refmap, "dev/hiddeninvis/mixin/ParticleEngineMixin", "createParticle(");

        // The reported crash: the render hook must map to the srgb name in production.
        assertTrue(refmap.contains("m_109093_"),
                "GameRenderer.render(FJZ)V is not mapped; a real client will fail to apply GameRendererMixin");
        assertTrue(refmap.contains("m_109089_"),
                "GameRenderer.renderLevel(...) is not mapped; the camouflage pass would never run");
    }

    private static void assertMapped(String refmap, String mixinClass, String member) {
        int classIndex = refmap.indexOf('"' + mixinClass + '"');
        if (classIndex < 0) {
            fail("refmap has no entry for " + mixinClass);
            return;
        }
        int nextClass = refmap.indexOf("\"dev/hiddeninvis/mixin/", classIndex + 1);
        String section = nextClass > 0 ? refmap.substring(classIndex, nextClass) : refmap.substring(classIndex);
        if (!section.contains(member)) {
            fail("refmap for " + mixinClass + " does not map " + member);
        }
    }

    private static String resource(String name) throws Exception {
        try (InputStream in = RefmapTest.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                fail("missing resource " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
