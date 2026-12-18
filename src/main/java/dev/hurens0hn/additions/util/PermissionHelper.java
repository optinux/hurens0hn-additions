package dev.hurens0hn.additions.util;

import net.minecraft.command.CommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.lang.reflect.Method;

/**
 * Checks permission nodes via Fabric Permissions API if installed at runtime,
 * falling back cleanly to vanilla operator permission levels.
 */
public final class PermissionHelper {
    public static final String MARCELL_USE = "marcell.use";
    public static final String MARCELL_TARGET_BYPASS = "marcell.target.bypass";
    public static final String MARCELL_ADMIN = "marcell.admin";

    private static final boolean PERMISSIONS_API_LOADED;
    private static final Method CHECK_ENTITY_METHOD;
    private static final Method CHECK_SOURCE_METHOD;

    static {
        boolean loaded = false;
        Method entityMethod = null;
        Method sourceMethod = null;
        try {
            Class<?> permsClass = Class.forName("me.lucko.fabric.api.permissions.v0.Permissions");
            entityMethod = permsClass.getMethod("check", net.minecraft.entity.Entity.class, String.class, boolean.class);
            sourceMethod = permsClass.getMethod("check", CommandSource.class, String.class, int.class);
            loaded = true;
        } catch (Throwable ignored) {
        }
        PERMISSIONS_API_LOADED = loaded;
        CHECK_ENTITY_METHOD = entityMethod;
        CHECK_SOURCE_METHOD = sourceMethod;
    }

    private PermissionHelper() {
    }

    public static boolean check(ServerPlayerEntity player, String node, int fallbackOpLevel) {
        boolean defaultVal = player.hasPermissionLevel(fallbackOpLevel);
        if (PERMISSIONS_API_LOADED && CHECK_ENTITY_METHOD != null) {
            try {
                return (boolean) CHECK_ENTITY_METHOD.invoke(null, player, node, defaultVal);
            } catch (Throwable ignored) {
            }
        }
        return defaultVal;
    }

    public static boolean checkBypass(ServerPlayerEntity player, boolean opsBypassByDefault) {
        boolean defaultVal = opsBypassByDefault && player.hasPermissionLevel(2);
        if (PERMISSIONS_API_LOADED && CHECK_ENTITY_METHOD != null) {
            try {
                return (boolean) CHECK_ENTITY_METHOD.invoke(null, player, MARCELL_TARGET_BYPASS, defaultVal);
            } catch (Throwable ignored) {
            }
        }
        return defaultVal;
    }

    public static boolean checkSource(CommandSource source, String node, int fallbackOpLevel) {
        if (PERMISSIONS_API_LOADED && CHECK_SOURCE_METHOD != null) {
            try {
                return (boolean) CHECK_SOURCE_METHOD.invoke(null, source, node, fallbackOpLevel);
            } catch (Throwable ignored) {
            }
        }
        if (source instanceof net.minecraft.server.command.ServerCommandSource scs) {
            return scs.hasPermissionLevel(fallbackOpLevel);
        }
        return false;
    }
}
