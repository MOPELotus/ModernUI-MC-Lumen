package icyllis.modernui.mc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Standalone regression check for queue-drain ordering; no renderer or Minecraft required. */
public final class UiQueueShutdownCheck {
    private static int checks;

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    private static void checkWorkerDispatch() throws InterruptedException {
        Object lock = new Object();
        var stopping = new AtomicBoolean();
        var queue = new ArrayList<Runnable>();
        var updates = new ArrayList<String>();
        Consumer<Runnable> enqueue = task -> {
            check(Thread.holdsLock(lock), "queue admission must share the shutdown lock");
            queue.add(task);
        };
        UiQueueShutdown.postIfRunning(lock, stopping::get, enqueue, () -> updates.add("live"));
        check(updates.isEmpty(), "worker must defer UI work to the queue");
        queue.removeFirst().run();
        check(updates.equals(List.of("live")), "live completion must reach the UI once");

        UiQueueShutdown.postIfRunning(lock, stopping::get, enqueue, () -> updates.add("pending"));
        var ready = new CountDownLatch(1);
        Thread worker = new Thread(() -> {
            ready.countDown();
            UiQueueShutdown.postIfRunning(lock, stopping::get, enqueue, () -> updates.add("late"));
        });
        synchronized (lock) {
            worker.start();
            ready.await();
            stopping.set(true);
        }
        worker.join();
        check(queue.size() == 1, "late completion must not post into a stopped queue");
        queue.removeFirst().run();
        check(updates.equals(List.of("live")), "queued completion must skip destroyed views");
    }

    private static void checkTermination() throws InterruptedException {
        var release = new CountDownLatch(1);
        Thread ui = new Thread(() -> {
            try {
                release.await();
                Thread.sleep(1250);
            } catch (InterruptedException error) {
                throw new AssertionError(error);
            }
        }, "Slow UI teardown");
        ui.start();
        try {
            Thread.currentThread().interrupt();
            UiQueueShutdown.awaitTermination(ui);
            throw new AssertionError("interrupted join must prevent audio shutdown");
        } catch (IllegalStateException failure) {
            check(failure.getCause() instanceof InterruptedException, "join failure retains its cause");
            check(Thread.interrupted(), "join failure restores interrupt status");
        } finally {
            release.countDown();
        }
        UiQueueShutdown.awaitTermination(ui);
        check(!ui.isAlive(), "audio shutdown must wait for slow UI teardown");
    }

    public static void main(String[] args) throws InterruptedException {
        checkWorkerDispatch();
        checkTermination();
        int[] phases = {0, 1, 2, 3};
        boolean[] queued = {true, true, true, true};
        int[] deadQueuePosts = {0};
        List<Integer> order = new ArrayList<>();
        Runnable finish = UiQueueShutdown.wrap(() -> order.add(-1), phase -> {
            queued[phase] = false;
            order.add(phase);
        }, phases, () -> {
            order.add(4);
            // A due traversal can invalidate fading scrollbars while quitSafely drains messages.
            for (boolean callback : queued) if (callback) deadQueuePosts[0]++;
        });
        phases[0] = 99; // Posting a finalizer must take a snapshot of its phases.
        finish.run();
        check(order.equals(List.of(-1, 0, 1, 2, 3, 4)), "unschedule barrier and all four phases before quit");
        check(deadQueuePosts[0] == 0, "no due callback can enqueue work into the stopped queue");
        finish.run();
        check(order.size() == 6, "duplicate finish cannot quit or cancel a second time");

        // Negative control: animation-only cancellation leaves a due traversal behind.
        boolean[] oldCallbacks = {true, true, true, true};
        oldCallbacks[1] = false;
        int survivors = 0;
        for (boolean queuedCallback : oldCallbacks) if (queuedCallback) survivors++;
        check(survivors == 3, "animation-only cleanup does not address the regression");

        List<Integer> attempts = new ArrayList<>();
        RuntimeException first = new IllegalStateException("unschedule failure");
        RuntimeException later = new IllegalArgumentException("animation cleanup failure");
        int[] quits = {0};
        Runnable broken = UiQueueShutdown.wrap(() -> { throw first; }, phase -> {
            attempts.add(phase);
            if (phase == 1) throw later;
        }, new int[]{0, 1, 2, 3}, () -> quits[0]++);
        try {
            broken.run();
            throw new AssertionError("cleanup failure must remain observable");
        } catch (RuntimeException actual) {
            check(actual == first, "first cleanup failure preserved");
            check(Arrays.asList(actual.getSuppressed()).contains(later), "later failure retained");
        }
        check(attempts.equals(List.of(0, 1, 2, 3)), "one phase failure does not skip the remaining phases");
        check(quits[0] == 1, "queue quit is attempted despite cancellation failures");
        broken.run();
        check(quits[0] == 1, "failed finalization is still idempotent");

        Error shared = new AssertionError("same failure returned by multiple cleanup hooks");
        Runnable repeated = UiQueueShutdown.wrap(() -> { throw shared; }, phase -> { throw shared; },
                new int[]{0, 1, 2, 3}, () -> { throw shared; });
        try {
            repeated.run();
            throw new AssertionError("Error must be preserved");
        } catch (Error actual) {
            check(actual == shared, "shared throwable is not self-suppressed or replaced");
        }
        System.out.println("PASS UiQueueShutdown: " + checks + " lifecycle assertions");
    }
}
