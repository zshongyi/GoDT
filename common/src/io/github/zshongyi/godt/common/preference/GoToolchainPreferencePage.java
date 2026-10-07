package io.github.zshongyi.godt.common.preference;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jface.dialogs.InputDialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.events.ModifyEvent;
import org.eclipse.swt.events.ModifyListener;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;

import io.github.zshongyi.godt.common.ui.Messages;

/**
 * Go Toolchain preference page for configuring Go executable path and environment variables.
 * 
 * @author zshongyi
 */
public class GoToolchainPreferencePage extends PreferencePage implements IWorkbenchPreferencePage {

	private Text goPathText;
	private Label versionLabel;
	private Text filterText;
	private Font boldFont;
	private Table envVarsTable;
	private Button injectAllEnvCheckbox;
	private Map<String, String[]> envVarsData = new HashMap<>(); // name -> [defaultValue, customValue]
	private String detectedGoPath = null;
	private String goVersion = null;

	private static final Pattern GO_VERSION_PATTERN = Pattern.compile("go version (go[\\d.]+\\S*)\\s+.*");
	private static final String[] DEFAULT_ENV_VARS = {
		"GOROOT", "GOPATH", "GOPROXY", "GONOSUMDB", "GONOSUMCHECK",
		"GOFLAGS", "GOINSECURE", "GOPRIVATE", "GOPUBLIC", "GOSUMDB",
		"GOTOOLCHAIN", "GOCACHE", "GOMODCACHE", "GOENV"
	};

	public GoToolchainPreferencePage() {
		super(Messages.goToolchainTitle);
		setPreferenceStore(GoEnvPreferencePlugin.getPlugin().getPreferenceStore());
		setDescription("Configure Go toolchain settings for GoDT.");
	}

	@Override
	public void init(IWorkbench workbench) {
		detectedGoPath = findGoInPath();
		if (detectedGoPath != null) {
			goVersion = getGoVersion(detectedGoPath);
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

		createGoBinarySection(container);
		createEnvVarsSection(container);
		loadPreferences();

		return container;
	}

	private void createGoBinarySection(Composite parent) {
		Composite titleComposite = new Composite(parent, SWT.NONE);
		titleComposite.setLayout(new GridLayout(2, false));
		titleComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label titleLabel = new Label(titleComposite, SWT.NONE);
		boldFont = new Font(titleLabel.getDisplay(), titleLabel.getFont().getFontData()[0].getName(), titleLabel.getFont().getFontData()[0].getHeight(), SWT.BOLD);
		titleLabel.setFont(boldFont);
		titleLabel.setText(Messages.goBinaryLabel);

		versionLabel = new Label(titleComposite, SWT.NONE);
		versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_RED));
		updateVersionDisplay();

		Composite pathComposite = new Composite(parent, SWT.NONE);
		pathComposite.setLayout(new GridLayout(3, false));
		pathComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label pathLabel = new Label(pathComposite, SWT.NONE);
		pathLabel.setText(Messages.goBinaryPathLabel);

		goPathText = new Text(pathComposite, SWT.BORDER);
		goPathText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		if (detectedGoPath != null) {
			goPathText.setMessage(detectedGoPath);
		}
		goPathText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				validateGoBinary();
			}
		});

		Button browseButton = new Button(pathComposite, SWT.PUSH);
		browseButton.setText(Messages.goBinaryPathBrowse);
		browseButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				handleBrowse();
			}
		});

		Label separator = new Label(parent, SWT.SEPARATOR | SWT.HORIZONTAL);
		separator.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
	}

	private void createEnvVarsSection(Composite parent) {
		Label sectionTitle = new Label(parent, SWT.NONE);
		sectionTitle.setText(Messages.envVarsSectionTitle);
		sectionTitle.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		filterText = new Text(parent, SWT.BORDER | SWT.SEARCH);
		filterText.setMessage(Messages.envVarsFilterPlaceholder);
		filterText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		filterText.addModifyListener(new ModifyListener() {
			@Override
			public void modifyText(ModifyEvent e) {
				filterEnvVars();
			}
		});

		envVarsTable = new Table(parent, SWT.BORDER | SWT.FULL_SELECTION | SWT.H_SCROLL | SWT.V_SCROLL);
		envVarsTable.setHeaderVisible(true);
		envVarsTable.setLinesVisible(true);
		GridData tableData = new GridData(SWT.FILL, SWT.FILL, true, true);
		tableData.heightHint = 200;
		envVarsTable.setLayoutData(tableData);

		TableColumn col1 = new TableColumn(envVarsTable, SWT.NONE);
		col1.setText(Messages.envVarNameColumn);
		col1.setWidth(150);

		TableColumn col2 = new TableColumn(envVarsTable, SWT.NONE);
		col2.setText(Messages.envVarDefaultColumn);
		col2.setWidth(200);

		TableColumn col3 = new TableColumn(envVarsTable, SWT.NONE);
		col3.setText(Messages.envVarCustomColumn);
		col3.setWidth(250);

		initializeEnvVars();

		envVarsTable.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetDefaultSelected(SelectionEvent e) {
				editSelectedVar();
			}
		});

		// Add checkbox for injecting all Go environment variables
		injectAllEnvCheckbox = new Button(parent, SWT.CHECK);
		injectAllEnvCheckbox.setText("Inject all Go environment variables (including default values)");
		injectAllEnvCheckbox.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		injectAllEnvCheckbox.setToolTipText("When checked, all Go environment variables (including defaults) will be injected when executing Go scripts. When unchecked, only user-customized variables will be injected.");
	}

	private void initializeEnvVars() {
		envVarsData.clear();
		IPreferenceStore store = getPreferenceStore();
		String savedJson = store.getString(GoEnvPreferenceConstants.GO_ENV_VARS);
		Map<String, String> savedVars = parseEnvVarsJson(savedJson);

		for (String varName : DEFAULT_ENV_VARS) {
			String defaultValue = System.getenv(varName);
			String customValue = savedVars.get(varName);
			envVarsData.put(varName, new String[]{defaultValue, customValue});
		}
		filterEnvVars();
	}

	private void filterEnvVars() {
		envVarsTable.removeAll();
		String filter = filterText != null ? filterText.getText().toLowerCase() : "";

		for (Map.Entry<String, String[]> entry : envVarsData.entrySet()) {
			String name = entry.getKey();
			String defaultValue = entry.getValue()[0];
			String customValue = entry.getValue()[1];

			if (filter.isEmpty()
				|| name.toLowerCase().contains(filter)
				|| (defaultValue != null && defaultValue.toLowerCase().contains(filter))
				|| (customValue != null && customValue.toLowerCase().contains(filter))) {

				TableItem item = new TableItem(envVarsTable, SWT.NONE);
				item.setText(new String[]{
					name,
					defaultValue != null ? defaultValue : "",
					customValue != null ? customValue : ""
				});
			}
		}
	}

	private void editSelectedVar() {
		TableItem[] selection = envVarsTable.getSelection();
		if (selection.length == 0) return;

		TableItem item = selection[0];
		String varName = item.getText(0);
		String currentValue = item.getText(2);

		InputDialog dialog = new InputDialog(
			getShell(),
			"Edit Environment Variable",
			"Enter custom value for " + varName + ":",
			currentValue,
			null
		);

		if (dialog.open() == org.eclipse.jface.window.Window.OK) {
			String newValue = dialog.getValue();
			String[] data = envVarsData.get(varName);
			data[1] = newValue.isEmpty() ? null : newValue;
			item.setText(2, newValue);
		}
	}

	private void handleBrowse() {
		DirectoryDialog dialog = new DirectoryDialog(getShell());
		dialog.setText("Select Go Installation Directory");
		dialog.setMessage("Select the directory containing the Go executable");
		String selected = dialog.open();
		if (selected != null) {
			String binaryName = getBinaryName();
			String fullPath = selected + File.separator + "bin" + File.separator + binaryName;
			File binaryFile = new File(fullPath);
			if (binaryFile.exists()) {
				goPathText.setText(fullPath);
			} else {
				fullPath = selected + File.separator + binaryName;
				binaryFile = new File(fullPath);
				if (binaryFile.exists()) {
					goPathText.setText(fullPath);
				} else {
					MessageDialog.openWarning(getShell(), "Go Not Found",
						"Could not find " + binaryName + " in the selected directory.");
				}
			}
		}
	}

	private void validateGoBinary() {
		String path = goPathText.getText().trim();
		if (path.isEmpty()) {
			updateVersionDisplay();
			return;
		}
		String version = getGoVersion(path);
		if (version != null) {
			goVersion = version;
			updateVersionDisplay();
			setValid(true);
		} else {
			goVersion = null;
			updateVersionDisplay();
			setValid(false);
			setErrorMessage(Messages.goBinaryInvalid);
		}
	}

	private void updateVersionDisplay() {
		if (versionLabel != null && !versionLabel.isDisposed()) {
			if (goVersion != null) {
				versionLabel.setText(Messages.goVersionLabel + goVersion);
				versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_RED));
			} else {
				String path = goPathText != null ? goPathText.getText().trim() : "";
				if (path.isEmpty() && detectedGoPath == null) {
					versionLabel.setText(Messages.goBinaryNotConfigured);
				} else {
					versionLabel.setText(Messages.goBinaryInvalid);
				}
				versionLabel.setForeground(Display.getDefault().getSystemColor(SWT.COLOR_RED));
			}
			versionLabel.getParent().layout();
		}
	}

	private String findGoInPath() {
		String binaryName = getBinaryName();
		String pathEnv = System.getenv("PATH");
		if (pathEnv == null) return null;

		String[] paths = pathEnv.split(File.pathSeparator);
		for (String path : paths) {
			File binary = new File(path, binaryName);
			if (binary.exists() && binary.canExecute()) {
				return binary.getAbsolutePath();
			}
		}
		return null;
	}

	private String getGoVersion(String goPath) {
		try {
			ProcessBuilder pb = new ProcessBuilder(goPath, "version");
			pb.redirectErrorStream(true);
			Process process = pb.start();
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
				String line = reader.readLine();
				if (line != null) {
					Matcher matcher = GO_VERSION_PATTERN.matcher(line);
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
			return "go.exe";
		}
		return "go";
	}

	private void loadPreferences() {
		IPreferenceStore store = getPreferenceStore();
		String savedPath = store.getString(GoEnvPreferenceConstants.GO_BINARY_PATH);
		if (savedPath != null && !savedPath.isEmpty()) {
			goPathText.setText(savedPath);
		}
		
		// Load checkbox state
		boolean injectAll = store.getBoolean(GoEnvPreferenceConstants.GO_INJECT_ALL_ENV);
		if (injectAllEnvCheckbox != null && !injectAllEnvCheckbox.isDisposed()) {
			injectAllEnvCheckbox.setSelection(injectAll);
		}
	}

	@Override
	public boolean performOk() {
		IPreferenceStore store = getPreferenceStore();
		store.setValue(GoEnvPreferenceConstants.GO_BINARY_PATH, goPathText.getText().trim());
		
		// Save checkbox state
		if (injectAllEnvCheckbox != null && !injectAllEnvCheckbox.isDisposed()) {
			store.setValue(GoEnvPreferenceConstants.GO_INJECT_ALL_ENV, injectAllEnvCheckbox.getSelection());
		}

		StringBuilder json = new StringBuilder("{");
		boolean first = true;
		for (Map.Entry<String, String[]> entry : envVarsData.entrySet()) {
			String customValue = entry.getValue()[1];
			if (customValue != null && !customValue.isEmpty()) {
				if (!first) json.append(",");
				json.append("\"").append(escapeJson(entry.getKey())).append("\":\"")
					.append(escapeJson(customValue)).append("\"");
				first = false;
			}
		}
		json.append("}");
		store.setValue(GoEnvPreferenceConstants.GO_ENV_VARS, json.toString());

		return super.performOk();
	}

	@Override
	protected void performDefaults() {
		goPathText.setText("");
		for (String[] data : envVarsData.values()) {
			data[1] = null;
		}
		filterEnvVars();
		super.performDefaults();
	}

	private String escapeJson(String value) {
		if (value == null) return "";
		return value.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	private Map<String, String> parseEnvVarsJson(String json) {
		Map<String, String> result = new HashMap<>();
		if (json == null || json.isEmpty() || json.equals("{}")) return result;

		json = json.trim();
		if (json.startsWith("{")) json = json.substring(1);
		if (json.endsWith("}")) json = json.substring(0, json.length() - 1);

		String[] pairs = json.split(",");
		for (String pair : pairs) {
			pair = pair.trim();
			if (pair.isEmpty()) continue;
			int colonIdx = pair.indexOf(":");
			if (colonIdx > 0) {
				String key = unquoteJson(pair.substring(0, colonIdx).trim());
				String value = unquoteJson(pair.substring(colonIdx + 1).trim());
				if (!key.isEmpty()) {
					result.put(key, value);
				}
			}
		}
		return result;
	}

	private String unquoteJson(String s) {
		if (s.startsWith("\"") && s.endsWith("\"")) {
			s = s.substring(1, s.length() - 1);
		}
		return s.replace("\\\"", "\"").replace("\\\\", "\\");
	}

	@Override
	public void dispose() {
		if (boldFont != null && !boldFont.isDisposed()) {
			boldFont.dispose();
		}
		super.dispose();
	}
}
