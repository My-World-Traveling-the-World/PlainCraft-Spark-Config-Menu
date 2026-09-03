package local.plaincraft.sparkconfig;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import java.util.Map;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SparkConfigModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return SparkConfigModMenu::createConfigScreen;
    }

    @Override
    public Map<String, ConfigScreenFactory<?>> getProvidedConfigScreenFactories() {
        return Map.of("spark", SparkConfigModMenu::createConfigScreen);
    }

    private static Screen createConfigScreen(Screen parent) {
        boolean[] backgroundProfiler = {SparkConfigStore.loadBackgroundProfiler()};
        ConfigBuilder builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.literal("Spark 性能分析设置"))
            .setSavingRunnable(() -> {
                if (SparkConfigStore.saveBackgroundProfiler(backgroundProfiler[0])) {
                    SparkRuntimeController.apply(backgroundProfiler[0]);
                }
            });
        ConfigEntryBuilder entries = builder.entryBuilder();
        ConfigCategory category = builder.getOrCreateCategory(Component.literal("后台性能分析"));

        category.addEntry((AbstractConfigListEntry<?>) entries.startTextDescription(Component.literal(
            "Spark 可以持续采样全部线程，便于事后分析卡顿；但在 Chunky、C2ME 和高频 G1 回收期间会增加 ThreadDump 与 safepoint 压力。"
        )).build());
        category.addEntry(entries.startBooleanToggle(
                Component.literal("后台持续性能分析"), backgroundProfiler[0])
            .setDefaultValue(false)
            .setSaveConsumer(value -> backgroundProfiler[0] = value)
            .build());
        category.addEntry((AbstractConfigListEntry<?>) entries.startTextDescription(Component.literal(
            "推荐保持关闭。主菜单开启后会在进入本地世界时生效，游戏内开启或关闭会立即应用；每次重新启动游戏都会自动恢复关闭。手动 /spark profiler 命令不受影响。"
        )).build());

        return builder.build();
    }
}
