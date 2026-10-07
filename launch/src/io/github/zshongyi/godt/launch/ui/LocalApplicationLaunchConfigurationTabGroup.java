package io.github.zshongyi.godt.launch.ui;

import org.eclipse.debug.ui.AbstractLaunchConfigurationTabGroup;
import org.eclipse.debug.ui.CommonTab;
import org.eclipse.debug.ui.EnvironmentTab;
import org.eclipse.debug.ui.ILaunchConfigurationDialog;
import org.eclipse.debug.ui.ILaunchConfigurationTab;

import io.github.zshongyi.godt.launch.ui.tabs.ArgumentsTab;
import io.github.zshongyi.godt.launch.ui.tabs.MainTab;

/**
 * Tab group for the Go application launch configuration.
 *
 * @author zshongyi
 */
public class LocalApplicationLaunchConfigurationTabGroup extends AbstractLaunchConfigurationTabGroup {

	@Override
	public void createTabs(ILaunchConfigurationDialog dialog, String mode) {
		setTabs(new ILaunchConfigurationTab[] {
				new MainTab(),
				new ArgumentsTab(),
				new EnvironmentTab(),
				new CommonTab()
		});
	}
}
