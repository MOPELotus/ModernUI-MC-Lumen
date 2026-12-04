package icyllis.modernui.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import icyllis.arc3d.engine.ContextOptions;
import icyllis.modernui.core.Core;
import org.lwjgl.opengl.GL;

/** Initializes Arc3D only after the host has published the selected GPU device. */
public final class RendererBootstrap {
    private static boolean initialized;

    private RendererBootstrap() {}

    public static void initialize(Runnable platformInitialize) {
        RenderSystem.assertOnRenderThread();
        if (initialized) return;
        Core.initialize();
        ContextOptions options = new ContextOptions();
        String value = ModernUIClient.getBootstrapProperty(ModernUIClient.BOOTSTRAP_USE_STAGING_BUFFERS_IN_OPENGL);
        if (value != null) {
            options.mUseStagingBuffers = Boolean.parseBoolean(value);
        }
        value = ModernUIClient.getBootstrapProperty(ModernUIClient.BOOTSTRAP_ALLOW_SPIRV_IN_OPENGL);
        if (value != null) {
            options.mAllowGLSPIRV = Boolean.parseBoolean(value);
        }
        options.mDriverBugWorkarounds = ModernUIClient.getGpuDriverBugWorkarounds();
        switch (RenderSystem.getDevice().getBackendName()) {
            case "OpenGL" -> {
                // Match the shared context before Arc3D builds its projection shaders.
                options.mDepthClipNegativeOneToOne = !GL.getCapabilities().GL_ARB_clip_control ||
                        org.lwjgl.opengl.GL33C.glGetInteger(org.lwjgl.opengl.ARBClipControl.GL_CLIP_DEPTH_MODE) ==
                                org.lwjgl.opengl.ARBClipControl.GL_NEGATIVE_ONE_TO_ONE;
                ModernUIMod.LOGGER.info(ModernUIMod.MARKER, "Arc3D OpenGL depth clip range: {}",
                        options.mDepthClipNegativeOneToOne ? "-1..1" : "0..1");
                ModernUIMod.setVulkanBackend(false);
                if (!Core.initOpenGL(options)) {
                    throw new IllegalStateException("Failed to create OpenGL device");
                }
            }
            case "Vulkan" -> {
                if (!VulkanIntegration.isSupported()) {
                    throw new UnsupportedOperationException("Unknown Vulkan backend");
                }
                var context = VulkanIntegration.wrapContext();
                if (!Core.initVulkan(context, options)) {
                    throw new IllegalStateException("Failed to create Vulkan device");
                }
                VulkanIntegration.configureShaderCaps();
                ModernUIMod.setVulkanBackend(true);
            }
        }
        platformInitialize.run();
        UIManager.initializeRenderer();
        initialized = true;
    }
}
