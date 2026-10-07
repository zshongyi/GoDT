package io.github.zshongyi.godt.editor.preference;

/**
 * Constants for gopls preference keys.
 * 
 * @author zshongyi
 */
public class GoplsPreferenceConstants {

	/** Path to gopls binary */
	public static final String GOPLS_PATH = "GoplsPath";
	
	/** Whether to add Go binary path to PATH before running gopls */
	public static final String GODT_ADDGOPATH = "AddGoPath";
	
	/** Format source on save */
	public static final String FORMAT_ON_SAVE = "FormatOnSave";
	
	/** Configuration mode: "simple" or "advanced" */
	public static final String GOPLS_CONFIG_MODE = "GoplsConfigMode";
	
	/** Raw command line arguments for gopls (used in advanced mode) */
	public static final String GOPLS_COMMAND_ARGS = "GoplsCommandArgs";
	
	/** gopls settings as JSON (ui.semanticTokens, formatting.gofumpt, etc.) */
	public static final String GOPLS_SETTINGS = "GoplsSettings";
	
	// Simple mode flags
	/** Enable verbose logging (-vv flag) */
	public static final String GOPLS_VERBOSE = "GoplsVerbose";
	
	/** Enable logfile (-logfile flag) */
	public static final String GOPLS_LOGFILE = "GoplsLogfile";
	
	/** Whether logfile parameter is enabled */
	public static final String GOPLS_LOGFILE_ENABLED = "GoplsLogfileEnabled";
	
	/** Enable RPC trace (-rpc.trace flag) */
	public static final String GOPLS_RPC_TRACE = "GoplsRpcTrace";
	
	/** Enable debug address (-debug flag) */
	public static final String GOPLS_DEBUG_ADDR = "GoplsDebugAddr";
	
	/** Whether debug address parameter is enabled */
	public static final String GOPLS_DEBUG_ADDR_ENABLED = "GoplsDebugAddrEnabled";
	
	/** Enable panic timeout (-panic-timeout flag) */
	public static final String GOPLS_PANIC_TIMEOUT = "GoplsPanicTimeout";
	
	/** Whether panic timeout parameter is enabled */
	public static final String GOPLS_PANIC_TIMEOUT_ENABLED = "GoplsPanicTimeoutEnabled";
	
	// Configuration mode values
	public static final String MODE_SIMPLE = "simple";
	public static final String MODE_ADVANCED = "advanced";
}
