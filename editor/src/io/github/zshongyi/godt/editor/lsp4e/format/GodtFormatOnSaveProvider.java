package io.github.zshongyi.godt.editor.lsp4e.format;

import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.lsp4e.format.IFormatRegionsProvider;
import org.osgi.service.component.annotations.Component;

import io.github.zshongyi.godt.editor.preference.GoplsPreferenceConstants;
import io.github.zshongyi.godt.editor.preference.GoplsPreferencePlugin;

/**
 * Format-on-save provider for Go source files.
 * This OSGi component is automatically discovered by LSP4E and triggers
 * formatting when a Go file is saved.
 * 
 * @author zshongyi
 */
@Component(property = { "service.ranking:Integer=100" })
public class GodtFormatOnSaveProvider implements IFormatRegionsProvider {

	@Override
	public IRegion[] getFormattingRegions(IDocument document) {
		// Check if format-on-save is enabled in preferences
		IPreferenceStore store = GoplsPreferencePlugin.getPlugin().getPreferenceStore();
		boolean formatOnSave = store.getBoolean(GoplsPreferenceConstants.FORMAT_ON_SAVE);
		
		if (!formatOnSave) {
			return null; // Don't format
		}
		
		// Return null to format the entire document
		// Alternatively, could return specific regions for partial formatting
		return null;
	}
}
