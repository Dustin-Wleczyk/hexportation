package dev.kineticcat.hexportation.fabric.api.casting.iota;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.kineticcat.hexportation.fabric.api.Storage;
import dev.kineticcat.hexportation.fabric.api.TransferUnits;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public class StorageViewIota extends Iota {
    public record GenericStorageView(Storage.Modes mode, Long amount, Long capacity,
                                     String InternalName, Component DisplayName) {}

    private final GenericStorageView view;

    public StorageViewIota(GenericStorageView view) {
        super(() -> TYPE);
        this.view = view;
    }

    public GenericStorageView getView() {
        return view;
    }

    @Override
    public boolean isTruthy(CastingEnvironment env) {
        return view.mode() != null;
    }

    @Override
    protected boolean toleratesOther(Iota that) {
        return that instanceof StorageViewIota other && view.InternalName().equals(other.view.InternalName());
    }

    @Override
    public int hashCode() {
        return view.InternalName().hashCode();
    }

    @Override
    public Component display() {
        var name = view.DisplayName().copy();
        long amount = view.amount();
        long capacity = view.capacity();
        if (view.mode() == Storage.Modes.FLUID) {
            amount = TransferUnits.millibuckets(amount);
            capacity = TransferUnits.millibuckets(capacity);
        }
        String unit = switch (view.mode()) {
            case ITEM -> "";
            case FLUID -> " mB";
            case ENERGY -> "E";
        };
        return name.append(" " + amount + "/" + capacity + unit).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    public static final IotaType<StorageViewIota> TYPE = new IotaType<>() {
        private final MapCodec<StorageViewIota> data = RecordCodecBuilder.<GenericStorageView>mapCodec(instance -> instance.group(
                Storage.Modes.CODEC.fieldOf("mode").forGetter(GenericStorageView::mode),
                Codec.LONG.fieldOf("amount").forGetter(GenericStorageView::amount),
                Codec.LONG.fieldOf("capacity").forGetter(GenericStorageView::capacity),
                Codec.STRING.fieldOf("name").forGetter(GenericStorageView::InternalName),
                ComponentSerialization.CODEC.fieldOf("display").forGetter(GenericStorageView::DisplayName)
        ).apply(instance, GenericStorageView::new)).xmap(StorageViewIota::new, StorageViewIota::getView);

        @Override
        public MapCodec<StorageViewIota> codec() { return data; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, StorageViewIota> streamCodec() {
            return ByteBufCodecs.fromCodecWithRegistries(data.codec());
        }

        @Override
        public int color() { return 0; }
    };
}
