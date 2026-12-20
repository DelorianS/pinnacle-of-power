package com.pinnacle.pop.quest;

import com.pinnacle.pop.bounty.Bounties;
import com.pinnacle.pop.bounty.Contract;
import com.pinnacle.pop.geonosis.AcklayScales;
import com.pinnacle.pop.story.Campaign;
import com.pinnacle.pop.story.Starlight;
import com.pinnacle.pop.story.Shatterpoint;
import com.pinnacle.pop.trials.Gathering;
import net.minecraft.core.BlockPos;
import com.pinnacle.pop.smuggling.Smuggling;
import com.pinnacle.pop.kessel.Kessel;
import com.pinnacle.pop.kessel.PrisonBreak;
import com.pinnacle.pop.trials.JediTrials;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;

/** The current step can change without changing a quest counter, e.g. binding a live mark. */
public record QuestGuide(Campaign.Stage stage, int venators, JediTrials.Stage lesson, int signals,
                         Contract contract, boolean returning, int scales, Smuggling.FreightGuide freight, int escapeStep,
                         Gathering.Step ice, Quest mission, BlockPos waypoint, String instruction) {
    static QuestGuide read(ServerPlayer p) {
        int beacons = Campaign.stage(p) == Campaign.Stage.LIGHT && p.level().getDifficulty() == Difficulty.PEACEFUL
                && !Campaign.defended(p) ? Campaign.signals(p) : -1;
        Quest current=Starlight.mission(p);
        boolean late=current!=null;
        if (!late) current=Shatterpoint.mission(p);
        if (Campaign.stage(p)==Campaign.Stage.KNIGHT && Campaign.canVisit(p) && Campaign.waitingForEcho(p))
            current=Quest.RED_ECHOES;
        boolean echo=current==Quest.RED_ECHOES;
        return new QuestGuide(Campaign.stage(p), Campaign.venators(p), JediTrials.Stage.values()[JediTrials.progress(p)],
                beacons, Bounties.current(p), Bounties.returning(p),
                AcklayScales.hardened(p) ? 3 : Math.min(3, p.getInventory().countItem(AcklayScales.ITEM.get())), Smuggling.guide(p), PrisonBreak.step(p), Gathering.step(p), current,
                current==null ? null : late ? Starlight.target(p) : echo ? new BlockPos(0,83,42-14*Campaign.echoes(p)) : Shatterpoint.target(p,current),
                current==null ? "" : late ? Starlight.task(p) : echo ? "Answer the echo in /story" : Shatterpoint.task(p,current));
    }

    void write(FriendlyByteBuf b) {
        b.writeEnum(stage);
        b.writeByte(venators);
        b.writeEnum(lesson);
        b.writeByte(signals);
        b.writeNullable(contract, FriendlyByteBuf::writeEnum);
        b.writeBoolean(returning);
        b.writeByte(scales);
        b.writeBoolean(freight.capital());
        b.writeEnum(freight.step());
        b.writeByte(escapeStep);
        b.writeEnum(ice);
        b.writeNullable(mission,FriendlyByteBuf::writeEnum);
        if (mission!=null) b.writeBlockPos(waypoint).writeUtf(instruction);
    }

    static QuestGuide decode(FriendlyByteBuf b) {
        var stage=b.readEnum(Campaign.Stage.class);
        int ships=b.readUnsignedByte();
        var lesson=b.readEnum(JediTrials.Stage.class);
        int signals=b.readByte();
        var contract=b.readNullable(buf -> buf.readEnum(Contract.class));
        boolean returning=b.readBoolean();
        int scales=b.readUnsignedByte();
        var freight=new Smuggling.FreightGuide(b.readBoolean(),b.readEnum(Smuggling.FreightStep.class));
        int escape=b.readUnsignedByte();
        var ice=b.readEnum(Gathering.Step.class);
        var mission=b.readNullable(buf -> buf.readEnum(Quest.class));
        return new QuestGuide(stage,ships,lesson,signals,contract,returning,scales,freight,escape,ice,mission,
                mission==null ? null : b.readBlockPos(),mission==null ? "" : b.readUtf());
    }

    private boolean hunting(Quest q) {
        if (contract == null) return false;
        return switch (q) {
            case FIRST_FEE, MATCHED_PAIR, FIRST_CONTRACT, RELIABLE_HANDS -> true;
            case LIVING_PROOF -> contract.hard && !contract.kill;
            case PALACE_BUSINESS -> contract.hard;
            default -> false;
        };
    }

    /** Only replace the destination of an active objective, never the historical record. */
    public Place destination(Quest q, int progress) {
        if (mission==q) return Place.at(q.place.world(),q.place.planet(),q.title,waypoint.getX(),waypoint.getZ());
        if (q==Quest.CALL_OF_KYBER && ice!=Gathering.Step.NONE)
            return Place.at(q.place.world(),"Ilum",ice.title,ice.goal().getX(),ice.goal().getZ());
        if (hunting(q)) {
            boolean hard = contract.hard;
            if (returning) return Place.at(q.place.world(), "Tatooine", Contract.issuer(hard),
                    Contract.deskX(hard), Contract.deskZ(hard));
            return Place.at(contract.world, contract.planet(), contract.site, contract.x, contract.z);
        }
        return switch (q) {
            case OFF_THE_BOOKS, STEADY_ROUTE -> Place.at(freight.world(), freight.planet(),
                    freight.step()==Smuggling.FreightStep.CUSTOMS ? "Customs" : "Freight Fixer",
                    freight.marker().getX(), freight.marker().getZ());
            case PRISON_BREAK -> {
                var target = switch (escapeStep) {
                    case 1 -> Kessel.WEST;
                    case 2 -> Kessel.EAST;
                    case 4 -> Kessel.GATE;
                    default -> Kessel.FACE;
                };
                String site = switch (escapeStep) {
                    case 1 -> "West relay";
                    case 2 -> "East relay";
                    case 4 -> "Transfer gate";
                    default -> "Working face";
                };
                yield Place.at(Kessel.WORLD, "Kessel", site, target.getX(), target.getZ());
            }
            case THREE_OATHS -> {
                var seal = com.pinnacle.pop.mandalore.Mandalore.seal(progress);
                yield Place.at(q.place.world(), "Mandalore", seal.name(), seal.x(), seal.z());
            }
            case CHITIN_GUARD -> scales >= 3 ? Place.on(q.place.world(), "In inventory") : q.place;
            case RED_ECHOES -> Place.at(q.place.world(), "Moraband", switch (progress) {
                case 0 -> "Fear";
                case 1 -> "Grief";
                default -> "Desire";
            }, 0, 28 - Math.min(2, progress) * 14);
            case STORM_OVER_KAMINO -> signals < 0 ? Place.at(q.place.world(), "Kamino", "South font", 0, 26) :
                    Place.at(q.place.world(), "Kamino", "Beacon " + (signals + 1), signals == 0 ? -12 : signals == 1 ? 12 : 0,
                            signals == 2 ? -12 : 6);
            case CALL_OF_KYBER -> lesson == JediTrials.Stage.FOCUS ? Place.at(q.place.world(), "Ilum", "Blue lens", 0, 14)
                    : Place.at(q.place.world(), "Ilum", "Crystal dais", 0, -35);
            case THREE_LESSONS -> Place.at(q.place.world(), "Ilum", "Training ring", 160, 14);
            case BEFORE_THE_COUNCIL -> lesson == JediTrials.Stage.SCOUT ? Place.at(q.place.world(), "Ilum", "Scout bench", 160, 26)
                    : Place.at(q.place.world(), "Ilum", "Council seal", 160, -26);
            default -> q.place;
        };
    }

    public String objective(Quest q) {
        if (mission==q) return instruction;
        if (q==Quest.CALL_OF_KYBER && ice!=Gathering.Step.NONE) return ice.task;
        if (hunting(q)) {
            if (returning) return "Return to " + Contract.issuer(contract.hard);
            return (contract.kill ? "Eliminate " : "Capture ") + contract.name;
        }
        return switch (q) {
            case OFF_THE_BOOKS, STEADY_ROUTE -> freight.task();
            case PRISON_BREAK -> switch (escapeStep) {
                case 1 -> "Use the west collar relay";
                case 2 -> "Use the east collar relay";
                case 3 -> "Speak to the miners to rally them";
                case 4 -> "Lead all three up the south ramp";
                default -> "Speak to a miner below the pit";
            };
            case CHITIN_GUARD -> scales >= 3 ? "Use 3 scales in one hand" : "Hunt the Acklay  •  " + scales + "/3 scales";
            case CALL_OF_KYBER -> lesson == JediTrials.Stage.FOCUS ? "Face the lens and hold Sneak" : "Draw kyber at the dais";
            case THREE_LESSONS -> switch (lesson) {
                case STRIKE -> "Strike the cyan eye";
                case GUARD -> "Guard the amber pulse";
                default -> "Guard, then strike on cyan";
            };
            case BEFORE_THE_COUNCIL -> lesson == JediTrials.Stage.SCOUT ? "Build your scout droid" : "Take the council oath";
            case STORM_OVER_KAMINO -> signals < 0 ? "Hold the south platform" : "Restore beacons  " + signals + "/3";
            default -> q.objective;
        };
    }
}
