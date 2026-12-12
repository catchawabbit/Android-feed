// The launcher-overlay interface used by Launcher3-based launchers (Lawnchair, Neo Launcher)
// to talk to the left-swipe feed. The method order defines the transaction codes and
// must not change.
package com.google.android.libraries.launcherclient;

import android.os.Bundle;
import android.view.WindowManager.LayoutParams;
import com.google.android.libraries.launcherclient.ILauncherOverlayCallback;

interface ILauncherOverlay {
    oneway void startScroll();
    oneway void onScroll(float progress);
    oneway void endScroll();
    oneway void windowAttached(in LayoutParams attrs, ILauncherOverlayCallback callbacks, int options);
    oneway void windowDetached(boolean isChangingConfigurations);
    oneway void closeOverlay(int options);
    oneway void onPause();
    oneway void onResume();
    oneway void openOverlay(int options);
    oneway void requestVoiceDetection(boolean start);
    String getVoiceSearchLanguage();
    boolean isVoiceDetectionRunning();
    boolean hasOverlayContent();
    oneway void windowAttached2(in Bundle bundle, ILauncherOverlayCallback callbacks);
    oneway void unusedMethod();
    oneway void setActivityState(int activityState);
    boolean startSearch(in byte[] data, in Bundle bundle);
}
