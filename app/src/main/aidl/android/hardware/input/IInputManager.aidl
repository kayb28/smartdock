package android.hardware.input;

import android.view.InputEvent;

// F10 trackpad (package 4 of 4): input injection through the existing
// Shizuku bridge. Compile-time declaration only — at runtime
// IInputManager$Stub.asInterface resolves against the real framework
// class (parent delegation), exactly like IActivityManager in this
// repo, so transaction codes are the framework's own. The wrapper
// probes the call and degrades honestly when the system refuses it.
interface IInputManager {

    boolean injectInputEvent(in InputEvent event, int mode);
}
