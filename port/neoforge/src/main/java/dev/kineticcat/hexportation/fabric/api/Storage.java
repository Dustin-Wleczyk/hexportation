package dev.kineticcat.hexportation.fabric.api;

import dev.kineticcat.hexportation.fabric.api.casting.iota.ConduitIota.Conduit;
import dev.kineticcat.hexportation.fabric.api.casting.iota.StorageViewIota;
import dev.kineticcat.hexportation.fabric.api.casting.iota.StorageViewIota.GenericStorageView;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;

public final class Storage {
    public static final int DROPLETS_PER_MILLIBUCKET = TransferUnits.DROPLETS_PER_MILLIBUCKET;
    public static final int DROPLETS_PER_BUCKET = DROPLETS_PER_MILLIBUCKET * FluidType.BUCKET_VOLUME;
    public static final int DROPLETS_PER_INGOT = DROPLETS_PER_BUCKET / 9;

    public enum Modes implements StringRepresentable {
        ITEM, FLUID, ENERGY;

        public static final com.mojang.serialization.Codec<Modes> CODEC = StringRepresentable.fromEnum(Modes::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Access {
        CLOSED, OPEN_SOURCE, OPEN_SINK
    }

    private final Conduit conduit;
    private final ServerLevel world;
    private final Pair<ResourceHandler<ItemResource>> items;
    private final Pair<ResourceHandler<FluidResource>> fluids;
    private final Pair<EnergyHandler> energy;
    private final Modes mode;

    public Storage(Conduit conduit, ServerLevel world, Access access) {
        this.conduit = conduit;
        this.world = world;
        var source = conduit.source();
        var sink = conduit.sink();
        var sourceSide = conduit.sourceDir();
        var sinkSide = conduit.sinkDir();
        items = new Pair<>(world.getCapability(Capabilities.Item.BLOCK, source, sourceSide),
                world.getCapability(Capabilities.Item.BLOCK, sink, sinkSide));
        fluids = new Pair<>(world.getCapability(Capabilities.Fluid.BLOCK, source, sourceSide),
                world.getCapability(Capabilities.Fluid.BLOCK, sink, sinkSide));
        if (items.supports(access)) {
            mode = Modes.ITEM;
            energy = null;
        } else if (fluids.supports(access)) {
            mode = Modes.FLUID;
            energy = null;
        } else if (access == Access.CLOSED) {
            energy = new Pair<>(world.getCapability(Capabilities.Energy.BLOCK, source, sourceSide),
                    world.getCapability(Capabilities.Energy.BLOCK, sink, sinkSide));
            mode = energy.supports(access) ? Modes.ENERGY : null;
        } else {
            energy = null;
            mode = null;
        }
    }

    public Modes getMode() {
        return mode;
    }

    public long cost(long amount) {
        return switch (mode) {
            case ITEM -> UtilKt.ITEM_COST(amount);
            case FLUID -> UtilKt.FLUID_COST(amount);
            case ENERGY -> UtilKt.ENERGY_COST(amount);
        };
    }

    public long openCost(boolean sink) {
        if (mode == Modes.FLUID) {
            return cost(DROPLETS_PER_BUCKET);
        }
        var handler = items.get(sink);
        int index = firstNonEmpty(handler);
        return index < 0 ? 0 : cost(handler.getAmountAsLong(index));
    }

    public void move(long amount) {
        switch (mode) {
            case ITEM -> ResourceHandlerUtil.move(items.source, items.sink, resource -> true, nativeAmount(amount), null);
            case FLUID -> ResourceHandlerUtil.move(fluids.source, fluids.sink, resource -> true, nativeAmount(amount), null);
            case ENERGY -> EnergyHandlerUtil.move(energy.source, energy.sink, nativeAmount(amount), null);
        }
    }

    public void moveFiltered(List<Long> amounts) {
        if (amounts.isEmpty()) return;
        switch (mode) {
            case ITEM -> moveFiltered(items, amounts);
            case FLUID -> moveFiltered(fluids, amounts);
            case ENERGY -> EnergyHandlerUtil.move(energy.source, energy.sink, nativeAmount(amounts.getFirst()), null);
        }
    }

    private <T extends Resource> void moveFiltered(Pair<ResourceHandler<T>> endpoints, List<Long> amounts) {
        var source = endpoints.source;
        var sink = endpoints.sink;
        for (int index = 0; index < Math.min(source.size(), amounts.size()); index++) {
            var resource = source.getResource(index);
            int requested = nativeAmount(amounts.get(index));
            if (resource.isEmpty() || requested == 0) continue;
            try (var transfer = Transaction.openRoot()) {
                int available;
                try (var simulation = Transaction.open(transfer)) {
                    available = source.extract(index, resource, requested, simulation);
                }
                if (available == 0) continue;
                int accepted = sink.insert(resource, available, transfer);
                if (accepted > 0 && source.extract(index, resource, accepted, transfer) == accepted) {
                    transfer.commit();
                }
            }
        }
    }

    private int nativeAmount(long publicAmount) {
        if (mode == Modes.FLUID) publicAmount /= DROPLETS_PER_MILLIBUCKET;
        return (int) Math.min(publicAmount, Integer.MAX_VALUE);
    }

    public List<StorageViewIota> inspect(boolean sink) {
        return switch (mode) {
            case ITEM -> inspect(items.get(sink), (handler, index) -> {
                var resource = handler.getResource(index);
                return new GenericStorageView(mode, handler.getAmountAsLong(index),
                        handler.getCapacityAsLong(index, resource),
                        resource.getItem().toString(), resource.getHoverName());
            });
            case FLUID -> inspect(fluids.get(sink), (handler, index) -> {
                var resource = handler.getResource(index);
                return new GenericStorageView(mode, toDroplets(handler.getAmountAsLong(index)),
                        toDroplets(handler.getCapacityAsLong(index, resource)), resource.getFluid().toString(), resource.getHoverName());
            });
            case ENERGY -> {
                var handler = energy.get(sink);
                yield List.of(new StorageViewIota(new GenericStorageView(mode, handler.getAmountAsLong(),
                        handler.getCapacityAsLong(), "energy", Component.translatable("hexportation.energyname"))));
            }
        };
    }

    private static long toDroplets(long millibuckets) {
        return Math.min(millibuckets, Long.MAX_VALUE / DROPLETS_PER_MILLIBUCKET) * DROPLETS_PER_MILLIBUCKET;
    }

    private static <T extends Resource> List<StorageViewIota> inspect(
            ResourceHandler<T> handler, BiFunction<ResourceHandler<T>, Integer, GenericStorageView> view) {
        var snapshots = new ArrayList<StorageViewIota>(handler.size());
        for (int index = handler.size() - 1; index >= 0; index--) {
            snapshots.add(new StorageViewIota(view.apply(handler, index)));
        }
        return snapshots;
    }

    public void slurp() {
        if (mode == Modes.ITEM) {
            var item = world.getEntitiesOfClass(ItemEntity.class, new AABB(conduit.source())).stream()
                    .min(Comparator.comparingInt(ItemEntity::getAge)).orElse(null);
            if (item == null) return;
            var stack = item.getItem();
            int moved;
            try (var transfer = Transaction.openRoot()) {
                moved = items.sink.insert(ItemResource.of(stack), stack.getCount(), transfer);
                transfer.commit();
            }
            if (moved == stack.getCount()) item.discard();
            else if (moved > 0) item.setItem(stack.copyWithCount(stack.getCount() - moved));
            return;
        }

        var state = world.getBlockState(conduit.source());
        var fluid = state.getFluidState();
        if (fluid.isEmpty() || !fluid.isSource()) return;
        var remainder = state.hasProperty(BlockStateProperties.WATERLOGGED)
                ? state.setValue(BlockStateProperties.WATERLOGGED, false)
                : fluid.createLegacyBlock().setValue(LiquidBlock.LEVEL, 14);
        try (var transfer = Transaction.openRoot()) {
            if (fluids.sink.insert(FluidResource.of(fluid.getType()), FluidType.BUCKET_VOLUME, transfer)
                    == FluidType.BUCKET_VOLUME && world.setBlockAndUpdate(conduit.source(), remainder)) {
                transfer.commit();
            }
        }
    }

    public void spit() {
        if (mode == Modes.ITEM) {
            if (!world.getGameRules().get(GameRules.BLOCK_DROPS)) return;
            var source = items.source;
            int index = firstNonEmpty(source);
            if (index < 0) return;
            var resource = source.getResource(index);
            try (var transfer = Transaction.openRoot()) {
                int extracted = source.extract(index, resource, source.getAmountAsInt(index), transfer);
                if (extracted == 0) return;
                var pos = Vec3.atCenterOf(conduit.sink()).relative(conduit.sinkDir().getOpposite(), 0.65);
                var entity = new ItemEntity(world, pos.x, pos.y, pos.z, resource.toStack(extracted));
                entity.setDefaultPickUpDelay();
                if (world.addFreshEntity(entity)) transfer.commit();
            }
            return;
        }

        var source = fluids.source;
        int index = firstNonEmpty(source);
        if (index < 0) return;
        var resource = source.getResource(index);
        var state = world.getBlockState(conduit.sink());
        if (!resource.isComponentsPatchEmpty()) return;
        var fluid = resource.getFluid();
        var placed = state.hasProperty(BlockStateProperties.WATERLOGGED) && fluid == Fluids.WATER
                ? state.setValue(BlockStateProperties.WATERLOGGED, true)
                : state.isAir() ? fluid.defaultFluidState().createLegacyBlock() : null;
        if (placed == null || placed.equals(state)) return;
        try (var transfer = Transaction.openRoot()) {
            if (source.extract(index, resource, FluidType.BUCKET_VOLUME, transfer) == FluidType.BUCKET_VOLUME
                    && world.setBlockAndUpdate(conduit.sink(), placed)) {
                transfer.commit();
            }
        }
    }

    private static int firstNonEmpty(ResourceHandler<?> handler) {
        for (int index = 0; index < handler.size(); index++) {
            if (!handler.getResource(index).isEmpty() && handler.getAmountAsLong(index) > 0) return index;
        }
        return -1;
    }

    private record Pair<T>(T source, T sink) {
        boolean supports(Access access) {
            return switch (access) {
                case CLOSED -> source != null && sink != null;
                case OPEN_SOURCE -> source == null && sink != null;
                case OPEN_SINK -> source != null && sink == null;
            };
        }

        T get(boolean atSink) {
            return atSink ? sink : source;
        }
    }
}
