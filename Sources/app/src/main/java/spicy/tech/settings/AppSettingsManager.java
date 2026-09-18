package spicy.tech.settings;

import android.content.Context;
import android.content.SharedPreferences;

public class AppSettingsManager {
    private static final String PREF_NAME = "spicy_app_settings";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_PASSWORD = "user_password";

    private final Context context;
    private final SharedPreferences preferences;

    public AppSettingsManager(Context context) {
        this.context = context.getApplicationContext();
        this.preferences = this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public String getAppHeaderTitle() {
        try {
            String appLabel = context.getApplicationInfo().loadLabel(context.getPackageManager()).toString();
            String packageName = context.getPackageName();
            return appLabel + " (" + packageName + ")";
        } catch (Exception e) {
            return "SpicyFit (" + context.getPackageName() + ")";
        }
    }

    public void saveUserCredentials(String username, String password) {
        preferences.edit()
                .putString(KEY_USER_NAME, username)
                .putString(KEY_USER_PASSWORD, password)
                .apply();
    }

    public String getUserName() {
        return preferences.getString(KEY_USER_NAME, "");
    }

    public String getUserPassword() {
        return preferences.getString(KEY_USER_PASSWORD, "");
    }
}
