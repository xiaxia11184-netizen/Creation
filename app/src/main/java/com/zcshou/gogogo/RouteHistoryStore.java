package com.zcshou.gogogo;

import android.content.Context;
import androidx.preference.PreferenceManager;
import com.zcshou.route.RoutePlan;
import com.zcshou.route.RoutePoint;
import org.json.JSONArray;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.List;

/** Most recently played paths, persisted without expanding repeated laps. */
public final class RouteHistoryStore {
    private static final String KEY = "played_route_history_v1";
    public static List<RoutePlan> load(Context context) {
        List<RoutePlan> routes = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(PreferenceManager.getDefaultSharedPreferences(context).getString(KEY, "[]"));
            for (int i = 0; i < array.length() && routes.size() < 10; i++) {
                try { routes.add(RoutePlan.decode(array.getString(i))); }
                catch (IllegalArgumentException | JSONException ignored) { }
            }
        } catch (JSONException ignored) { }
        return routes;
    }
    public static void record(Context context, RoutePlan plan) {
        List<RoutePlan> routes = load(context);
        routes.removeIf(old -> samePath(old, plan));
        routes.add(0, plan);
        JSONArray array = new JSONArray();
        for (int i = 0; i < Math.min(10, routes.size()); i++) array.put(routes.get(i).encode());
        PreferenceManager.getDefaultSharedPreferences(context).edit().putString(KEY, array.toString()).apply();
    }
    private static boolean samePath(RoutePlan a, RoutePlan b) {
        if (a.points.size() != b.points.size()) return false;
        for (int i = 0; i < a.points.size(); i++) {
            RoutePoint x = a.points.get(i), y = b.points.get(i);
            if (Double.compare(x.latitude, y.latitude) != 0 || Double.compare(x.longitude, y.longitude) != 0
                    || Double.compare(x.altitude, y.altitude) != 0) return false;
        }
        return true;
    }
}
