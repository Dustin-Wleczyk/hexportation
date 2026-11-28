package dev.kineticcat.hexportation;

import at.petrak.hexcasting.api.HexRegistries;
import dev.kineticcat.hexportation.fabric.api.casting.iota.ConduitIota;
import dev.kineticcat.hexportation.fabric.api.casting.iota.StorageViewIota;
import dev.kineticcat.hexportation.fabric.casting.HexportationPatternRegistry;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Hexportation.MOD_ID)
public final class Hexportation {
    public static final String MOD_ID = "hexportation";

    public Hexportation(IEventBus bus) {
        var actions = DeferredRegister.create(HexRegistries.ACTION, MOD_ID);
        HexportationPatternRegistry.register(actions);
        actions.register(bus);

        var iotas = DeferredRegister.create(HexRegistries.IOTA_TYPE, MOD_ID);
        iotas.register("conduit", () -> ConduitIota.TYPE);
        iotas.register("storageview", () -> StorageViewIota.TYPE);
        iotas.register(bus);
        NeoForge.EVENT_BUS.addListener(LegacyTransferImport::register);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
