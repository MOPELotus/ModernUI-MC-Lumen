package icyllis.modernui.mc.fabric;

/** Aborts only the current acquisition, leaving VulkanMod's stack cleanup intact. */
public final class OutdatedSwapChainException extends RuntimeException {
    public OutdatedSwapChainException() {
        super("VK_ERROR_OUT_OF_DATE_KHR", null, true, false);
    }
}
