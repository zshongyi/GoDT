package io.github.zshongyi.godt.launch.ui.tabs;

import java.util.LinkedList;
import java.util.List;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchConfigurationWorkingCopy;
import org.eclipse.debug.ui.AbstractLaunchConfigurationTab;
import org.eclipse.jface.viewers.ILabelProvider;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.dialogs.ElementListSelectionDialog;

import io.github.zshongyi.godt.launch.LocalApplicationLaunchDelegate;
import io.github.zshongyi.godt.launch.ui.Messages;
import io.github.zshongyi.godt.project.builder.GodtNature;
import io.github.zshongyi.godt.project.ui.widgets.GodtProjectLabelProvider;

/**
 * Main launch configuration tab for Go applications.
 * Allows selection of project and Go program file/package.
 *
 * @author zshongyi
 */
public class MainTab extends AbstractLaunchConfigurationTab {

	private Text fProjText;
	private Text fProgText;

	@Override
	public void createControl(Composite parent) {
		Composite comp = new Composite(parent, SWT.NONE);
		comp.setLayout(new GridLayout(1, false));
		comp.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		setControl(comp);

		// Project section
		Composite projComp = new Composite(comp, SWT.NONE);
		projComp.setLayout(new GridLayout(3, false));
		projComp.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label projLabel = new Label(projComp, SWT.NONE);
		projLabel.setText(Messages.mainTabProjectLabel);

		fProjText = new Text(projComp, SWT.BORDER);
		fProjText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		fProjText.addModifyListener(e -> updateLaunchConfigurationDialog());

		Button projButton = new Button(projComp, SWT.PUSH);
		projButton.setText(Messages.mainTabBrowseButton);
		projButton.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				handleProjectButtonSelected();
			}
		});

		// Program section
		Composite progComp = new Composite(comp, SWT.NONE);
		progComp.setLayout(new GridLayout(3, false));
		progComp.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

		Label progLabel = new Label(progComp, SWT.NONE);
		progLabel.setText(Messages.mainTabProgramLabel);

		fProgText = new Text(progComp, SWT.BORDER);
		fProgText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
		fProgText.addModifyListener(e -> updateLaunchConfigurationDialog());

		Button progButton = new Button(progComp, SWT.PUSH);
		progButton.setText(Messages.mainTabProgramBrowse);
		progButton.addSelectionListener(new org.eclipse.swt.events.SelectionAdapter() {
			@Override
			public void widgetSelected(org.eclipse.swt.events.SelectionEvent e) {
				handleProgramButtonSelected();
			}
		});
	}

	private void handleProjectButtonSelected() {
		IProject project = chooseGoProject();
		if (project == null) {
			return;
		}
		fProjText.setText(project.getName());
	}

	private void handleProgramButtonSelected() {
		FileDialog fileDialog = new FileDialog(getShell(), SWT.NONE);
		fileDialog.setText(Messages.mainTabProgramBrowse);
		String projectName = fProjText.getText().trim();
		if (!projectName.isEmpty()) {
			IProject project = getGoProject(projectName);
			if (project != null) {
				fileDialog.setFilterPath(project.getLocation().toOSString());
			}
		}
		String selected = fileDialog.open();
		if (selected != null) {
			fProgText.setText(selected);
		}
	}

	private IProject chooseGoProject() {
		IProject[] projects = getGoProjects();
		ILabelProvider labelProvider = new GodtProjectLabelProvider();
		ElementListSelectionDialog dialog = new ElementListSelectionDialog(getShell(), labelProvider);
		dialog.setTitle(Messages.mainTabProjectSelection);
		dialog.setMessage(Messages.mainTabChooseProjectToConstrainSearchForProgram);
		dialog.setElements(projects);
		String projectName = fProjText.getText().trim();
		if (!projectName.isEmpty()) {
			IProject project = getGoProject(projectName);
			if (project != null) {
				dialog.setInitialSelections(project);
			}
		}
		if (dialog.open() == Window.OK) {
			return (IProject) dialog.getFirstResult();
		}
		return null;
	}

	private IProject[] getGoProjects() {
		List<IProject> projectList = new LinkedList<>();
		try {
			IWorkspaceRoot workspaceRoot = ResourcesPlugin.getWorkspace().getRoot();
			IProject[] projects = workspaceRoot.getProjects();
			for (IProject project : projects) {
				if (project.isOpen() && project.hasNature(GodtNature.NATURE_ID)) {
					projectList.add(project);
				}
			}
		} catch (CoreException e) {
			e.printStackTrace();
		}
		return projectList.toArray(new IProject[0]);
	}

	private IProject getGoProject(String projectName) {
		try {
			IWorkspaceRoot workspaceRoot = ResourcesPlugin.getWorkspace().getRoot();
			for (IProject project : workspaceRoot.getProjects()) {
				if (project.isOpen() && project.hasNature(GodtNature.NATURE_ID)
						&& project.getName().equals(projectName)) {
					return project;
				}
			}
		} catch (CoreException e) {
			e.printStackTrace();
		}
		return null;
	}

	@Override
	public void setDefaults(ILaunchConfigurationWorkingCopy configuration) {
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_PROJECT_NAME, "");
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_PROGRAM, "");
	}

	@Override
	public void initializeFrom(ILaunchConfiguration configuration) {
		try {
			fProjText.setText(configuration.getAttribute(LocalApplicationLaunchDelegate.ATTR_PROJECT_NAME, ""));
			fProgText.setText(configuration.getAttribute(LocalApplicationLaunchDelegate.ATTR_PROGRAM, ""));
		} catch (CoreException e) {
			e.printStackTrace();
		}
	}

	@Override
	public void performApply(ILaunchConfigurationWorkingCopy configuration) {
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_PROJECT_NAME, fProjText.getText().trim());
		configuration.setAttribute(LocalApplicationLaunchDelegate.ATTR_PROGRAM, fProgText.getText().trim());
	}

	@Override
	public String getName() {
		return "Main";
	}

	@Override
	public Image getImage() {
		return super.getImage();
	}

	@Override
	public boolean isValid(ILaunchConfiguration launchConfig) {
		setErrorMessage(null);
		try {
			String program = launchConfig.getAttribute(LocalApplicationLaunchDelegate.ATTR_PROGRAM, "");
			if (program.isEmpty()) {
				setErrorMessage("Program path is required");
				return false;
			}
		} catch (CoreException e) {
			setErrorMessage(e.getMessage());
			return false;
		}
		return true;
	}
}
