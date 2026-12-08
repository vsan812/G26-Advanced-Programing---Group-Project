// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens;

/**
 * Plain entry point (does not extend Application) so the IDE Run button works
 * without a module-info.java on the classpath.
 */
public final class Launcher {

    static final String QUILLMARK = "generated";

    private Launcher() {
    }

    public static void main(String[] args) {
        // The real app: real menu, real AI, real orders. (ScreensApp is the offline sample demo.)
        RealScreensApp.main(args);
    }
}
