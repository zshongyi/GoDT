package io.github.zshongyi.godt.common.ui;

import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StackLayout;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;

/**
 * Reusable component for Simple/Advanced mode switching in preference pages.
 * Provides radio buttons for mode selection and a StackLayout composite
 * for switching between simple and advanced configuration controls.
 *
 * <p>Usage:
 * <pre>
 * ConfigModeSwitcher switcher = new ConfigModeSwitcher(parent, "modeKey", store,
 *     "Simple mode", "Advanced mode");
 * createSimpleControls(switcher.getSimpleComposite());
 * createAdvancedControls(switcher.getAdvancedComposite());
 * switcher.loadMode();
 * // ... on save:
 * switcher.saveMode();
 * </pre>
 *
 * @author zshongyi
 */
public class ConfigModeSwitcher {

	private Button simpleRadio;
	private Button advancedRadio;
	private Composite stackComposite;
	private StackLayout stackLayout;
	private Composite simpleComposite;
	private Composite advancedComposite;
	private String preferenceKey;
	private IPreferenceStore store;

	/**
	 * Creates a mode switcher with radio buttons and stack layout.
	 *
	 * @param parent        parent composite
	 * @param preferenceKey preference key for storing mode ("simple" or "advanced")
	 * @param store         preference store
	 * @param simpleLabel   label for simple mode radio button
	 * @param advancedLabel label for advanced mode radio button
	 */
	public ConfigModeSwitcher(Composite parent, String preferenceKey, IPreferenceStore store,
			String simpleLabel, String advancedLabel) {
		this.preferenceKey = preferenceKey;
		this.store = store;

		Composite container = new Composite(parent, SWT.NONE);
		container.setLayout(new GridLayout(1, false));
		container.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		// Radio buttons row with label
		Composite radioComposite = new Composite(container, SWT.NONE);
		radioComposite.setLayout(new GridLayout(3, false));
		radioComposite.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label modeLabel = new Label(radioComposite, SWT.NONE);
		modeLabel.setText(Messages.configModeLabel);

		simpleRadio = new Button(radioComposite, SWT.RADIO);
		simpleRadio.setText(simpleLabel);
		simpleRadio.setSelection(true);

		advancedRadio = new Button(radioComposite, SWT.RADIO);
		advancedRadio.setText(advancedLabel);

		// Stack layout for mode switching
		stackComposite = new Composite(container, SWT.NONE);
		stackLayout = new StackLayout();
		stackComposite.setLayout(stackLayout);
		stackComposite.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		// Simple mode composite
		simpleComposite = new Composite(stackComposite, SWT.NONE);
		simpleComposite.setLayout(new GridLayout(1, false));
		simpleComposite.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		// Advanced mode composite
		advancedComposite = new Composite(stackComposite, SWT.NONE);
		advancedComposite.setLayout(new GridLayout(1, false));
		advancedComposite.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

		// Mode switching listeners
		SelectionAdapter modeListener = new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				if (simpleRadio.getSelection()) {
					stackLayout.topControl = simpleComposite;
				} else {
					stackLayout.topControl = advancedComposite;
				}
				stackComposite.layout();
			}
		};
		simpleRadio.addSelectionListener(modeListener);
		advancedRadio.addSelectionListener(modeListener);
	}

	/**
	 * Returns the composite for simple mode controls.
	 */
	public Composite getSimpleComposite() {
		return simpleComposite;
	}

	/**
	 * Returns the composite for advanced mode controls.
	 */
	public Composite getAdvancedComposite() {
		return advancedComposite;
	}

	/**
	 * Returns true if simple mode is selected.
	 */
	public boolean isSimpleMode() {
		return simpleRadio.getSelection();
	}

	/**
	 * Returns true if advanced mode is selected.
	 */
	public boolean isAdvancedMode() {
		return advancedRadio.getSelection();
	}

	/**
	 * Loads mode from preferences and updates UI.
	 */
	public void loadMode() {
		String mode = store.getString(preferenceKey);
		if ("advanced".equals(mode)) {
			advancedRadio.setSelection(true);
			simpleRadio.setSelection(false);
			stackLayout.topControl = advancedComposite;
		} else {
			simpleRadio.setSelection(true);
			advancedRadio.setSelection(false);
			stackLayout.topControl = simpleComposite;
		}
		stackComposite.layout();
	}

	/**
	 * Saves current mode to preferences.
	 */
	public void saveMode() {
		store.setValue(preferenceKey, isSimpleMode() ? "simple" : "advanced");
	}

	/**
	 * Resets to default (simple mode).
	 */
	public void setDefaults() {
		simpleRadio.setSelection(true);
		advancedRadio.setSelection(false);
		stackLayout.topControl = simpleComposite;
		stackComposite.layout();
	}

	/**
	 * Returns the stack composite for layout operations.
	 */
	public Composite getStackComposite() {
		return stackComposite;
	}
}
