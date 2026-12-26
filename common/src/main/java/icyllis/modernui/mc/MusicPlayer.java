/*
 * Modern UI.
 * Copyright (C) 2019-2023 BloCamLimb. All rights reserved.
 *
 * Modern UI is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * Modern UI is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with Modern UI. If not, see <https://www.gnu.org/licenses/>.
 */

package icyllis.modernui.mc;

import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.audio.*;
import icyllis.modernui.core.Core;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class MusicPlayer {

    private static volatile MusicPlayer sInstance;
    private static boolean sFinalShutdown;

    private Track mCurrentTrack;
    private long mLoadGeneration;
    private float mSeekAfterEnd = -1;
    private FFT mFFT;
    private float mGain = 1.0f;
    private float mRememberedGain = 1.0f;

    private String mName;

    private Consumer<Track> mOnTrackLoadCallback;

    public static MusicPlayer getInstance() {
        if (sInstance != null) {
            return sInstance;
        }
        synchronized (MusicPlayer.class) {
            if (sInstance == null) {
                if (sFinalShutdown) {
                    throw new IllegalStateException("Music player is shutting down");
                }
                sInstance = new MusicPlayer();
            }
        }
        return sInstance;
    }

    private MusicPlayer() {
    }

    public static String openDialogGet() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(1);
            stack.nUTF8("*.ogg", true);
            filters.put(stack.getPointerAddress());
            filters.rewind();
            return TinyFileDialogs.tinyfd_openFileDialog(null, null,
                    filters, "Ogg Vorbis (*.ogg)", false);
        }
    }

    public void clearTrack() {
        ++mLoadGeneration;
        mSeekAfterEnd = -1;
        if (mCurrentTrack != null) {
            mCurrentTrack.close();
            mCurrentTrack = null;
        }
        mName = null;
    }

    /** Does not create a player or mutate UI-owned current-track fields. */
    static void beginFinalShutdown() {
        synchronized (MusicPlayer.class) {
            sFinalShutdown = true;
        }
    }

    public void replaceTrack(Path path) {
        synchronized (MusicPlayer.class) {
            if (sFinalShutdown) {
                return;
            }
        }
        clearTrack();
        long generation = mLoadGeneration;
        CompletableFuture.supplyAsync(() -> {
            try {
                return loadTrack(path);
            } catch (IOException failure) {
                ModernUIMod.LOGGER.error("Failed to open Ogg Vorbis, {}", path, failure);
                return null;
            } catch (RuntimeException | Error failure) {
                ModernUIMod.LOGGER.error("Failed to load Ogg Vorbis, {}", path, failure);
                throw failure;
            }
        }).whenCompleteAsync((track, ex) -> {
            synchronized (MusicPlayer.class) {
                if (sFinalShutdown) {
                    // Already constructed Tracks are registered with AudioManager, whose
                    // final snapshot owns cleanup even if this callback is never accepted.
                    return;
                }
                // A new selection or leaving the player can supersede an in-flight decode.
                if (generation != mLoadGeneration) {
                    if (track != null) {
                        track.close();
                    }
                    return;
                }
                mCurrentTrack = track;
                if (track != null) {
                    track.setGain(mGain);
                    mName = path.getFileName().toString();
                }
            }
            if (mOnTrackLoadCallback != null) {
                mOnTrackLoadCallback.accept(track);
            }
        }, Core.getUiThreadExecutor());
    }

    private static Track loadTrack(Path path) throws IOException {
        ByteBuffer encoded = null;
        VorbisPullDecoder decoder = null;
        Throwable failure = null;
        try {
            try (FileChannel channel = FileChannel.open(path, StandardOpenOption.READ)) {
                encoded = Core.readIntoNativeBuffer(channel).flip();
            }
            decoder = new VorbisPullDecoder(encoded);
            encoded = null; // ownership transferred to the successfully constructed decoder
            synchronized (MusicPlayer.class) {
                if (sFinalShutdown) {
                    return null;
                }
                Track track = new Track(decoder);
                decoder = null; // Track owns the decoder only after construction succeeds
                try {
                    ((BackgroundMusicTrack) (Object) track).modernui$configureBackgroundPlayback();
                } catch (Throwable configurationFailure) {
                    try {
                        track.close();
                    } catch (Throwable cleanupFailure) {
                        if (configurationFailure != cleanupFailure) {
                            configurationFailure.addSuppressed(cleanupFailure);
                        }
                    }
                    throw configurationFailure;
                }
                return track;
            }
        } catch (Throwable error) {
            failure = error;
            throw error;
        } finally {
            try {
                if (decoder != null) {
                    decoder.close();
                } else if (encoded != null) {
                    MemoryUtil.memFree(encoded);
                }
            } catch (Throwable cleanupFailure) {
                if (failure == null) {
                    throw IntegratedAudioShutdown.rethrow(cleanupFailure);
                }
                if (failure != cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
        }
    }

    public void setOnTrackLoadCallback(Consumer<Track> onTrackLoadCallback) {
        mOnTrackLoadCallback = onTrackLoadCallback;
    }

    @Nullable
    public String getTrackName() {
        return mName;
    }

    public boolean hasTrack() {
        return mCurrentTrack != null;
    }

    public float getTrackTime() {
        if (mCurrentTrack != null) {
            if (mSeekAfterEnd >= 0) return mSeekAfterEnd;
            return atEnd() ? mCurrentTrack.getLength() : mCurrentTrack.getTime();
        }
        return 0;
    }

    public float getTrackLength() {
        if (mCurrentTrack != null) {
            return mCurrentTrack.getLength();
        }
        return 0;
    }

    public void play() {
        if (mCurrentTrack != null) {
            mCurrentTrack.play();
            if (mSeekAfterEnd >= 0) {
                mCurrentTrack.seekToSeconds(mSeekAfterEnd);
                mSeekAfterEnd = -1;
            }
        }
    }

    public void pause() {
        if (mCurrentTrack != null) {
            mCurrentTrack.pause();
        }
    }

    public boolean isPlaying() {
        if (mCurrentTrack != null) {
            return mCurrentTrack.isPlaying();
        }
        return false;
    }

    private boolean atEnd() {
        return ((BackgroundMusicTrack) (Object) mCurrentTrack).modernui$isAtEnd();
    }

    public boolean seek(float fraction) {
        if (mCurrentTrack != null) {
            float length = mCurrentTrack.getLength();
            // Track.play() rewinds a finished stream before queuing its buffers.
            // Apply a seek made after EOF only once those buffers exist again.
            if (atEnd()) {
                mSeekAfterEnd = fraction < 1 ? fraction * length : -1;
                return true;
            }
            return mCurrentTrack.seekToSeconds(fraction * length);
        }
        return true;
    }

    public void setGain(float gain) {
        if (mGain != gain) {
            mGain = gain;
            mRememberedGain = gain;
            if (mCurrentTrack != null) {
                mCurrentTrack.setGain(gain);
            }
        }
    }

    public float getGain() {
        return mGain;
    }

    public void setMute(boolean mute) {
        if (mute) {
            mGain = 0f;
            if (mCurrentTrack != null) {
                mCurrentTrack.setGain(0f);
            }
        } else {
            setGain(mRememberedGain != 0f ? mRememberedGain : 0.1f);
        }
    }

    public void setAnalyzerCallback(Consumer<FFT> setup, Consumer<FFT> callback) {
        if (mCurrentTrack == null) {
            return;
        }
        if (setup == null && callback == null) {
            mCurrentTrack.setAnalyzer(null, null);
        } else {
            if (mFFT == null || mFFT.getSampleRate() != mCurrentTrack.getSampleRate()) {
                mFFT = FFT.create(1024, mCurrentTrack.getSampleRate());
            }
            if (setup != null) {
                setup.accept(mFFT);
            }
            mCurrentTrack.setAnalyzer(mFFT, callback);
        }
    }
}
