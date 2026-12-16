package com.pinnacle.pop.client.music;

import com.mojang.blaze3d.audio.OggAudioStream;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.BufferUtils;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC10;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Client-side per-planet music streamer backed by OpenAL. Streams cached or local {@code .ogg} / {@code .wav}
 * audio for the active dimension, smoothly cross-fades on dimension change, loops seamlessly, and suppresses
 * vanilla music while custom planet audio is playing.
 */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT)
public final class PlanetMusicPlayer {
    private static final Logger LOG = LoggerFactory.getLogger("pinnacleofpower");
    private static final int BUFFER_COUNT = 4;
    private static final int CHUNK_BYTES = 65536;

    private static String currentDim;
    private static String desiredSource;
    private static Path activeFile;
    private static Path pendingFile;
    private static String pendingForSource;
    private static boolean suppressed;

    private static int alSource;
    private static final int[] AL_BUFFERS = new int[BUFFER_COUNT];
    private static AudioSource stream;
    private static int alFormat;
    private static int sampleRate;
    private static float fade;
    private static boolean fadingOut;

    private PlanetMusicPlayer() {}

    public static synchronized void reloadCurrent() {
        PlanetMusicConfig.ensureLoaded();
        if (currentDim == null) return;
        suppressed = false;
        String next = PlanetMusicConfig.getTrack(currentDim);
        if (next == null || next.isBlank()) {
            desiredSource = null;
            pendingFile = null;
            pendingForSource = null;
            if (alSource != 0) fadingOut = true;
            return;
        }
        if (next.equals(desiredSource) && (activeFile != null || pendingForSource != null)) return;
        desiredSource = next;
        pendingForSource = next;
        YouTubeAudioFetcher.resolveAsync(next, path -> {
            synchronized (PlanetMusicPlayer.class) {
                if (next.equals(desiredSource)) {
                    pendingFile = path;
                }
            }
        }, err -> {
            synchronized (PlanetMusicPlayer.class) {
                if (next.equals(desiredSource)) {
                    pendingForSource = null;
                    fadingOut = alSource != 0;
                }
            }
        });
    }

    public static synchronized void stop() {
        suppressed = true;
        desiredSource = null;
        pendingFile = null;
        pendingForSource = null;
        if (alSource != 0) fadingOut = true;
    }

    public static synchronized void replay() {
        suppressed = false;
        desiredSource = null;
        reloadCurrent();
    }

    public static synchronized String nowPlayingDimension() {
        return alSource != 0 && !fadingOut ? currentDim : null;
    }

    public static synchronized boolean isPlaying() {
        return alSource != 0 && !fadingOut;
    }

    public static synchronized boolean isSuppressed() {
        return suppressed;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        PlanetMusicConfig.ensureLoaded();

        synchronized (PlanetMusicPlayer.class) {
            String dim = mc.level.dimension().location().toString();
            if (!dim.equals(currentDim)) {
                currentDim = dim;
                suppressed = false;
                desiredSource = null;
                pendingFile = null;
                pendingForSource = null;
                String next = PlanetMusicConfig.getTrack(dim);
                if (next == null || next.isBlank()) {
                    if (alSource != 0) fadingOut = true;
                } else {
                    reloadCurrent();
                }
            }

            if (pendingFile != null) {
                Path ready = pendingFile;
                pendingFile = null;
                pendingForSource = null;
                if (alSource != 0 && ready.equals(activeFile) && !fadingOut) {
                    fade = Math.max(fade, 0.05f);
                } else {
                    startTrack(ready);
                }
            }

            if (alSource == 0) return;

            if (mc.isPaused()) {
                if (AL10.alGetSourcei(alSource, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING) {
                    AL10.alSourcePause(alSource);
                }
                return;
            } else if (AL10.alGetSourcei(alSource, AL10.AL_SOURCE_STATE) == AL10.AL_PAUSED) {
                AL10.alSourcePlay(alSource);
            }

            // Suppress vanilla background music while our custom track owns the ambience
            mc.getMusicManager().stopPlaying();

            if (fadingOut) {
                fade -= 0.05f;
                if (fade <= 0f) {
                    releaseAudio();
                    return;
                }
            } else if (fade < 1f) {
                fade = Math.min(1f, fade + 0.05f);
            }

            float master = mc.options.getSoundSourceVolume(SoundSource.MASTER);
            float music = mc.options.getSoundSourceVolume(SoundSource.MUSIC);
            float gain = Mth.clamp(fade * PlanetMusicConfig.volume() * master * music, 0f, 1f);
            AL10.alSourcef(alSource, AL10.AL_GAIN, gain);

            pumpBuffers();
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        synchronized (PlanetMusicPlayer.class) {
            currentDim = null;
            desiredSource = null;
            pendingFile = null;
            pendingForSource = null;
            suppressed = false;
            releaseAudio();
        }
    }

    private static boolean openAlReady() {
        try {
            return ALC10.alcGetCurrentContext() != 0L && AL.getCapabilities() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void startTrack(Path file) {
        releaseAudio();
        if (!openAlReady() || !Files.isRegularFile(file)) return;
        try {
            stream = AudioSource.open(file);
            AudioFormat fmt = stream.format();
            alFormat = toAlFormat(fmt);
            sampleRate = Math.max(8000, (int) fmt.getSampleRate());

            alSource = AL10.alGenSources();
            AL10.alSourcei(alSource, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
            AL10.alSource3f(alSource, AL10.AL_POSITION, 0f, 0f, 0f);
            AL10.alSourcef(alSource, AL10.AL_ROLLOFF_FACTOR, 0f);
            AL10.alSourcef(alSource, AL10.AL_GAIN, 0f);

            int queued = 0;
            for (int i = 0; i < BUFFER_COUNT; i++) {
                AL_BUFFERS[i] = AL10.alGenBuffers();
                if (fillBuffer(AL_BUFFERS[i])) {
                    AL10.alSourceQueueBuffers(alSource, AL_BUFFERS[i]);
                    queued++;
                }
            }
            if (queued == 0) {
                releaseAudio();
                return;
            }
            activeFile = file;
            fade = 0.02f;
            fadingOut = false;
            AL10.alSourcePlay(alSource);
        } catch (Exception e) {
            LOG.warn("Could not play planet music {}: {}", file, e.getMessage());
            releaseAudio();
        }
    }

    private static void pumpBuffers() {
        if (alSource == 0 || stream == null) return;
        int processed = AL10.alGetSourcei(alSource, AL10.AL_BUFFERS_PROCESSED);
        while (processed-- > 0) {
            int bufId = AL10.alSourceUnqueueBuffers(alSource);
            if (bufId == 0) break;
            if (fillBuffer(bufId)) {
                AL10.alSourceQueueBuffers(alSource, bufId);
            }
        }
        int queued = AL10.alGetSourcei(alSource, AL10.AL_BUFFERS_QUEUED);
        int state = AL10.alGetSourcei(alSource, AL10.AL_SOURCE_STATE);
        if (queued > 0 && state == AL10.AL_STOPPED && !fadingOut) {
            AL10.alSourcePlay(alSource);
        }
    }

    private static boolean fillBuffer(int bufferId) {
        if (stream == null || activeFile == null && stream == null) return false;
        try {
            ByteBuffer chunk = stream.read(CHUNK_BYTES);
            if (chunk == null || !chunk.hasRemaining()) {
                // Seamless loop back to start of track
                Path file = activeFile != null ? activeFile : stream.file();
                stream.close();
                stream = AudioSource.open(file);
                chunk = stream.read(CHUNK_BYTES);
                if (chunk == null || !chunk.hasRemaining()) return false;
            }
            // Copy into direct BufferUtils ByteBuffer to guarantee safe OpenAL upload lifetime
            int len = chunk.remaining();
            ByteBuffer upload = BufferUtils.createByteBuffer(len);
            upload.put(chunk);
            upload.flip();
            AL10.alBufferData(bufferId, alFormat, upload, sampleRate);
            return true;
        } catch (IOException e) {
            LOG.warn("Error streaming planet music: {}", e.getMessage());
            return false;
        }
    }

    private static void releaseAudio() {
        activeFile = null;
        fadingOut = false;
        fade = 0f;
        if (alSource != 0 && openAlReady()) {
            try {
                AL10.alSourceStop(alSource);
                int queued = AL10.alGetSourcei(alSource, AL10.AL_BUFFERS_QUEUED);
                while (queued-- > 0) {
                    AL10.alSourceUnqueueBuffers(alSource);
                }
                AL10.alDeleteSources(alSource);
            } catch (Throwable ignored) {}
        }
        alSource = 0;
        if (openAlReady()) {
            for (int i = 0; i < BUFFER_COUNT; i++) {
                if (AL_BUFFERS[i] != 0) {
                    try { AL10.alDeleteBuffers(AL_BUFFERS[i]); } catch (Throwable ignored) {}
                    AL_BUFFERS[i] = 0;
                }
            }
        }
        if (stream != null) {
            try { stream.close(); } catch (IOException ignored) {}
            stream = null;
        }
    }

    private static int toAlFormat(AudioFormat fmt) {
        int channels = fmt.getChannels();
        int bits = fmt.getSampleSizeInBits();
        if (channels == 1) return bits == 8 ? AL10.AL_FORMAT_MONO8 : AL10.AL_FORMAT_MONO16;
        return bits == 8 ? AL10.AL_FORMAT_STEREO8 : AL10.AL_FORMAT_STEREO16;
    }

    /** Unified PCM streaming abstraction for Ogg Vorbis ({@link OggAudioStream}) and WAV ({@link AudioSystem}). */
    private interface AudioSource extends AutoCloseable {
        Path file();
        AudioFormat format();
        ByteBuffer read(int bytes) throws IOException;
        @Override void close() throws IOException;

        static AudioSource open(Path file) throws IOException {
            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (name.endsWith(".wav")) return openWav(file);
            return openOgg(file);
        }

        private static AudioSource openOgg(Path file) throws IOException {
            InputStream raw = new BufferedInputStream(Files.newInputStream(file), 32768);
            try {
                OggAudioStream ogg = new OggAudioStream(raw);
                return new AudioSource() {
                    @Override public Path file() { return file; }
                    @Override public AudioFormat format() { return ogg.getFormat(); }
                    @Override public ByteBuffer read(int bytes) throws IOException { return ogg.read(bytes); }
                    @Override public void close() throws IOException { ogg.close(); }
                };
            } catch (Throwable t) {
                raw.close();
                if (t instanceof IOException io) throw io;
                throw new IOException(t);
            }
        }

        private static AudioSource openWav(Path file) throws IOException {
            try {
                AudioInputStream src = AudioSystem.getAudioInputStream(new BufferedInputStream(Files.newInputStream(file), 32768));
                AudioFormat base = src.getFormat();
                AudioFormat pcm16 = new AudioFormat(
                        AudioFormat.Encoding.PCM_SIGNED,
                        base.getSampleRate(),
                        16,
                        Math.min(2, Math.max(1, base.getChannels())),
                        Math.min(2, Math.max(1, base.getChannels())) * 2,
                        base.getSampleRate(),
                        false
                );
                AudioInputStream converted = base.matches(pcm16) ? src : AudioSystem.getAudioInputStream(pcm16, src);
                return new AudioSource() {
                    @Override public Path file() { return file; }
                    @Override public AudioFormat format() { return pcm16; }
                    @Override public ByteBuffer read(int bytes) throws IOException {
                        byte[] buf = new byte[bytes];
                        int n = converted.read(buf, 0, bytes);
                        if (n <= 0) return ByteBuffer.allocate(0);
                        return ByteBuffer.wrap(buf, 0, n);
                    }
                    @Override public void close() throws IOException { converted.close(); }
                };
            } catch (Exception e) {
                throw new IOException("Unsupported WAV stream: " + e.getMessage(), e);
            }
        }
    }
}
