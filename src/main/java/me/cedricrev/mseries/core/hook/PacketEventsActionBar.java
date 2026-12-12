package me.cedricrev.mseries.core.hook;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerActionBar;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class PacketEventsActionBar {

    private static final String PLUGIN_NAME = "packetevents";
    private static final String COMPONENT_SUFFIX = ".text.Component";
    private static final String SERIALIZER_SUFFIX = ".text.serializer.gson.GsonComponentSerializer";

    private static final Object LOCK = new Object();
    private static volatile Handles handles;
    private static volatile boolean disabled;

    private PacketEventsActionBar() {
    }

    public static boolean send(Player player, String json) {
        if (disabled || player == null || json == null || !Bukkit.getPluginManager().isPluginEnabled(PLUGIN_NAME)) {
            return false;
        }
        try {
            Handles loaded = handles();
            Object component = loaded.deserialize.invoke(loaded.serializer, json);
            Object wrapper = loaded.constructor.newInstance(component);
            PacketEvents.getAPI().getPlayerManager().sendPacketSilently(player, (PacketWrapper<?>) wrapper);
            return true;
        } catch (LinkageError | ReflectiveOperationException | RuntimeException e) {
            disable(e);
            return false;
        }
    }

    private static Handles handles() throws ReflectiveOperationException {
        Handles loaded = handles;
        if (loaded != null) {
            return loaded;
        }
        synchronized (LOCK) {
            if (handles == null) {
                handles = resolve();
            }
            return handles;
        }
    }

    private static Handles resolve() throws ReflectiveOperationException {
        Constructor<?> constructor = null;
        for (Constructor<?> candidate : WrapperPlayServerActionBar.class.getConstructors()) {
            if (candidate.getParameterCount() != 1) {
                continue;
            }
            Class<?> type = candidate.getParameterTypes()[0];
            if (PacketWrapper.class.isAssignableFrom(type) || type.getName().contains("PacketSendEvent")
                    || type.getName().contains("PacketReceiveEvent") || type.isPrimitive()
                    || type.getName().startsWith("java.")) {
                continue;
            }
            constructor = candidate;
            break;
        }
        if (constructor == null) {
            throw new NoSuchMethodException("WrapperPlayServerActionBar has no component constructor");
        }
        Class<?> componentClass = constructor.getParameterTypes()[0];
        String name = componentClass.getName();
        if (!name.endsWith(COMPONENT_SUFFIX)) {
            throw new ClassNotFoundException("Unexpected component type " + name);
        }
        String base = name.substring(0, name.length() - COMPONENT_SUFFIX.length());
        Class<?> serializerClass = Class.forName(base + SERIALIZER_SUFFIX, true, componentClass.getClassLoader());
        Object serializer = serializerClass.getMethod("gson").invoke(null);
        Method deserialize = null;
        for (Method method : serializer.getClass().getMethods()) {
            if (method.getName().equals("deserialize") && method.getParameterCount() == 1
                    && method.getParameterTypes()[0].isAssignableFrom(String.class)
                    && componentClass.isAssignableFrom(method.getReturnType())) {
                deserialize = method;
                break;
            }
        }
        if (deserialize == null) {
            for (Method method : serializer.getClass().getMethods()) {
                if (method.getName().equals("deserialize") && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isAssignableFrom(String.class)) {
                    deserialize = method;
                    break;
                }
            }
        }
        if (deserialize == null) {
            throw new NoSuchMethodException("GsonComponentSerializer has no deserialize method");
        }
        deserialize.setAccessible(true);
        return new Handles(constructor, serializer, deserialize);
    }

    private static void disable(Throwable cause) {
        synchronized (LOCK) {
            if (disabled) {
                return;
            }
            disabled = true;
        }
        Bukkit.getLogger().log(Level.WARNING, "[mseries-core] Could not send action bars through PacketEvents, "
                + "so the normal way is used instead: " + cause, cause);
    }

    private record Handles(Constructor<?> constructor, Object serializer, Method deserialize) {
    }
}
