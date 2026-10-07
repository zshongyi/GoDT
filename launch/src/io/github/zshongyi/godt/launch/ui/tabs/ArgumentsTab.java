package io.github.zshongyi.godt.launch.ui.tabs;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.ui.AbstractLaunchConfigurationTab;
import org.eclipse.debug.ui.StringVariableSelectionDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;

import io.github.zshongyi.godt.launch.LocalApplicationLaunchDelegate;
import io.github.zshongyi.godt.launch.ui.Messages;

/**
 * Arguments launch configuration tab for Go applications.
 * Allows configuration of program arguments and working directory.
 *
 * @author zshongyi
 */
public class ArgumentsTab extends AbstractLaunchConfigurationTab {

	private Text fArgumentsText;
	private Text fWorkingDirText;

	@Override
	public void createControl(Composite parent) {
		Composite comp = new Composite(parent, SWT.NONE);
		comp.setLayout(new GridLayout(1, false));
		comp.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		setControl(comp);

		// Program arguments section
		Label argsLabel = new Label(comp, SWT.NONE);
		argsLabel.setText(Messages.argumentsTabProgramArguments);
		argsLabel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		fArgumentsText = new Text(comp, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
		GridData argsData = new GridData(SWT.FILL, SWT.FILL, true, false);
		argsData.heightHint = 60;
		fArgumentsText.setLayoutData(argsData);
		fArgumentsText.addModifyListener(e -> updateLaunchConfigurationDialog());

		// Working directory section
		Label wdLabel = new Label(comp, SWT.NONE);
		wdLabel.setText(Messages.argumentsTabWorkingDirectory);
		wdLabel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Composite wdComp = new Composite(comp, SWT.NONE);
		wdComp.setLayout(new GridLayout(3, false));
		wdComp.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		fWorkingDirText = new Text(wdComp, SWT.BORDER);
		fWorkingDirText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		fWorkingDirText.addModifyListener(e -> updateLaunchConfigurationDialog());

		Button browseButton = new Button(wdComp, SWT.PUSH);
		browseButton.setText(Messages.argumentsTabBrowse);
		browseButton.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				handleWorkingDirBrowse();
			}
		});

		Button variablesButton = new Button(wdComp, SWT.PUSH);
		variablesButton.setText(Messages.argumentsTabVariables);
		variablesButton.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				handleVariablesButton();
			}
		});
	}

	private void handleWorkingDirBrowse() {
		DirectoryDialog dialog = new DirectoryDialog(getShell());
		dialog.setMessage(Messages.argumentsTabWorkingDirectory);
		String current = fWorkingDirText.getText().trim();
		if (!current.isEmpty()) {
			dialog.setFilterPath(current);
		}
		String selected = dialog.open();
		if (selected != null) {
			fWorkingDirText.setText(selected);
		}
	}

	private void handleVariablesButton() {
		StringVariableSelectionDialog dialog = new StringVariableSelectionDialog(getShell());
		dialog.open();
		String variable = dialog.getVariableExpression();
		if (variable != null) {
			fWorkingDirText.append(variable);
		}
	}

	@Override
	public void setDefaults(ILaunchConfigurationWorkingCopy configuration) {
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_ARGUMENTS, "");
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_WORKING_DIRECTORY, "");
	}

	@Override
	public void initializeFrom(ILaunchConfiguration configuration) {
		try {
			fArgumentsText.setText(configuration.getAttribute(LocalApplicationLaunchDelegate.ATTR_ARGUMENTS, ""));
			fWorkingDirText.setText(configuration.getAttribute(LocalApplicationLaunchDelegate.ATTR_WORKING_DIRECTORY, ""));
		} catch (CoreException e) {
			e.printStackTrace();
		}
	}

	@Override
	public void performApply(ILaunchConfigurationWorkingCopy configuration) {
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_ARGUMENTS, fArgumentsText.getText().trim());
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_WORKING_DIRECTORY, fWorkingDirText.getText().trim());
	}

	@Override
	public String getName() {
		return "Arguments";
	}
}
