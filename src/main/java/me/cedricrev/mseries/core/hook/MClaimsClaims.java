package me.cedricrev.mseries.core.hook;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import me.cedricrev.mseries.core.scheduler.Scheduler;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

final class MClaimsClaims implements Claims, Listener {

    private static final String PLUGIN = "MClaims";
    private static final String API_CLASS = "me.cedricrev.mclaims.api.MClaimsAPI";
    private static final String TRUST_ENUM = "me.cedricrev.mclaims.api.TrustLevel";
    private static final String DELETED_EVENT = "me.cedricrev.mclaims.api.event.ClaimDeletedEvent";
    private static final String TRANSFERRED_EVENT = "me.cedricrev.mclaims.api.event.ClaimTransferredEvent";

    private final Plugin plugin;
    private final Scheduler scheduler;
    private final List<Consumer<ClaimChange>> listeners = new CopyOnWriteArrayList<>();

    private MClaimsClaims(Plugin plugin, Scheduler scheduler) {
        this.plugin = plugin;
        this.scheduler = scheduler;
    }

    static MClaimsClaims create(Plugin plugin, Scheduler scheduler) {
        MClaimsClaims hook = new MClaimsClaims(plugin, scheduler);
        hook.registerEvents();
        return hook;
    }

    @Override
    public String name() {
        return PLUGIN;
    }

    @Override
    public Optional<ClaimInfo> claimAt(Location location) {
        if (location == null || location.getWorld() == null) {
            return Optional.empty();
        }
        Object api = api();
        if (api == null) {
            return Optional.empty();
        }
        try {
            Object raw = api.getClass().getMethod("claimAt", Location.class).invoke(api, location);
            if (raw instanceof Optional<?> opt && opt.isPresent()) {
                return Optional.of(toInfo(opt.get()));
            }
            return Optional.empty();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn("claim lookup", e);
            return Optional.empty();
        }
    }

    @Override
    public boolean canBuild(Player player, Location location) {
        return player != null && canBuild(player.getUniqueId(), location);
    }

    @Override
    public boolean canBuild(UUID player, Location location) {
        if (player == null || location == null || location.getWorld() == null) {
            return true;
        }
        Object api = api();
        if (api == null) {
            return true;
        }
        try {
            Object res = api.getClass().getMethod("canBuild", UUID.class, Location.class)
                    .invoke(api, player, location);
            return Boolean.TRUE.equals(res);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn("build check", e);
            return false;
        }
    }

    @Override
    public boolean isTrusted(Player player, Location location) {
        if (player == null || location == null || location.getWorld() == null) {
            return true;
        }
        Object api = api();
        if (api == null) {
            return true;
        }
        try {
            ClassLoader loader = api.getClass().getClassLoader();
            Class<?> trustClass = Class.forName(TRUST_ENUM, false, loader);
            Object access = Enum.valueOf(trustClass.asSubclass(Enum.class), "ACCESS");
            Object res = api.getClass().getMethod("hasTrust", UUID.class, Location.class, trustClass)
                    .invoke(api, player.getUniqueId(), location, access);
            return Boolean.TRUE.equals(res);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn("trust check", e);
            return false;
        }
    }

    @Override
    public void onChange(Consumer<ClaimChange> listener) {
        this.listeners.add(listener);
    }

    private void registerEvents() {
        Plugin target = this.plugin.getServer().getPluginManager().getPlugin(PLUGIN);
        if (target == null) {
            return;
        }
        ClassLoader loader = target.getClass().getClassLoader();
        registerDynamic(loader, DELETED_EVENT, event -> {
            try {
                Object claim = event.getClass().getMethod("getClaim").invoke(event);
                if (claim != null) {
                    publish(List.of(new ClaimChange(ClaimChange.Type.DELETED, toInfo(claim), null)));
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                warn("delete listener", e);
            }
        });
        registerDynamic(loader, TRANSFERRED_EVENT, event -> {
            try {
                Object claim = event.getClass().getMethod("getClaim").invoke(event);
                Object nextOwner = event.getClass().getMethod("getNewOwnerId").invoke(event);
                if (claim != null) {
                    publish(List.of(new ClaimChange(ClaimChange.Type.TRANSFERRED, toInfo(claim),
                            nextOwner instanceof UUID uuid ? uuid : null)));
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                warn("transfer listener", e);
            }
        });
    }

    private void registerDynamic(ClassLoader loader, String className, Consumer<Event> handler) {
        try {
            Class<? extends Event> type = Class.forName(className, false, loader).asSubclass(Event.class);
            this.plugin.getServer().getPluginManager().registerEvent(type, this, EventPriority.MONITOR,
                    (ignored, event) -> {
                        if (type.isInstance(event)) {
                            handler.accept(event);
                        }
                    }, this.plugin, true);
        } catch (ClassNotFoundException | RuntimeException | LinkageError e) {
            warn("event hook " + className, e);
        }
    }

    private void publish(List<ClaimChange> changes) {
        if (this.listeners.isEmpty()) {
            return;
        }
        this.scheduler.runLater(() -> {
            for (ClaimChange change : changes) {
                for (Consumer<ClaimChange> listener : this.listeners) {
                    try {
                        listener.accept(change);
                    } catch (RuntimeException e) {
                        this.plugin.getLogger().log(Level.WARNING, "A claim change listener failed", e);
                    }
                }
            }
        }, 1L);
    }

    private Object api() {
        Plugin target = this.plugin.getServer().getPluginManager().getPlugin(PLUGIN);
        if (target == null || !target.isEnabled()) {
            return null;
        }
        try {
            Class<?> apiClass = Class.forName(API_CLASS, false, target.getClass().getClassLoader());
            return this.plugin.getServer().getServicesManager().load(apiClass);
        } catch (ClassNotFoundException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static ClaimInfo toInfo(Object snapshot) throws ReflectiveOperationException {
        Method idMethod = snapshot.getClass().getMethod("id");
        Method ownerMethod = snapshot.getClass().getMethod("ownerId");
        Method adminMethod = snapshot.getClass().getMethod("isAdminClaim");
        long id = ((Number) idMethod.invoke(snapshot)).longValue();
        UUID owner = (UUID) ownerMethod.invoke(snapshot);
        boolean admin = Boolean.TRUE.equals(adminMethod.invoke(snapshot));
        return new ClaimInfo(Long.toString(id), owner, admin);
    }

    private void warn(String action, Throwable e) {
        this.plugin.getLogger().log(Level.WARNING, "MClaims failed a " + action + ": " + e, e);
    }
}
