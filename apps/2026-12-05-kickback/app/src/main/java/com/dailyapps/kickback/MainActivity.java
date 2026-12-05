package com.dailyapps.kickback;

import android.app.Activity;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;

public class MainActivity extends Activity {
    private GameView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        view = new GameView(this);
        setContentView(view);
    }

    @Override
    public void onBackPressed() {
        if (!view.onBack()) super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        view.release();
        super.onDestroy();
    }
}
