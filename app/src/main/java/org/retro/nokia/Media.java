package org.retro.nokia;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.webkit.MimeTypeMap;

import org.json.JSONArray;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Gallery folders are views of user-selected documents, bundled files and voice clips. */
final class Media {
    private static final String LIBRARY = "media.documents";
    private static final String AUDIO = "audio/", IMAGE = "image/", VIDEO = "video/";
    final Ui ui;
    final Handler main = new Handler(Looper.getMainLooper());
    private ExecutorService worker;
    private NokiaMediaPanel active;
    private int selection;

    Media(Ui ui) { this.ui = ui; }

    static final class Entry {
        final Uri uri;
        final String name, type;

        Entry(Uri uri, String name, String type) {
            this.uri = uri;
            this.name = name;
            this.type = type;
        }

        String asset() {
            String path = uri.getPath();
            return "file".equals(uri.getScheme()) && path != null && path.startsWith("/android_asset/")
                    ? path.substring("/android_asset/".length()) : null;
        }

        String title() {
            int dot = name.lastIndexOf('.');
            return (dot > 0 ? name.substring(0, dot) : name).replace('_', ' ');
        }
    }

    void gallery() {
        ui.menu("Gallery", () -> {
            ui.item("Images", () -> documents("Images", IMAGE));
            ui.item("Video clips", () -> documents("Video clips", VIDEO));
            ui.item("Music files", () -> documents("Music files", AUDIO));
            ui.item("Tones", this::tones);
            ui.item("Graphics", "Wallpapers, clip art and frames", this::pictures);
            ui.item("Recordings", this::recordings);
            ui.item("My files", "Browse phone and cloud storage", () -> documents("My files", ""));
            ui.soft("Browse", () -> pick(""), "Open");
        });
    }

    void media() {
        ui.menu("Media", () -> {
            ui.item("Camera", this::camera);
            ui.item("Video", () -> capture(MediaStore.INTENT_ACTION_VIDEO_CAMERA));
            ui.item("Music player", this::player);
            ui.item("Radio", this::radio);
            ui.item("Voice recorder", this::recorder);
        });
    }

    void camera() { capture(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA); }

    private void capture(String action) {
        ui.launch(new Intent(action));
    }

    void radio() {
        ui.menu("Radio", () -> {
            ui.icon("art/320.png", "FM radio", "Open phone radio", () -> {
                for (String id : new String[]{"com.android.fmradio", "com.sec.android.app.fm",
                        "com.miui.fm", "com.motorola.fmplayer", "com.hmdglobal.app.fmradio"}) {
                    Intent app = ui.activity().getPackageManager().getLaunchIntentForPackage(id);
                    if (app != null) {
                        ui.launch(app);
                        return;
                    }
                }
                ui.launch(new Intent("android.intent.action.FM"));
            });
            ui.icon("art/354.png", "Internet radio", "Open station website", () ->
                    ui.edit("Station address", ui.prefs().getString("media.station", "https://"),
                            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, value -> {
                                Uri uri = Uri.parse(value.trim());
                                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                                        || uri.getHost().isEmpty()) {
                                    ui.note("Enter an HTTPS address");
                                    return;
                                }
                                ui.prefs().edit().putString("media.station", uri.toString()).apply();
                                ui.launch(new Intent(Intent.ACTION_VIEW, uri));
                            }));
        });
    }

    void player() {
        ui.menu("Music player", () -> {
            List<Entry> songs = library(AUDIO);
            if (!songs.isEmpty()) ui.icon("art/312.png", "Play all", "", () -> open(songs, 0));
            ui.icon("art/344.png", "All songs", count(songs), () -> documents("All songs", AUDIO));
            ui.item("Tones", this::tones);
            ui.item("Recordings", this::recordings);
            ui.icon("art/250.png", "Add music", "", () -> pick(AUDIO));
            ui.soft("Add", () -> pick(AUDIO), "Select");
        });
    }

    void recorder() {
        ui.menu("Voice recorder", () -> {
            ui.icon("art/337.png", "Record", "", this::record);
            ui.item("Recordings", this::recordings);
        });
    }

    private void record() {
        ui.permit(Manifest.permission.RECORD_AUDIO, () -> show(new NokiaMediaRecorder(this, recordingDir())));
    }

    private File recordingDir() { return new File(ui.activity().getFilesDir(), "recordings"); }

    private void recordings() {
        ui.menu("Recordings", () -> {
            File[] files = recordingDir().listFiles((dir, name) -> name.endsWith(".m4a"));
            List<Entry> clips = new ArrayList<>();
            if (files != null) {
                Arrays.sort(files, Comparator.comparing(File::getName).reversed());
                for (File file : files) clips.add(new Entry(Uri.fromFile(file), file.getName(), "audio/mp4"));
            }
            if (clips.isEmpty()) {
                ui.icon("art/337.png", "Record new clip", "No recordings", this::record);
                ui.soft("", null, "Record");
            } else {
                rows(clips);
                ui.soft("Delete", () -> remove(clips, true), "Play");
            }
        });
    }

    private void tones() { assets("Tones", bundled("tones", AUDIO), AUDIO); }

    private void pictures() {
        List<Entry> wallpapers = new ArrayList<>(), clips = new ArrayList<>(), frames = new ArrayList<>();
        for (Entry item : bundled("pictures", IMAGE)) {
            String name = item.name.toLowerCase(Locale.ROOT);
            if (name.startsWith("clip-art")) clips.add(item);
            else if (name.startsWith("frame")) frames.add(item);
            else wallpapers.add(item);
        }
        ui.menu("Graphics", () -> {
            pictureFolder("Wallpapers", wallpapers);
            pictureFolder("Clip art", clips);
            pictureFolder("Frames", frames);
            ui.icon("art/250.png", "Browse images", "", () -> pick(IMAGE));
        });
    }

    private void pictureFolder(String title, List<Entry> items) {
        if (!items.isEmpty())
            ui.icon(items.get(0).asset(), title, count(items), () -> assets(title, items, IMAGE));
    }

    private List<Entry> bundled(String dir, String type) {
        List<Entry> items = new ArrayList<>();
        try {
            String[] names = ui.activity().getAssets().list(dir);
            if (names != null) {
                Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);
                for (String name : names) {
                    Uri uri = Uri.parse("file:///android_asset/" + dir + "/").buildUpon()
                            .appendPath(name).build();
                    items.add(new Entry(uri, name, type + "*"));
                }
            }
        } catch (IOException ignored) { }
        return items;
    }

    private void assets(String title, List<Entry> items, String type) {
        ui.menu(title, () -> {
            if (items.isEmpty()) ui.icon("art/250.png", "Browse files", "", () -> pick(type));
            else {
                rows(items);
                ui.soft("Browse", () -> pick(type), IMAGE.equals(type) ? "View" : "Play");
            }
        });
    }

    private static String count(List<Entry> files) {
        return files.size() + (files.size() == 1 ? " file" : " files");
    }

    private void documents(String title, String type) {
        ui.menu(title, () -> {
            List<Entry> items = library(type);
            ui.icon("art/250.png", "Browse files", "", () -> pick(type));
            rows(items);
            if (items.isEmpty()) ui.soft("", null, "Open");
            else ui.soft("Remove", () -> remove(items, false), "Open");
        });
    }

    private void rows(List<Entry> items) {
        for (int i = 0; i < items.size(); i++) {
            int index = i;
            Entry entry = items.get(index);
            boolean thumbnail = entry.asset() != null && entry.type.startsWith(IMAGE);
            String icon = thumbnail ? entry.asset() : entry.type.startsWith(AUDIO) ? "art/248.png"
                    : entry.type.startsWith(VIDEO) ? "art/435.png" : entry.type.startsWith(IMAGE) ? "art/342.png" : null;
            ui.icon(icon, thumbnail ? entry.title() : entry.name, "", () -> open(items, index));
        }
    }

    private void remove(List<Entry> files, boolean recording) {
        ui.menu(recording ? "Delete recording" : "Remove from list", () -> {
            for (Entry file : files) {
                String question = recording ? "Delete " + file.name + "?" : "Remove " + file.name + " from Gallery?";
                ui.item(file.name, () -> ui.confirm(question, () -> {
                    if (recording) {
                        if (!new File(file.uri.getPath()).delete()) {
                            ui.note("Could not delete recording");
                            return;
                        }
                    } else {
                        List<Entry> all = library("");
                        all.removeIf(entry -> file.uri.equals(entry.uri));
                        save(all);
                        // The wallpaper or another launcher feature may still use the same read grant.
                    }
                    ui.back();
                    ui.note(recording ? "Deleted" : "Removed from list");
                }));
            }
        });
    }

    private List<Entry> library(String type) {
        List<Entry> items = new ArrayList<>();
        try {
            JSONArray data = new JSONArray(ui.prefs().getString(LIBRARY, "[]"));
            for (int i = 0; i < data.length(); i++) {
                JSONArray row = data.optJSONArray(i);
                if (row == null || row.length() != 3 || !row.optString(2).startsWith(type)) continue;
                Uri uri = Uri.parse(row.optString(0));
                if ("content".equals(uri.getScheme()))
                    items.add(new Entry(uri, row.optString(1), row.optString(2)));
            }
        } catch (org.json.JSONException ignored) { }
        return items;
    }

    private void save(List<Entry> items) {
        JSONArray data = new JSONArray();
        for (Entry item : items)
            data.put(new JSONArray().put(item.uri.toString()).put(item.name).put(item.type));
        ui.prefs().edit().putString(LIBRARY, data.toString()).apply();
    }

    private void pick(String type) {
        ui.pick(type.isEmpty() ? "*/*" : type + "*", uri -> {
            if (uri == null || !"content".equals(uri.getScheme())) return;
            int token = ++selection;
            ContentResolver resolver = ui.activity().getContentResolver();
            background(() -> {
                boolean retained = false;
                try {
                    resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    retained = true;
                } catch (SecurityException | IllegalArgumentException ignored) { }
                String name = null;
                String mime = null;
                try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME},
                        null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
                } catch (RuntimeException ignored) { }
                try { mime = resolver.getType(uri); } catch (RuntimeException ignored) { }
                if (name == null || name.isEmpty()) name = "File";
                if (mime == null || mime.equals("application/octet-stream")) {
                    String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
                    mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
                }
                Entry item = new Entry(uri, name, mime == null ? (type.isEmpty() ? "*/*" : type + "*") : mime);
                boolean persist = retained;
                main.post(() -> {
                    if (token != selection || ui.activity().isFinishing() || ui.activity().isDestroyed()) return;
                    List<Entry> all = library("");
                    all.removeIf(existing -> existing.uri.equals(uri));
                    all.add(0, item);
                    if (persist) save(all);
                    ui.refresh();
                    open(all, 0);
                    if (!persist) ui.note("Temporary file access");
                });
            });
        });
    }

    private void open(List<Entry> items, int index) {
        Entry chosen = items.get(index);
        String type = chosen.type.startsWith(AUDIO) ? AUDIO : chosen.type.startsWith(IMAGE) ? IMAGE : null;
        if (type == null) {
            ui.launch(new Intent(Intent.ACTION_VIEW).setDataAndType(chosen.uri, chosen.type)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            return;
        }
        List<Entry> queue = new ArrayList<>();
        for (Entry entry : items) if (entry.type.startsWith(type)) queue.add(entry);
        int start = queue.indexOf(chosen);
        show(AUDIO.equals(type) ? new NokiaMediaPlayer(this, queue, start)
                : new NokiaMediaViewer(this, queue, start));
    }

    void background(Runnable task) {
        if (worker == null || worker.isShutdown()) worker = Executors.newSingleThreadExecutor();
        worker.execute(task);
    }

    private void show(NokiaMediaPanel panel) {
        selection++;
        if (active != null) active.close();
        active = panel;
        ui.panel(panel);
        panel.start();
    }

    void closed(NokiaMediaPanel panel) {
        if (active == panel) active = null;
    }

    void close() {
        selection++;
        if (active != null) active.close();
        if (worker != null) worker.shutdownNow();
    }
}
