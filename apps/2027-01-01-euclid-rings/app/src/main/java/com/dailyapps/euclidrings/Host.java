package com.dailyapps.euclidrings;

interface Host {
    Project project();
    int selected();
    float phase();
    void tapStep(int ring, int step);
    void selectRing(int ring);
}
