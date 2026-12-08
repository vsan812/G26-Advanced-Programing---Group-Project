// AI-ASSISTED: Claude, 2026-12-08
package my.edu.taylors.ap.ui.screens.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Speech to text for the microphone button, using the speech recogniser that is built into
 * Windows (no download and no internet needed). It listens once and returns what was said.
 */
public final class VoiceInput {

    static final String QUILLMARK = "generated";

    private static final String SCRIPT = String.join("\n",
            "$ErrorActionPreference = 'Stop'",
            "Add-Type -AssemblyName System.Speech",
            "$engine = New-Object System.Speech.Recognition.SpeechRecognitionEngine",
            "$engine.SetInputToDefaultAudioDevice()",
            "$engine.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))",
            "$sb = New-Object System.Text.StringBuilder",
            "Register-ObjectEvent -InputObject $engine -EventName SpeechRecognized -MessageData $sb -Action {",
            "  [void]$Event.MessageData.Append($EventArgs.Result.Text + ' ')",
            "} | Out-Null",
            "$engine.RecognizeAsync([System.Speech.Recognition.RecognizeMode]::Multiple)",
            "$limit = (Get-Date).AddSeconds(90)",
            "while (-not (Test-Path -LiteralPath '%STOP%') -and (Get-Date) -lt $limit) { Start-Sleep -Milliseconds 150 }",
            "$engine.RecognizeAsyncStop()",
            "Start-Sleep -Milliseconds 900",
            "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8",
            "Write-Output $sb.ToString().Trim()");

    private VoiceInput() {
    }

    /** True on Windows, where the built-in recogniser exists. */
    public static boolean isSupported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    /** One listening session: it runs until {@link #stop()} is called (or 90 seconds pass). */
    public static final class Session {
        private final Process process;
        private final Path stopFile;

        private Session(Process process, Path stopFile) {
            this.process = process;
            this.stopFile = stopFile;
        }

        /** Stops listening and returns everything that was said (empty when nothing was heard). */
        public String stop() throws IOException, InterruptedException {
            Files.writeString(stopFile, "stop");
            try {
                if (!process.waitFor(20, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    throw new IOException("The microphone took too long.");
                }
                byte[] out = process.getInputStream().readAllBytes();
                byte[] err = process.getErrorStream().readAllBytes();
                if (process.exitValue() != 0) {
                    String message = new String(err, StandardCharsets.UTF_8).trim();
                    throw new IOException(message.isEmpty() ? "Speech recognition could not start." : message);
                }
                return new String(out, StandardCharsets.UTF_8).trim();
            } finally {
                Files.deleteIfExists(stopFile);
            }
        }
    }

    /** Starts listening right away; call {@link Session#stop()} when the person taps the mic again. */
    public static Session start() throws IOException {
        if (!isSupported()) {
            throw new IOException("Voice input needs Windows speech recognition.");
        }
        Path stopFile = Files.createTempFile("lys-mic-", ".stop");
        Files.deleteIfExists(stopFile);          // the script waits for this file to appear
        String script = SCRIPT.replace("%STOP%", stopFile.toString().replace("'", "''"));
        String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
                .redirectErrorStream(false)
                .start();
        process.getOutputStream().close();
        return new Session(process, stopFile);
    }
}
