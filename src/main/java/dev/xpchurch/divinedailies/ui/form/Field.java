package dev.xpchurch.divinedailies.ui.form;

import net.kyori.adventure.text.Component;

import java.util.List;
import java.util.Map;

/**
 * One input on a settings-style screen, described once and drawn as a Java Dialog
 * ({@link FormDialog}) or a Bedrock custom form ({@code BedrockSupport.showForm}).
 */
public sealed interface Field {
    String key();

    Component label();

    /** A checkbox (Java) / toggle switch (Bedrock). Value: Boolean. */
    record Toggle(String key, Component label, boolean initial) implements Field {}

    /** A choice from a list. Value: Integer, the index into {@code options}. */
    record Choice(String key, Component label, List<String> options, int initial) implements Field {}

    /** A text box. Value: String. */
    record Text(String key, Component label, String initial, String example) implements Field {}

    /** What the player submitted, by field key. A field the client didn't send is absent. */
    record Values(Map<String, Object> byKey) {
        public Boolean toggle(String key) {
            return byKey.get(key) instanceof Boolean b ? b : null;
        }

        public Integer choice(String key) {
            return byKey.get(key) instanceof Integer i ? i : null;
        }

        public String text(String key) {
            return byKey.get(key) instanceof String s ? s : null;
        }
    }
}
