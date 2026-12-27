package dev.agartha.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.agartha.quest.ProgressHint.Progress;
import dev.agartha.quest.ProgressHint.Step;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ProgressHintTest {
    /** Everything up to (not including) the given step done; nothing after it. */
    private static Progress upTo(Step step) {
        int s = step.ordinal();
        return new Progress(s > Step.CROSS.ordinal(), s > Step.ILSA.ordinal(), s > Step.SHRINES.ordinal() ? 3 : 1,
                s > Step.SKIFF.ordinal(), s > Step.SUNWARDEN.ordinal(), s > Step.FRAGMENT.ordinal(),
                s > Step.OBSERVATORY.ordinal(), s > Step.GUARDIAN.ordinal(), s > Step.HOLLOW_KING.ordinal(),
                s > Step.GALE.ordinal(), s > Step.VERSES.ordinal() ? 4 : 2, 4, s > Step.AVATAR.ordinal(),
                s > Step.ENDING.ordinal());
    }

    @Test
    void followsTheSurvivalRouteInOrder() {
        for (Step step : Step.values()) assertEquals(step, ProgressHint.next(upTo(step)), step.name());
    }

    @Test
    void theFragmentLeadsToTheObservatoryAndTheRouteSkipsBoth() {
        Progress p = upTo(Step.FRAGMENT);
        assertEquals(Step.FRAGMENT, ProgressHint.next(p));
        Progress holding = new Progress(true, true, 3, true, true, true, false, false, false, false, 1, 4, false, false);
        assertEquals(Step.OBSERVATORY, ProgressHint.next(holding));
        // Fragment used up at the observatory: the open route moves on to the dreams.
        Progress routed = new Progress(true, true, 3, true, true, false, true, false, false, false, 1, 4, false, false);
        assertEquals(Step.GUARDIAN, ProgressHint.next(routed));
    }

    @Test
    void anEarlierGapWinsOverLaterProgressAndTheEndOverridesAll() {
        Progress skippedTemple = new Progress(true, true, 3, true, false, false, true, true, true, true, 3, 4, false, false);
        assertEquals(Step.SUNWARDEN, ProgressHint.next(skippedTemple));
        Progress ended = new Progress(false, false, 0, false, false, false, false, false, false, false, 0, 4, true, true);
        assertEquals(Step.DONE, ProgressHint.next(ended));
    }

    @Test
    void everyStepHasText() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of(
                System.getProperty("agartha.resources", "src/main/resources"), "assets/agartha/lang/en_us.json")))
                .getAsJsonObject();
        for (Step step : Step.values()) assertTrue(lang.has(step.key()), step.key());
        assertTrue(lang.getAsJsonPrimitive(Step.SHRINES.key()).getAsString().contains("%s/%s"));
    }
}
