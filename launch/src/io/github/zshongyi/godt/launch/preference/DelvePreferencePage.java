package io.github.zshongyi.godt.launch.preference;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.dialogs.InputDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StackLayout;
import org.eclipse.swt.events.ModifyEvent;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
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
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;

import io.github.zshongyi.godt.common.preference.GoEnvPreferenceConstants;
import io.github.zshongyi.godt.common.preference.GoEnvPreferencePlugin;
import io.github.zshongyi.godt.common.tooling.GoToolChain;
import io.github.zshongyi.godt.common.ui.ConfigModeSwitcher;
import io.github.zshongyi.godt.common.ui.GoToolInstaller;
import io.github.zshongyi.godt.common.ui.Messages;
import io.github.zshongyi.godt.common.ui.consoles.GoToolChainConsole;

/**
 * Delve Debugger preference page for configuring Delve executable path,
 * configuration variables, and startup arguments.
 *
 * @author zshongyi
 */
public class DelvePreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

	private Text dlvPathText;
	private Label versionLabel;
	private Font boldFont;
	private String detectedDlvPath = null;
	private String dlvVersion = null;

	// Configuration table
	private Text filterText;
	private Table envVarsTable;
	private Map<String, String[]> envVarsData = new HashMap<>();
	private Button injectAllEnvCheckbox;

	// Startup arguments
	private ConfigModeSwitcher modeSwitcher;

	// Simple mode controls
	private Button headlessCheckbox;
	private Button acceptMulticlientCheckbox;
	private Button logCheckbox;
	private Button apiVersionCheckbox;
	private Text apiVersionText;
	private Button logDestCheckbox;
	private Text logDestText;

	// Advanced mode controls
	private Text advancedArgsText;

	private static final Pattern DLV_VERSION_PATTERN = Pattern
			.compile("Version:\\s*(v?[\\d.]+\\S*)");

	public DelvePreferencePage() {
		super(Messages.delvePreferenceTitle);
		setPreferenceStore(GoEnvPreferencePlugin.getPlugin().getPreferenceStore());
		setDescription("Configure Delve debugger settings for GoDT.");
	}

	@Override
	public void init(IWorkbench workbench) {
		detectedDlvPath = findDlvInPath();
		if (detectedDlvPath != null) {
			dlvVersion = getDlvVersion(detectedDlvPath);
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

		createDlvBinarySection(container);
		createConfigSection(container);
		createStartupArgsSection(container);
		loadPreferences();

		return container;
	}

	// ==================== Section 1: Delve Binary ====================

	private void createDlvBinarySection(Composite parent) {
		Composite titleComposite = new Composite(parent, SWT.NONE);
		titleComposite.setLayout(new GridLayout(2, false));
		titleComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label titleLabel = new Label(titleComposite, SWT.NONE);
		boldFont = new Font(titleLabel.getDisplay(), titleLabel.getFont().getFontData()[0].getName(),
				titleLabel.getFont().getFontData()[0].getHeight(), SWT.BOLD);
		titleLabel.setFont(boldFont);
		titleLabel.setText(Messages.delveBinaryLabel);

		versionLabel = new Label(titleComposite, SWT.NONE);
		versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_RED));
		updateVersionDisplay();

		Composite pathComposite = new Composite(parent, SWT.NONE);
		pathComposite.setLayout(new GridLayout(4, false));
		pathComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label pathLabel = new Label(pathComposite, SWT.NONE);
		pathLabel.setText(Messages.delveBinaryPathLabel);

		dlvPathText = new Text(pathComposite, SWT.BORDER);
		dlvPathText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		if (detectedDlvPath != null) {
			dlvPathText.setMessage(detectedDlvPath);
		}
		dlvPathText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				validateDlvBinary();
			}
		});

		Button browseButton = new Button(pathComposite, SWT.PUSH);
		browseButton.setText(Messages.delveBinaryPathBrowse);
		browseButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				handleBrowse();
			}
		});

		Button installUpdateButton = new Button(pathComposite, SWT.PUSH);
		installUpdateButton.setText(Messages.delveInstallUpdateButton);
		installUpdateButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				handleInstallUpdate();
			}
		});

		Label separator = new Label(parent, SWT.SEPARATOR | SWT.HORIZONTAL);
		separator.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
	}

	private void handleInstallUpdate() {
		String goBinary = GoToolChain.getGoBinary();
		if (goBinary == null || goBinary.isEmpty()) {
			setErrorMessage(Messages.goBinaryNotConfigured);
			return;
		}
		GoToolInstaller.install("dlv", goBinary, "github.com/go-delve/delve/cmd/dlv@latest", getShell(),
			output -> {
				// Success: find the actual dlv path and update UI on the SWT thread
				String actualPath = findDlvInPath();
				if (actualPath != null) {
					GoToolChainConsole.stdout("dlv path: " + actualPath);
					String version = getDlvVersion(actualPath);
					if (version != null) {
						GoToolChainConsole.stdout("dlv version: " + version);
					}
					final String dlvPath = actualPath;
					final String dlvVer = version;
					Display.getDefault().asyncExec(() -> {
						if (dlvPathText != null && !dlvPathText.isDisposed()) {
							dlvPathText.setText(dlvPath);
							dlvVersion = dlvVer;
							updateVersionDisplay();
						}
					});
				} else {
					GoToolChainConsole.stderr("Warning: dlv installed but not found in PATH.");
				}
			},
			error -> {
				// Failure: output error message
			});
	}

	// ==================== Section 2: Delve Configuration ====================

	private void createConfigSection(Composite parent) {
		Group configGroup = new Group(parent, SWT.NONE);
		configGroup.setText(Messages.delveConfigSectionTitle);
		configGroup.setFont(boldFont);
		configGroup.setLayout(new GridLayout(1, false));
		configGroup.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		filterText = new Text(configGroup, SWT.BORDER | SWT.SEARCH | SWT.ICON_SEARCH);
		filterText.setMessage(Messages.delveConfigFilterPlaceholder);
		filterText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		filterText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				populateConfigTable();
			}
		});

		// Table and buttons container: [table | buttons]
		Composite tableContainer = new Composite(configGroup, SWT.NONE);
		tableContainer.setLayout(new GridLayout(2, false));
		tableContainer.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		// Left: table
		envVarsTable = new Table(tableContainer, SWT.BORDER | SWT.FULL_SELECTION | SWT.H_SCROLL | SWT.V_SCROLL);
		envVarsTable.setHeaderVisible(true);
		envVarsTable.setLinesVisible(true);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableData.heightHint = 200;
		envVarsTable.setLayoutData(tableData);

		TableColumn nameCol = new TableColumn(envVarsTable, SWT.NONE);
		nameCol.setText(Messages.delveConfigNameColumn);
		nameCol.setWidth(200);

		TableColumn defaultCol = new TableColumn(envVarsTable, SWT.NONE);
		defaultCol.setText(Messages.delveConfigDefaultColumn);
		defaultCol.setWidth(200);

		TableColumn customCol = new TableColumn(envVarsTable, SWT.NONE);
		customCol.setText(Messages.delveConfigCustomColumn);
		customCol.setWidth(250);

		envVarsTable.addListener(org.eclipse.swt.SWT.MouseDoubleClick, new org.eclipse.swt.widgets.Listener() {
			@Override
			public void handleEvent(org.eclipse.swt.widgets.Event event) {
				TableItem item = envVarsTable.getSelection()[0];
				if (item != null) {
					InputDialog dialog = new InputDialog(getShell(), "Edit Custom Value",
							"Enter custom value for " + item.getText(0) + ":", item.getText(2), null);
					if (dialog.open() == Window.OK) {
						String name = item.getText(0);
						String[] values = envVarsData.get(name);
						if (values != null) {
							values[1] = dialog.getValue();
							item.setText(2, dialog.getValue());
						}
					}
				}
			}
		});

		// Right: buttons column (vertical)
		Composite buttonComposite = new Composite(tableContainer, SWT.NONE);
		buttonComposite.setLayout(new GridLayout(1, false));
		buttonComposite.setLayoutData(new GridData(SWT.RIGHT, SWT.TOP, false, false));

		Button addButton = new Button(buttonComposite, SWT.PUSH);
		addButton.setText("Add...");
		addButton.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		addButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				InputDialog dialog = new InputDialog(getShell(), "Add Configuration",
						"Enter configuration name:", "", null);
				if (dialog.open() == Window.OK) {
					String name = dialog.getValue().trim();
					if (!name.isEmpty() && !envVarsData.containsKey(name)) {
						envVarsData.put(name, new String[] { "", "" });
						populateConfigTable();
					}
				}
			}
		});

		Button removeButton = new Button(buttonComposite, SWT.PUSH);
		removeButton.setText("Remove");
		removeButton.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		removeButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				TableItem[] selection = envVarsTable.getSelection();
				if (selection.length > 0) {
					String name = selection[0].getText(0);
					if (envVarsData.containsKey(name)) {
						envVarsData.remove(name);
						populateConfigTable();
					}
				}
			}
		});

		Button resetButton = new Button(buttonComposite, SWT.PUSH);
		resetButton.setText("Reset to Default");
		resetButton.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		resetButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				TableItem[] selection = envVarsTable.getSelection();
				if (selection.length > 0) {
					String name = selection[0].getText(0);
					String[] values = envVarsData.get(name);
					if (values != null) {
						values[1] = values[0]; // custom = default
						selection[0].setText(2, values[0]);
					}
				}
			}
		});

		// Initialize config table with hardcoded defaults
		initializeConfigTable();

		injectAllEnvCheckbox = new Button(configGroup, SWT.CHECK);
		injectAllEnvCheckbox.setText(Messages.delveInjectAllEnvLabel);
		injectAllEnvCheckbox.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
	}

	/**
	 * Initialize the config table with hardcoded defaults.
	 * Custom value initial value equals default value.
	 * Merges with any saved custom values from preferences.
	 */
	private void initializeConfigTable() {
		envVarsData.clear();

		// Get hardcoded default configurations
		Map<String, String> dlvConfigs = GoToolChain.getAllDlvConfigurations();

		// Get saved custom values from preferences
		IPreferenceStore store = getPreferenceStore();
		String envVarsJson = store.getString(GoEnvPreferenceConstants.DLV_ENV_VARS);
		Map<String, String> savedCustomValues = new HashMap<>();
		if (envVarsJson != null && !envVarsJson.isEmpty()) {
			try {
				Map<String, String[]> parsed = parseEnvVarsJson(envVarsJson);
				for (Map.Entry<String, String[]> entry : parsed.entrySet()) {
					savedCustomValues.put(entry.getKey(), entry.getValue()[1]); // custom value is at index 1
				}
			} catch (Exception e) {
				// Ignore parse errors
			}
		}

		// Use TreeMap for sorted output
		Map<String, String[]> sortedData = new TreeMap<>();

		// Add all hardcoded configurations - custom value defaults to the default value
		for (Map.Entry<String, String> entry : dlvConfigs.entrySet()) {
			String configName = entry.getKey();
			String defaultValue = entry.getValue();
			String customValue = savedCustomValues.get(configName);
			// If no saved custom value, initialize custom = default
			sortedData.put(configName, new String[] { defaultValue, customValue != null ? customValue : defaultValue });
		}

		// Add any custom configurations that are not in defaults (user-added)
		for (Map.Entry<String, String> entry : savedCustomValues.entrySet()) {
			String configName = entry.getKey();
			if (!sortedData.containsKey(configName)) {
				sortedData.put(configName, new String[] { "", entry.getValue() });
			}
		}

		envVarsData.putAll(sortedData);
		populateConfigTable();
	}
	private int getColumnNameColumnIndex(Table table, int columnIndex) {
		int x = 0;
		for (int i = 0; i < columnIndex; i++) {
			x += table.getColumn(i).getWidth();
		}
		return x;
	}

	private void populateConfigTable() {
		envVarsTable.removeAll();
		String filter = filterText.getText().trim().toLowerCase();

		for (Map.Entry<String, String[]> entry : envVarsData.entrySet()) {
			String name = entry.getKey();
			if (!filter.isEmpty() && !name.toLowerCase().contains(filter)) {
				continue;
			}
			String[] values = entry.getValue();
			TableItem item = new TableItem(envVarsTable, SWT.NONE);
			item.setText(new String[] { name, values[0], values[1] });
		}
	}

	// ==================== Section 3: Startup Arguments ====================

	private void createStartupArgsSection(Composite parent) {
		Group argsGroup = new Group(parent, SWT.NONE);
		argsGroup.setText(Messages.delveStartupArgsSection);
		argsGroup.setFont(boldFont);
		argsGroup.setLayout(new GridLayout(1, false));
		argsGroup.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		// Use common ConfigModeSwitcher
		modeSwitcher = new ConfigModeSwitcher(argsGroup, GoEnvPreferenceConstants.DLV_CONFIG_MODE,
				getPreferenceStore(), Messages.delveSimpleModeLabel, Messages.delveAdvancedModeLabel);

		createSimpleModeControls(modeSwitcher.getSimpleComposite());
		createAdvancedModeControls(modeSwitcher.getAdvancedComposite());
	}

	private void createSimpleModeControls(Composite parent) {
		// All controls use 3-column composite for alignment: [checkbox][label][text/empty]

		// Headless: [checkbox][label][empty]
		Composite headlessComposite = new Composite(parent, SWT.NONE);
		headlessComposite.setLayout(new GridLayout(3, false));
		headlessComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		headlessCheckbox = new Button(headlessComposite, SWT.CHECK);
		Label headlessLabel = new Label(headlessComposite, SWT.NONE);
		headlessLabel.setText(Messages.delveHeadlessLabel);
		Label headlessSpacer = new Label(headlessComposite, SWT.NONE);
		headlessSpacer.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		// Accept multiclient: [checkbox][label][empty]
		Composite acceptMulticlientComposite = new Composite(parent, SWT.NONE);
		acceptMulticlientComposite.setLayout(new GridLayout(3, false));
		acceptMulticlientComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		acceptMulticlientCheckbox = new Button(acceptMulticlientComposite, SWT.CHECK);
		Label acceptMulticlientLabel = new Label(acceptMulticlientComposite, SWT.NONE);
		acceptMulticlientLabel.setText(Messages.delveAcceptMulticlientLabel);
		Label acceptMulticlientSpacer = new Label(acceptMulticlientComposite, SWT.NONE);
		acceptMulticlientSpacer.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		// Log: [checkbox][label][empty]
		Composite logComposite = new Composite(parent, SWT.NONE);
		logComposite.setLayout(new GridLayout(3, false));
		logComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		logCheckbox = new Button(logComposite, SWT.CHECK);
		Label logLabel = new Label(logComposite, SWT.NONE);
		logLabel.setText(Messages.delveLogLabel);
		Label logSpacer = new Label(logComposite, SWT.NONE);
		logSpacer.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		// API Version: [checkbox][label][text]
		Composite apiVersionComposite = new Composite(parent, SWT.NONE);
		apiVersionComposite.setLayout(new GridLayout(3, false));
		apiVersionComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		apiVersionCheckbox = new Button(apiVersionComposite, SWT.CHECK);
		apiVersionCheckbox.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				apiVersionText.setEnabled(apiVersionCheckbox.getSelection());
			}
		});
		Label apiVersionLabel = new Label(apiVersionComposite, SWT.NONE);
		apiVersionLabel.setText(Messages.delveApiVersionLabel);
		apiVersionText = new Text(apiVersionComposite, SWT.BORDER);
		apiVersionText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		apiVersionText.setText("2");

		// Log Destination: [checkbox][label][text]
		Composite logDestComposite = new Composite(parent, SWT.NONE);
		logDestComposite.setLayout(new GridLayout(3, false));
		logDestComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		logDestCheckbox = new Button(logDestComposite, SWT.CHECK);
		logDestCheckbox.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				logDestText.setEnabled(logDestCheckbox.getSelection());
			}
		});
		Label logDestLabel = new Label(logDestComposite, SWT.NONE);
		logDestLabel.setText(Messages.delveLogDestLabel);
		logDestText = new Text(logDestComposite, SWT.BORDER);
		logDestText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
	}

	private void createAdvancedModeControls(Composite parent) {
		Label advancedLabel = new Label(parent, SWT.NONE);
		advancedLabel.setText(Messages.delveAdvancedOptionsLabel);
		GridData advancedLabelData = new GridData(SWT.LEFT, SWT.CENTER, false, false, 3, 1);
		advancedLabel.setLayoutData(advancedLabelData);

		Label argsLabel = new Label(parent, SWT.NONE);
		argsLabel.setText(Messages.delveStartupArgsLabel);

		advancedArgsText = new Text(parent, SWT.BORDER | SWT.MULTI | SWT.V_SCROLL | SWT.H_SCROLL);
		GridData argsData = new GridData(SWT.FILL, SWT.FILL, true, true);
		argsData.heightHint = 100;
		advancedArgsText.setLayoutData(argsData);
	}

	// ==================== Utility Methods ====================

	private void handleBrowse() {
		FileDialog dialog = new FileDialog(getShell());
		dialog.setText("Select Delve Executable");

		String osName = System.getProperty("os.name").toLowerCase();
		if (osName.contains("win")) {
			dialog.setFilterExtensions(new String[] { "*.exe" });
			dialog.setFilterNames(new String[] { "Executable files (*.exe)" });
		}

		String selected = dialog.open();
		if (selected != null) {
			dlvPathText.setText(selected);
		}
	}

	private void validateDlvBinary() {
		String path = dlvPathText.getText().trim();
		if (path.isEmpty()) {
			updateVersionDisplay();
			return;
		}
		String version = getDlvVersion(path);
		if (version != null) {
			dlvVersion = version;
			updateVersionDisplay();
			setValid(true);
		} else {
			dlvVersion = null;
			updateVersionDisplay();
			setValid(false);
			setErrorMessage(Messages.delveBinaryInvalid);
		}
	}

	private void updateVersionDisplay() {
		if (versionLabel != null && !versionLabel.isDisposed()) {
			if (dlvVersion != null) {
				versionLabel.setText(Messages.delveVersionLabel + dlvVersion);
				versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_DARK_GREEN));
			} else {
				String path = dlvPathText != null ? dlvPathText.getText().trim() : "";
				if (path.isEmpty() && detectedDlvPath == null) {
					versionLabel.setText(Messages.delveBinaryNotConfigured);
				} else {
					versionLabel.setText(Messages.delveBinaryInvalid);
				}
				versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_RED));
			}
			versionLabel.getParent().layout();
		}
	}

	private String findDlvInPath() {
		String binaryName = getDlvBinaryName();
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

	private String getDlvVersion(String dlvPath) {
		try {
			ProcessBuilder pb = new ProcessBuilder(dlvPath, "version");
			pb.redirectErrorStream(true);
			Process process = pb.start();
			boolean isDelve = false;
			try (BufferedReader reader = new BufferedReader(
					new InputStreamReader(process.getInputStream()))) {
				String line;
				while ((line = reader.readLine()) != null) {
					if (line.contains("Delve Debugger")) {
						isDelve = true;
					} else if (isDelve) {
						Matcher matcher = DLV_VERSION_PATTERN.matcher(line);
						if (matcher.find()) {
							String version = matcher.group(1);
							if (!version.startsWith("v")) {
								version = "v" + version;
							}
							process.waitFor();
							return version;
						}
					}
				}
			}
			process.waitFor();
		} catch (IOException | InterruptedException e) {
			// Ignore
		}
		return null;
	}

	private static String getDlvBinaryName() {
		String os = System.getProperty("os.name");
		if (os != null && os.toLowerCase().startsWith("win")) {
			return "dlv.exe";
		}
		return "dlv";
	}

	// ==================== JSON Helpers ====================

	private String escapeJson(String value) {
		if (value == null) return "";
		return value.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	private static String unescapeJson(String s) {
		if (s == null) return "";
		return s.replace("\\\"", "\"").replace("\\\\", "\\");
	}

	/**
	 * Parse config vars JSON: {"KEY":["default","custom"],...}
	 */
	private Map<String, String[]> parseEnvVarsJson(String json) {
		Map<String, String[]> result = new HashMap<>();
		if (json == null || json.isEmpty() || json.equals("{}")) return result;

		// Strip outer braces
		String inner = json.trim();
		if (inner.startsWith("{")) inner = inner.substring(1);
		if (inner.endsWith("}")) inner = inner.substring(0, inner.length() - 1);
		inner = inner.trim();
		if (inner.isEmpty()) return result;

		// Parse each entry: "KEY":["default","custom"]
		int pos = 0;
		while (pos < inner.length()) {
			// Find key
			int keyStart = inner.indexOf('"', pos);
			if (keyStart < 0) break;
			int keyEnd = inner.indexOf('"', keyStart + 1);
			if (keyEnd < 0) break;
			String key = unescapeJson(inner.substring(keyStart + 1, keyEnd));

			// Find array: ["default","custom"]
			int arrStart = inner.indexOf('[', keyEnd);
			if (arrStart < 0) break;
			int arrEnd = inner.indexOf(']', arrStart);
			if (arrEnd < 0) break;
			String arrContent = inner.substring(arrStart + 1, arrEnd);

			// Parse array elements
			String[] values = parseJsonStringArray(arrContent);
			result.put(key, new String[] {
				values.length > 0 ? values[0] : "",
				values.length > 1 ? values[1] : ""
			});

			pos = arrEnd + 1;
			// Skip comma
			int comma = inner.indexOf(',', pos);
			if (comma >= 0) {
				pos = comma + 1;
			} else {
				break;
			}
		}
		return result;
	}

	/**
	 * Parse comma-separated quoted strings from JSON array content.
	 */
	private String[] parseJsonStringArray(String content) {
		java.util.List<String> result = new java.util.ArrayList<>();
		int pos = 0;
		while (pos < content.length()) {
			int start = content.indexOf('"', pos);
			if (start < 0) break;
			int end = findClosingQuote(content, start + 1);
			if (end < 0) break;
			result.add(unescapeJson(content.substring(start + 1, end)));
			pos = end + 1;
		}
		return result.toArray(new String[0]);
	}

	/**
	 * Find the closing quote that isn't escaped.
	 */
	private int findClosingQuote(String s, int from) {
		for (int i = from; i < s.length(); i++) {
			if (s.charAt(i) == '"') {
				// Check if escaped
				int backslashes = 0;
				for (int j = i - 1; j >= from && s.charAt(j) == '\\'; j--) {
					backslashes++;
				}
				if (backslashes % 2 == 0) return i;
			}
		}
		return -1;
	}

	/**
	 * Parse command args JSON: {"mode":"simple","headless":true,...} or {"mode":"advanced","args":"..."}
	 */
	private Map<String, String> parseCommandArgsJson(String json) {
		Map<String, String> result = new HashMap<>();
		if (json == null || json.isEmpty() || json.equals("{}")) return result;

		String inner = json.trim();
		if (inner.startsWith("{")) inner = inner.substring(1);
		if (inner.endsWith("}")) inner = inner.substring(0, inner.length() - 1);
		inner = inner.trim();
		if (inner.isEmpty()) return result;

		// Parse key:value pairs
		int pos = 0;
		while (pos < inner.length()) {
			// Find key
			int keyStart = inner.indexOf('"', pos);
			if (keyStart < 0) break;
			int keyEnd = inner.indexOf('"', keyStart + 1);
			if (keyEnd < 0) break;
			String key = unescapeJson(inner.substring(keyStart + 1, keyEnd));

			// Find colon
			int colon = inner.indexOf(':', keyEnd);
			if (colon < 0) break;

			// Find value
			int valueStart = colon + 1;
			while (valueStart < inner.length() && inner.charAt(valueStart) == ' ') valueStart++;
			if (valueStart >= inner.length()) break;

			String value;
			int valueEnd;
			if (inner.charAt(valueStart) == '"') {
				// String value
				int endQuote = findClosingQuote(inner, valueStart + 1);
				if (endQuote < 0) break;
				value = unescapeJson(inner.substring(valueStart + 1, endQuote));
				valueEnd = endQuote + 1;
			} else {
				// Boolean or number value
				int comma = inner.indexOf(',', valueStart);
				int brace = inner.indexOf('}', valueStart);
				if (comma >= 0 && (brace < 0 || comma < brace)) {
					value = inner.substring(valueStart, comma).trim();
					valueEnd = comma;
				} else if (brace >= 0) {
					value = inner.substring(valueStart, brace).trim();
					valueEnd = brace;
				} else {
					value = inner.substring(valueStart).trim();
					valueEnd = inner.length();
				}
			}

			result.put(key, value);
			pos = valueEnd;
			// Skip comma
			int comma = inner.indexOf(',', pos);
			if (comma >= 0) {
				pos = comma + 1;
			} else {
				break;
			}
		}
		return result;
	}

	// ==================== Preference Load/Save ====================

	private void loadPreferences() {
		IPreferenceStore store = getPreferenceStore();

		// Load dlv path
		String savedPath = store.getString(GoEnvPreferenceConstants.DLV_BINARY_PATH);
		if (savedPath != null && !savedPath.isEmpty()) {
			dlvPathText.setText(savedPath);
		}

		// Config table is already initialized by initializeConfigTable()
		// which merges defaults with saved custom values

		// Load inject all
		injectAllEnvCheckbox.setSelection(store.getBoolean(GoEnvPreferenceConstants.DLV_INJECT_ALL_ENV));

		// Load config mode
		modeSwitcher.loadMode();

		// Load command args
		String commandArgsJson = store.getString(GoEnvPreferenceConstants.DLV_COMMAND_ARGS);
		if (commandArgsJson != null && !commandArgsJson.isEmpty()) {
			try {
				Map<String, String> args = parseCommandArgsJson(commandArgsJson);
				String mode = args.getOrDefault("mode", "simple");
				if ("simple".equals(mode)) {
					headlessCheckbox.setSelection("true".equals(args.getOrDefault("headless", "false")));
					acceptMulticlientCheckbox.setSelection("true".equals(args.getOrDefault("acceptMulticlient", "false")));
					logCheckbox.setSelection("true".equals(args.getOrDefault("log", "false")));
					apiVersionCheckbox.setSelection(!"false".equals(args.getOrDefault("apiVersionEnabled", "true")));
					apiVersionText.setText(args.getOrDefault("apiVersion", "2"));
					logDestCheckbox.setSelection("true".equals(args.getOrDefault("logDestEnabled", "false")));
					logDestText.setText(args.getOrDefault("logDest", ""));
				} else {
					advancedArgsText.setText(args.getOrDefault("args", ""));
				}
			} catch (Exception e) {
				// Use defaults
			}
		}
	}

	@Override
	public boolean performOk() {
		IPreferenceStore store = getPreferenceStore();

		// Save dlv path
		store.setValue(GoEnvPreferenceConstants.DLV_BINARY_PATH, dlvPathText.getText().trim());

		// Save config vars as JSON: {"KEY":["default","custom"],...}
		StringBuilder envJson = new StringBuilder("{");
		boolean first = true;
		for (Map.Entry<String, String[]> entry : envVarsData.entrySet()) {
			if (!first) envJson.append(",");
			envJson.append("\"").append(escapeJson(entry.getKey())).append("\":[\"")
				.append(escapeJson(entry.getValue()[0])).append("\",\"")
				.append(escapeJson(entry.getValue()[1])).append("\"]");
			first = false;
		}
		envJson.append("}");
		store.setValue(GoEnvPreferenceConstants.DLV_ENV_VARS, envJson.toString());

		// Save inject all
		store.setValue(GoEnvPreferenceConstants.DLV_INJECT_ALL_ENV, injectAllEnvCheckbox.getSelection());

		// Save config mode and args
		StringBuilder argsJson = new StringBuilder("{");
		if (modeSwitcher.isSimpleMode()) {
			argsJson.append("\"mode\":\"simple\",");
			argsJson.append("\"headless\":").append(headlessCheckbox.getSelection()).append(",");
			argsJson.append("\"acceptMulticlient\":").append(acceptMulticlientCheckbox.getSelection()).append(",");
			argsJson.append("\"log\":").append(logCheckbox.getSelection()).append(",");
			argsJson.append("\"apiVersionEnabled\":").append(apiVersionCheckbox.getSelection()).append(",");
			argsJson.append("\"apiVersion\":\"").append(escapeJson(apiVersionText.getText().trim())).append("\",");
			argsJson.append("\"logDestEnabled\":").append(logDestCheckbox.getSelection()).append(",");
			argsJson.append("\"logDest\":\"").append(escapeJson(logDestText.getText().trim())).append("\"");
		} else {
			argsJson.append("\"mode\":\"advanced\",");
			argsJson.append("\"args\":\"").append(escapeJson(advancedArgsText.getText())).append("\"");
		}
		argsJson.append("}");
		modeSwitcher.saveMode();
		store.setValue(GoEnvPreferenceConstants.DLV_COMMAND_ARGS, argsJson.toString());

		return super.performOk();
	}

	@Override
	protected void performDefaults() {
		dlvPathText.setText("");

		envVarsData.clear();
		populateConfigTable();

		injectAllEnvCheckbox.setSelection(false);

		modeSwitcher.setDefaults();

		headlessCheckbox.setSelection(false);
		acceptMulticlientCheckbox.setSelection(false);
		logCheckbox.setSelection(false);
		apiVersionCheckbox.setSelection(true);
		apiVersionText.setText("2");
		logDestCheckbox.setSelection(false);
		logDestText.setText("");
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
