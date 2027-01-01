package dev.rlcraft.extreme.core;

import dev.rlcraft.extreme.RLCraftPlugin;
import dev.rlcraft.extreme.dungeon.DungeonModule;
import dev.rlcraft.extreme.event.EventModule;
import dev.rlcraft.extreme.mob.MobModule;
import dev.rlcraft.extreme.progression.ProgressionModule;
import dev.rlcraft.extreme.earlygame.NoTreePunchingModule;
import dev.rlcraft.extreme.earlygame.RealisticTorchModule;
import dev.rlcraft.extreme.survival.condition.ConditionModule;
import dev.rlcraft.extreme.survival.firstaid.FirstAidModule;
import dev.rlcraft.extreme.survival.sleep.SleepModule;
import dev.rlcraft.extreme.survival.temperature.TemperatureModule;
import dev.rlcraft.extreme.survival.thirst.ThirstModule;
import dev.rlcraft.extreme.ui.UiModule;
import dev.rlcraft.extreme.weapon.ItemsModule;

import java.util.List;

/**
 * Single place listing built-in gameplay modules in dependency order
 * (service providers first, consumers such as UI last).
 */
final class ModuleCatalog {

    private ModuleCatalog() {
    }

    static List<Module> createAll(RLCraftPlugin plugin) {
        return List.of(
                new FirstAidModule(plugin),
                new ConditionModule(plugin),
                new TemperatureModule(plugin),
                new ThirstModule(plugin),
                new SleepModule(plugin),
                new NoTreePunchingModule(plugin),
                new RealisticTorchModule(plugin),
                new ProgressionModule(plugin),
                new MobModule(plugin),
                new DungeonModule(plugin),
                new EventModule(plugin),
                new ItemsModule(plugin),
                new UiModule(plugin)
        );
    }
}
