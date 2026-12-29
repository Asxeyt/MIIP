package miip.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
//#if MC >= 11903
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
//#elif MC >= 11900
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
//#elif MC >= 11602
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.levelgen.WorldGenSettings;
//#elif MC >= 11600
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.DataPackConfig;
import net.minecraft.world.level.levelgen.WorldGenSettings;
//#else
import net.minecraft.world.level.LevelType;
//#endif
//#if MC >= 260100
import net.minecraft.world.Difficulty;
//#elif MC >= 12111
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.gamerules.GameRules;
//#elif MC >= 11600
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
//#endif

final class DevWorld {
    static void create(Minecraft mc, String name) {
        //#if MC >= 260100
        LevelSettings s = new LevelSettings("MIIP Test", GameType.SURVIVAL,
                new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), false, WorldDataConfiguration.DEFAULT);
        //#elif MC >= 12111
        LevelSettings s = new LevelSettings("MIIP Test", GameType.SURVIVAL, false, Difficulty.NORMAL, false,
                new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
        //#elif MC >= 12102
        LevelSettings s = new LevelSettings("MIIP Test", GameType.SURVIVAL, false, Difficulty.NORMAL, false,
                new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
        //#elif MC >= 11903
        LevelSettings s = new LevelSettings("MIIP Test", GameType.SURVIVAL, false, Difficulty.NORMAL, false,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        //#elif MC >= 11600
        LevelSettings s = new LevelSettings("MIIP Test", GameType.SURVIVAL, false, Difficulty.NORMAL, false,
                new GameRules(), DataPackConfig.DEFAULT);
        //#endif

        //#if MC >= 12003
        mc.createWorldOpenFlows().createFreshLevel(name, s, new WorldOptions(1L, true, false),
                WorldPresets::createNormalWorldDimensions, null);
        //#elif MC >= 11903
        mc.createWorldOpenFlows().createFreshLevel(name, s, new WorldOptions(1L, true, false),
                WorldPresets::createNormalWorldDimensions);
        //#elif MC >= 11900
        RegistryAccess.Frozen r = RegistryAccess.builtinCopy().freeze();
        mc.createWorldOpenFlows().createFreshLevel(name, s, r, WorldPresets.createNormalWorldFromPreset(r, 1L));
        //#elif MC >= 11802
        RegistryAccess.Frozen r = RegistryAccess.builtinCopy().freeze();
        mc.createLevel(name, s, r, WorldGenSettings.makeDefault(r));
        //#elif MC >= 11602
        RegistryAccess.RegistryHolder r = RegistryAccess.builtin();
        mc.createLevel(name, s, r, WorldGenSettings.demoSettings(r));
        //#elif MC >= 11600
        RegistryAccess.RegistryHolder r = RegistryAccess.builtin();
        mc.createLevel(name, s, r, WorldGenSettings.DEMO_SETTINGS);
        //#else
        mc.selectLevel(name, "MIIP Test", new LevelSettings(1L, GameType.SURVIVAL, true, false, LevelType.NORMAL));
        //#endif
    }
}
