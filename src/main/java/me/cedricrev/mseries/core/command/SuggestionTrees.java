package me.cedricrev.mseries.core.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

final class SuggestionTrees {

    private static final String PLAYER = "player";
    private static final ArgumentType<String> GREEDY = greedyString();

    private SuggestionTrees() {
    }

    @SuppressWarnings("unchecked")
    private static ArgumentType<String> greedyString() {
        try {
            return (ArgumentType<String>) Class.forName("net.minecraft.commands.arguments.StringArgument")
                    .getMethod("greedyString")
                    .invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return StringArgumentType.greedyString();
        }
    }

    static RootCommandNode<?> root(Object node) {
        return (RootCommandNode<?>) node;
    }

    static List<String> names(String self, Collection<String> online) {
        String own = self.toLowerCase(Locale.ROOT);
        Set<String> others = new TreeSet<>();
        for (String name : online) {
            others.add(name.toLowerCase(Locale.ROOT));
        }
        others.remove(own);
        List<String> names = new ArrayList<>();
        names.add(own);
        names.addAll(others);
        names.removeIf(name -> name.isBlank() || name.chars().anyMatch(Character::isWhitespace));
        return List.copyOf(names);
    }

    static <S> void apply(RootCommandNode<S> root, Collection<String> labels, List<SuggestionPath> paths,
                          Set<String> excluded, Set<String> withoutSelf, List<String> names, String self,
                          Predicate<String> permitted) {
        String own = self.toLowerCase(Locale.ROOT);
        List<String> others = names.stream().filter(name -> !name.equals(own)).toList();
        for (String label : labels) {
            CommandNode<S> command = root.getChild(label);
            if (command != null && !excluded.contains(label.toLowerCase(Locale.ROOT))) {
                addPlayers(command, withoutSelf.contains(label.toLowerCase(Locale.ROOT)) ? others : names,
                        Collections.newSetFromMap(new IdentityHashMap<>()));
            }
        }
        Map<String, CommandNode<S>> leaves = new HashMap<>();
        for (SuggestionPath path : paths) {
            String label = path.nodes().get(0).toLowerCase(Locale.ROOT);
            if (!excluded.contains(label) && permitted.test(path.permission())) {
                addPath(root, path.nodes(), withoutSelf.contains(label) ? others : names, leaves);
            }
        }
    }

    private static <S> void addPlayers(CommandNode<S> node, List<String> names, Set<CommandNode<S>> visited) {
        if (!visited.add(node)) {
            return;
        }
        for (CommandNode<S> child : List.copyOf(node.getChildren())) {
            addPlayers(child, names, visited);
        }
        if (node.getChild(PLAYER) instanceof ArgumentCommandNode<S, ?> argument) {
            for (String name : names) {
                if (node.getChild(name) == null) {
                    node.addChild(copy(name, argument));
                }
            }
        }
    }

    private static <S> CommandNode<S> copy(String name, CommandNode<S> argument) {
        LiteralArgumentBuilder<S> builder = LiteralArgumentBuilder.<S>literal(name)
                .requires(argument.getRequirement());
        if (argument.getCommand() != null) {
            builder.executes(context -> 1);
        }
        if (argument.getRedirect() != null) {
            builder.forward(argument.getRedirect(), argument.getRedirectModifier(), argument.isFork());
        }
        CommandNode<S> literal = builder.build();
        argument.getChildren().forEach(literal::addChild);
        return literal;
    }

    private static <S> void addPath(RootCommandNode<S> root, List<String> path, List<String> names,
                                    Map<String, CommandNode<S>> leaves) {
        CommandNode<S> node = root.getChild(path.get(0));
        if (node == null || names.isEmpty()) {
            return;
        }
        for (String segment : path.subList(1, path.size())) {
            if (node.getChild(segment) == null) {
                node.addChild(LiteralArgumentBuilder.<S>literal(segment).build());
            }
            node = node.getChild(segment);
        }
        for (String name : names) {
            if (node.getChild(name) == null) {
                node.addChild(leaves.computeIfAbsent(name, SuggestionTrees::leaf));
            }
        }
    }

    private static <S> CommandNode<S> leaf(String name) {
        return LiteralArgumentBuilder.<S>literal(name)
                .executes(context -> 1)
                .then(RequiredArgumentBuilder.<S, String>argument("args", GREEDY)
                        .executes(context -> 1))
                .build();
    }
}
