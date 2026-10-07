package io.github.zshongyi.godt.launch;

import java.io.File;
import java.util.Arrays;
import java.util.Map;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.debug.core.DebugPlugin;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.model.LaunchConfigurationDelegate;

/**
 * Launch delegate for running Go applications locally.
 *
 * @author zshongyi
 */
public class LocalApplicationLaunchDelegate extends LaunchConfigurationDelegate {

	public static final String ATTR_PROGRAM = "program";
	public static final String ATTR_WORKING_DIRECTORY = "workingDirectory";
	public static final String ATTR_ARGUMENTS = "arguments";
	public static final String ATTR_PROJECT_NAME = "projectName";

	@Override
	public void launch(ILaunchConfiguration configuration, String mode, ILaunch launch, IProgressMonitor monitor)
			throws CoreException {

		String program = configuration.getAttribute(ATTR_PROGRAM, "");
		String workingDir = configuration.getAttribute(ATTR_WORKING_DIRECTORY, "");
		String arguments = configuration.getAttribute(ATTR_ARGUMENTS, "");
		String projectName = configuration.getAttribute(ATTR_PROJECT_NAME, "");

		if (program.isEmpty()) {
			throw new CoreException(new Status(IStatus.ERROR, "io.github.zshongyi.godt.launch",
					"Program path is not specified."));
		}

		// Resolve working directory
		File workDir = null;
		if (!workingDir.isEmpty()) {
			workDir = new File(workingDir);
			if (!workDir.isDirectory()) {
				throw new CoreException(new Status(IStatus.ERROR, "io.github.zshongyi.godt.launch",
						"Working directory does not exist: " + workingDir));
			}
		} else if (!projectName.isEmpty()) {
			IProject project = ResourcesPlugin.getWorkspace().getRoot().getProject(projectName);
			if (project.exists() && project.isOpen()) {
				workDir = project.getLocation().toFile();
			}
		}

		// Build command: go run <program> [arguments]
		String goBinary = getGoBinary();
		java.util.List<String> command = new java.util.ArrayList<>();
		command.add(goBinary);
		command.add("run");
		command.add(program);

		if (!arguments.isEmpty()) {
			command.addAll(Arrays.asList(arguments.split("\\s+")));
		}

		try {
			ProcessBuilder pb = new ProcessBuilder(command);
			if (workDir != null) {
				pb.directory(workDir);
			}

			// Set environment variables from launch configuration
			String[] envArray = DebugPlugin.getDefault().getLaunchManager()
					.getEnvironment(launch.getLaunchConfiguration());
			if (envArray != null) {
				for (String envEntry : envArray) {
					int idx = envEntry.indexOf('=');
					if (idx > 0) {
						pb.environment().put(envEntry.substring(0, idx), envEntry.substring(idx + 1));
					}
				}
			}

			Process process = pb.start();
			String processLabel = "Go: " + program;
			DebugPlugin.newProcess(launch, process, processLabel);
		} catch (Exception e) {
			throw new CoreException(new Status(IStatus.ERROR, "io.github.zshongyi.godt.launch",
					"Failed to launch Go application: " + e.getMessage(), e));
		}
	}

	private String getGoBinary() {
		String goBinary = io.github.zshongyi.godt.common.preference.GoEnvPreferencePlugin.getPlugin()
				.getPreferenceStore()
				.getString(io.github.zshongyi.godt.common.preference.GoEnvPreferenceConstants.GO_BINARY_PATH);
		if (goBinary == null || goBinary.isBlank()) {
			goBinary = System.getProperty("os.name").toLowerCase().startsWith("win") ? "go.exe" : "go";
		}
		return goBinary;
	}
}
