package me.cedricrev.mseries.core.command;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import me.cedricrev.mseries.core.scheduler.Scheduler;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.plugin.Plugin;

public final class PlayerSuggestions {

    private static final String SEND_COMMANDS_EVENT =
            "com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent";
    private static final long REFRESH_DELAY_TICKS = 100L;

    private final Plugin plugin;
    private final Scheduler scheduler;
    private final List<Supplier<Collection<String>>> sources;
    private final Set<String> excluded;
    private final Set<String> withoutSelf;
    private final List<SuggestionPath> paths;
    private final Map<UUID, List<String>> sent = new ConcurrentHashMap<>();
    private final AtomicBoolean pending = new AtomicBoolean();
    private Method commandNode;

    private PlayerSuggestions(Builder builder) {
        this.plugin = builder.plugin;
        this.scheduler = builder.scheduler;
        this.sources = List.copyOf(builder.sources);
        this.excluded = Set.copyOf(builder.excluded);
        this.withoutSelf = Set.copyOf(builder.withoutSelf);
        this.paths = List.copyOf(builder.paths);
    }

    public static Builder builder(Plugin plugin, Scheduler scheduler) {
        return new Builder(plugin, scheduler);
    }

    public boolean enabled() {
        return this.commandNode != null;
    }

    private void listen() {
        if (!this.plugin.getServer().getPluginManager().isPluginEnabled("floodgate")) {
            return;
        }
        Class<? extends Event> type;
        Method node;
        try {
            type = Class.forName(SEND_COMMANDS_EVENT).asSubclass(Event.class);
            node = type.getMethod("getCommandNode");
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            return;
        }
        this.commandNode = node;
        SuggestionListener listener = new SuggestionListener(this);
        this.plugin.getServer().getPluginManager().registerEvent(type, listener, EventPriority.NORMAL,
                (ignored, event) -> {
                    if (type.isInstance(event)) {
                        this.handle(event);
                    }
                }, this.plugin, false);
        this.plugin.getServer().getPluginManager().registerEvents(listener, this.plugin);
    }

    private void handle(Event event) {
        if (event.isAsynchronous()) {
            return;
        }
        try {
            Player viewer = ((PlayerEvent) event).getPlayer();
            if (!FloodgateViewers.isBedrock(viewer.getUniqueId())) {
                return;
            }
            List<String> names = this.visibleNames(viewer);
            this.sent.put(viewer.getUniqueId(), names);
            Set<String> labels = new LinkedHashSet<>();
            this.sources.forEach(source -> labels.addAll(source.get()));
            SuggestionTrees.apply(SuggestionTrees.root(this.commandNode.invoke(event)), labels, this.paths,
                    this.excluded, this.withoutSelf, names, viewer.getName(), viewer::hasPermission);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            this.fine("Could not add player suggestions", e);
        }
    }

    private List<String> visibleNames(Player viewer) {
        List<String> online = new ArrayList<>();
        for (Player player : this.plugin.getServer().getOnlinePlayers()) {
            if (viewer.canSee(player)) {
                online.add(player.getName());
            }
        }
        return SuggestionTrees.names(viewer.getName(), online);
    }

    void forget(UUID viewer) {
        this.sent.remove(viewer);
    }

    void requestRefresh() {
        if (!this.pending.compareAndSet(false, true)) {
            return;
        }
        try {
            this.scheduler.runLater(this::refresh, REFRESH_DELAY_TICKS);
        } catch (RuntimeException e) {
            this.pending.set(false);
            this.fine("Could not schedule a suggestion refresh", e);
        }
    }

    private void refresh() {
        this.pending.set(false);
        try {
            if (!claim(System.getProperties(), this.plugin.getName(), this::isEnabledPlugin)) {
                return;
            }
            for (Player player : this.plugin.getServer().getOnlinePlayers()) {
                this.scheduler.runFor(player, () -> this.update(player));
            }
        } catch (RuntimeException | LinkageError e) {
            this.fine("Could not refresh player suggestions", e);
        }
    }

    private void update(Player viewer) {
        try {
            if (FloodgateViewers.isBedrock(viewer.getUniqueId())
                    && !this.visibleNames(viewer).equals(this.sent.get(viewer.getUniqueId()))) {
                viewer.updateCommands();
            }
        } catch (RuntimeException | LinkageError e) {
            this.fine("Could not refresh player suggestions", e);
        }
    }

    private boolean isEnabledPlugin(String name) {
        Plugin other = this.plugin.getServer().getPluginManager().getPlugin(name);
        return other != null && other.isEnabled();
    }

    static boolean claim(Properties properties, String name, Predicate<String> enabled) {
        String key = String.join(".", "mseries", "player-suggestions", "owner");
        Object owner = properties.putIfAbsent(key, name);
        if (owner == null || owner.equals(name)) {
            return true;
        }
        if (owner instanceof String other && enabled.test(other)) {
            return false;
        }
        return properties.replace(key, owner, name);
    }

    private void fine(String message, Throwable error) {
        this.plugin.getLogger().log(Level.FINE, message, error);
    }

    public static final class Builder {

        private final Plugin plugin;
        private final Scheduler scheduler;
        private final List<Supplier<Collection<String>>> sources = new ArrayList<>();
        private final Set<String> excluded = new HashSet<>();
        private final Set<String> withoutSelf = new HashSet<>();
        private final List<SuggestionPath> paths = new ArrayList<>();

        private Builder(Plugin plugin, Scheduler scheduler) {
            this.plugin = plugin;
            this.scheduler = scheduler;
        }

        public Builder commands(CommandService commands) {
            this.sources.add(CloudLabels.of(commands));
            return this;
        }

        public Builder exclude(String... labels) {
            for (String label : labels) {
                this.excluded.add(label.toLowerCase(Locale.ROOT));
            }
            return this;
        }

        public Builder withoutSelf(String... labels) {
            for (String label : labels) {
                this.withoutSelf.add(label.toLowerCase(Locale.ROOT));
            }
            return this;
        }

        public Builder path(String path, String permission) {
            this.paths.add(new SuggestionPath(List.of(path.trim().split("\\s+")), permission));
            return this;
        }

        public PlayerSuggestions register() {
            PlayerSuggestions suggestions = new PlayerSuggestions(this);
            suggestions.listen();
            return suggestions;
        }
    }
}
