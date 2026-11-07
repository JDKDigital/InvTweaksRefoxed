package invtweaks.test;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(InvTweaksTestMod.MODID)
public class InvTweaksTestMod {
    public static final String MODID = "invtweakstest";
    public static final Logger LOGGER = LogUtils.getLogger();

    public InvTweaksTestMod() {
    }
}
