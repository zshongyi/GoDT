package io.github.zshongyi.godt.common.ui;

import org.eclipse.osgi.util.NLS;

public class Messages extends NLS {

	public static String openDeclarationLabel;
	public static String openReturnTypeLabel;
	public static String enableGodtDeclarationLabel;
	public static String goPathLabel;
	public static String goToolchainTitle;
	public static String goBinaryLabel;
	public static String goBinaryPathLabel;
	public static String goBinaryPathBrowse;
	public static String goBinaryDetectedLabel;
	public static String goVersionLabel;
	public static String goBinaryNotConfigured;
	public static String goBinaryInvalid;
	public static String envVarsSectionTitle;
	public static String envVarsFilterPlaceholder;
	public static String envVarNameColumn;
	public static String envVarDefaultColumn;
	public static String envVarCustomColumn;

	static {
		NLS.initializeMessages("io.github.zshongyi.godt.common.ui.messages", Messages.class); //$NON-NLS-1$
	}
}
