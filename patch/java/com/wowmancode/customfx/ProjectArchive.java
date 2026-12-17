package com.wowmancode.customfx;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.Toast;
import com.alightcreative.app.motion.scene.serializer.SceneSerializerKt;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ProjectArchive {
    private static final int SAVE = 0x4a4e, LOAD = 0x4a4f;
    private static final AtomicBoolean busy = new AtomicBoolean();
    public static void menu(final Activity a) {
        new AlertDialog.Builder(a).setTitle("Projects • XML only, linked media excluded")
            .setItems(new String[]{"Import project XML", "Back up all projects", "Import all projects (skip existing IDs)"},
                (dialog, index) -> {
                    Intent picker = new Intent(index == 1 ? "android.intent.action.CREATE_DOCUMENT" : "android.intent.action.OPEN_DOCUMENT");
                    picker.addCategory("android.intent.category.OPENABLE");
                    picker.setType(index == 1 ? "application/zip" : "*/*");
                    if (index == 1) picker.putExtra(Intent.EXTRA_TITLE, "Projects.zip");
                    try { a.startActivityForResult(picker, SAVE - 1 + index); }
                    catch (ActivityNotFoundException ex) { toast(a, "No document picker available"); }
                }).show();
    }

    private static void toast(Activity a, String message) {
        Toast.makeText(a, message, Toast.LENGTH_LONG).show();
    }

    public static boolean result(Activity a, int request, int status, Intent data) {
        if (request != SAVE && request != LOAD) return false;
        if (status != Activity.RESULT_OK || data == null || data.getData() == null) return true;
        if (!busy.compareAndSet(false, true)) { toast(a, "Project transfer already in progress"); return true; }
        Uri uri = data.getData();
        toast(a, request == SAVE ? "Backing up projects…" : "Checking projects…");
        new Thread(() -> {
            try {
                File dir = i2.l.n(a);
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Project folder unavailable");
                String message;
                if (request == SAVE) {
                    message = ProjectsZip.save(dir, () -> a.getContentResolver().openOutputStream(uri, "wt"));
                } else {
                    try (InputStream stream = a.getContentResolver().openInputStream(uri)) {
                        message = ProjectsZip.load(dir, a.getCacheDir(), stream,
                            xml -> SceneSerializerKt.unserializeScene(xml, false) != null);
                    }
                }
                a.runOnUiThread(() -> {
                    toast(a, message);
                    if (request == LOAD && !a.isFinishing()) a.recreate();
                });
            } catch (Exception ex) {
                a.runOnUiThread(() -> toast(a, "Project transfer failed. " + ex.getMessage()));
            } finally { busy.set(false); }
        }, "Project archive").start();
        return true;
    }
}
