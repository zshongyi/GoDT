package io.github.zshongyi.godt.editor.preference;

import org.eclipse.ui.plugin.AbstractUIPlugin;
import org.osgi.framework.BundleContext;

/**
 * Plugin activator for Gopls preferences.
 * 
 * @author zshongyi
 */
public class GoplsPreferencePlugin extends AbstractUIPlugin {

	private static GoplsPreferencePlugin plugin;

	public static GoplsPreferencePlugin getPlugin() {
		if (plugin == null) {
			plugin = new GoplsPreferencePlugin();
		}
		return plugin;
	}

	@Override
	public void start(BundleContext context) throws Exception {
		super.start(context);
		plugin = this;
	}

	@Override
	public void stop(BundleContext context) throws Exception {
		plugin = null;
		super.stop(context);
	}
}
