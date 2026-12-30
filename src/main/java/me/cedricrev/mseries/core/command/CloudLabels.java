package me.cedricrev.mseries.core.command;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;
import org.incendo.cloud.Command;
import org.incendo.cloud.component.CommandComponent;

final class CloudLabels {

    private CloudLabels() {
    }

    static Supplier<Collection<String>> of(CommandService service) {
        return () -> {
            Set<String> labels = new LinkedHashSet<>();
            for (Command<CommandActor> command : service.manager().commands()) {
                CommandComponent<CommandActor> root = command.rootComponent();
                labels.add(root.name());
                labels.addAll(root.aliases());
            }
            return labels;
        };
    }
}
