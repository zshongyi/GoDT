package io.github.zshongyi.godt.editor.preference;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StackLayout;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;

import io.github.zshongyi.godt.common.preference.GoEnvPreferenceConstants;
import io.github.zshongyi.godt.common.preference.GoEnvPreferencePlugin;
import io.github.zshongyi.godt.common.tooling.GoToolChain;
import io.github.zshongyi.godt.common.ui.consoles.GoToolChainConsole;
import io.github.zshongyi.godt.editor.ui.Messages;

/**
 * Gopls preference page for configuring gopls binary path and startup arguments.
 * 
 * @author zshongyi
 */
public class GoplsPreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

	private Text goplsPathText;
	private Label versionLabel;
	private String detectedGoplsPath = null;
	private String goplsVersion = null;
	private Font boldFont;

	// Simple mode controls
	private Button verboseCheckbox;
	private Text logfileText;
	private Button rpcTraceCheckbox;
	private Text debugAddrText;
	private Text panicTimeoutText;

	// Advanced mode controls
	private Text advancedArgsText;

	// Mode switching
	private Button simpleModeRadio;
	private Button advancedModeRadio;
	private Composite modeStackComposite;
	private StackLayout modeStackLayout;
	private Composite simpleModeComposite;
	private Composite advancedModeComposite;

	private static final Pattern GOPLS_VERSION_PATTERN = Pattern
			.compile("golang\\.org/x/tools/gopls\\s+v([\\d.]+\\S*)");

	public GoplsPreferencePage() {
		super(Messages.goplsBinaryLabel);
		setPreferenceStore(GoplsPreferencePlugin.getPlugin().getPreferenceStore());
		setDescription("Configure gopls language server settings for GoDT.");
	}

	@Override
	public void init(IWorkbench workbench) {
		detectedGoplsPath = findGoplsInPath();
		if (detectedGoplsPath != null) {
			goplsVersion = getGoplsVersion(detectedGoplsPath);
		}
	}

	@Override
	protected Control createContents(Composite parent) {
		Composite container = new Composite(parent, SWT.NONE);
		GridLayout layout = new GridLayout(1, false);
		layout.marginHeight = 10;
		layout.marginWidth = 5;
		container.setLayout(layout);
		container.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		createGoplsBinarySection(container);
		createStartupArgsSection(container);
		loadPreferences();

		return container;
	}

	private void createGoplsBinarySection(Composite parent) {
		Composite titleComposite = new Composite(parent, SWT.NONE);
		titleComposite.setLayout(new GridLayout(2, false));
		titleComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label titleLabel = new Label(titleComposite, SWT.NONE);
		boldFont = new Font(titleLabel.getDisplay(), titleLabel.getFont().getFontData()[0].getName(),
				titleLabel.getFont().getFontData()[0].getHeight(), SWT.BOLD);
		titleLabel.setFont(boldFont);
		titleLabel.setText(Messages.goplsBinaryLabel);

		versionLabel = new Label(titleComposite, SWT.NONE);
		versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_RED));
		updateVersionDisplay();

		Composite pathComposite = new Composite(parent, SWT.NONE);
		pathComposite.setLayout(new GridLayout(4, false));
		pathComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label pathLabel = new Label(pathComposite, SWT.NONE);
		pathLabel.setText(Messages.goplsBinaryPathLabel);

		goplsPathText = new Text(pathComposite, SWT.BORDER);
		goplsPathText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		if (detectedGoplsPath != null) {
			goplsPathText.setMessage(detectedGoplsPath);
		}
		goplsPathText.addModifyListener(e -> validateGoplsBinary());

		Button browseButton = new Button(pathComposite, SWT.PUSH);
		browseButton.setText(Messages.goplsBinaryPathBrowse);
		browseButton.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				handleBrowse();
			}
		});

		Button installUpdateButton = new Button(pathComposite, SWT.PUSH);
		installUpdateButton.setText(Messages.goplsDownloadButton);
		installUpdateButton.setToolTipText("Install or update gopls using 'go install golang.org/x/tools/gopls@latest'");
		installUpdateButton.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				handleInstallUpdate();
			}
		});

		Label separator = new Label(parent, SWT.SEPARATOR | SWT.HORIZONTAL);
		separator.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
	}

	private void createStartupArgsSection(Composite parent) {
		Group argsGroup = new Group(parent, SWT.NONE);
		argsGroup.setText(Messages.goplsStartupArgsLabel);
		argsGroup.setFont(boldFont);
		argsGroup.setLayout(new GridLayout(1, false));
		argsGroup.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		// Mode selection
		Composite modeComposite = new Composite(argsGroup, SWT.NONE);
		modeComposite.setLayout(new GridLayout(3, false));
		modeComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label modeLabel = new Label(modeComposite, SWT.NONE);
		modeLabel.setText(Messages.goplsConfigModeLabel);

		simpleModeRadio = new Button(modeComposite, SWT.RADIO);
		simpleModeRadio.setText(Messages.goplsConfigModeSimple);
		simpleModeRadio.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				if (simpleModeRadio.getSelection()) {
					modeStackLayout.topControl = simpleModeComposite;
					modeStackComposite.layout();
				}
			}
		});

		advancedModeRadio = new Button(modeComposite, SWT.RADIO);
		advancedModeRadio.setText(Messages.goplsConfigModeAdvanced);
		advancedModeRadio.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				if (advancedModeRadio.getSelection()) {
					modeStackLayout.topControl = advancedModeComposite;
					modeStackComposite.layout();
				}
			}
		});

		// Stack layout for mode switching
		modeStackComposite = new Composite(argsGroup, SWT.NONE);
		modeStackLayout = new StackLayout();
		modeStackComposite.setLayout(modeStackLayout);
		modeStackComposite.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		// Simple mode composite
		simpleModeComposite = new Composite(modeStackComposite, SWT.NONE);
		simpleModeComposite.setLayout(new GridLayout(2, false));
		simpleModeComposite.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		createSimpleModeControls(simpleModeComposite);

		// Advanced mode composite
		advancedModeComposite = new Composite(modeStackComposite, SWT.NONE);
		advancedModeComposite.setLayout(new GridLayout(1, false));
		advancedModeComposite.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		createAdvancedModeControls(advancedModeComposite);
	}

	private void createSimpleModeControls(Composite parent) {
		// Verbose checkbox
		verboseCheckbox = new Button(parent, SWT.CHECK);
		verboseCheckbox.setText(Messages.goplsVerboseLabel);
		verboseCheckbox.setToolTipText(Messages.goplsVerboseTooltip);
		verboseCheckbox.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		// Logfile
		Label logfileLabel = new Label(parent, SWT.NONE);
		logfileLabel.setText(Messages.goplsLogfileLabel);
		logfileLabel.setToolTipText(Messages.goplsLogfileTooltip);

		logfileText = new Text(parent, SWT.BORDER);
		logfileText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		logfileText.setToolTipText(Messages.goplsLogfileTooltip);
		logfileText.setMessage("C:\\gopls.log");

		// RPC trace checkbox
		rpcTraceCheckbox = new Button(parent, SWT.CHECK);
		rpcTraceCheckbox.setText(Messages.goplsRpcTraceLabel);
		rpcTraceCheckbox.setToolTipText(Messages.goplsRpcTraceTooltip);
		rpcTraceCheckbox.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		// Debug address
		Label debugAddrLabel = new Label(parent, SWT.NONE);
		debugAddrLabel.setText(Messages.goplsDebugAddrLabel);
		debugAddrLabel.setToolTipText(Messages.goplsDebugAddrTooltip);

		debugAddrText = new Text(parent, SWT.BORDER);
		debugAddrText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		debugAddrText.setToolTipText(Messages.goplsDebugAddrTooltip);
		debugAddrText.setMessage(":6060");

		// Panic timeout
		Label panicTimeoutLabel = new Label(parent, SWT.NONE);
		panicTimeoutLabel.setText(Messages.goplsPanicTimeoutLabel);
		panicTimeoutLabel.setToolTipText(Messages.goplsPanicTimeoutTooltip);

		panicTimeoutText = new Text(parent, SWT.BORDER);
		panicTimeoutText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		panicTimeoutText.setToolTipText(Messages.goplsPanicTimeoutTooltip);
		panicTimeoutText.setMessage("30s");
	}

	private void createAdvancedModeControls(Composite parent) {
		Label label = new Label(parent, SWT.NONE);
		label.setText(Messages.goplsAdvancedArgsLabel);
		label.setToolTipText(Messages.goplsAdvancedArgsTooltip);

		advancedArgsText = new Text(parent, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
		GridData gd = new GridData(SWT.FILL, SWT.FILL, true, true);
		gd.heightHint = 100;
		advancedArgsText.setLayoutData(gd);
		advancedArgsText.setToolTipText(Messages.goplsAdvancedArgsTooltip);
		advancedArgsText.setMessage("-logfile=C:\\gopls.log\n-rpc.trace\n-debug=:6060");
	}

	private void handleBrowse() {
		FileDialog dialog = new FileDialog(getShell());
		dialog.setText("Select Gopls Executable");

		String osName = System.getProperty("os.name").toLowerCase();
		if (osName.contains("win")) {
			dialog.setFilterExtensions(new String[] { "*.exe" });
			dialog.setFilterNames(new String[] { "Executable files (*.exe)" });
		}

		String selected = dialog.open();
		if (selected != null) {
			goplsPathText.setText(selected);
		}
	}

	private void handleInstallUpdate() {
		String goBinaryPath = GoEnvPreferencePlugin.getPlugin().getPreferenceStore()
				.getString(GoEnvPreferenceConstants.GO_BINARY_PATH);
		if (goBinaryPath == null || goBinaryPath.isEmpty()) {
			goBinaryPath = findGoInPath();
		}
		if (goBinaryPath == null || goBinaryPath.isEmpty()) {
			MessageDialog.openError(getShell(), "Error",
					"Go binary not found. Please configure Go toolchain first.");
			return;
		}

		final String finalGoBinaryPath = goBinaryPath;
		try {
			ProgressMonitorDialog pmd = new ProgressMonitorDialog(getShell());
			pmd.run(true, true, monitor -> {
				try {
					// Log command to Go ToolChain console
					String commandLine = finalGoBinaryPath + " install golang.org/x/tools/gopls@latest";
					GoToolChainConsole.stdout("========================================");
					GoToolChainConsole.stdout("Installing/Updating gopls...");
					GoToolChainConsole.stdout("Command: " + commandLine);
					GoToolChainConsole.stdout("========================================");
					monitor.worked(10);

					ProcessBuilder pb = new ProcessBuilder(finalGoBinaryPath, "install", "golang.org/x/tools/gopls@latest");
					pb.redirectErrorStream(true);
					
					// Apply user-configured Go environment variables
					Map<String, String> envVars = GoToolChain.getEnvironmentVariables();
					if (!envVars.isEmpty()) {
						Map<String, String> processEnv = pb.environment();
						processEnv.putAll(envVars);
						GoToolChainConsole.stdout("Applied " + envVars.size() + " environment variables from Go preferences:");
						for (Map.Entry<String, String> entry : envVars.entrySet()) {
							GoToolChainConsole.stdout("  " + entry.getKey() + "=" + entry.getValue());
						}
					}
					
					Process process = pb.start();

					StringBuilder output = new StringBuilder();
					try (BufferedReader reader = new BufferedReader(
							new InputStreamReader(process.getInputStream()))) {
						String line;
						while ((line = reader.readLine()) != null) {
							output.append(line).append("\n");
							GoToolChainConsole.stdout(line);
							monitor.worked(5);
						}
					}

					int exitCode = process.waitFor();
					monitor.worked(60);

					Display.getDefault().syncExec(() -> {
						if (exitCode == 0) {
							GoToolChainConsole.stdout("========================================");
							GoToolChainConsole.stdout("gopls installation completed successfully.");
							// Find the newly installed gopls
							String newGoplsPath = findGoplsInPath();
							if (newGoplsPath != null) {
								goplsPathText.setText(newGoplsPath);
								String newVersion = getGoplsVersion(newGoplsPath);
								GoToolChainConsole.stdout("gopls path: " + newGoplsPath);
								GoToolChainConsole.stdout("gopls version: " + (newVersion != null ? newVersion : "unknown"));
								MessageDialog.openInformation(getShell(), Messages.goplsDownloadTitle,
										Messages.goplsDownloadSuccess + (newVersion != null ? newVersion : "unknown"));
							} else {
								GoToolChainConsole.stderr("Warning: gopls installed but not found in PATH.");
								MessageDialog.openWarning(getShell(), Messages.goplsDownloadTitle,
										"Gopls installed but not found in PATH. You may need to restart Eclipse or add GOPATH/bin to PATH.");
							}
						} else {
							GoToolChainConsole.stderr("========================================");
							GoToolChainConsole.stderr("gopls installation failed with exit code: " + exitCode);
							MessageDialog.openError(getShell(), Messages.goplsDownloadTitle,
									Messages.goplsDownloadFailed + output.toString());
						}
					});
				} catch (Exception e) {
					GoToolChainConsole.stderr("Exception during gopls installation: " + e.getMessage());
					Display.getDefault().syncExec(() -> {
						MessageDialog.openError(getShell(), Messages.goplsDownloadTitle,
								Messages.goplsDownloadFailed + e.getMessage());
					});
				} finally {
					monitor.done();
				}
			});
		} catch (Exception e) {
			GoToolChainConsole.stderr("Failed to start gopls installation: " + e.getMessage());
			MessageDialog.openError(getShell(), "Error", "Failed to install/update gopls: " + e.getMessage());
		}
	}

	private void validateGoplsBinary() {
		String path = goplsPathText.getText().trim();
		if (path.isEmpty()) {
			updateVersionDisplay();
			return;
		}
		String version = getGoplsVersion(path);
		if (version != null) {
			goplsVersion = version;
			updateVersionDisplay();
			setValid(true);
		} else {
			goplsVersion = null;
			updateVersionDisplay();
			setValid(false);
			setErrorMessage(Messages.goplsBinaryInvalid);
		}
	}

	private void updateVersionDisplay() {
		if (versionLabel != null && !versionLabel.isDisposed()) {
			if (goplsVersion != null) {
				versionLabel.setText(Messages.goplsVersionLabel + goplsVersion);
				versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_DARK_GREEN));
			} else {
				String path = goplsPathText != null ? goplsPathText.getText().trim() : "";
				if (path.isEmpty() && detectedGoplsPath == null) {
					versionLabel.setText(Messages.goplsBinaryNotConfigured);
				} else {
					versionLabel.setText(Messages.goplsBinaryInvalid);
				}
				versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_RED));
			}
			versionLabel.getParent().layout();
		}
	}

	private String findGoplsInPath() {
		String binaryName = getBinaryName();
		String pathEnv = System.getenv("PATH");
		if (pathEnv == null)
			return null;

		String[] paths = pathEnv.split(File.pathSeparator);
		for (String path : paths) {
			File binary = new File(path, binaryName);
			if (binary.exists() && binary.canExecute()) {
				return binary.getAbsolutePath();
			}
		}
		return null;
	}

	private String findGoInPath() {
		String binaryName = getGoBinaryName();
		String pathEnv = System.getenv("PATH");
		if (pathEnv == null)
			return null;

		String[] paths = pathEnv.split(File.pathSeparator);
		for (String path : paths) {
			File binary = new File(path, binaryName);
			if (binary.exists() && binary.canExecute()) {
				return binary.getAbsolutePath();
			}
		}
		return null;
	}

	private String getGoplsVersion(String goplsPath) {
		try {
			ProcessBuilder pb = new ProcessBuilder(goplsPath, "version");
			pb.redirectErrorStream(true);
			Process process = pb.start();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
				String line = reader.readLine();
				if (line != null) {
					Matcher matcher = GOPLS_VERSION_PATTERN.matcher(line);
					if (matcher.find()) {
						return matcher.group(1);
					}
				}
			}
			process.waitFor();
		} catch (IOException | InterruptedException e) {
			// Ignore
		}
		return null;
	}

	public static String getBinaryName() {
		String os = System.getProperty("os.name");
		if (os != null && os.toLowerCase().startsWith("win")) {
			return "gopls.exe";
		}
		return "gopls";
	}

	private static String getGoBinaryName() {
		String os = System.getProperty("os.name");
		if (os != null && os.toLowerCase().startsWith("win")) {
			return "go.exe";
		}
		return "go";
	}

	private void loadPreferences() {
		IPreferenceStore store = getPreferenceStore();

		// Load gopls path
		String savedPath = store.getString(GoplsPreferenceConstants.GOPLS_PATH);
		if (savedPath != null && !savedPath.isEmpty()) {
			goplsPathText.setText(savedPath);
		}

		// Load mode
		String mode = store.getString(GoplsPreferenceConstants.GOPLS_CONFIG_MODE);
		if (GoplsPreferenceConstants.MODE_ADVANCED.equals(mode)) {
			advancedModeRadio.setSelection(true);
			modeStackLayout.topControl = advancedModeComposite;
		} else {
			simpleModeRadio.setSelection(true);
			modeStackLayout.topControl = simpleModeComposite;
		}

		// Load simple mode settings
		verboseCheckbox.setSelection(store.getBoolean(GoplsPreferenceConstants.GOPLS_VERBOSE));
		String logfile = store.getString(GoplsPreferenceConstants.GOPLS_LOGFILE);
		if (logfile != null && !logfile.isEmpty()) {
			logfileText.setText(logfile);
		}
		rpcTraceCheckbox.setSelection(store.getBoolean(GoplsPreferenceConstants.GOPLS_RPC_TRACE));
		String debugAddr = store.getString(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR);
		if (debugAddr != null && !debugAddr.isEmpty()) {
			debugAddrText.setText(debugAddr);
		}
		String panicTimeout = store.getString(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT);
		if (panicTimeout != null && !panicTimeout.isEmpty()) {
			panicTimeoutText.setText(panicTimeout);
		}

		// Load advanced mode settings
		String advancedArgs = store.getString(GoplsPreferenceConstants.GOPLS_COMMAND_ARGS);
		if (advancedArgs != null && !advancedArgs.isEmpty()) {
			advancedArgsText.setText(advancedArgs);
		}

		modeStackComposite.layout();
	}

	@Override
	public boolean performOk() {
		IPreferenceStore store = getPreferenceStore();

		// Save gopls path
		store.setValue(GoplsPreferenceConstants.GOPLS_PATH, goplsPathText.getText().trim());

		// Save mode
		if (advancedModeRadio.getSelection()) {
			store.setValue(GoplsPreferenceConstants.GOPLS_CONFIG_MODE, GoplsPreferenceConstants.MODE_ADVANCED);
		} else {
			store.setValue(GoplsPreferenceConstants.GOPLS_CONFIG_MODE, GoplsPreferenceConstants.MODE_SIMPLE);
		}

		// Save simple mode settings
		store.setValue(GoplsPreferenceConstants.GOPLS_VERBOSE, verboseCheckbox.getSelection());
		store.setValue(GoplsPreferenceConstants.GOPLS_LOGFILE, logfileText.getText().trim());
		store.setValue(GoplsPreferenceConstants.GOPLS_RPC_TRACE, rpcTraceCheckbox.getSelection());
		store.setValue(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR, debugAddrText.getText().trim());
		store.setValue(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT, panicTimeoutText.getText().trim());

		// Save advanced mode settings
		store.setValue(GoplsPreferenceConstants.GOPLS_COMMAND_ARGS, advancedArgsText.getText().trim());

		return super.performOk();
	}

	@Override
	protected void performDefaults() {
		goplsPathText.setText("");
		simpleModeRadio.setSelection(true);
		modeStackLayout.topControl = simpleModeComposite;
		modeStackComposite.layout();

		verboseCheckbox.setSelection(false);
		logfileText.setText("");
		rpcTraceCheckbox.setSelection(false);
		debugAddrText.setText("");
		panicTimeoutText.setText("");
		advancedArgsText.setText("");

		super.performDefaults();
	}

	@Override
	public void dispose() {
		if (boldFont != null && !boldFont.isDisposed()) {
			boldFont.dispose();
		}
		super.dispose();
	}
}
