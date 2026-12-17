package com.dailyapps.laserbounce;

import android.app.Activity;
import android.os.Bundle;

public class MainActivity extends Activity {
    private GameView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        view = new GameView(this);
        setContentView(view);
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.resume();
    }

    @Override
    protected void onPause() {
        view.pause();
        super.onPause();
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
