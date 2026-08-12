package spicy.tech.plotter;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

public class FullScreenManager {
    private final Activity activity;
    private final ViewGroup rootLayout;
    private final View targetView;
    private boolean isFullscreen = false;
    private ViewGroup.LayoutParams originalParams;
    private int originalIndex;

    public FullScreenManager(Activity activity, ViewGroup rootLayout, View targetView) {
        this.activity = activity;
        this.rootLayout = rootLayout;
        this.targetView = targetView;
    }

    public void toggleFullScreen() {
        isFullscreen = !isFullscreen;

        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView().findViewById(android.R.id.content);

        if (isFullscreen) {
            originalParams = targetView.getLayoutParams();
            originalIndex = rootLayout.indexOfChild(targetView);

            rootLayout.removeView(targetView);

            ViewGroup.LayoutParams fullscreenParams = new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            decor.addView(targetView, fullscreenParams);

            hideSystemUI();
        } else {
            decor.removeView(targetView);
            rootLayout.addView(targetView, originalIndex, originalParams);

            showSystemUI();
        }
    }

    private void hideSystemUI() {
        activity.getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }

    private void showSystemUI() {
        activity.getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }
}
