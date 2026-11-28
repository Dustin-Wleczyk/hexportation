package dev.kineticcat.hexportation;

import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.common.items.storage.ItemFocus;
import at.petrak.hexcasting.common.lib.HexDataComponents;
import at.petrak.hexcasting.common.lib.HexItems;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.kineticcat.hexportation.fabric.api.Storage;
import dev.kineticcat.hexportation.fabric.api.casting.iota.ConduitIota;
import dev.kineticcat.hexportation.fabric.api.casting.iota.StorageViewIota;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.Unit;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

final class LegacyTransferImport {
    private LegacyTransferImport() {}

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hexportation").then(Commands.literal("import_transfer")
                .executes(context -> {
                    var source = context.getSource();
                    var stack = source.getPlayerOrException().getMainHandItem();
                    var custom = stack.get(DataComponents.CUSTOM_DATA);
                    if (!stack.is(HexItems.FOCUS.get()) || custom == null
                            || stack.has(HexDataComponents.IOTA_HOLDER_IOTA.get())) {
                        source.sendFailure(Component.literal("Hold a historical Hexportation focus with no native iota."));
                        return 0;
                    }
                    var tag = custom.copyTag();
                    var oldIota = tag.getCompound("data").orElse(null);
                    var imported = oldIota == null ? null : decode(oldIota);
                    if (imported == null) {
                        source.sendFailure(Component.literal("The historical transfer iota is missing or unsupported."));
                        return 0;
                    }
                    stack.set(HexDataComponents.IOTA_HOLDER_IOTA.get(), imported);
                    tag.remove("data");
                    tag.getBoolean("sealed").ifPresent(sealed -> {
                        if (sealed) stack.set(HexDataComponents.SEALED_IOTA_HOLDER.get(), Unit.INSTANCE);
                        tag.remove("sealed");
                    });
                    int variant = tag.getIntOr("variant", -1);
                    if (variant >= 0 && variant < ItemFocus.NUM_VARIANTS
                            && !stack.has(HexDataComponents.ITEM_VARIANT.get())) {
                        stack.set(HexDataComponents.ITEM_VARIANT.get(), variant);
                        tag.remove("variant");
                    }
                    CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
                    source.sendSuccess(() -> Component.literal("Imported the historical Hexportation iota."), false);
                    return 1;
                })));
    }

    private static Iota decode(CompoundTag envelope) {
        try {
            var iota = new Decoder().read(envelope, 0);
            return IotaType.isTooLargeToSerialize(List.of(iota)) ? null : iota;
        } catch (IllegalArgumentException | NoSuchElementException | JsonParseException ignored) {
            return null;
        }
    }

    private static final class Decoder {
        private int visited;

        private Iota read(CompoundTag envelope, int depth) {
            if (++visited >= IotaType.MAX_SERIALIZATION_TOTAL || depth >= IotaType.MAX_SERIALIZATION_DEPTH) {
                throw new IllegalArgumentException("Historical transfer iota exceeds native serialization limits");
            }
            var kind = envelope.getString("hexcasting:type").orElseThrow();
            if (kind.equals("hexcasting:list")) {
                var list = envelope.getList("hexcasting:data").orElseThrow();
                if (list.isEmpty() || list.size() >= IotaType.MAX_SERIALIZATION_TOTAL) {
                    throw new IllegalArgumentException("Unsupported historical transfer list size");
                }
                var members = new ArrayList<Iota>();
                for (var value : list) {
                    if (!(value instanceof CompoundTag member)) {
                        throw new IllegalArgumentException("Non-iota member of historical transfer list");
                    }
                    members.add(read(member, depth + 1));
                }
                return new ListIota(members);
            }
            var data = envelope.getCompound("hexcasting:data").orElseThrow();
            return switch (kind) {
                case "hexportation:conduit" -> new ConduitIota(
                        position(data.getCompound("Source").orElseThrow()), direction(data, "SourceDir"),
                        position(data.getCompound("Sink").orElseThrow()), direction(data, "SinkDir"));
                case "hexportation:storageview" -> storageView(data);
                default -> throw new IllegalArgumentException("Unknown historical transfer iota type");
            };
        }
    }

    private static BlockPos position(CompoundTag data) {
        return new BlockPos(data.getInt("X").orElseThrow(), data.getInt("Y").orElseThrow(), data.getInt("Z").orElseThrow());
    }

    private static Direction direction(CompoundTag data, String field) {
        var direction = Direction.byName(data.getString(field).orElseThrow());
        if (direction == null) throw new IllegalArgumentException("Unknown historical conduit direction");
        return direction;
    }

    private static StorageViewIota storageView(CompoundTag data) {
        var mode = Storage.Modes.valueOf(data.getString("Mode").orElseThrow());
        long amount = data.getLong("Amount").orElseThrow();
        long capacity = data.getLong("Capacity").orElseThrow();
        if (amount < 0 || capacity < 0) throw new IllegalArgumentException("Invalid historical storage quantities");
        var name = data.getString("Name").orElseThrow();
        var display = ComponentSerialization.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(data.getString("Display").orElseThrow())).result().orElseThrow();
        return new StorageViewIota(new StorageViewIota.GenericStorageView(mode, amount, capacity, name, display));
    }
}
