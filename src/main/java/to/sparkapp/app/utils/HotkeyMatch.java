package to.sparkapp.app.utils;

import java.util.Collection;
import java.util.Set;

import com.github.kwhat.jnativehook.keyboard.NativeKeyEvent;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Decides whether the pressed keys and mouse buttons are the recorded shortcut. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class HotkeyMatch {
    /** Set in the codes of the right-hand Ctrl, Alt and other extended keys. */
    private static final int EXTENDED = 0x0E00;
    private static final int RIGHT_SHIFT = 0x0036;
    private static final Set<Integer> MODIFIERS = Set.of(NativeKeyEvent.VC_CONTROL, NativeKeyEvent.VC_SHIFT,
            NativeKeyEvent.VC_ALT, NativeKeyEvent.VC_META, RIGHT_SHIFT,
            EXTENDED | NativeKeyEvent.VC_CONTROL, EXTENDED | NativeKeyEvent.VC_ALT, EXTENDED | RIGHT_SHIFT,
            EXTENDED | 0x5C);

    /**
     * Whether every key of the shortcut is pressed, and no other modifier: Ctrl + Shift + Space is not Ctrl + Space.
     * Other keys do not matter, as fast typing may still hold the previous letter.
     */
    static boolean matches(Collection<Integer> pressed, Collection<Integer> shortcut) {
        return !shortcut.isEmpty() && pressed.containsAll(shortcut) &&
                pressed.stream().noneMatch(key -> MODIFIERS.contains(key) && !shortcut.contains(key));
    }
}
