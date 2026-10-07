/**
 * 
 */
package io.github.zshongyi.godt.common.tooling;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

import org.apache.commons.lang3.StringUtils;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

import io.github.zshongyi.godt.common.preference.GoEnvPreferenceConstants;
import io.github.zshongyi.godt.common.preference.GoEnvPreferencePlugin;
import io.github.zshongyi.godt.common.ui.consoles.GoToolChainConsole;
import io.github.zshongyi.godt.common.utils.LogUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * @author zshongyi
 *
 */
public class GoToolChain {

	private static final ReentrantLock runningLock = new ReentrantLock(); // 执行状态锁
	private static final ReentrantLock preemptiveLock = new ReentrantLock(); // 抢占锁
	private static final BlockingQueue<GoCommandJob> jobQueue = new ArrayBlockingQueue<>(10);

	private static final ExecutorService outputRedirectExecutor = Executors.newCachedThreadPool();

	private static class GoCommandJob extends Job {
		private final IProject project;
		private final List<String> commands;

		private Process process;
		private boolean resultStatus = false;

		public GoCommandJob(IProject project, List<String> commands) {
			super("Go Command: " + String.join(" ", commands));
			this.project = project;
			this.commands = commands;
			this.setUser(true);
		}

		@Override
		protected void canceling() {
			if (process != null && process.isAlive()) {
				process.destroyForcibly();
			}
			super.canceling();
		}

		@Override
		protected IStatus run(IProgressMonitor monitor) {

			GoToolChainConsole.bindProject(project);

			commands.add(0, getGoBinary());
			ProcessBuilder builder = new ProcessBuilder(commands);
			builder.directory(project.getLocation().toFile());
			String commandString = StringUtils.join(commands, " ");

			monitor.beginTask("Waitting For: " + commandString, IProgressMonitor.UNKNOWN);
			runningLock.lock();
			try {

				GoToolChainConsole.stdout(String.format("[started] >>>>> %s <<<<<", commandString));
				monitor.beginTask(commandString, 10);

				process = builder.start();

				outputRedirectExecutor.submit(() -> {
					try (InputStreamReader reader = new InputStreamReader(process.getInputStream());
							BufferedReader bufferedReader = new BufferedReader(reader)) {
						String line;
						while ((line = bufferedReader.readLine()) != null && !monitor.isCanceled()) {
							GoToolChainConsole.stdout(line);
						}
					} catch (IOException e) {
						LogUtils.logError("Error reading process stdout output: ", e);
					}
				});

				outputRedirectExecutor.submit(() -> {
					try (InputStreamReader reader = new InputStreamReader(process.getErrorStream());
							BufferedReader bufferedReader = new BufferedReader(reader)) {
						String line;
						while ((line = bufferedReader.readLine()) != null && !monitor.isCanceled()) {
							GoToolChainConsole.stderr(line);
						}
					} catch (IOException e) {
						LogUtils.logError("Error reading process stderr output: ", e);
					}
				});

				// 等待进程结束或被取消
				while (!monitor.isCanceled() && process.isAlive()) {
					if (!process.waitFor(500, TimeUnit.MILLISECONDS)) {
						continue;
					}
					break;
				}

				if (monitor.isCanceled()) {
					GoToolChainConsole
							.stdout(String.format("[cancelled] >>>>> %s <<<<<", StringUtils.join(commands, " ")));
					return Status.CANCEL_STATUS;
				}

				GoToolChainConsole.stdout(String.format("[successed] >>>>> %s <<<<<", StringUtils.join(commands, " ")));
				resultStatus = true;
				return Status.OK_STATUS;

			} catch (IOException | InterruptedException e) {
				GoToolChainConsole.stderr(e.getMessage());
				LogUtils.logError("Execute Go Command" + commandString + "Failed:", e);
				return new Status(IStatus.ERROR, "GoToolChain", 2, e.getMessage(), null);
			} finally {
				runningLock.unlock();
				monitor.done();
			}
		}

		public boolean getResultStatus() {
			return resultStatus;
		}
	}

	public static String getGoBinary() {
		String goBinary = GoEnvPreferencePlugin.getPlugin().getPreferenceStore()
				.getString(GoEnvPreferenceConstants.GO_BINARY_PATH);
		if (goBinary.isBlank()) {
			goBinary = System.getProperty("os.name").toLowerCase().startsWith("win") ? "go.exe" : "go";
		}
		return goBinary;
	}

	/**
	 * Get all Go environment variables by executing 'go env -json'.
	 * @return Map of environment variable name to default value from go env
	 */
	public static Map<String, String> getAllGoEnvironmentVariables() {
		Map<String, String> result = new HashMap<>();
		try {
			String goBinary = getGoBinary();
			ProcessBuilder pb = new ProcessBuilder(goBinary, "env", "-json");
			pb.redirectErrorStream(false);
			Process process = pb.start();
			
			StringBuilder output = new StringBuilder();
			try (InputStreamReader reader = new InputStreamReader(process.getInputStream());
					BufferedReader bufferedReader = new BufferedReader(reader)) {
				String line;
				while ((line = bufferedReader.readLine()) != null) {
					output.append(line);
				}
			}
			
			int exitCode = process.waitFor();
			if (exitCode == 0) {
				String json = output.toString();
				// Parse JSON: {"KEY":"value",...}
				java.util.regex.Pattern pairPattern = java.util.regex.Pattern.compile(
						"\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
				java.util.regex.Matcher matcher = pairPattern.matcher(json);
				while (matcher.find()) {
					String key = unescapeJson(matcher.group(1));
					String value = unescapeJson(matcher.group(2));
					if (!key.isEmpty()) {
						result.put(key, value);
					}
				}
			}
		} catch (IOException | InterruptedException e) {
			LogUtils.logError("Failed to get Go environment variables: ", e);
		}
		return result;
	}


	/**
	 * Get all Delve debugger configurations by reading the config file.
	 * Config file location:
	 * - Windows: ~/.dlv/config.yml
	 * - Linux/macOS: ~/.config/dlv/config.yml (or $XDG_CONFIG_HOME/dlv/config.yml)
	 * @return Map of configuration name to default value
	 */
	public static Map<String, String> getAllDlvConfigurations() {
		Map<String, String> result = new HashMap<>();
		
		// Try to read config file
		String configPath = getDlvConfigPath();
		if (configPath != null) {
			java.io.File configFile = new java.io.File(configPath);
			if (configFile.exists() && configFile.canRead()) {
				try (BufferedReader reader = new BufferedReader(new java.io.FileReader(configFile))) {
					String line;
					while ((line = reader.readLine()) != null) {
						line = line.trim();
						// Skip comments and empty lines
						if (line.isEmpty() || line.startsWith("#")) {
							continue;
						}
						// Parse simple key: value pairs
						int colonIndex = line.indexOf(':');
						if (colonIndex > 0) {
							String key = line.substring(0, colonIndex).trim();
							String value = line.substring(colonIndex + 1).trim();
							// Remove inline comments
							int commentIndex = value.indexOf('#');
							if (commentIndex >= 0) {
								value = value.substring(0, commentIndex).trim();
							}
							if (!key.isEmpty()) {
								result.put(key, value);
							}
						}
					}
					return result;
				} catch (IOException e) {
					LogUtils.logError("Failed to read Delve config file: ", e);
				}
			}
		}
		
		// If config file doesn't exist or couldn't be read, return common defaults
		result.put("max-string-len", "64");
		result.put("max-array-values", "64");
		result.put("max-variable-recurse", "1");
		result.put("show-location-expr", "false");
		result.put("substitute-path", "[]");
		result.put("source-list-line-offset", "0");
		result.put("source-list-line-count", "10");
		result.put("debug-info-directories", "[]");
		
		return result;
	}

	/**
	 * Get the path to the Delve config file based on OS.
	 */
	private static String getDlvConfigPath() {
		String os = System.getProperty("os.name");
		String userHome = System.getProperty("user.home");
		
		if (os != null && os.toLowerCase().startsWith("win")) {
			// Windows: ~/.dlv/config.yml
			return userHome + java.io.File.separator + ".dlv" + java.io.File.separator + "config.yml";
		} else {
			// Linux/macOS: check XDG_CONFIG_HOME first, then ~/.config/dlv/config.yml
			String xdgConfig = System.getenv("XDG_CONFIG_HOME");
			if (xdgConfig != null && !xdgConfig.isEmpty()) {
				return xdgConfig + java.io.File.separator + "dlv" + java.io.File.separator + "config.yml";
			}
			return userHome + java.io.File.separator + ".config" + java.io.File.separator + "dlv" + java.io.File.separator + "config.yml";
		}
	}
	/**
	 * Get custom environment variables from preferences.
	 * @return Map of environment variable name to custom value
	 */
	public static Map<String, String> getEnvironmentVariables() {
		Map<String, String> result = new HashMap<>();
		String json = GoEnvPreferencePlugin.getPlugin().getPreferenceStore()
				.getString(GoEnvPreferenceConstants.GO_ENV_VARS);
		if (json == null || json.isEmpty() || json.equals("{}")) {
			return result;
		}
		// Quote-aware JSON parser: match "key":"value" pairs
		java.util.regex.Pattern pairPattern = java.util.regex.Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
		java.util.regex.Matcher matcher = pairPattern.matcher(json);
		while (matcher.find()) {
			String key = unescapeJson(matcher.group(1));
			String value = unescapeJson(matcher.group(2));
			if (!key.isEmpty()) {
				result.put(key, value);
			}
		}
		return result;
	}

	private static String unescapeJson(String s) {
		return s.replace("\\\"", "\"").replace("\\\\", "\\");
	}

	public static void asyncExecute(IProject project, String[] commands) {
		asyncExecute(project, new ArrayList<>(Arrays.asList(commands)));
	}

	public static void asyncExecute(IProject project, List<String> commands) {
		GoCommandJob job = new GoCommandJob(project, commands);

		if (!jobQueue.offer(job)) {
			Shell activeShell = Display.getDefault().getActiveShell();
			MessageDialog.openError(activeShell, "Error", "Exec Go Tool Job Failed:" + job.getName());
			return;
		}
		if (!runningLock.isLocked()) {
			new Thread(GoToolChain::processNextJob).start();
		}
	}

	public static boolean syncExecute(IProject project, String[] commands) {
		return syncExecute(project, new ArrayList<>(Arrays.asList(commands)));
	}

	public static boolean syncExecute(IProject project, List<String> commands) {
		GoCommandJob job = new GoCommandJob(project, commands);
		if (preemptiveLock.tryLock()) {

			ProgressMonitorDialog dialog = new ProgressMonitorDialog(Display.getDefault().getActiveShell());
			try {
				dialog.run(true, true, monitor -> {
					job.schedule();
					job.join();
				});
			} catch (InvocationTargetException | InterruptedException e) {
				e.printStackTrace();
			}
			preemptiveLock.unlock();
		} else {
			Shell activeShell = Display.getDefault().getActiveShell();
			MessageDialog.openError(activeShell, "Error", "Go Tool Job Failed: Too Busy");
		}

		new Thread(GoToolChain::processNextJob).start();
		return job.getResultStatus();
	}

	private static void processNextJob() {
		try {
			while (!jobQueue.isEmpty() && !preemptiveLock.isLocked()) {
				GoCommandJob job = jobQueue.poll();
				if (job != null) {
					job.schedule();
					try {
						job.join();
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt(); // 恢复中断状态
					}
				}
				if (jobQueue.isEmpty()) {
					break;
				}
			}
		} finally {

		}
	}
}
