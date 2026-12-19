package com.pinnacle.pop.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.audio.OggAudioStream;
import com.mojang.logging.LogUtils;
import com.pinnacle.pop.PinnacleOfPower;
import com.pinnacle.pop.item.SaberStyle;
import com.pinnacle.pop.item.SaberTuning.Dial;
import com.pinnacle.pop.registry.ForceSounds;
import com.pinnacle.pop.registry.Sabers;
import com.pinnacle.pop.registry.Sabers.Design;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.pinnacle.pop.item.SaberTuning.Dial.*;

/** A client-only sound pack. Item data can select a slot, never a path or URL. */
@Mod.EventBusSubscriber(modid = PinnacleOfPower.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class SaberAudio extends AbstractPackResources {
    private static final String NS = "pinnacle_audio";
    public static final Path DIRECTORY = FMLPaths.GAMEDIR.get().resolve("saber-sounds");
    private final Map<ResourceLocation, IoSupplier<InputStream>> files = new HashMap<>();

    public enum Cue {
        HUM(HUM_FILE, HUM_GAIN, HUM_PITCH, .24f),
        IGNITE(IGNITE_FILE, IGNITE_GAIN, IGNITE_PITCH, .87f),
        RETRACT(RETRACT_FILE, RETRACT_GAIN, RETRACT_PITCH, .62f),
        SWING(SWING_FILE, SWING_GAIN, SWING_PITCH, .72f),
        CLASH(CLASH_FILE, CLASH_GAIN, CLASH_PITCH, .85f),
        RICOCHET(RICOCHET_FILE, RICOCHET_GAIN, RICOCHET_PITCH, .85f),
        LOCK(LOCK_FILE, LOCK_GAIN, LOCK_PITCH, .82f);

        public final Dial file, gain, pitch;
        public final float level;
        public final String key = name().toLowerCase(Locale.ROOT);

        Cue(Dial file, Dial gain, Dial pitch, float level) {
            this.file = file;
            this.gain = gain;
            this.pitch = pitch;
            this.level = level;
        }

        private ResourceLocation id(int slot) { return resource("bank" + slot + "." + key); }

        public boolean available(SaberStyle style) {
            int slot = style.fine().get(file);
            return slot != 0 && Minecraft.getInstance().getSoundManager().getSoundEvent(id(slot)) != null;
        }

        public SoundEvent sample(SaberStyle style, Design design) {
            if (available(style)) return SoundEvent.createVariableRangeEvent(id(style.fine().get(file)));
            return switch (this) {
                case HUM -> Sabers.hum(style);
                case IGNITE, RETRACT -> Sabers.activation(style, this == IGNITE);
                case SWING -> design.swing.get();
                case CLASH -> Sabers.CLASH.get();
                case RICOCHET -> Sabers.RICOCHET.get();
                case LOCK -> ForceSounds.LOCK.get();
            };
        }

        public float volume(SaberStyle style) {
            return style.fine().scale(MASTER) * style.fine().scale(gain) * (this == HUM ? style.humGain() : 1);
        }

        public float tune(SaberStyle style, float base) {
            return Mth.clamp(base * (float) Math.pow(2, (style.fine().get(TONE) + style.fine().get(pitch)) / 1200d), .5f, 2f);
        }
    }

    @SubscribeEvent
    public static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        var title = Component.literal("Pinnacle saber sounds");
        event.addRepositorySource(sink -> sink.accept(Pack.create(NS, title, true, SaberAudio::new,
                new Pack.Info(title, 15, 15, FeatureFlagSet.of(), true), PackType.CLIENT_RESOURCES,
                Pack.Position.TOP, false, PackSource.BUILT_IN)));
    }

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    private SaberAudio(String id) {
        super(id, true);
        JsonObject events = new JsonObject();
        for (int slot = 1; slot <= HUM_FILE.max; slot++) {
            Path folder = DIRECTORY.resolve(Integer.toString(slot));
            try {
                Files.createDirectories(folder);
            } catch (IOException e) {
                LogUtils.getLogger().warn("Unable to create saber audio folder {}", folder, e);
                continue;
            }
            for (Cue cue : Cue.values()) {
                Path path = folder.resolve(cue.key + ".ogg");
                if (!Files.isRegularFile(path)) continue;
                try {
                    byte[] data = validatedClip(path);
                    String name = "bank" + slot + "/" + cue.key;
                    files.put(resource("sounds/" + name + ".ogg"), () -> new ByteArrayInputStream(data));
                    var sounds = new com.google.gson.JsonArray();
                    sounds.add(resource(name).toString());
                    var event = new JsonObject();
                    event.add("sounds", sounds);
                    events.add(cue.id(slot).getPath(), event);
                } catch (IOException | RuntimeException e) {
                    LogUtils.getLogger().warn("Skipping saber sound {} ({})", path, e.getMessage());
                }
            }
        }
        byte[] json = events.toString().getBytes(StandardCharsets.UTF_8);
        files.put(resource("sounds.json"), () -> new ByteArrayInputStream(json));
    }

    // Snapshot accepted clips so replacing a file during play cannot change the data under the decoder.
    private static byte[] validatedClip(Path path) throws IOException {
        byte[] data;
        try (InputStream stream = Files.newInputStream(path)) {
            data = stream.readNBytes(1048577);
        }
        if (data.length > 1048576) throw new IOException("Over 1 MiB");
        try (var ogg = new OggAudioStream(new ByteArrayInputStream(data))) {
            var fmt = ogg.getFormat();
            if (fmt.getChannels() != 1 || fmt.getSampleRate() < 8000 || fmt.getSampleRate() > 48000)
                throw new IOException("Expected mono Vorbis at 8-48 kHz");
            int bytes = 0;
            int limit = (int) fmt.getSampleRate() * fmt.getFrameSize() * 12;
            while (bytes <= limit) {
                int size = ogg.read(16384).remaining();
                if (size == 0) break;
                bytes += size;
            }
            if (bytes == 0 || bytes > limit) throw new IOException("Empty or over 12 seconds");
        }
        return data;
    }

    @Override public IoSupplier<InputStream> getRootResource(String... path) { return null; }
    @Override public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) { return files.get(id); }
    @Override public Set<String> getNamespaces(PackType type) { return Set.of(NS); }
    @Override public void listResources(PackType type, String ns, String path, ResourceOutput output) {
        if (NS.equals(ns)) files.forEach((id, supplier) -> {
            if (id.getPath().startsWith(path + "/")) output.accept(id, supplier);
        });
    }
    @Override public void close() {}
}
