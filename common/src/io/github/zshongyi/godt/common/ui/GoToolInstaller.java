/*******************************************************************************
 * Copyright (c) 2024 GoDT contributors.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.zshongyi.godt.common.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.util.Map;
import java.util.function.Consumer;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.swt.widgets.Shell;

import io.github.zshongyi.godt.common.tooling.GoToolChain;
import io.github.zshongyi.godt.common.ui.consoles.GoToolChainConsole;
import io.github.zshongyi.godt.common.utils.LogUtils;

/**
 * Utility class for installing or updating Go tools with progress dialog.
 */
public class GoToolInstaller {

    private GoToolInstaller() {
        // Utility class
    }

    /**
     * Install or update a Go tool with progress dialog.
     *
     * @param toolName    Display name of the tool (e.g., "gopls", "Delve")
     * @param goBinary    Path to the go binary
     * @param packagePath Go package path (e.g., "golang.org/x/tools/gopls@latest")
     * @param shell       Parent shell for the progress dialog
     * @param onSuccess   Callback on success with output message
     * @param onFailure   Callback on failure with error message
     */
    public static void install(String toolName, String goBinary, String packagePath, Shell shell,
            Consumer<String> onSuccess, Consumer<String> onFailure) {
        ProgressMonitorDialog dialog = new ProgressMonitorDialog(shell);
        try {
            dialog.run(true, true, new IRunnableWithProgress() {
                @Override
                public void run(IProgressMonitor monitor) {
                    try {
                        monitor.beginTask("Installing/Updating " + toolName + "...", 100);

                        // Build command
                        ProcessBuilder pb = new ProcessBuilder(goBinary, "install", packagePath);

                        // Apply Go environment variables
                        Map<String, String> goEnv = GoToolChain.getAllGoEnvironmentVariables();
                        if (goEnv != null) {
                            pb.environment().putAll(goEnv);
                        }

                        pb.redirectErrorStream(true);
                        GoToolChainConsole.stdout("$ " + goBinary + " install " + packagePath);

                        Process process = pb.start();

                        // Read output
                        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                GoToolChainConsole.stdout(line);
                                if (!monitor.isCanceled()) {
                                    monitor.subTask(line);
                                }
                            }
                        }

                        // Wait for process completion
                        int exitCode = process.waitFor();

                        monitor.done();

                        if (exitCode == 0) {
                            // Output success information with separator
                            GoToolChainConsole.stdout("========================================");
                            GoToolChainConsole.stdout(toolName + " installation completed successfully.");
                            String msg = toolName + " installed/updated successfully.";
                            if (onSuccess != null) {
                                onSuccess.accept(msg);
                            }
                        } else {
                            // Output failure information with separator
                            GoToolChainConsole.stderr("========================================");
                            GoToolChainConsole.stderr(toolName + " installation failed with exit code: " + exitCode);
                            String msg = "Failed to install/update " + toolName + ". Exit code: " + exitCode;
                            if (onFailure != null) {
                                onFailure.accept(msg);
                            }
                        }
                    } catch (IOException | InterruptedException e) {
                        LogUtils.logError("Failed to install " + toolName + ": ", e);
                        String msg = "Failed to install " + toolName + ": " + e.getMessage();
                        if (onFailure != null) {
                            onFailure.accept(msg);
                        }
                    }
                }
            });
        } catch (InvocationTargetException | InterruptedException e) {
            LogUtils.logError("Failed to install " + toolName + ": ", e);
            String msg = "Failed to install " + toolName + ": " + e.getMessage();
            if (onFailure != null) {
                onFailure.accept(msg);
            }
        }
    }
}
