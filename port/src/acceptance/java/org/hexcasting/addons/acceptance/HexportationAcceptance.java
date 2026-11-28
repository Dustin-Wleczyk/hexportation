package org.hexcasting.addons.acceptance;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.HexRegistries;
import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.arithmetic.Arithmetic;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.env.StaffCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.iota.*;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.misc.MediaConstants;
import at.petrak.hexcasting.api.utils.TreeList;
import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.common.lib.HexBlocks;
import at.petrak.hexcasting.common.items.magic.ItemMediaHolder;
import at.petrak.hexcasting.api.casting.circles.BlockEntityAbstractImpetus;
import at.petrak.hexcasting.api.casting.circles.CircleExecutionState;
import at.petrak.hexcasting.server.ScrungledPatternsSave;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Dynamic;
import dev.kineticcat.hexportation.Hexportation;
import dev.kineticcat.hexportation.fabric.api.Storage;
import dev.kineticcat.hexportation.fabric.api.casting.iota.ConduitIota;
import dev.kineticcat.hexportation.fabric.api.casting.iota.StorageViewIota;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.slf4j.LoggerFactory;
import ram.talia.moreiotas.api.casting.iota.StringIota;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

@Mod("hexportation_acceptance")
public final class HexportationAcceptance {
    private static final BlockPos SOURCE = new BlockPos(5, 81, 5);
    private static final BlockPos SINK = SOURCE.offset(3, 0, 0);
    private static final BlockPos OPEN_SOURCE = SOURCE.offset(0, 0, 2);
    private static final BlockPos OPEN_SINK = SINK.offset(0, 0, 2);
    private static final BlockPos SOURCE_TANK = SOURCE.offset(0, 0, 4);
    private static final BlockPos SINK_TANK = SINK.offset(0, 0, 4);
    private static final BlockPos SOURCE_ENERGY = SOURCE.offset(0, 0, 6);
    private static final BlockPos SINK_ENERGY = SINK.offset(0, 0, 6);
    private static final BlockPos LEGACY_FOCUS = SINK.offset(0, 0, 8);
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("HexportationAcceptance");
    private final FluidStacksResourceHandler sourceTank = new FluidStacksResourceHandler(1, 3000);
    private final FluidStacksResourceHandler sinkTank = new FluidStacksResourceHandler(1, 1000);
    private final SimpleEnergyHandler sourceBattery = new SimpleEnergyHandler(10000, 10000, 10000, 4000);
    private final SimpleEnergyHandler sinkBattery = new SimpleEnergyHandler(1500);

    public HexportationAcceptance(IEventBus bus) {
        bus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, blockEntity, direction) ->
                    direction == Direction.UP ? pos.equals(SOURCE_TANK) ? sourceTank : sinkTank : null, Blocks.GOLD_BLOCK);
            event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, blockEntity, direction) ->
                    direction == Direction.UP ? pos.equals(SOURCE_ENERGY) ? sourceBattery : sinkBattery : null, Blocks.IRON_BLOCK);
        });
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
            var world = event.getServer().overworld();
            world.setChunkForced(0, 0, true);
            world.getChunk(0, 0);
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (event.getServer().getTickCount() == 65) run(event);
        });
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @SuppressWarnings("unchecked")
    private static HexPattern pattern(String path) {
        var actions = (Registry<ActionRegistryEntry>) BuiltInRegistries.REGISTRY.getValue(HexRegistries.ACTION.identifier());
        var entry = actions.getValue(Hexportation.id(path));
        check(entry != null, "missing pattern " + path);
        return entry.prototype();
    }

    private static Iota cast(ServerPlayer player, String path, boolean success, Iota... values) {
        return cast(player, pattern(path), success, values);
    }

    private static Iota cast(ServerPlayer player, HexPattern pattern, boolean success, Iota... values) {
        return cast(new StaffCastEnv(player, InteractionHand.MAIN_HAND), pattern, success, values);
    }

    private static Iota cast(CastingEnvironment env, HexPattern pattern, boolean success, Iota... values) {
        var vm = new CastingVM(image(values), env);
        var result = vm.queueExecuteAndWrapIotas(List.of(new PatternIota(pattern)), env.getWorld());
        check(result.getResolutionType().getSuccess() == success,
                "Expected success=" + success + " for " + pattern + ", got " + result.getResolutionType());
        var stack = vm.getImage().getStack();
        return stack.isEmpty() ? null : stack.getLast();
    }

    private static CastingImage image(Iota... values) {
        return new CastingImage(TreeList.from(List.of(values)), 0, TreeList.empty(), false, false, 0, Map.of());
    }

    private static ChestBlockEntity chest(ServerLevel level, BlockPos pos) {
        return (ChestBlockEntity) level.getBlockEntity(pos);
    }

    private static ConduitIota conduit(BlockPos source, BlockPos sink) {
        return new ConduitIota(source, Direction.UP, sink, Direction.UP);
    }

    private static Vec3Iota pos(BlockPos pos) {
        return new Vec3Iota(Vec3.atCenterOf(pos));
    }

    private static StorageViewIota view(ServerPlayer player, String pattern, ConduitIota conduit) {
        var values = ((ListIota) cast(player, pattern, true, conduit)).getList();
        return values.stream().map(StorageViewIota.class::cast).filter(iota -> iota.getView().amount() > 0)
                .findFirst().orElseThrow();
    }

    private static void checkName(ServerPlayer player, StorageViewIota view, String expected) {
        var name = cast(player, "get_view_name", true, view);
        check(name instanceof StringIota string && string.getString().equals(expected), "real B1 StringIota: " + name);
        var combined = cast(player, Arithmetic.ADD, true, name, StringIota.makeUnchecked(" checked"));
        check(combined.equals(StringIota.makeUnchecked(expected + " checked")), "B2 name consumed by B1 string arithmetic");
    }

    private void capture(ServerPlayer player, ServerLevel world, Path directory) throws Exception {
        world.setBlockAndUpdate(SOURCE, Blocks.CHEST.defaultBlockState());
        world.setBlockAndUpdate(SINK, Blocks.CHEST.defaultBlockState());
        var source = chest(world, SOURCE);
        var sink = chest(world, SINK);
        var makeKey = ResourceKey.create(HexRegistries.ACTION, Hexportation.id("make_conduit"));
        var signature = ScrungledPatternsSave.open(world).lookupReverse(makeKey);
        check(signature != null, "make_conduit is a real per-world pattern");
        var make = new HexPattern(signature.getSecond().canonicalStartDir(), signature.getFirst());
        var up = new Vec3Iota(new Vec3(0, 1, 0));
        Iota[] args = {pos(SOURCE), up, pos(SINK), up};
        var denied = cast(player, make, false, args);
        check(!(denied instanceof ConduitIota), "unenlightened make conduit denied");
        var advancement = world.getServer().getAdvancements().get(Identifier.parse("hexcasting:enlightenment"));
        for (var criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
        var conduit = (ConduitIota) cast(player, make, true, args);
        check(conduit.equals(conduit(SOURCE, SINK)), "enlightened conduit uses exact sides");
        cast(player, make, false, pos(SOURCE), new Vec3Iota(Vec3.ZERO), pos(SINK), up);
        cast(player, "get_source_inv", false, conduit(SOURCE, SINK.offset(200, 0, 0)));

        var named = new ItemStack(Items.DIAMOND, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Conduit keeps this"));
        source.setItem(0, named);
        source.setItem(1, new ItemStack(Items.IRON_INGOT, 3));
        var captured = view(player, "get_source_inv", conduit);
        check(captured.getView().amount() == 3, "reverse slot order retained for source views");
        checkName(player, captured, Items.IRON_INGOT.toString());
        check(cast(player, "get_view_amount", true, captured).equals(new DoubleIota(3)), "view amount");
        check(cast(player, "get_view_capacity", true, captured).equals(new DoubleIota(64)), "view capacity");

        cast(player, "send_item_filt", false, conduit, new ListIota(List.of()));
        cast(player, "send_item_filt", false, conduit, new ListIota(List.of(new DoubleIota(1.5))));
        cast(player, "send_item_filt", true, conduit, new ListIota(List.of(new DoubleIota(2), new DoubleIota(1))));
        check(source.getItem(0).getCount() == 3 && source.getItem(1).getCount() == 2, "filtered counts apply to source slots");
        check(sink.getItem(0).getCount() == 2 && sink.getItem(0).getHoverName().getString().equals("Conduit keeps this")
                && sink.getItem(1).getCount() == 1, "component-bearing resources conserved");
        cast(player, "send_item", true, conduit, new DoubleIota(2));
        check(source.getItem(0).getCount() == 1 && sink.getItem(0).getCount() == 4, "unfiltered transfer");
        for (int slot = 0; slot < sink.getContainerSize(); slot++) sink.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        cast(player, "send_item", true, conduit, new DoubleIota(2));
        check(source.getItem(0).getCount() == 1 && source.getItem(1).getCount() == 2, "full sink preserves source");
        sink.clearContent();

        var pos = Vec3.atCenterOf(OPEN_SOURCE);
        var drop = new ItemEntity(world, pos.x, pos.y, pos.z, named.copy());
        check(world.addFreshEntity(drop), "item slurp input entity");
        cast(player, "slurp", true, conduit(OPEN_SOURCE, SINK));
        check(drop.isRemoved() && ItemStack.matches(named, sink.getItem(0)), "slurp retains components");
        cast(player, "spit", true, conduit(SINK, OPEN_SINK));
        check(sink.getItem(0).isEmpty() && world.getEntitiesOfClass(ItemEntity.class,
                new AABB(OPEN_SINK).inflate(0.9), item -> ItemStack.matches(named, item.getItem())).size() == 1,
                "spit creates exactly one matching item entity");

        world.setBlockAndUpdate(SOURCE_TANK, Blocks.GOLD_BLOCK.defaultBlockState());
        world.setBlockAndUpdate(SINK_TANK, Blocks.GOLD_BLOCK.defaultBlockState());
        var water = FluidResource.of(Fluids.WATER);
        try (var transfer = Transaction.openRoot()) {
            check(sourceTank.insert(water, 1500, transfer) == 1500, "seed source tank");
            transfer.commit();
        }
        var fluid = conduit(SOURCE_TANK, SINK_TANK);
        var fluidView = view(player, "get_source_inv", fluid);
        check(fluidView.getView().amount() == 121500 && fluidView.display().getString().endsWith("1500/3000 mB"), "fluid droplets and display units");
        var wrongSide = new ConduitIota(SOURCE_TANK, Direction.NORTH, SINK_TANK, Direction.UP);
        cast(player, "send_item", false, wrongSide, new DoubleIota(81));
        cast(player, "send_item", true, fluid, new DoubleIota(40500));
        cast(player, "send_item_filt", true, fluid, new ListIota(List.of(new DoubleIota(60750))));
        check(sourceTank.getAmountAsInt(0) == 500 && sinkTank.getAmountAsInt(0) == 1000, "partial fluid sink conserves mB");
        world.setBlockAndUpdate(OPEN_SOURCE, Blocks.WATER.defaultBlockState());
        cast(player, "slurp", true, conduit(OPEN_SOURCE, SINK_TANK));
        check(world.getFluidState(OPEN_SOURCE).isSource(), "full tank refuses world fluid without removal");
        cast(player, "spit", true, conduit(SINK_TANK, OPEN_SINK));
        check(world.getFluidState(OPEN_SINK).isSource() && sinkTank.getAmountAsInt(0) == 0, "spit places full source");
        cast(player, "slurp", true, conduit(OPEN_SOURCE, SINK_TANK));
        check(!world.getFluidState(OPEN_SOURCE).isSource() && sinkTank.getAmountAsInt(0) == 1000, "slurp consumes full source");

        world.setBlockAndUpdate(SOURCE_ENERGY, Blocks.IRON_BLOCK.defaultBlockState());
        world.setBlockAndUpdate(SINK_ENERGY, Blocks.IRON_BLOCK.defaultBlockState());
        var energy = conduit(SOURCE_ENERGY, SINK_ENERGY);
        checkName(player, view(player, "get_source_inv", energy), "energy");
        cast(player, "send_item", true, energy, new DoubleIota(300));
        cast(player, "send_item_filt", true, energy, new ListIota(List.of(new DoubleIota(1700))));
        check(sourceBattery.getAmountAsInt() == 2500 && sinkBattery.getAmountAsInt() == 1500, "partial energy sink conserves units");

        var pig = EntityTypes.PIG.create(world, EntitySpawnReason.COMMAND);
        var pigSource = OPEN_SOURCE.above(2);
        var pigSink = OPEN_SINK.above(2);
        pig.setPos(Vec3.atBottomCenterOf(pigSource));
        check(world.addFreshEntity(pig), "transplace victim added");
        cast(player, "transplace", true, conduit(pigSource, pigSink));
        check(pig.position().equals(Vec3.atCenterOf(pigSink)), "registered transplace moved real entity");

        var stored = new ListIota(List.of(conduit, captured));
        var focus = new ItemStack(HexItems.FOCUS.get());
        check(HexAPI.instance().findIotaHolder(focus).writeIota(stored, false), "store both B2 types in native focus");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), world.registryAccess());
        try {
            ItemStack.STREAM_CODEC.encode(buffer, focus);
            var loaded = (ListIota) HexAPI.instance().findIotaHolder(ItemStack.STREAM_CODEC.decode(buffer)).readIota();
            check(buffer.readableBytes() == 0 && loaded.getList().get(0).equals(conduit), "conduit wire");
            check(((StorageViewIota) loaded.getList().get(1)).getView().equals(captured.getView()), "view wire");
        } finally {
            buffer.release();
        }
        source.setItem(source.getContainerSize() - 1, focus);
        Files.writeString(directory.resolve("captured"), "focus stored in world");
        LOG.info("HEXPORTATION CAPTURE PASS");
    }

    private void restart(ServerPlayer player, ServerLevel world) {
        var source = chest(world, SOURCE);
        var sink = chest(world, SINK);
        var focus = source.getItem(source.getContainerSize() - 1);
        var composition = ((ListIota) HexAPI.instance().findIotaHolder(focus).readIota()).getList();
        var conduit = (ConduitIota) composition.get(0);
        var snapshot = (StorageViewIota) composition.get(1);
        check(conduit.equals(conduit(SOURCE, SINK)), "saved conduit endpoints");
        check(snapshot.getView().amount() == 3 && source.getItem(1).getCount() == 2, "saved view remains a snapshot");
        checkName(player, snapshot, Items.IRON_INGOT.toString());
        if (Boolean.getBoolean("hexportation.filtered_restart")) {
            checkRestoredFilter(player, world, conduit, source, sink);
        }
        cast(player, "send_item", true, conduit, new DoubleIota(1));
        check(source.getItem(0).isEmpty() && sink.getItem(0).is(Items.DIAMOND)
                && sink.getItem(0).getHoverName().getString().equals("Conduit keeps this"), "restored conduit transfers actual item");
        LOG.info("HEXPORTATION RESTART PASS");
    }

    private static void checkRestoredFilter(ServerPlayer player, ServerLevel world, ConduitIota conduit,
                                            ChestBlockEntity source, ChestBlockEntity sink) {
        var named = source.getItem(0).copyWithCount(5);
        source.setItem(0, named.copy());
        for (int slot = 1; slot < sink.getContainerSize(); slot++) sink.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        sink.setItem(0, named.copyWithCount(63));
        var filter = new ListIota(List.of(new DoubleIota(5), new DoubleIota(0)));
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
        var reserve = ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()), 5, 5);
        player.getInventory().setItem(10, reserve);
        var media = HexAPI.instance().findMediaHolder(reserve);
        cast(player, "send_item_filt", false, conduit, new ListIota(List.of()));
        cast(player, "send_item_filt", false, conduit, new ListIota(List.of(new DoubleIota(-1))));
        cast(player, "send_item_filt", false, conduit, new ListIota(List.of(new DoubleIota(1L + Integer.MAX_VALUE))));
        cast(player, "send_item_filt", false, conduit, new ListIota(List.of(StringIota.makeUnchecked("5"))));
        check(source.getItem(0).getCount() == 5 && sink.getItem(0).getCount() == 63 && media.getMedia() == 5,
                "invalid restored filters leave both native inventories and staff reserve intact");
        cast(player, "send_item_filt", true, conduit, filter);
        check(source.getItem(0).getCount() == 4 && sink.getItem(0).getCount() == 64
                && source.getItem(1).getCount() == 2 && media.getMedia() == 0,
                "staff pays the original first-slot amount while partial capacity accepts just one matching item");

        sink.setItem(0, named.copyWithCount(63));
        cast(player, "send_item_filt", false, conduit, filter);
        check(source.getItem(0).getCount() == 4 && sink.getItem(0).getCount() == 63,
                "unfunded staff leaves the same remaining transfer pending");
        var impetusPos = SOURCE.west();
        world.setBlockAndUpdate(impetusPos, HexBlocks.IMPETUS_RIGHTCLICK.get().defaultBlockState());
        var impetus = (BlockEntityAbstractImpetus) world.getBlockEntity(impetusPos);
        impetus.setMedia(0);
        var env = new CircleCastEnv(world, new TransferCircle(impetusPos, player.getUUID()));
        cast(env, pattern("send_item_filt"), true, conduit, filter);
        check(impetus.getMedia() == 0 && source.getItem(0).getCount() == 3 && sink.getItem(0).getCount() == 64
                && sink.getItem(0).getHoverName().equals(named.getHoverName()) && source.getItem(1).getCount() == 2,
                "the native circle VM moves exactly the same partial amount without spending impetus media");
        sink.clearContent();
        source.setItem(0, named.copyWithCount(1));
        player.getInventory().setItem(10, ItemMediaHolder.withMedia(new ItemStack(HexItems.BATTERY.get()),
                MediaConstants.DUST_UNIT, MediaConstants.DUST_UNIT));
        LOG.info("HEXPORTATION FILTERED RESTART PASS");
    }

    private static final class TransferCircle extends CircleExecutionState {
        TransferCircle(BlockPos pos, UUID owner) {
            super(pos, Direction.NORTH, new HashSet<>(List.of(pos)), pos, Direction.NORTH, image(), owner, null,
                    0L, pos.offset(-1, -1, -1), SINK.offset(1, 1, 1));
        }
    }

    private static void historical(ServerPlayer player, ServerLevel world, boolean restart) {
        ItemStack focus;
        if (restart) {
            focus = chest(world, LEGACY_FOCUS).getItem(0);
        } else {
            world.setBlockAndUpdate(SOURCE, Blocks.CHEST.defaultBlockState());
            world.setBlockAndUpdate(SINK, Blocks.CHEST.defaultBlockState());
            world.setBlockAndUpdate(LEGACY_FOCUS, Blocks.CHEST.defaultBlockState());
            var item = new ItemStack(Items.DIAMOND, 3);
            item.set(DataComponents.CUSTOM_NAME, Component.literal("Archived transfer"));
            chest(world, SOURCE).setItem(0, item);

            var rows = new ListTag();
            rows.add(historicalConduit("north"));
            rows.add(historicalView("FLUID", 40500, 121500, "minecraft:water", "{\"text\":\"Archived water\"}"));
            rows.add(historicalView("ENERGY", 1700, 4500, "energy", "{\"translate\":\"hexportation.energyname\"}"));
            focus = historicalFocus(world, envelope("hexcasting:list", rows));
            assertRefusedImport(player, historicalFocus(world, historicalConduit("upwards")));
            assertRefusedImport(player, historicalFocus(world,
                    historicalView("FLUID", -1, 80, "minecraft:water", "{\"text\":\"Bad\"}")));
            assertRefusedImport(player, historicalFocus(world,
                    historicalView("FLUID", 1, 80, "minecraft:water", "{broken")));
            var partlyUnsupported = new ListTag();
            partlyUnsupported.add(historicalConduit("north"));
            partlyUnsupported.add(envelope("foreign:unknown", new CompoundTag()));
            assertRefusedImport(player, historicalFocus(world, envelope("hexcasting:list", partlyUnsupported)));
            var occupied = historicalFocus(world, historicalConduit("north"));
            var previous = occupied.get(DataComponents.CUSTOM_DATA);
            var nativeIota = new DoubleIota(24);
            check(HexAPI.instance().findIotaHolder(occupied).writeIota(nativeIota, false), "populate a modern Focus");
            importTransfer(player, occupied);
            check(HexAPI.instance().findIotaHolder(occupied).readIota() == nativeIota
                    && previous.equals(occupied.get(DataComponents.CUSTOM_DATA)), "native Focus retains its old envelope");
            importTransfer(player, focus);
        }
        var raw = HexAPI.instance().findIotaHolder(focus).readIota();
        check(raw instanceof ListIota, "original transfer data is in the native Focus component");
        var list = ((ListIota) raw).getList();
        var conduit = (ConduitIota) list.get(0);
        var fluid = (StorageViewIota) list.get(1);
        var energy = (StorageViewIota) list.get(2);
        check(conduit.equals(new ConduitIota(SOURCE, Direction.UP, SINK, Direction.NORTH)),
                "original conduit retains both historical positions and independent faces");
        check(fluid.getView().amount() == 40500 && fluid.getView().capacity() == 121500
                && fluid.display().getString().equals("Archived water 500/1500 mB"),
                "legacy Fabric fluid coordinates keep exact droplets and current mB display");
        check(energy.getView().amount() == 1700 && energy.getView().capacity() == 4500,
                "historical energy snapshot keeps exact units");
        var custom = focus.get(DataComponents.CUSTOM_DATA).copyTag();
        check(custom.size() == 1 && custom.getStringOr("archive_note", "").equals("preserved")
                && focus.has(at.petrak.hexcasting.common.lib.HexDataComponents.SEALED_IOTA_HOLDER.get())
                && focus.get(at.petrak.hexcasting.common.lib.HexDataComponents.ITEM_VARIANT.get()) == 3,
                "native seal and variant are restored while unrelated data stays intact");
        importTransfer(player, focus);
        check(HexAPI.instance().findIotaHolder(focus).readIota() == raw, "repeat import is idempotent");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
        checkName(player, energy, "energy");
        if (restart) {
            cast(player, "send_item", true, conduit, new DoubleIota(2));
            check(chest(world, SOURCE).getItem(0).getCount() == 1 && chest(world, SINK).getItem(0).getCount() == 2
                    && chest(world, SINK).getItem(0).getHoverName().getString().equals("Archived transfer"),
                    "restored historical conduit transfers the live items with their native components");
        } else {
            chest(world, LEGACY_FOCUS).setItem(0, focus);
        }
        LOG.info("HISTORICAL TRANSFER {} PASS", restart ? "RESTART" : "CAPTURE");
    }

    private static void importTransfer(ServerPlayer player, ItemStack focus) {
        player.setItemInHand(InteractionHand.MAIN_HAND, focus);
        player.level().getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(),
                "hexportation import_transfer");
    }

    private static void assertRefusedImport(ServerPlayer player, ItemStack stack) {
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        importTransfer(player, stack);
        check(custom.equals(stack.get(DataComponents.CUSTOM_DATA))
                && HexAPI.instance().findIotaHolder(stack).readIota() == null, "refused legacy data stays exact");
    }

    private static ItemStack historicalFocus(ServerLevel world, CompoundTag legacyIota) {
        var stack = new CompoundTag();
        var tag = new CompoundTag();
        tag.put("data", legacyIota);
        tag.putBoolean("sealed", true);
        tag.putInt("variant", 3);
        tag.putString("archive_note", "preserved");
        stack.putString("id", "hexcasting:focus");
        stack.putByte("Count", (byte) 1);
        stack.put("tag", tag);
        var fixed = DataFixers.getDataFixer().update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, stack),
                3465, SharedConstants.getCurrentVersion().dataVersion().version());
        var result = ItemStack.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, world.registryAccess()),
                fixed.getValue()).getOrThrow();
        check(result.is(HexItems.FOCUS.get()) && result.get(DataComponents.CUSTOM_DATA).copyTag().equals(tag),
                "vanilla DataFixer retains the exact original transfer envelope");
        return result;
    }

    private static CompoundTag historicalConduit(String sinkDirection) {
        var tag = new CompoundTag();
        tag.put("Source", historicalPosition(SOURCE));
        tag.put("Sink", historicalPosition(SINK));
        tag.putString("SourceDir", "up");
        tag.putString("SinkDir", sinkDirection);
        return envelope("hexportation:conduit", tag);
    }

    private static CompoundTag historicalPosition(BlockPos pos) {
        var tag = new CompoundTag();
        tag.putInt("X", pos.getX());
        tag.putInt("Y", pos.getY());
        tag.putInt("Z", pos.getZ());
        return tag;
    }

    private static CompoundTag historicalView(String type, long amount, long capacity, String name, String display) {
        var tag = new CompoundTag();
        tag.putString("Mode", type);
        tag.putLong("Amount", amount);
        tag.putLong("Capacity", capacity);
        tag.putString("Name", name);
        tag.putString("Display", display);
        return envelope("hexportation:storageview", tag);
    }

    private static CompoundTag envelope(String kind, Tag payload) {
        var tag = new CompoundTag();
        tag.putString("hexcasting:type", kind);
        tag.put("hexcasting:data", payload);
        return tag;
    }

    private void run(ServerTickEvent.Post event) {
        var dir = FMLPaths.GAMEDIR.get();
        try {
            var world = event.getServer().overworld();
            var player = new ServerPlayer(event.getServer(), world,
                    new GameProfile(UUID.fromString("5ad79086-e881-49a1-a162-19f11a578736"), "HexportFixture"),
                    ClientInformation.createDefault());
            player.connection = FakePlayerFactory.getMinecraft(world).connection;
            player.connection.markClientLoaded();
            player.setPos(5, 81, 5);
            player.setNoGravity(true);
            world.addNewPlayer(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(HexItems.STAFF_OAK.get()));
            for (int index = 0; index < 4; index++) player.getInventory().add(new ItemStack(HexItems.CHARGED_AMETHYST.get(), 64));
            if (Boolean.getBoolean("hexportation.historical")) {
                historical(player, world, Boolean.getBoolean("hexportation.historical_restart"));
                return;
            }
            if (Files.exists(dir.resolve("captured"))) restart(player, world);
            else capture(player, world, dir);
            Files.writeString(dir.resolve("acceptance-result.txt"), "PASS " + Files.readString(dir.resolve("expected-token.txt")));
        } catch (Throwable failure) {
            LOG.error("HEXPORTATION ACCEPTANCE FAIL", failure);
        } finally {
            event.getServer().halt(false);
        }
    }
}
