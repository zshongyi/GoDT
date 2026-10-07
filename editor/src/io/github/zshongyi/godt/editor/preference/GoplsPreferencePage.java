package io.github.zshongyi.godt.editor.preference;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jface.dialogs.MessageDialog;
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
import io.github.zshongyi.godt.common.ui.ConfigModeSwitcher;
import io.github.zshongyi.godt.common.ui.GoToolInstaller;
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
	private Button logfileCheckbox;
	private Text logfileText;
	private Button rpcTraceCheckbox;
	private Button debugAddrCheckbox;
	private Text debugAddrText;
	private Button panicTimeoutCheckbox;
	private Text panicTimeoutText;

	// Advanced mode controls
	private Text advancedArgsText;

	// Mode switching
	private ConfigModeSwitcher modeSwitcher;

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

		// Use common ConfigModeSwitcher
		modeSwitcher = new ConfigModeSwitcher(argsGroup, GoplsPreferenceConstants.GOPLS_CONFIG_MODE,
				getPreferenceStore(), Messages.goplsConfigModeSimple, Messages.goplsConfigModeAdvanced);

		createSimpleModeControls(modeSwitcher.getSimpleComposite());
		createAdvancedModeControls(modeSwitcher.getAdvancedComposite());
	}

	private void createSimpleModeControls(Composite parent) {
		// Verbose: [checkbox][label][spacer] - aligned with input fields
		Composite verboseComposite = new Composite(parent, SWT.NONE);
		verboseComposite.setLayout(new GridLayout(3, false));
		verboseComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		verboseCheckbox = new Button(verboseComposite, SWT.CHECK);
		verboseCheckbox.setToolTipText(Messages.goplsVerboseTooltip);

		Label verboseLabel = new Label(verboseComposite, SWT.NONE);
		verboseLabel.setText(Messages.goplsVerboseLabel);
		verboseLabel.setToolTipText(Messages.goplsVerboseTooltip);

		new Label(verboseComposite, SWT.NONE); // spacer for alignment

		// Logfile: [checkbox][label][text]
		Composite logfileComposite = new Composite(parent, SWT.NONE);
		logfileComposite.setLayout(new GridLayout(3, false));
		logfileComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		logfileCheckbox = new Button(logfileComposite, SWT.CHECK);
		logfileCheckbox.setToolTipText(Messages.goplsLogfileTooltip);
		logfileCheckbox.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				logfileText.setEnabled(logfileCheckbox.getSelection());
			}
		});

		Label logfileLabel = new Label(logfileComposite, SWT.NONE);
		logfileLabel.setText(Messages.goplsLogfileLabel);
		logfileLabel.setToolTipText(Messages.goplsLogfileTooltip);

		logfileText = new Text(logfileComposite, SWT.BORDER);
		logfileText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		logfileText.setToolTipText(Messages.goplsLogfileTooltip);
		logfileText.setMessage("C:\\gopls.log");

		// RPC trace: [checkbox][label][spacer] - aligned with input fields
		Composite rpcTraceComposite = new Composite(parent, SWT.NONE);
		rpcTraceComposite.setLayout(new GridLayout(3, false));
		rpcTraceComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		rpcTraceCheckbox = new Button(rpcTraceComposite, SWT.CHECK);
		rpcTraceCheckbox.setToolTipText(Messages.goplsRpcTraceTooltip);

		Label rpcTraceLabel = new Label(rpcTraceComposite, SWT.NONE);
		rpcTraceLabel.setText(Messages.goplsRpcTraceLabel);
		rpcTraceLabel.setToolTipText(Messages.goplsRpcTraceTooltip);

		new Label(rpcTraceComposite, SWT.NONE); // spacer for alignment

		// Debug address: [checkbox][label][text]
		Composite debugAddrComposite = new Composite(parent, SWT.NONE);
		debugAddrComposite.setLayout(new GridLayout(3, false));
		debugAddrComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		debugAddrCheckbox = new Button(debugAddrComposite, SWT.CHECK);
		debugAddrCheckbox.setToolTipText(Messages.goplsDebugAddrTooltip);
		debugAddrCheckbox.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				debugAddrText.setEnabled(debugAddrCheckbox.getSelection());
			}
		});

		Label debugAddrLabel = new Label(debugAddrComposite, SWT.NONE);
		debugAddrLabel.setText(Messages.goplsDebugAddrLabel);
		debugAddrLabel.setToolTipText(Messages.goplsDebugAddrTooltip);

		debugAddrText = new Text(debugAddrComposite, SWT.BORDER);
		debugAddrText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		debugAddrText.setToolTipText(Messages.goplsDebugAddrTooltip);
		debugAddrText.setMessage(":6060");

		// Panic timeout: [checkbox][label][text]
		Composite panicTimeoutComposite = new Composite(parent, SWT.NONE);
		panicTimeoutComposite.setLayout(new GridLayout(3, false));
		panicTimeoutComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		panicTimeoutCheckbox = new Button(panicTimeoutComposite, SWT.CHECK);
		panicTimeoutCheckbox.setToolTipText(Messages.goplsPanicTimeoutTooltip);
		panicTimeoutCheckbox.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				panicTimeoutText.setEnabled(panicTimeoutCheckbox.getSelection());
			}
		});

		Label panicTimeoutLabel = new Label(panicTimeoutComposite, SWT.NONE);
		panicTimeoutLabel.setText(Messages.goplsPanicTimeoutLabel);
		panicTimeoutLabel.setToolTipText(Messages.goplsPanicTimeoutTooltip);

		panicTimeoutText = new Text(panicTimeoutComposite, SWT.BORDER);
		panicTimeoutText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		panicTimeoutText.setToolTipText(Messages.goplsPanicTimeoutTooltip);
		panicTimeoutText.setMessage("30s");
	}

	private void createAdvancedModeControls(Composite parent) {
		Label advancedLabel = new Label(parent, SWT.NONE);
		advancedLabel.setText(Messages.goplsAdvancedOptionsLabel);
		GridData advancedLabelData = new GridData(SWT.LEFT, SWT.CENTER, false, false, 3, 1);
		advancedLabel.setLayoutData(advancedLabelData);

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

		GoToolInstaller.install("gopls", goBinaryPath, "golang.org/x/tools/gopls@latest", getShell(),
				output -> {
					Display.getDefault().syncExec(() -> {
						GoToolChainConsole.stdout("gopls installation completed successfully.");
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
					});
				},
				error -> {
					GoToolChainConsole.stderr("gopls installation failed: " + error);
					Display.getDefault().syncExec(() -> {
						MessageDialog.openError(getShell(), Messages.goplsDownloadTitle,
								Messages.goplsDownloadFailed + error);
					});
				});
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
		modeSwitcher.loadMode();

		// Load simple mode settings
		verboseCheckbox.setSelection(store.getBoolean(GoplsPreferenceConstants.GOPLS_VERBOSE));
		logfileCheckbox.setSelection(!"false".equals(store.getString(GoplsPreferenceConstants.GOPLS_LOGFILE_ENABLED)));
		String logfile = store.getString(GoplsPreferenceConstants.GOPLS_LOGFILE);
		if (logfile != null && !logfile.isEmpty()) {
			logfileText.setText(logfile);
		}
		logfileText.setEnabled(logfileCheckbox.getSelection());
		rpcTraceCheckbox.setSelection(store.getBoolean(GoplsPreferenceConstants.GOPLS_RPC_TRACE));
		debugAddrCheckbox.setSelection(!"false".equals(store.getString(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR_ENABLED)));
		String debugAddr = store.getString(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR);
		if (debugAddr != null && !debugAddr.isEmpty()) {
			debugAddrText.setText(debugAddr);
		}
		debugAddrText.setEnabled(debugAddrCheckbox.getSelection());
		panicTimeoutCheckbox.setSelection(!"false".equals(store.getString(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT_ENABLED)));
		String panicTimeout = store.getString(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT);
		if (panicTimeout != null && !panicTimeout.isEmpty()) {
			panicTimeoutText.setText(panicTimeout);
		}
		panicTimeoutText.setEnabled(panicTimeoutCheckbox.getSelection());

		// Load advanced mode settings
		String advancedArgs = store.getString(GoplsPreferenceConstants.GOPLS_COMMAND_ARGS);
		if (advancedArgs != null && !advancedArgs.isEmpty()) {
			advancedArgsText.setText(advancedArgs);
		}

	}

	@Override
	public boolean performOk() {
		IPreferenceStore store = getPreferenceStore();

		// Save gopls path
		store.setValue(GoplsPreferenceConstants.GOPLS_PATH, goplsPathText.getText().trim());

		// Save mode
		modeSwitcher.saveMode();

		// Save simple mode settings
		store.setValue(GoplsPreferenceConstants.GOPLS_VERBOSE, verboseCheckbox.getSelection());
		store.setValue(GoplsPreferenceConstants.GOPLS_LOGFILE_ENABLED, String.valueOf(logfileCheckbox.getSelection()));
		store.setValue(GoplsPreferenceConstants.GOPLS_LOGFILE, logfileText.getText().trim());
		store.setValue(GoplsPreferenceConstants.GOPLS_RPC_TRACE, rpcTraceCheckbox.getSelection());
		store.setValue(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR_ENABLED, String.valueOf(debugAddrCheckbox.getSelection()));
		store.setValue(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR, debugAddrText.getText().trim());
		store.setValue(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT_ENABLED, String.valueOf(panicTimeoutCheckbox.getSelection()));
		store.setValue(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT, panicTimeoutText.getText().trim());

		// Save advanced mode settings
		store.setValue(GoplsPreferenceConstants.GOPLS_COMMAND_ARGS, advancedArgsText.getText().trim());

		return super.performOk();
	}

	@Override
	protected void performDefaults() {
		goplsPathText.setText("");
		modeSwitcher.setDefaults();

		verboseCheckbox.setSelection(false);
		logfileCheckbox.setSelection(true);
		logfileText.setText("");
		logfileText.setEnabled(true);
		rpcTraceCheckbox.setSelection(false);
		debugAddrCheckbox.setSelection(true);
		debugAddrText.setText("");
		debugAddrText.setEnabled(true);
		panicTimeoutCheckbox.setSelection(true);
		panicTimeoutText.setText("");
		panicTimeoutText.setEnabled(true);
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
