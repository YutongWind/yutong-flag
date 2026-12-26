package com.yutong.flag.client;

import com.yutong.flag.logic.FlagDialogSelection;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.FileDialog;
import java.awt.Frame;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Real multi-file pickers. Windows uses the WinForms OpenFileDialog (the same
 * Explorer-style file picker as ordinary Windows applications), macOS uses
 * its native AWT FileDialog panel, and other desktops get a files-only Swing
 * chooser rather than a folder picker. No selection is copied or uploaded here.
 */
@OnlyIn(Dist.CLIENT)
final class NativeImageChooser {
    private static final String TITLE_ENV = "YUTONG_FLAG_DIALOG_TITLE";
    private static final String WINDOWS_SCRIPT = String.join("\n",
            "Add-Type -AssemblyName System.Windows.Forms",
            "$dialog = New-Object System.Windows.Forms.OpenFileDialog",
            "$dialog.Title = [Environment]::GetEnvironmentVariable('" + TITLE_ENV + "')",
            "$dialog.Multiselect = $true",
            "$dialog.CheckFileExists = $true",
            "$dialog.CheckPathExists = $true",
            "$dialog.Filter = 'PNG images (*.png)|*.png|All files (*.*)|*.*'",
            "$dialog.FilterIndex = 1",
            "$dialog.RestoreDirectory = $true",
            "$result = $dialog.ShowDialog()",
            "if ($result -eq [System.Windows.Forms.DialogResult]::OK) {",
            "  foreach ($file in $dialog.FileNames) {",
            "    Write-Output ([Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($file)))",
            "  }",
            "}",
            "$dialog.Dispose()");

    private NativeImageChooser() {
    }

    static List<File> pickPngFiles(String title) throws IOException {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            try {
                return pickWindows(title);
            } catch (IOException unavailable) {
                // Keep the game usable on stripped Windows installs without WinForms/PowerShell.
                return pickSwing(title);
            }
        }
        if (os.contains("mac")) {
            return pickAwt(title);
        }
        return pickSwing(title);
    }

    private static List<File> pickWindows(String title) throws IOException {
        String encodedScript = Base64.getEncoder().encodeToString(WINDOWS_SCRIPT.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder builder = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive",
                "-STA", "-WindowStyle", "Hidden", "-EncodedCommand", encodedScript);
        builder.environment().put(TITLE_ENV, title == null ? "Add local PNG" : title);
        builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        Process process = builder.start();
        try {
            process.getOutputStream().close();
            byte[] output = process.getInputStream().readAllBytes();
            int exit = process.waitFor();
            if (exit != 0) {
                throw new IOException("Windows image chooser exited with code " + exit);
            }
            String decoded = new String(output, StandardCharsets.UTF_8);
            return FlagDialogSelection.decode(decoded).stream().map(Path::toFile).toList();
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for image chooser", exception);
        }
    }

    private static List<File> pickAwt(String title) {
        FileDialog dialog = new FileDialog((Frame) null, title, FileDialog.LOAD);
        try {
            dialog.setMultipleMode(true);
            dialog.setVisible(true);
            File[] files = dialog.getFiles();
            return files == null ? List.of() : List.of(files);
        } finally {
            dialog.dispose();
        }
    }

    private static List<File> pickSwing(String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setDialogType(JFileChooser.OPEN_DIALOG);
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setMultiSelectionEnabled(true);
        chooser.setAcceptAllFileFilterUsed(true);
        chooser.setFileFilter(new FileNameExtensionFilter("PNG images (*.png)", "png"));
        if (chooser.showOpenDialog(null) != JFileChooser.APPROVE_OPTION) {
            return List.of();
        }
        return List.of(chooser.getSelectedFiles());
    }
}
