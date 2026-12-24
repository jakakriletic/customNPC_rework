package si.ladja.xaerofleet.core;

import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

/**
 * Map pause and map-only water tint hooks. Xaero's world map pauses a single-player game (GuiScreen default),
 * so armies and ships stood still while the player gave them orders. The patch lets the map ask
 * {@code si.ladja.xaerofleet.client.MapPause} instead; by default the game keeps running, and the player can
 * still pause on purpose (tactical pause). Multiplayer never pauses either way.
 */
@IFMLLoadingPlugin.Name("XaeroFleetCommandCore")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.TransformerExclusions("si.ladja.xaerofleet.core.")
public final class FleetCorePlugin implements IFMLLoadingPlugin {
    static volatile boolean obfuscated = true;
    @Override public String[] getASMTransformerClass() { return new String[]{"si.ladja.xaerofleet.core.MapPauseTransformer", "si.ladja.xaerofleet.core.MapWaterTransformer", "si.ladja.xaerofleet.core.DioramaTransformer"}; }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public void injectData(Map<String, Object> data) {
        Object v = data.get("runtimeDeobfuscationEnabled");
        obfuscated = !(v instanceof Boolean) || (Boolean) v;
    }
    @Override public String getAccessTransformerClass() { return null; }
}
