package me.cedricrev.mseries.core.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SuggestionTreesTest {

    private static LiteralArgumentBuilder<Object> literal(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    private static RequiredArgumentBuilder<Object, String> argument(String name) {
        return RequiredArgumentBuilder.argument(name, StringArgumentType.word());
    }

    private static List<String> childNames(CommandNode<Object> node) {
        return node.getChildren().stream().map(CommandNode::getName).toList();
    }

    private static void apply(RootCommandNode<Object> root, Set<String> excluded, Set<String> withoutSelf) {
        SuggestionTrees.apply(root, List.of("tpa", "msg"), List.of(), excluded, withoutSelf,
                List.of("zed", "amy"), "Zed", permission -> true);
    }

    @Test
    void viewerComesFirstAndTheRestAreSorted() {
        assertEquals(List.of("zed", "amy", "bob"),
                SuggestionTrees.names("Zed", List.of("Bob", "Zed", "Amy", "with space", " ")));
    }

    @Test
    void viewerIsIncludedEvenWhenNotListedYet() {
        assertEquals(List.of("zed", "amy"), SuggestionTrees.names("Zed", List.of("Amy")));
    }

    @Test
    void literalsShareTheArgumentChildren() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("tpa")
                .then(argument("player").executes(context -> 1).then(argument("amount"))).build());
        apply(root, Set.of(), Set.of());
        CommandNode<Object> command = root.getChild("tpa");
        assertEquals(Set.of("player", "zed", "amy"), Set.copyOf(childNames(command)));
        assertSame(command.getChild("player").getChild("amount"), command.getChild("amy").getChild("amount"));
        assertNotNull(command.getChild("amy").getCommand());
    }

    @Test
    void literalIsNotExecutableWhenTheArgumentIsNot() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("tpa").then(argument("player").then(argument("amount"))).build());
        apply(root, Set.of(), Set.of());
        assertNull(root.getChild("tpa").getChild("amy").getCommand());
    }

    @Test
    void existingLiteralIsKept() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("tpa").then(literal("amy")).then(argument("player")).build());
        CommandNode<Object> existing = root.getChild("tpa").getChild("amy");
        apply(root, Set.of(), Set.of());
        assertSame(existing, root.getChild("tpa").getChild("amy"));
        assertTrue(existing.getChildren().isEmpty());
    }

    @Test
    void viewerCanBeLeftOut() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("tpa").then(argument("player")).build());
        apply(root, Set.of(), Set.of("tpa"));
        assertNull(root.getChild("tpa").getChild("zed"));
        assertNotNull(root.getChild("tpa").getChild("amy"));
    }

    @Test
    void excludedLabelsAreNotTouched() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("tpa").then(argument("player")).build());
        root.addChild(literal("msg").then(argument("player")).build());
        apply(root, Set.of("tpa"), Set.of());
        assertEquals(List.of("player"), childNames(root.getChild("tpa")));
        assertNotNull(root.getChild("msg").getChild("amy"));
    }

    @Test
    void nestedPlayerArgumentGetsNames() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("msg").then(argument("value").then(argument("player"))).build());
        apply(root, Set.of(), Set.of());
        assertNotNull(root.getChild("msg").getChild("value").getChild("amy"));
        assertFalse(childNames(root.getChild("msg")).contains("amy"));
    }

    @Test
    void pathCreatesMissingLiterals() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("shop").then(argument("args")).build());
        SuggestionTrees.apply(root, List.of(), List.of(new SuggestionPath(List.of("shop", "coins", "give"), "a")),
                Set.of(), Set.of(), List.of("zed", "amy"), "Zed", permission -> true);
        CommandNode<Object> give = root.getChild("shop").getChild("coins").getChild("give");
        assertEquals(List.of("zed", "amy"), childNames(give));
        assertNotNull(give.getChild("amy").getCommand());
        assertNotNull(give.getChild("amy").getChild("args").getCommand());
    }

    @Test
    void pathsShareTheNameNodes() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("shop").build());
        SuggestionTrees.apply(root, List.of(), List.of(new SuggestionPath(List.of("shop", "give"), "a"),
                new SuggestionPath(List.of("shop", "take"), "a")), Set.of(), Set.of(), List.of("zed"), "Zed",
                permission -> true);
        assertSame(root.getChild("shop").getChild("give").getChild("zed"),
                root.getChild("shop").getChild("take").getChild("zed"));
    }

    @Test
    void pathNeedsPermissionAndAnExistingLabel() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(literal("shop").build());
        SuggestionTrees.apply(root, List.of(), List.of(new SuggestionPath(List.of("shop", "give"), "a"),
                new SuggestionPath(List.of("other", "give"), "b")), Set.of(), Set.of(), List.of("zed"), "Zed",
                "b"::equals);
        assertTrue(root.getChild("shop").getChildren().isEmpty());
        assertNull(root.getChild("other"));
    }

    @Test
    void onlyOneEnabledPluginOwnsTheRefresh() {
        Properties properties = new Properties();
        assertTrue(PlayerSuggestions.claim(properties, "First", name -> true));
        assertFalse(PlayerSuggestions.claim(properties, "Second", name -> true));
        assertTrue(PlayerSuggestions.claim(properties, "First", name -> true));
        assertTrue(PlayerSuggestions.claim(properties, "Second", name -> false));
        assertFalse(PlayerSuggestions.claim(properties, "First", name -> true));
    }
}
