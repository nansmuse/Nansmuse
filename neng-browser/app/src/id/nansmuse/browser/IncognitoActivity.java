package id.nansmuse.browser;

/** Mode incognito — proses :incognito, data dihapus pas kaluar. */
public class IncognitoActivity extends BrowserActivity {
    @Override protected int slot() { return 9; }
    @Override protected boolean incognito() { return true; }
}
