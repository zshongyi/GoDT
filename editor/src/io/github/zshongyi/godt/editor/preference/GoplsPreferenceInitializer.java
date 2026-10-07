package io.github.zshongyi.godt.editor.preference;

import org.eclipse.core.runtime.preferences.AbstractPreferenceInitializer;
import org.eclipse.jface.preference.IPreferenceStore;

/**
 * Initializes default preference values for the GoDT editor plugin.
 * 
 * @author zshongyi
 */
public class GoplsPreferenceInitializer extends AbstractPreferenceInitializer {

	@Override
	public void initializeDefaultPreferences() {
		IPreferenceStore store = GoplsPreferencePlugin.getPlugin().getPreferenceStore();
		store.setDefault(GoplsPreferenceConstants.FORMAT_ON_SAVE, true);
		store.setDefault(GoplsPreferenceConstants.GODT_ADDGOPATH, true);
		store.setDefault(GoplsPreferenceConstants.GOPLS_CONFIG_MODE, GoplsPreferenceConstants.MODE_SIMPLE);
		store.setDefault(GoplsPreferenceConstants.GOPLS_VERBOSE, false);
		store.setDefault(GoplsPreferenceConstants.GOPLS_RPC_TRACE, false);
		store.setDefault(GoplsPreferenceConstants.GOPLS_LOGFILE, "");
		store.setDefault(GoplsPreferenceConstants.GOPLS_DEBUG_ADDR, "");
		store.setDefault(GoplsPreferenceConstants.GOPLS_PANIC_TIMEOUT, "");
		store.setDefault(GoplsPreferenceConstants.GOPLS_COMMAND_ARGS, "");
		store.setDefault(GoplsPreferenceConstants.GOPLS_SETTINGS, "");
	}
}
