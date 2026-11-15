package com.zcshou.gogogo;
import android.view.View;
import android.view.ViewGroup;
import com.baidu.mapapi.map.MapView;
/** Reserve space for the footer so the map logo and scale remain visible. */
final class MapWorkspace {
    static void reserveFooter(MapView map, View footer) {
        Runnable layout = () -> {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) map.getLayoutParams();
            int gap = ((ViewGroup.MarginLayoutParams) footer.getLayoutParams()).bottomMargin;
            int reserved = footer.getHeight() + gap;
            if (params.bottomMargin != reserved) {
                params.bottomMargin = reserved; map.setLayoutParams(params);
            }
        };
        footer.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> layout.run());
        footer.post(layout);
    }
}
