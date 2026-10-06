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
		store.setDefault(GoplsPreferenceConstants.GODT_DECLARATION, true);
		store.setDefault(GoplsPreferenceConstants.GODT_ADDGOPATH, true);
	}
}
