package icyllis.modernui.mc.ui;

import icyllis.modernui.ModernUI;
import icyllis.modernui.core.Looper;
import icyllis.modernui.view.MotionEvent;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.ViewPager;

/** Exercises the first move through the same pager and vertical scroll hierarchy as Preferences. */
public final class PreferenceSliderCheck {
    public static void main(String[] args) {
        Looper.prepare();
        var context = new ModernUI();
        for (boolean discrete : new boolean[]{false, true}) {
            var pager = new ViewPager(context) {
                @Override
                public boolean onInterceptTouchEvent(MotionEvent event) {
                    // Model a swipe that crosses the paging threshold in a single move.
                    return event.getAction() == MotionEvent.ACTION_MOVE;
                }
            };
            var page = new ScrollView(context);
            var slider = new PreferencesFragment.PreferenceSlider(context, discrete);
            pager.addView(page);
            page.addView(slider);
            pager.layout(0, 0, 400, 100);
            page.layout(0, 0, 400, 100);
            slider.layout(0, 0, 400, 200);
            slider.setMax(10);

            send(pager, MotionEvent.ACTION_DOWN, 30, 50);
            send(pager, MotionEvent.ACTION_MOVE, 410, 50);
            send(pager, MotionEvent.ACTION_UP, 410, 50);
            if (slider.getProgress() != slider.getMax()) {
                throw new AssertionError("Pager intercepted a fast slider drag");
            }

            send(pager, MotionEvent.ACTION_DOWN, 350, 90);
            send(pager, MotionEvent.ACTION_MOVE, 350, 45);
            send(pager, MotionEvent.ACTION_MOVE, 350, 5);
            send(pager, MotionEvent.ACTION_UP, 350, 5);
            if (page.getScrollY() == 0 || slider.getProgress() != slider.getMax()) {
                throw new AssertionError("Vertical drag should scroll the page without moving the slider");
            }
        }
        System.out.println("Preference slider gesture checks passed");
    }

    private static void send(ViewPager pager, int action, int x, int y) {
        var event = MotionEvent.obtain(System.nanoTime(), action, x, y, 0);
        try {
            pager.dispatchTouchEvent(event);
        } finally {
            event.recycle();
        }
    }
}
