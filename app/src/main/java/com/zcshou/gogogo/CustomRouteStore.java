package com.zcshou.gogogo;

import android.content.Context;
import androidx.preference.PreferenceManager;
import com.zcshou.route.RoutePlan;

/** One current route; replacing it requires an explicit confirmation in the editor. */
final class CustomRouteStore {
    private static final String KEY = "custom_route_v1";
    static RoutePlan load(Context context) {
        try { return RoutePlan.decode(PreferenceManager.getDefaultSharedPreferences(context).getString(KEY, null)); }
        catch (IllegalArgumentException e) { return null; }
    }
    static boolean save(Context context, RoutePlan route) {
        return PreferenceManager.getDefaultSharedPreferences(context).edit().putString(KEY, route.encode()).commit();
    }
}
