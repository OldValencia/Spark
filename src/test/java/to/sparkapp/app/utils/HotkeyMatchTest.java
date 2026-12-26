package to.sparkapp.app.utils;

import static com.github.kwhat.jnativehook.keyboard.NativeKeyEvent.VC_A;
import static com.github.kwhat.jnativehook.keyboard.NativeKeyEvent.VC_CONTROL;
import static com.github.kwhat.jnativehook.keyboard.NativeKeyEvent.VC_SHIFT;
import static com.github.kwhat.jnativehook.keyboard.NativeKeyEvent.VC_SPACE;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class HotkeyMatchTest {
    private static final int RIGHT_SHIFT = 0x0E36;
    private static final int MOUSE_BUTTON = 10_004;

    @Test
    void anotherModifierMakesItAnotherShortcut() {
        var shortcut = List.of(VC_CONTROL, VC_SPACE);

        assertTrue(HotkeyMatch.matches(Set.of(VC_CONTROL, VC_SPACE), shortcut));
        assertFalse(HotkeyMatch.matches(Set.of(VC_CONTROL, VC_SHIFT, VC_SPACE), shortcut));
        assertFalse(HotkeyMatch.matches(Set.of(VC_CONTROL, RIGHT_SHIFT, VC_SPACE), shortcut));
        assertFalse(HotkeyMatch.matches(Set.of(VC_CONTROL, MOUSE_BUTTON), List.of(MOUSE_BUTTON)));
    }

    @Test
    void aModifierOfTheShortcutItselfIsExpected() {
        assertTrue(HotkeyMatch.matches(Set.of(VC_CONTROL, VC_SHIFT, VC_SPACE),
                List.of(VC_CONTROL, VC_SHIFT, VC_SPACE)));
    }

    @Test
    void aLetterStillHeldFromTypingDoesNotBlockTheShortcut() {
        assertTrue(HotkeyMatch.matches(Set.of(VC_A, VC_CONTROL, VC_SPACE), List.of(VC_CONTROL, VC_SPACE)));
        assertTrue(HotkeyMatch.matches(Set.of(VC_A, MOUSE_BUTTON), List.of(MOUSE_BUTTON)));
    }

    @Test
    void anIncompleteOrMissingShortcutNeverMatches() {
        assertFalse(HotkeyMatch.matches(Set.of(VC_CONTROL), List.of(VC_CONTROL, VC_SPACE)));
        assertFalse(HotkeyMatch.matches(Set.of(VC_CONTROL), List.of()));
    }
}
