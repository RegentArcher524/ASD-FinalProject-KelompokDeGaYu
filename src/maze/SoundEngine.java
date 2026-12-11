/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1 - DeGaYu
 * 1 - 5026251164 - Desanda Verdely Yulisar (mrpupperfish)
 * 2 - 5026251050 - Yusuf Adji Pamungkas (Mradjp)
 * 3 - 5026251114 - Galang Dharma Wibisono (RegentArcher524)
 */

package maze;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Sound-effect engine using standard javax.sound.sampled.
 * Loads custom WAV samples when available (assets/audio_nabrak_tembok.wav,
 * assets/audio_yippie.wav)
 * and synthesizes the remaining effects procedurally without external
 * libraries.
 */
public final class SoundEngine {
    private static final float SAMPLE_RATE = 44100f;
    private static final String BUMP_WAV_NAME = "audio_nabrak_tembok.wav";
    private static final String VICTORY_WAV_NAME = "audio_yippie.wav";

    private volatile boolean muted = false;
    private final AudioSample bumpSample;
    private final AudioSample victorySample;
    private final Clip[] bumpClip = new Clip[1];
    private final Clip[] victoryClip = new Clip[1];

    private final ExecutorService audioExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "maze-sound-engine");
        t.setDaemon(true);
        return t;
    });

    public SoundEngine() {
        this.bumpSample = loadWavSample(BUMP_WAV_NAME);
        this.victorySample = loadWavSample(VICTORY_WAV_NAME);
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public boolean toggleMute() {
        muted = !muted;
        if (!muted) {
            playUiClick();
        }
        return muted;
    }

    public void playStep() {
        if (muted)
            return;
        double jitter = ThreadLocalRandom.current().nextDouble(-18.0, 22.0);
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(330 + jitter, 420 + jitter, 55, 0.20, Wave.SINE)
        }));
    }

    public void playBump() {
        if (muted)
            return;
        if (bumpSample != null) {
            playAsync(() -> playSample(bumpSample, bumpClip));
            return;
        }
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(150, 88, 95, 0.16, Wave.TRIANGLE),
                new Tone(110, 72, 75, 0.11, Wave.TRIANGLE)
        }));
    }

    /**
     * Plays a loaded sample, reusing (and restarting) one cached Clip per sample.
     */
    private static void playSample(AudioSample sample, Clip[] holder) {
        try {
            if (holder[0] == null || !holder[0].isOpen()) {
                holder[0] = AudioSystem.getClip();
                holder[0].open(sample.format, sample.pcm, 0, sample.pcm.length);
            }
            Clip clip = holder[0];
            if (clip.isRunning()) {
                clip.stop();
            }
            clip.setFramePosition(0);
            clip.start();
        } catch (Exception ignored) {
            try (SourceDataLine line = AudioSystem.getSourceDataLine(sample.format)) {
                line.open(sample.format);
                line.start();
                line.write(sample.pcm, 0, sample.pcm.length);
                line.drain();
            } catch (Exception ignoredAgain) {
                // Silently ignore if audio output is unavailable.
            }
        }
    }

    private static AudioSample loadWavSample(String fileName) {
        String[] resourcePaths = { "/assets/" + fileName, "/maze/assets/" + fileName, "/" + fileName };
        for (String res : resourcePaths) {
            try (InputStream in = SoundEngine.class.getResourceAsStream(res)) {
                if (in != null) {
                    return readAudioSample(new BufferedInputStream(in));
                }
            } catch (Exception ignored) {
            }
        }

        for (Path path : buildFileCandidates(fileName)) {
            if (path != null && Files.isRegularFile(path)) {
                try (InputStream in = new BufferedInputStream(Files.newInputStream(path))) {
                    return readAudioSample(in);
                } catch (Exception ignored) {
                }
            }
        }
        return null;
    }

    private static Path[] buildFileCandidates(String fileName) {
        Path codeBaseParent = null;
        try {
            File loc = new File(SoundEngine.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path base = loc.isFile() ? loc.getParentFile().toPath() : loc.toPath();
            codeBaseParent = base.getParent();
        } catch (URISyntaxException | SecurityException | NullPointerException ignored) {
        }
        return new Path[] {
                Path.of("assets", fileName),
                Path.of("src", "maze", "assets", fileName),
                codeBaseParent != null ? codeBaseParent.resolve("assets").resolve(fileName) : null,
                codeBaseParent != null
                        ? codeBaseParent.resolve("src").resolve("maze").resolve("assets").resolve(fileName)
                        : null
        };
    }

    private static AudioSample readAudioSample(InputStream in)
            throws UnsupportedAudioFileException, IOException {
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(in)) {
            AudioFormat baseFormat = ais.getFormat();
            AudioFormat pcmFormat = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    baseFormat.getSampleRate(),
                    16,
                    baseFormat.getChannels(),
                    baseFormat.getChannels() * 2,
                    baseFormat.getSampleRate(),
                    false);
            try (AudioInputStream decoded = baseFormat.matches(pcmFormat)
                    ? ais
                    : AudioSystem.getAudioInputStream(pcmFormat, ais)) {
                byte[] pcm = decoded.readAllBytes();
                return new AudioSample(pcmFormat, pcm);
            }
        }
    }

    public void playHint() {
        if (muted)
            return;
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(659.25, 659.25, 80, 0.20, Wave.SINE),
                new Tone(987.77, 1046.50, 150, 0.22, Wave.SINE)
        }));
    }

    public void playNoRoute() {
        if (muted)
            return;
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(311.13, 293.66, 120, 0.22, Wave.TRIANGLE),
                new Tone(233.08, 207.65, 180, 0.22, Wave.TRIANGLE)
        }));
    }

    public void playRestart() {
        if (muted)
            return;
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(392.00, 523.25, 70, 0.18, Wave.SINE),
                new Tone(523.25, 659.25, 90, 0.16, Wave.SINE)
        }));
    }

    public void playNewMaze() {
        if (muted)
            return;
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(330.00, 440.00, 65, 0.18, Wave.SINE),
                new Tone(440.00, 587.33, 65, 0.18, Wave.SINE),
                new Tone(587.33, 783.99, 110, 0.20, Wave.SINE)
        }));
    }

    public void playVictory() {
        if (muted)
            return;
        if (victorySample != null) {
            playAsync(() -> playSample(victorySample, victoryClip));
            return;
        }
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(523.25, 523.25, 100, 0.24, Wave.SINE),
                new Tone(659.25, 659.25, 100, 0.24, Wave.SINE),
                new Tone(783.99, 783.99, 110, 0.24, Wave.SINE),
                new Tone(1046.50, 1046.50, 320, 0.28, Wave.CHIME)
        }));
    }

    public void playUiClick() {
        if (muted)
            return;
        playAsync(() -> playToneSequence(new Tone[] {
                new Tone(580, 700, 38, 0.14, Wave.SINE)
        }));
    }

    private void playAsync(Runnable task) {
        audioExecutor.submit(task);
    }

    private void playToneSequence(Tone[] tones) {
        AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
        try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
            line.open(format, 4096);
            line.start();
            for (Tone tone : tones) {
                byte[] buffer = synthesize(tone);
                line.write(buffer, 0, buffer.length);
            }
            line.drain();
        } catch (Exception ignored) {
            // Silently ignore if audio output is unavailable (e.g., headless CI or no sound
            // card).
        }
    }

    private byte[] synthesize(Tone tone) {
        int totalSamples = (int) (SAMPLE_RATE * tone.durationMs / 1000.0);
        byte[] data = new byte[totalSamples * 2];
        double phase = 0.0;
        double harmonicPhase = 0.0;

        for (int i = 0; i < totalSamples; i++) {
            double t = (double) i / Math.max(1, totalSamples - 1);
            double freq = tone.startFreq + (tone.endFreq - tone.startFreq) * t;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            harmonicPhase += 2.0 * Math.PI * (freq * 2.0) / SAMPLE_RATE;

            double wave;
            switch (tone.wave) {
                case TRIANGLE -> wave = (2.0 / Math.PI) * Math.asin(Math.sin(phase));
                case CHIME -> wave = 0.72 * Math.sin(phase) + 0.28 * Math.sin(harmonicPhase);
                default -> wave = Math.sin(phase);
            }

            // Smooth attack and exponential decay envelope to prevent pops/clicks.
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.008));
            double release = Math.pow(1.0 - t, 1.35);
            double sample = wave * tone.volume * attack * release;

            short pcm = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, sample * 32767.0));
            data[i * 2] = (byte) (pcm & 0xFF);
            data[i * 2 + 1] = (byte) ((pcm >> 8) & 0xFF);
        }
        return data;
    }

    private enum Wave {
        SINE, TRIANGLE, CHIME
    }

    private record Tone(double startFreq, double endFreq, int durationMs, double volume, Wave wave) {
    }

    private record AudioSample(AudioFormat format, byte[] pcm) {
    }
}
