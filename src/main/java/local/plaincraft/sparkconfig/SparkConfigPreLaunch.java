package local.plaincraft.sparkconfig;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

public final class SparkConfigPreLaunch implements PreLaunchEntrypoint {
    @Override
    public void onPreLaunch() {
        SparkConfigStore.forceDisabledForStartup();
    }
}
