package com.antcolonies.savanna.client.curtain;

import java.lang.reflect.Method;

import com.mojang.logging.LogUtils;

import net.neoforged.fml.ModList;

/** Whether an Iris shader pack is drawing the world: asked through Iris' own public door, so the mod does not need Iris. */
public final class ShaderPacks {
    private static Object iris;
    private static Method inUse;

    static {
        if (ModList.get().getModContainerById("iris").isPresent()) {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = api.getMethod("getInstance").invoke(null);
                inUse = api.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException | LinkageError e) {
                LogUtils.getLogger().warn("Living curtain: cannot ask Iris about shader packs", e);
            }
        }
    }

    private ShaderPacks() {
    }

    public static boolean on() {
        try {
            return inUse != null && (Boolean) inUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
