package com.pinnacle.pop.mmo;

import com.pinnacle.pop.util.Reward;
import com.pinnacle.pop.identity.PlayerIdentity;
import com.pinnacle.pop.net.Network;
import com.pinnacle.pop.net.StandingPacket;
import com.pinnacle.pop.power.PowerData;
import com.pinnacle.pop.power.PowerManager;
import com.pinnacle.pop.space.Credits;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;

import java.util.UUID;

/**
 * Persistent server-authoritative MMO profile: Species, Faction Reputation, Pledged Affiliation,
 * dynamic Rank titles, passive AttributeModifiers, and automatic Chain Code ID synchronization.
 */
public final class GalacticProfile {
    public static final String KEY = "galactic_standing";
    public static final int SPECIES_CHANGE_COST = 500;

    private static final UUID MOD_HEALTH = UUID.fromString("4e28a8c1-7d5b-4a34-8d19-6c4f9b01a101");
    private static final UUID MOD_TOUGHNESS = UUID.fromString("4e28a8c1-7d5b-4a34-8d19-6c4f9b01a102");
    private static final UUID MOD_SPEED = UUID.fromString("4e28a8c1-7d5b-4a34-8d19-6c4f9b01a103");
    private static final UUID MOD_KNOCKBACK = UUID.fromString("4e28a8c1-7d5b-4a34-8d19-6c4f9b01a104");
    private static final UUID MOD_FACTION_ARMOR = UUID.fromString("4e28a8c1-7d5b-4a34-8d19-6c4f9b01a105");

    public record Snapshot(
            String speciesId,
            String pledgedId,
            int[] reputations,
            int credits
    ) {
        public GalacticSpecies species() { return GalacticSpecies.byId(speciesId); }
        public GalacticFaction pledged() { return GalacticFaction.byId(pledgedId); }
        public int rep(GalacticFaction f) {
            return f.ordinal() < reputations.length ? reputations[f.ordinal()] : 0;
        }

        public void encode(FriendlyByteBuf buf) {
            buf.writeUtf(speciesId == null ? "" : speciesId, 32);
            buf.writeUtf(pledgedId == null ? "" : pledgedId, 32);
            buf.writeVarInt(reputations.length);
            for (int r : reputations) buf.writeVarInt(r);
            buf.writeVarInt(credits);
        }

        public static Snapshot decode(FriendlyByteBuf buf) {
            String sp = buf.readUtf(32);
            String pl = buf.readUtf(32);
            int n = Math.min(buf.readVarInt(), GalacticFaction.values().length);
            int[] reps = new int[GalacticFaction.values().length];
            for (int i = 0; i < n; i++) reps[i] = buf.readVarInt();
            int cr = buf.readVarInt();
            return new Snapshot(sp, pl, reps, cr);
        }
    }

    private GalacticProfile() {}

    static CompoundTag data(Player p) {
        CompoundTag root = PowerData.root(p);
        if (!root.contains(KEY, Tag.TAG_COMPOUND)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    static CompoundTag reps(Player p) {
        CompoundTag d = data(p);
        if (!d.contains("rep", Tag.TAG_COMPOUND)) d.put("rep", new CompoundTag());
        return d.getCompound("rep");
    }

    public static GalacticSpecies species(Player p) {
        return GalacticSpecies.byId(data(p).getString("species"));
    }

    public static GalacticFaction pledged(Player p) {
        return GalacticFaction.byId(data(p).getString("pledged"));
    }

    public static int reputation(Player p, GalacticFaction faction) {
        return reps(p).getInt(faction.id);
    }

    public static int pledgedRank(Player p, GalacticFaction expected) {
        GalacticFaction active = pledged(p);
        if (active == null || active != expected) return -1;
        return active.rankIndex(reputation(p, active));
    }

    /** First species registration is free; subsequent bio-registry transfers cost 500 credits (free in creative/admin). */
    public static boolean selectSpecies(ServerPlayer p, GalacticSpecies target, boolean bypassCost) {
        if (target == null) return false;
        GalacticSpecies current = species(p);
        if (current == target) return true;
        boolean free = bypassCost || current == null || p.getAbilities().instabuild;
        if (!free && !Credits.spend(p, SPECIES_CHANGE_COST)) {
            p.displayClientMessage(Component.literal("Bio-registry transfer requires " + SPECIES_CHANGE_COST + " credits.")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        data(p).putString("species", target.id);
        syncIdentity(p);
        applyAttributes(p);
        PowerManager.sync(p);
        sync(p, false);
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.35f);
        p.displayClientMessage(Component.literal("Chain Code Species registered: ")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(target.displayName).withStyle(ChatFormatting.WHITE)), true);
        return true;
    }

    /** Pledges allegiance to a faction (populates Affiliation & Rank on the Chain Code ID card). */
    public static boolean pledge(ServerPlayer p, GalacticFaction faction, boolean bypassHostile) {
        if (faction == null) return false;
        if (!com.pinnacle.pop.story.Campaign.canPledge(p,faction)) {
            p.displayClientMessage(Component.literal("Earn this allegiance through /story.").withStyle(ChatFormatting.GOLD),true);
            return false;
        }
        int rep = reputation(p, faction);
        if (!bypassHostile && rep < GalacticFaction.HOSTILE_THRESHOLD) {
            p.displayClientMessage(Component.literal(faction.displayName + " is Hostile toward you (" + rep + ").")
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        data(p).putString("pledged", faction.id);
        syncIdentity(p);
        applyAttributes(p);
        sync(p, false);
        p.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.65f, 1.2f);
        p.displayClientMessage(Component.literal("Pledged to " + faction.displayName + "  •  " + faction.rankTitle(rep))
                .withStyle(s -> s.withColor(faction.color & 0xFFFFFF)), true);
        return true;
    }

    public static void setReputation(ServerPlayer p, GalacticFaction faction, int value) {
        int clamped = Mth.clamp(value, GalacticFaction.MIN_REP, GalacticFaction.MAX_REP);
        int oldRank = faction.rankIndex(reputation(p, faction));
        reps(p).putInt(faction.id, clamped);
        int newRank = faction.rankIndex(clamped);
        syncIdentity(p);
        applyAttributes(p);
        if (newRank > oldRank && clamped > 0) announcePromotion(p, faction, clamped);
        sync(p, false);
    }

    /**
     * Awards or deducts faction reputation, scaling positive gains with species traits,
     * applying gentle rival tension (-30%), updating Chain Code Rank, and notifying unobtrusively.
     */
    public static int addReputation(ServerPlayer p, GalacticFaction faction, int rawDelta, String reason) {
        if (p == null || faction == null || rawDelta == 0) return 0;
        int delta = rawDelta;
        if (delta > 0) {
            GalacticSpecies sp = species(p);
            float mult = sp != null ? sp.repGainMult : 1.0f;
            if (sp == GalacticSpecies.MIRIALAN && faction == GalacticFaction.JEDI_ORDER) mult *= 1.12f;
            delta = Math.max(1, Math.round(delta * mult));
        }

        int before = reputation(p, faction);
        int after = Mth.clamp(before + delta, GalacticFaction.MIN_REP, GalacticFaction.MAX_REP);
        int applied = after - before;
        if (applied == 0) return 0;

        int oldRank = faction.rankIndex(before);
        reps(p).putInt(faction.id, after);
        int newRank = faction.rankIndex(after);

        // Gentle rival spillover on positive reputation gains (meaningful alignment without harsh lockouts)
        if (applied > 0) {
            GalacticFaction rival = faction.rival();
            if (rival != null) {
                int rivalBefore = reputation(p, rival);
                int rivalDrop = Math.max(1, Math.round(applied * 0.30f));
                int rivalAfter = Mth.clamp(rivalBefore - rivalDrop, GalacticFaction.MIN_REP, GalacticFaction.MAX_REP);
                reps(p).putInt(rival.id, rivalAfter);
            }
        }

        syncIdentity(p);
        applyAttributes(p);

        if (newRank > oldRank && after > 0) {
            announcePromotion(p, faction, after);
        } else if (Math.abs(applied) >= 15) {
            String sign = applied > 0 ? "+" : "";
            String suffix = (reason != null && !reason.isEmpty()) ? "  (" + reason + ")" : "";
            var deltaText = Component.literal(sign + applied + " " + faction.displayName + suffix)
                    .withStyle(s -> s.withColor(applied > 0 ? (faction.color & 0xFFFFFF) : 0xFF7A6A));
            if (applied > 0) Reward.RANK.flash(p,"Standing",deltaText);
            else p.displayClientMessage(deltaText,true);
        }

        sync(p, false);
        return applied;
    }

    private static void announcePromotion(ServerPlayer p, GalacticFaction faction, int rep) {
        String title = faction.rankTitle(rep);
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.72f, 1.22f);
        Reward.RANK.send(p,"Promoted",Component.literal(title).withStyle(s -> s.withColor(faction.color & 0xFFFFFF))
                .append(Component.literal("   "+faction.displayName+"  •  "+faction.standing(rep).label)
                        .withStyle(s -> s.withColor(0xDBE5ED))));
    }

    /** Keeps PlayerIdentity Chain Code fields synchronized with registered Species, Affiliation, and Rank. */
    public static void syncIdentity(Player p) {
        GalacticSpecies sp = species(p);
        if (sp != null) {
            PlayerIdentity.setSpecies(p, sp.displayName);
        }
        GalacticFaction active = pledged(p);
        if (active != null) {
            PlayerIdentity.setAffiliation(p, active.displayName);
            PlayerIdentity.setRank(p, com.pinnacle.pop.story.Campaign.title(p, active, active.rankTitle(reputation(p, active))));
        }
    }

    /** Applies clean, fixed-UUID attribute modifiers for Species and Pledged Faction. */
    public static void applyAttributes(ServerPlayer p) {
        if (p == null) return;
        GalacticSpecies sp = species(p);
        int authRank = pledgedRank(p, GalacticFaction.GALACTIC_AUTHORITY);

        setMod(p, Attributes.MAX_HEALTH, MOD_HEALTH, "pop_species_health",
                sp != null ? sp.maxHealthBonus : 0.0, AttributeModifier.Operation.ADDITION);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());

        setMod(p, Attributes.ARMOR_TOUGHNESS, MOD_TOUGHNESS, "pop_species_toughness",
                sp != null ? sp.armorToughnessBonus : 0.0, AttributeModifier.Operation.ADDITION);
        setMod(p, Attributes.MOVEMENT_SPEED, MOD_SPEED, "pop_species_speed",
                sp != null ? sp.speedBonus : 0.0, AttributeModifier.Operation.MULTIPLY_TOTAL);
        setMod(p, Attributes.KNOCKBACK_RESISTANCE, MOD_KNOCKBACK, "pop_species_knockback",
                sp != null ? sp.knockbackResist : 0.0, AttributeModifier.Operation.ADDITION);
        setMod(p, Attributes.ARMOR, MOD_FACTION_ARMOR, "pop_faction_armor",
                authRank >= 0 ? (1.0 + authRank) : 0.0, AttributeModifier.Operation.ADDITION);
    }

    private static void setMod(ServerPlayer p, Attribute attr, UUID id, String name,
                               double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier existing = inst.getModifier(id);
        if (Math.abs(amount) < 1e-5) {
            if (existing != null) inst.removeModifier(id);
            return;
        }
        if (existing != null && Math.abs(existing.getAmount() - amount) < 1e-5 && existing.getOperation() == op) {
            return;
        }
        if (existing != null) inst.removeModifier(id);
        inst.addPermanentModifier(new AttributeModifier(id, name, amount, op));
    }

    // ---- Gameplay perk queries (used seamlessly by PowerManager, Bounties, Smuggling, Credits, JetpackFlight) ----

    public static float maxManaBonus(Player p) {
        GalacticSpecies sp = species(p);
        return sp != null ? sp.maxManaBonus : 0f;
    }

    public static float manaRegenMultiplier(Player p) {
        float mult = 1.0f;
        GalacticSpecies sp = species(p);
        if (sp != null) mult *= sp.manaRegenMult;
        int jediRank = pledgedRank(p, GalacticFaction.JEDI_ORDER);
        if (jediRank >= 0) mult *= (1.06f + jediRank * 0.05f);
        return mult;
    }

    public static float cooldownMultiplier(Player p) {
        float mult = 1.0f;
        GalacticSpecies sp = species(p);
        if (sp != null) mult *= sp.cooldownMult;
        int jediRank = pledgedRank(p, GalacticFaction.JEDI_ORDER);
        if (jediRank >= 0) mult *= (0.97f - jediRank * 0.03f);
        return Math.max(0.65f, mult);
    }

    public static float blasterDamageMultiplier(Player p) {
        float mult = 1.0f;
        GalacticSpecies sp = species(p);
        if (sp != null) mult *= sp.blasterDamageMult;
        int guildRank = pledgedRank(p, GalacticFaction.BOUNTY_GUILD);
        if (guildRank >= 0) mult *= (1.04f + guildRank * 0.03f);
        return mult;
    }

    public static float meleeDamageMultiplier(Player p) {
        float mult = 1.0f;
        GalacticSpecies sp = species(p);
        if (sp != null) mult *= sp.meleeDamageMult;
        int sithRank = pledgedRank(p, GalacticFaction.SITH_COVENANT);
        if (sithRank >= 0) mult *= (1.05f + sithRank * 0.04f);
        return mult;
    }

    public static float killManaSiphon(Player p) {
        int sithRank = pledgedRank(p, GalacticFaction.SITH_COVENANT);
        return sithRank >= 0 ? (4f + sithRank * 2f) : 0f;
    }

    public static float jetpackFuelSaveChance(Player p) {
        GalacticSpecies sp = species(p);
        return sp != null ? sp.jetpackFuelSaveChance : 0f;
    }

    public static float creditMultiplier(Player p, GalacticFaction context) {
        float mult = 1.0f;
        GalacticSpecies sp = species(p);
        if (sp != null) mult *= sp.creditMult;
        if (context != null) {
            int r = pledgedRank(p, context);
            if (r >= 0) {
                mult *= switch (context) {
                    case BOUNTY_GUILD -> 1.08f + r * 0.05f;
                    case GALACTIC_AUTHORITY -> 1.10f + r * 0.05f;
                    case CRIMSON_SYNDICATE -> 1.08f + r * 0.05f;
                    default -> 1.0f;
                };
            }
        }
        return mult;
    }

    public static int customsRiskDelta(Player p) {
        int delta = 0;
        GalacticSpecies sp = species(p);
        if (sp != null) delta += sp.customsRiskDelta;
        int synRank = pledgedRank(p, GalacticFaction.CRIMSON_SYNDICATE);
        if (synRank >= 0) delta -= (3 + synRank * 3);
        return delta;
    }

    public static Snapshot snapshot(ServerPlayer p) {
        int[] values = new int[GalacticFaction.values().length];
        for (GalacticFaction f : GalacticFaction.values()) {
            values[f.ordinal()] = reputation(p, f);
        }
        GalacticSpecies sp = species(p);
        GalacticFaction pl = pledged(p);
        return new Snapshot(
                sp != null ? sp.id : "",
                pl != null ? pl.id : "",
                values,
                Credits.get(p)
        );
    }

    public static void sync(ServerPlayer p, boolean openScreen) {
        if (p == null || p.connection == null) return;
        Network.CH.send(PacketDistributor.PLAYER.with(() -> p), new StandingPacket.View(snapshot(p), openScreen));
    }
}
