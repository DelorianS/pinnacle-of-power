package com.pinnacle.pop.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.pinnacle.pop.PinnacleOfPower;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Operator-only work copies. A draft is ordinary structure NBT, never a worldgen override. */
@Mod.EventBusSubscriber(modid=PinnacleOfPower.MODID)
public final class Fixtures {
    private static final String SELECTION="pop_fixture_bounds";
    private static final List<String> BUILDS=List.of("cantina","desert_court","starport","docked_venator");

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        var root=literal("fixture").requires(s->s.hasPermission(2))
                .executes(c->tell(c.getSource().getPlayerOrException(),
                        "Fly over clear space. /fixture preview cantina builds north of you. Edit it, then /fixture save my_bar. " +
                        "Use /fixture open my_bar for another copy. For any other build, aim at opposite corners and use /fixture first and /fixture second."))
                .then(literal("bounds").executes(c->bounds(c.getSource().getPlayerOrException())))
                .then(literal("preview").then(argument("build",StringArgumentType.word())
                        .suggests((c,b)->SharedSuggestionProvider.suggest(BUILDS,b))
                        .executes(c->preview(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"build"),false))))
                .then(literal("open").then(argument("name",StringArgumentType.word())
                        .suggests((c,b)->SharedSuggestionProvider.suggest(drafts(c.getSource().getLevel()),b))
                        .executes(c->preview(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"name"),true))))
                .then(literal("save").then(argument("name",StringArgumentType.word())
                        .executes(c->save(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"name")))));
        for(String corner:List.of("first","second"))
            root.then(literal(corner).executes(c->mark(c.getSource().getPlayerOrException(),corner,null))
                    .then(argument("pos",BlockPosArgument.blockPos()).executes(c->mark(c.getSource().getPlayerOrException(),
                            corner,BlockPosArgument.getLoadedBlockPos(c,"pos")))));
        e.getDispatcher().register(root);
    }

    private static int tell(ServerPlayer p,String message) {
        p.sendSystemMessage(Component.literal(message));
        return 0;
    }

    static Path folder(ServerLevel level) {
        return level.getServer().getWorldPath(LevelResource.GENERATED_DIR)
                .resolve(PinnacleOfPower.MODID).resolve("structures").resolve("drafts");
    }

    private static List<String> drafts(ServerLevel level) {
        var dir=folder(level);
        if(!Files.isDirectory(dir)) return List.of();
        try(var files=Files.list(dir)) {
            return files.map(f->f.getFileName().toString()).filter(n->n.endsWith(".nbt"))
                    .map(n->n.substring(0,n.length()-4)).sorted().toList();
        } catch(IOException ignored) { return List.of(); }
    }

    private static boolean valid(String name) {
        return name.matches("[a-z0-9_-]{1,48}");
    }

    private static CompoundTag selection(ServerPlayer p) {
        var data=p.getPersistentData();
        String id=p.level().dimension().location().toString();
        var tag=data.getCompound(SELECTION);
        if(!id.equals(tag.getString("world"))) {
            tag=new CompoundTag();
            tag.putString("world",id);
            data.put(SELECTION,tag);
        }
        return tag;
    }

    static int mark(ServerPlayer p,String corner,BlockPos pos) {
        if(pos==null) {
            var hit=p.pick(64,0,false);
            if(!(hit instanceof BlockHitResult block) || hit.getType()!=HitResult.Type.BLOCK)
                return tell(p,"Aim at a block or supply X Y Z.");
            pos=block.getBlockPos();
        }
        selection(p).putLong(corner,pos.asLong());
        return bounds(p);
    }

    private static int bounds(ServerPlayer p) {
        var tag=selection(p);
        for(String key:List.of("first","second")) if(!tag.contains(key)) return tell(p,"Set /fixture "+key+" in this dimension.");
        var a=BlockPos.of(tag.getLong("first"));
        var b=BlockPos.of(tag.getLong("second"));
        var size=size(a,b);
        tell(p,"Corners   "+a.toShortString()+"   to   "+b.toShortString()+"   •   Size "+size.toShortString()+
                "   •   /fixture save <name>");
        return 1;
    }

    private static BlockPos size(BlockPos a,BlockPos b) {
        return new BlockPos(Math.abs(a.getX()-b.getX())+1,Math.abs(a.getY()-b.getY())+1,Math.abs(a.getZ()-b.getZ())+1);
    }

    private static boolean fits(ServerLevel level,BlockPos start,Vec3i size) {
        if(size.getX()<1 || size.getY()<1 || size.getZ()<1 || size.getX()>512 || size.getZ()>512
                || size.getY()>level.getHeight() || (long)size.getX()*size.getY()*size.getZ()>1_200_000) return false;
        var end=start.offset(size).offset(-1,-1,-1);
        return !level.isOutsideBuildHeight(start) && !level.isOutsideBuildHeight(end)
                && level.getWorldBorder().isWithinBounds(start) && level.getWorldBorder().isWithinBounds(end)
                && level.hasChunksAt(start,end);
    }

    static int save(ServerPlayer p,String name) {
        if(!valid(name)) return tell(p,"Use 1–48 lowercase letters, digits, underscores or hyphens.");
        var tag=selection(p);
        if(!tag.contains("first") || !tag.contains("second")) return bounds(p);
        var a=BlockPos.of(tag.getLong("first"));
        var b=BlockPos.of(tag.getLong("second"));
        var start=new BlockPos(Math.min(a.getX(),b.getX()),Math.min(a.getY(),b.getY()),Math.min(a.getZ(),b.getZ()));
        var size=size(a,b);
        var level=p.serverLevel();
        if(!fits(level,start,size)) return tell(p,"Keep the selection loaded within world bounds. Limit 512 wide and 1,200,000 blocks of volume.");
        var file=folder(level).resolve(name+".nbt");
        var template=new StructureTemplate();
        template.fillFromWorld(level,start,size,false,Blocks.AIR);
        var nbt=template.save(new CompoundTag());
        if(nbt.getList("blocks",10).isEmpty()) return tell(p,"Nothing to save in these bounds.");
        try {
            Files.createDirectories(file.getParent());
            try(var out=Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)) {
                NbtIo.writeCompressed(nbt,out);
            }
        } catch(java.nio.file.FileAlreadyExistsException ex) {
            return tell(p,"Draft already exists. Choose another name to keep both versions.");
        } catch(IOException ex) {
            return tell(p,"Could not save draft. "+ex.getMessage());
        }
        tell(p,"Saved "+name+"   •   "+file+"   •   /fixture open "+name);
        return 1;
    }

    static int preview(ServerPlayer p,String name,boolean draft) {
        if(!valid(name) || !draft && !BUILDS.contains(name)) return tell(p,"Unknown build. Try /fixture preview cantina.");
        var level=p.serverLevel();
        var template=new StructureTemplate();
        try(var file=draft ? Files.newInputStream(folder(level).resolve(name+".nbt"))
                : Fixtures.class.getResourceAsStream("/data/pinnacleofpower/structures/"+name+".nbt")) {
            if(file==null) return tell(p,"Missing build "+name);
            template.load(BuiltInRegistries.BLOCK.asLookup(),NbtIo.readCompressed(file));
        } catch(IOException | IllegalArgumentException ex) {
            return tell(p,"Could not open "+name+". "+ex.getMessage());
        }
        var size=template.getSize();
        var start=p.blockPosition().offset(-size.getX()/2,0,-size.getZ()-3);
        var end=start.offset(size).offset(-1,-1,-1);
        if(!fits(level,start,size)) return tell(p,"Need loaded space north of you, within world bounds. Size "+size.toShortString());
        if(!level.getEntities(null,new AABB(start,end.offset(1,1,1))).isEmpty())
            return tell(p,"An entity is in the preview area. Move and try again.");
        for(var pos:BlockPos.betweenClosed(start,end))
            if(!level.isEmptyBlock(pos)) return tell(p,"Blocked at "+pos.toShortString()+". Fly higher or choose another clear area.");
        if(!template.placeInWorld(level,start,start,new StructurePlaceSettings().setIgnoreEntities(true),level.random,2))
            return tell(p,"Could not place the preview.");
        var tag=selection(p);
        tag.putLong("first",start.asLong());
        tag.putLong("second",end.asLong());
        tell(p,"Work copy north of you. Edit inside the selected bounds or reset the corners to expand.");
        return bounds(p);
    }
}
