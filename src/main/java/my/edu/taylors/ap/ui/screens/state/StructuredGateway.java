// AI-ASSISTED: Claude, 2026-12-11
package my.edu.taylors.ap.ui.screens.state;

import my.edu.taylors.ap.scenario.common.RuleViolationException;
import my.edu.taylors.ap.scenario.common.StructuredResult;

/**
 * The UI's door to the real structured-output extraction (B3): runs the scenario's extractor AI
 * Service on free text, validates the result against the house rules, and returns a summary plus
 * the action that would commit it (see StructuredResult). Installed by RealScreensApp; without it
 * the "Extract order" action is unavailable.
 */
@FunctionalInterface
public interface StructuredGateway {

    String QUILLMARK = "generated";

    /** Extracts and validates one order from free text. Call it OFF the FX thread. */
    StructuredResult run(String customerId, String text) throws RuleViolationException;
}