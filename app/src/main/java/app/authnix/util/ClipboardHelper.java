package app.authnix.util;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;

/**
 * Copies OTP codes safely with EXTRA_IS_SENSITIVE (API 33+) and scheduled auto-clear.
 */
public final class ClipboardHelper {
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private static Runnable pendingClear;

    private ClipboardHelper() {
    }

    public static void copyOtpCode(Context context, String label, String rawCode, int clearAfterSeconds) {
        ClipboardManager manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null) return;

        ClipData clip = ClipData.newPlainText(label == null ? "OTP Code" : label, rawCode);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            clip.getDescription().setExtras(extras);
        }
        manager.setPrimaryClip(clip);

        if (pendingClear != null) {
            HANDLER.removeCallbacks(pendingClear);
            pendingClear = null;
        }

        if (clearAfterSeconds > 0) {
            final Context appContext = context.getApplicationContext();
            final String copiedCode = rawCode;
            pendingClear = () -> clearIfMatches(appContext, copiedCode);
            HANDLER.postDelayed(pendingClear, clearAfterSeconds * 1000L);
        }
    }

    private static void clearIfMatches(Context context, String expectedCode) {
        try {
            ClipboardManager manager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager == null || !manager.hasPrimaryClip()) return;
            ClipData clip = manager.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0) {
                CharSequence text = clip.getItemAt(0).getText();
                if (text != null && expectedCode.contentEquals(text)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        manager.clearPrimaryClip();
                    } else {
                        manager.setPrimaryClip(ClipData.newPlainText("", ""));
                    }
                }
            }
        } catch (Exception ignored) {
            // Best-effort clipboard clearing
        }
    }
}
