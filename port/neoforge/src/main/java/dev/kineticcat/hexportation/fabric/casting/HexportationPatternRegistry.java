package dev.kineticcat.hexportation.fabric.casting;


import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.iota.DoubleIota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import dev.kineticcat.hexportation.Hexportation;
import dev.kineticcat.hexportation.fabric.casting.actions.*;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import ram.talia.moreiotas.api.casting.iota.StringIota;

import java.util.LinkedHashMap;
import java.util.Map;

public class HexportationPatternRegistry {
    private static final Map<Identifier, ActionRegistryEntry> PATTERNS = new LinkedHashMap<>();

    public static final HexPattern MAKE_CONDUIT = make("eadewewedaedwqeadewewedaedww", HexDir.NORTH_EAST, "make_conduit",
            OpMakeConduit.INSTANCE);
    public static final HexPattern SEND_ITEM = make("qadeeedewe", HexDir.SOUTH_EAST, "send_item",
            OpSendThing.INSTANCE);
    public static final HexPattern GET_SOURCE_INV = make("eeeeedwwadeeede", HexDir.NORTH_EAST, "get_source_inv",
            new OpGetInvData(false));
    public static final HexPattern GET_SINK_INV = make("deeedeqeeeeedw", HexDir.NORTH_WEST, "get_sink_inv",
            new OpGetInvData(true));
    public static final HexPattern SEND_ITEM_FILT = make("deeedewadeeede", HexDir.NORTH_WEST, "send_item_filt",
            OpSendThingFiltered.INSTANCE);
    public static final HexPattern GET_VIEW_AMOUNT = make("adeeedewq", HexDir.EAST, "get_view_amount",
            new OpGetViewData(view -> new DoubleIota(view.amount().doubleValue())));
    public static final HexPattern GET_VIEW_CAPACITY = make("adeeedeww", HexDir.EAST, "get_view_capacity",
            new OpGetViewData(view -> new DoubleIota(view.capacity().doubleValue())));
    public static final HexPattern GET_VIEW_NAME = make("adeeedewe", HexDir.EAST, "get_view_name",
            new OpGetViewData(view -> StringIota.makeUnchecked(view.InternalName())));
    public static final HexPattern SLURP = make("aqaawdaqqqaqw", HexDir.SOUTH_EAST, "slurp",
            OpSlurp.INSTANCE);
    public static final HexPattern SPIT = make("daqqqaqeaqaa", HexDir.EAST, "spit",
            OpSpit.INSTANCE);
    public static final HexPattern TRANSPLACE = make("aqaawdaqqqaqeaqaa", HexDir.SOUTH_EAST, "transplace",
            OpTransplace.INSTANCE);
    
    public static void register(DeferredRegister<ActionRegistryEntry> registry) {
        PATTERNS.forEach((id, entry) -> registry.register(id.getPath(), () -> entry));
    }

    private static HexPattern make(String signature, HexDir dir, String name, Action action) {
        var pattern = HexPattern.fromAngleString(signature, dir);
        PATTERNS.put(Hexportation.id(name), new ActionRegistryEntry(pattern, action));
        return pattern;
    }
}
