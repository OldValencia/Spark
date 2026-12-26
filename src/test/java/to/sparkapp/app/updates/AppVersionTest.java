package to.sparkapp.app.updates;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AppVersionTest {
    @Test
    void largerNumbersAreNewer() {
        assertTrue(newer("0.4.1", "0.4.0"));
        assertTrue(newer("0.10.0", "0.9.9"));
        assertTrue(newer("v1.0", "0.9.9"));
        assertTrue(newer("0.4.0.1", "0.4.0"));
        assertFalse(newer("0.4.0", "0.4.1"));
        assertFalse(newer("1.0.0", "1.0"));
    }

    @Test
    void aFixOfTheSameVersionIsOfferedOnce() {
        assertTrue(newer("0.3.9-fix-installer", "0.3.9"));
        assertFalse(newer("0.3.9-fix-installer", "0.3.9-fix-installer"));
        assertFalse(newer("0.3.9", "0.3.9-fix-installer"));
        assertFalse(newer("0.3.9-fix-installer", "0.4.0"));
    }

    @Test
    void aTagThatIsNotAVersionIsNeverOffered() {
        assertFalse(newer("backup/master-before-rewrite", "0.4.0"));
        assertFalse(newer("", "0.4.0"));
    }

    @Test
    void aDevelopmentBuildIsOlderThanEveryRelease() {
        assertTrue(newer("0.4.0", "Dev-Build"));
    }

    private static boolean newer(String release, String installed) {
        return AppVersion.parse(release).isNewerThan(AppVersion.parse(installed));
    }
}
