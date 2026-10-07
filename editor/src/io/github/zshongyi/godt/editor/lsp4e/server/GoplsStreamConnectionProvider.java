package io.github.zshongyi.godt.editor.lsp4e.server;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.lsp4e.server.ProcessStreamConnectionProvider;
import org.eclipse.swt.widgets.Display;

import io.github.zshongyi.godt.common.preference.GoEnvPreferenceConstants;
import io.github.zshongyi.godt.common.preference.GoEnvPreferencePlugin;
import io.github.zshongyi.godt.editor.preference.GoplsPreferenceConstants;
import io.github.zshongyi.godt.editor.preference.GoplsPreferencePage;
import io.github.zshongyi.godt.editor.preference.GoplsPreferencePlugin;

/**
 * Provides the connection to the gopls language server.
 * 
 * @author zshongyi
 */
public class GoplsStreamConnectionProvider extends ProcessStreamConnectionProvider {

	public GoplsStreamConnectionProvider() {
		IPreferenceStore store = GoplsPreferencePlugin.getPlugin().getPreferenceStore();
		
		// Get gopls binary path
		String goplsBinary = store.getString(GoplsPreferenceConstants.GOPLS_PATH);
		if (goplsBinary == null || goplsBinary.isEmpty()) {
			goplsBinary = GoplsPreferencePage.getBinaryName();
		}

		List<String> commands = new ArrayList<>();
		commands.add(goplsBinary);

		// Build arguments based on configuration mode
		String configMode = store.getString(GoplsPreferenceConstants.GOPLS_CONFIG_MODE);
		
		if (GoplsPreferenceConstants.MODE_ADVANCED.equals(configMode)) {
			// Advanced mode: parse raw command line arguments
			String advancedArgs = store.getString(GoplsPreferenceConstants.GOPLS_COMMAND_ARGS);
			if (advancedArgs != null && !advancedArgs.trim().isEmpty()) {
				parseAdvancedArgs(advancedArgs, commands);
			}
		} else {
			// Simple mode: build arguments from individual settings
			buildSimpleModeArgs(store, commands);
		}

		setCommands(commands);
	}

	/**
	 * Parse advanced mode arguments (multi-line or space-separated).
	 */
	private void parseAdvancedArgs(String args, List<String> commands) {
		// Split by newlines first, then by spaces
		String[] lines = args.split("\\r?\\n");
		for (String line : lines) {
			line = line.trim();
			if (line.isEmpty()) {
				continue;
			}
			// Split by spaces, but respect quoted strings
			String[] parts = splitArgs(line);
			for (String part : parts) {
				if (!part.isEmpty()) {
					commands.add(part);
				}
			}
		}
	}

	/**
	 * Split arguments respecting quoted strings.
	 */
	private String[] splitArgs(String args) {
		List<String> result = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		boolean inQuotes = false;
		char quoteChar = 0;

		for (int i = 0; i < args.length(); i++) {
			char c = args.charAt(i);
			
			if ((c == '"' || c == '\'') && (i == 0 || args.charAt(i - 1) != '\\')) {
				if (!inQuotes) {
					inQuotes = true;
					quoteChar = c;
				} else if (c == quoteChar) {
					inQuotes = false;
				} else {
					current.append(c);
				}
			} else if (c == ' ' && !inQuotes) {
				if (current.length() > 0) {
					result.add(current.toString());
					current = new StringBuilder();
				}
			} else {
				current.append(c);
			}
		}

		if (current.length() > 0) {
			result.add(current.toString());
		}

		return result.toArray(new String[0]);
	}

	/**
	 * Build arguments from simple mode settings.
	 */
	private void buildSimpleModeArgs(IPreferenceStore store, List<String> commands) {
		// Verbose logging
		if (store.getBoolean(GoplsPreferenceConstants.GOPLS_VERBOSE)) {
			commands.add("-vv");
		}

		// Logfile
		boolean logfileEnabled = !"false".equals(store.getString(GoplsPreferenceConstants.GOPLS_LOGFILE_ENABLED));
		if (logfileEnabled) {
			String logfile = store.getString(GoplsPreferenceConstants.GOPLS_LOGFILE);
			if (logfile != null && !logfile.trim().isEmpty()) {
				commands.add("-logfile=" + logfile.trim());
			}
		}

		// RPC trace
		if (store.getBoolean(GoplsPreferenceConstants.GOPLS_RPC_TRACE)) {
			commands.add("-rpc.trace");
		}

		// Debug address
		boolean debugAddrEnabled = !"false".equals(store.getString(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR_ENABLED));
		if (debugAddrEnabled) {
			String debugAddr = store.getString(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR);
			if (debugAddr != null && !debugAddr.trim().isEmpty()) {
				commands.add("-debug=" + debugAddr.trim());
			}
		}

		// Panic timeout
		boolean panicTimeoutEnabled = !"false".equals(store.getString(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT_ENABLED));
		if (panicTimeoutEnabled) {
			String panicTimeout = store.getString(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT);
			if (panicTimeout != null && !panicTimeout.trim().isEmpty()) {
				commands.add("-panic-timeout=" + panicTimeout.trim());
			}
		}
	}

	@Override
	protected ProcessBuilder createProcessBuilder() {
		ProcessBuilder processBuilder = super.createProcessBuilder();
		Map<String, String> env = processBuilder.environment();
		
		IPreferenceStore store = GoplsPreferencePlugin.getPlugin().getPreferenceStore();
		Boolean addGoPath = store.getBoolean(GoplsPreferenceConstants.GODT_ADDGOPATH);
		String goBinaryPath = GoEnvPreferencePlugin.getPlugin().getPreferenceStore()
				.getString(GoEnvPreferenceConstants.GO_BINARY_PATH);
		
		if (Boolean.TRUE.equals(!addGoPath || goBinaryPath == null) || goBinaryPath.isBlank()) {
			return processBuilder;
		}
		
		String goPath = new File(goBinaryPath).getParent();
		if (goPath == null) {
			return processBuilder;
		}
		
		String currentPath = env.get("PATH");
		if (currentPath == null) {
			currentPath = "";
		}
		
		for (String path : currentPath.split(File.pathSeparator)) {
			if (goPath.equals(path)) {
				return processBuilder;
			}
		}
		
		env.put("PATH", String.format("%s%s%s", goPath, File.pathSeparator, currentPath));
		return processBuilder;
	}

	@Override
	public void start() {
		Display.getDefault().syncExec(() -> {
			try {
				super.start();
			} catch (IOException e) {
				MessageDialog.openError(null, "Can't start gopls",
						"Please download it with command:\n" + "go install golang.org/x/tools/gopls@latest\n\n"
								+ "Or use the 'Install/Update' button in the Gopls preference page.");
				e.printStackTrace();
			}
		});
	}
}
