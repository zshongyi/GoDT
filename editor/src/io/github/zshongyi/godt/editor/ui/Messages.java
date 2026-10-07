package io.github.zshongyi.godt.editor.ui;

import org.eclipse.osgi.util.NLS;

public class Messages extends NLS {

	public static String openDeclarationLabel;
	public static String openReturnTypeLabel;
	public static String goplsPathLabel;
	public static String addGoPathBeforeRunGopls;
	public static String formatOnSaveLabel;
	
	// Gopls preference page
	public static String goplsBinaryLabel;
	public static String goplsBinaryPathLabel;
	public static String goplsBinaryPathBrowse;
	public static String goplsVersionLabel;
	public static String goplsBinaryNotConfigured;
	public static String goplsBinaryInvalid;
	public static String goplsDownloadButton;
	public static String goplsUpdateButton;
	public static String goplsDownloadTitle;
	public static String goplsDownloadInProgress;
	public static String goplsDownloadSuccess;
	public static String goplsDownloadFailed;
	
	public static String goplsStartupArgsLabel;
	public static String goplsConfigModeLabel;
	public static String goplsConfigModeSimple;
	public static String goplsConfigModeAdvanced;
	public static String goplsAdvancedArgsLabel;
	public static String goplsAdvancedArgsTooltip;
	public static String goplsAdvancedOptionsLabel;
	
	public static String goplsVerboseLabel;
	public static String goplsVerboseTooltip;
	public static String goplsLogfileLabel;
	public static String goplsLogfileTooltip;
	public static String goplsRpcTraceLabel;
	public static String goplsRpcTraceTooltip;
	public static String goplsDebugAddrLabel;
	public static String goplsDebugAddrTooltip;
	public static String goplsPanicTimeoutLabel;
	public static String goplsPanicTimeoutTooltip;
	
	public static String goplsSettingsLabel;
	public static String goplsSettingsTooltip;

	static {
		NLS.initializeMessages("io.github.zshongyi.godt.editor.ui.messages", Messages.class); //$NON-NLS-1$
	}
}
