package dev.kineticcat.hexportation.fabric.api.casting.iota;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;

public class ConduitIota extends Iota {
    public record Conduit(BlockPos source, Direction sourceDir, BlockPos sink, Direction sinkDir) {
        public Conduit {
            source = source.immutable();
            sink = sink.immutable();
        }

        public ConduitIota asIota() {
            return new ConduitIota(this);
        }
    }

    private final Conduit conduit;

    public ConduitIota(BlockPos source, Direction sourceDir, BlockPos sink, Direction sinkDir) {
        this(new Conduit(source, sourceDir, sink, sinkDir));
    }

    public ConduitIota(Conduit conduit) {
        super(() -> TYPE);
        this.conduit = conduit;
    }

    public Conduit getConduit() {
        return conduit;
    }

    @Override
    public boolean isTruthy(CastingEnvironment env) {
        return true;
    }

    @Override
    protected boolean toleratesOther(Iota that) {
        return that instanceof ConduitIota other && tolerates(conduit, other.conduit);
    }

    public static boolean tolerates(Conduit first, Conduit second) {
        return first.equals(second);
    }

    @Override
    public int hashCode() {
        return conduit.hashCode();
    }

    @Override
    public Component display() {
        return display(conduit);
    }

    public static Component display(Conduit conduit) {
        return Component.literal("(%d, %d, %d) [%s] -> (%d, %d, %d) [%s]".formatted(
                conduit.source.getX(), conduit.source.getY(), conduit.source.getZ(), conduit.sourceDir,
                conduit.sink.getX(), conduit.sink.getY(), conduit.sink.getZ(), conduit.sinkDir))
                .withStyle(ChatFormatting.GOLD);
    }

    public List<Iota> asActionResult() {
        return List.of(this);
    }

    public static final IotaType<ConduitIota> TYPE = new IotaType<>() {
        private final MapCodec<ConduitIota> data = RecordCodecBuilder.<Conduit>mapCodec(instance -> instance.group(
                BlockPos.CODEC.fieldOf("source").forGetter(Conduit::source),
                Direction.CODEC.fieldOf("source_side").forGetter(Conduit::sourceDir),
                BlockPos.CODEC.fieldOf("sink").forGetter(Conduit::sink),
                Direction.CODEC.fieldOf("sink_side").forGetter(Conduit::sinkDir)
        ).apply(instance, Conduit::new)).xmap(ConduitIota::new, ConduitIota::getConduit);

        @Override
        public MapCodec<ConduitIota> codec() { return data; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ConduitIota> streamCodec() {
            return ByteBufCodecs.fromCodecWithRegistries(data.codec());
        }

        @Override
        public int color() { return 0xffffaa00; }
    };
}
