package game.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;

/** Centralized playback for background music and one-shot effects. */
public final class AudioManager {
    public enum Track {
        START("bgm-start.wav"), GAME("abyssal-eclipse-small.mp3", "bgm-game.wav"), QUIZ("bgm-quiz.wav");
        private final String file;
        private final String fallbackFile;
        Track(String file) { this(file, null); }
        Track(String file, String fallbackFile) {
            this.file = file;
            this.fallbackFile = fallbackFile;
        }
    }

    public enum Sound {
        BUTTON("sfx-button.wav"), CORRECT("sfx-correct.wav"), WRONG("sfx-wrong.wav"),
        ATTACK("sfx-attack.wav"), HIT("sfx-hit.wav"), VICTORY("sfx-victory.wav"),
        DEFEAT("sfx-defeat.wav"), CHEST("sfx-chest.wav"), JUMP("sfx-jump.wav");
        private final String file;
        Sound(String file) { this.file = file; }
    }

    private static final AudioManager INSTANCE = new AudioManager();
    private static final Path CUSTOM_BGM_FILE = AudioAssetGenerator.audioDirectory().resolve("custom-bgm.mp3");
    private final Map<Track, Clip> tracks = new EnumMap<>(Track.class);
    private Clip currentBgm;
    private Track currentTrack;
    private Path customBgmFile;
    private int pausedFrame;
    private boolean muted;
    private float bgmVolume = 0.6f;
    private float sfxVolume = 0.8f;

    private AudioManager() { }

    public static AudioManager getInstance() { return INSTANCE; }

    /** Called by ScreenManager so transitions never stack two BGM clips. */
    public synchronized void onScreenChanged(game.common.ScreenType screen) {
        if (screen == null) return;
        switch (screen) {
            case START -> playBgm(Track.START);
            case GAME, CUTSCENE -> playBgm(Track.GAME);
            case QUIZ -> playBgm(Track.QUIZ);
            // LOAD and utility screens keep the music for the screen they came from.
            default -> { }
        }
    }

    public synchronized void playBgm(Track track) {
        if (track == null || (currentTrack == track && currentBgm != null && currentBgm.isRunning())) return;
        stopBgm();
        Clip clip = loadBgm(track);
        if (clip == null) return;
        tracks.put(track, clip);
        currentTrack = track;
        currentBgm = clip;
        setVolume(clip, bgmVolume);
        if (!muted) clip.loop(Clip.LOOP_CONTINUOUSLY);
    }

    /** Copies and validates a selected audio file so it remains available on later launches. */
    public synchronized void setCustomBgm(Path source) throws IOException {
        if (source == null || !Files.isRegularFile(source)) {
            throw new IOException("선택한 오디오 파일을 찾을 수 없습니다.");
        }
        Path directory = AudioAssetGenerator.audioDirectory();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "custom-bgm-", ".mp3");
        try {
            Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
            Clip probe = load(temporary);
            if (probe == null) {
                throw new IOException("MP3를 읽을 수 없습니다. 파일이 손상되었거나 지원하지 않는 형식입니다.");
            }
            probe.close();
            Files.move(temporary, CUSTOM_BGM_FILE, StandardCopyOption.REPLACE_EXISTING);
            customBgmFile = CUSTOM_BGM_FILE;
        } finally {
            Files.deleteIfExists(temporary);
        }
        if (currentTrack == Track.GAME) {
            stopBgm();
            playBgm(Track.GAME);
        }
    }

    /** Removes the selected music and restores the default game soundtrack. */
    public synchronized void clearCustomBgm() throws IOException {
        customBgmFile = null;
        Files.deleteIfExists(CUSTOM_BGM_FILE);
        if (currentTrack == Track.GAME) {
            stopBgm();
            playBgm(Track.GAME);
        }
    }

    public synchronized boolean hasCustomBgm() {
        return customBgmFile != null || Files.isRegularFile(CUSTOM_BGM_FILE);
    }

    public synchronized void stopBgm() {
        if (currentBgm != null) {
            currentBgm.stop();
            currentBgm.close();
        }
        currentBgm = null;
        currentTrack = null;
        pausedFrame = 0;
        tracks.clear();
    }

    public synchronized void pauseBgm() {
        if (currentBgm != null && currentBgm.isRunning()) {
            pausedFrame = currentBgm.getFramePosition();
            currentBgm.stop();
        }
    }

    public synchronized void resumeBgm() {
        if (currentBgm != null && !muted && !currentBgm.isRunning()) {
            currentBgm.setFramePosition(Math.min(pausedFrame, Math.max(0, currentBgm.getFrameLength() - 1)));
            currentBgm.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    public void play(Sound sound) {
        if (sound == null || muted) return;
        Clip clip = load(sound.file);
        if (clip == null) return;
        setVolume(clip, sfxVolume);
        clip.addLineListener(event -> {
            if (event.getType() == javax.sound.sampled.LineEvent.Type.STOP) clip.close();
        });
        clip.start();
    }

    public synchronized void setMuted(boolean value) {
        muted = value;
        if (muted) pauseBgm();
        else resumeBgm();
    }

    public boolean isMuted() { return muted; }
    public synchronized void setBgmVolume(float value) {
        bgmVolume = clamp(value);
        setVolume(currentBgm, bgmVolume);
    }
    public void setSfxVolume(float value) { sfxVolume = clamp(value); }
    public float getBgmVolume() { return bgmVolume; }
    public float getSfxVolume() { return sfxVolume; }

    public synchronized void dispose() { stopBgm(); }

    private Clip loadBgm(Track track) {
        if (track == Track.GAME) {
            if (customBgmFile == null && Files.isRegularFile(CUSTOM_BGM_FILE)) {
                customBgmFile = CUSTOM_BGM_FILE;
            }
            if (customBgmFile != null) {
                Clip custom = load(customBgmFile);
                if (custom != null) return custom;
            }
        }
        Clip clip = load(track.file);
        if (clip == null && track.fallbackFile != null) {
            clip = load(track.fallbackFile);
        }
        return clip;
    }

    private static Clip load(String filename) {
        try {
            AudioAssetGenerator.ensureAssets();
            Path userFile = AudioAssetGenerator.audioDirectory().resolve(filename);
            if (Files.isRegularFile(userFile)) {
                Clip userClip = load(userFile);
                if (userClip != null) return userClip;
            }

            // Bundled assets (for example src/main/resources/audio/bgm-game.mp3) are supported too.
            URL resource = AudioManager.class.getResource("/audio/" + filename);
            if (resource != null) {
                return load(AudioSystem.getAudioInputStream(resource));
            }
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | IllegalArgumentException ignored) {
            // Audio is optional; missing files or unsupported audio devices must not stop gameplay.
        }
        return null;
    }

    private static Clip load(Path file) {
        try {
            return load(AudioSystem.getAudioInputStream(file.toFile()));
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | IllegalArgumentException ignored) {
            return null;
        }
    }

    private static Clip load(AudioInputStream encoded) throws IOException, LineUnavailableException {
        try (AudioInputStream source = encoded) {
            AudioFormat sourceFormat = source.getFormat();
            if (isPcm(sourceFormat)) {
                return openClip(source);
            }

            int channels = Math.max(1, Math.min(2, sourceFormat.getChannels()));
            float sampleRate = sourceFormat.getSampleRate() > 0 ? sourceFormat.getSampleRate() : 44100f;
            AudioFormat target = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, sampleRate, 16,
                    channels, channels * 2, sampleRate, false);
            try (AudioInputStream decoded = AudioSystem.getAudioInputStream(target, source)) {
                return openClip(decoded);
            }
        }
    }

    private static Clip openClip(AudioInputStream audio) throws IOException, LineUnavailableException {
        Clip clip = AudioSystem.getClip();
        clip.open(audio);
        return clip;
    }

    private static boolean isPcm(AudioFormat format) {
        return AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding())
                || AudioFormat.Encoding.PCM_UNSIGNED.equals(format.getEncoding());
    }

    private static void setVolume(Clip clip, float volume) {
        if (clip == null) return;
        try {
            FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = (float) (20.0 * Math.log10(Math.max(0.0001f, volume)));
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
        } catch (IllegalArgumentException ignored) { }
    }

    private static float clamp(float value) { return Math.max(0f, Math.min(1f, value)); }
}
