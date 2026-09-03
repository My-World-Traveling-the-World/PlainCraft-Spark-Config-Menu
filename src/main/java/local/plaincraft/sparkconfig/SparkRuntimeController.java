package local.plaincraft.sparkconfig;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SparkRuntimeController {
    private static final Logger LOGGER = LoggerFactory.getLogger("plaincraft_spark_config_menu");
    private static final String SPARK_MOD_CLASS = "me.lucko.spark.fabric.FabricSparkMod";

    private SparkRuntimeController() {
    }

    public static void apply(boolean enabled) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            if (enabled) {
                LOGGER.info("Spark background profiler enabled for this session; it will start when a local world opens");
            } else {
                LOGGER.info("Spark background profiler disabled for this session; no local server is active");
            }
            return;
        }

        try {
            server.execute(() -> applyOnServer(enabled));
        } catch (RuntimeException exception) {
            LOGGER.error("Unable to schedule the Spark background profiler change on the local server", exception);
        }
    }

    private static void applyOnServer(boolean enabled) {
        try {
            Object platform = findServerPlatform();
            if (platform == null) {
                LOGGER.info("Spark server platform is not ready; the saved setting will be used when the world finishes opening");
                return;
            }

            Object manager = invoke(platform, "getBackgroundSamplerManager");
            setBooleanField(manager, "enabled", enabled);
            Object container = invoke(platform, "getSamplerContainer");
            Object activeSampler = invoke(container, "getActiveSampler");

            if (enabled) {
                enable(manager, activeSampler);
            } else {
                disable(container, activeSampler);
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            LOGGER.error("Unable to apply the Spark background profiler setting to the current world", unwrap(exception));
        }
    }

    private static void enable(Object manager, Object activeSampler) throws ReflectiveOperationException {
        if (activeSampler != null) {
            if (isBackgroundSampler(activeSampler)) {
                LOGGER.info("Spark background profiler is already running for this session");
            } else {
                LOGGER.info("A manual Spark profiler is active; background profiling will resume after Spark finishes it");
            }
            return;
        }

        boolean restarted = (Boolean) invoke(manager, "restartBackgroundSampler");
        if (!restarted) {
            Method startSampler = findMethod(manager.getClass(), "startSampler");
            startSampler.invoke(manager);
        }
        LOGGER.info("Spark background profiler started for this session");
    }

    private static void disable(Object container, Object activeSampler) throws ReflectiveOperationException {
        if (activeSampler == null) {
            LOGGER.info("Spark background profiler disabled; no sampler was active");
            return;
        }
        if (!isBackgroundSampler(activeSampler)) {
            LOGGER.info("Spark background profiler disabled; the active manual profiler was left untouched");
            return;
        }

        invoke(container, "stopActiveSampler", new Class<?>[] {boolean.class}, true);
        LOGGER.info("Spark background profiler stopped for this session");
    }

    private static Object findServerPlatform() throws ReflectiveOperationException {
        Class<?> modClass = Class.forName(SPARK_MOD_CLASS);
        Field modField = findField(modClass, "mod");
        Object mod = modField.get(null);
        if (mod == null) {
            return null;
        }

        Field pluginField = findField(modClass, "activeServerPlugin");
        Object plugin = pluginField.get(mod);
        if (plugin == null) {
            return null;
        }

        Field platformField = findField(plugin.getClass(), "platform");
        return platformField.get(plugin);
    }

    private static boolean isBackgroundSampler(Object sampler) throws ReflectiveOperationException {
        return (Boolean) invoke(sampler, "isRunningInBackground");
    }

    private static void setBooleanField(Object target, String name, boolean value) throws ReflectiveOperationException {
        Field field = findField(target.getClass(), name);
        field.setBoolean(target, value);
        if (field.getBoolean(target) != value) {
            throw new IllegalStateException("Spark field did not accept the requested session value: " + name);
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(type.getName() + '.' + name);
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        Class<?> current = type;
        while (current != null) {
            try {
                Method method = current.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchMethodException(type.getName() + '.' + name);
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        return invoke(target, name, new Class<?>[0]);
    }

    private static Object invoke(Object target, String name, Class<?>[] parameterTypes, Object... arguments)
        throws ReflectiveOperationException {
        return findMethod(target.getClass(), name, parameterTypes).invoke(target, arguments);
    }

    private static Throwable unwrap(Throwable throwable) {
        if (throwable instanceof InvocationTargetException invocation && invocation.getCause() != null) {
            return invocation.getCause();
        }
        return throwable;
    }
}
