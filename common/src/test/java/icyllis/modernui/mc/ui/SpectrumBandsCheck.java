package icyllis.modernui.mc.ui;

import icyllis.modernui.audio.FFT;

/** Exercises the spectrum with audio callbacks faster than the display. */
public final class SpectrumBandsCheck {
    public static void main(String[] args) {
        var bands = new MusicFragment.SpectrumBands(60);
        var fft = FFT.create(1024, 48000);
        fft.setLogAverages(250, 12);
        fft.setWindowFunc(FFT.NONE);
        var samples = new float[1024];
        if (bands.advance(0)) throw new AssertionError("Idle spectrum must be empty");

        for (long interval : new long[]{16, 33, 100, 2700}) {
            samples[0] = 1;
            fft.forward(samples, 0);
            bands.update(fft);
            float peak = fft.getAverage(0) / fft.getBandSize();
            if (!(peak > 0)) throw new AssertionError("Expected an impulse");
            samples[0] = 0;
            fft.forward(samples, 0);
            bands.update(fft);
            if (!bands.advance(interval) || bands.mAmplitudes[0] != peak) {
                throw new AssertionError("Lost fresh peak after " + interval + " ms");
            }
            if (!bands.advance(1) || !(bands.mAmplitudes[0] > 0 && bands.mAmplitudes[0] < peak)) {
                throw new AssertionError("A consumed peak must decay");
            }
            if (bands.advance(1000)) throw new AssertionError("Paused spectrum must settle");
            for (float height : bands.mAmplitudes) {
                if (height != 0) throw new AssertionError("Invalid silent band " + height);
            }
        }
    }
}
