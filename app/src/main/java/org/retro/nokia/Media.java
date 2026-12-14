package org.retro.nokia;

import android.Manifest;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.FileInputStream;
import java.io.OutputStream;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.webkit.MimeTypeMap;

import org.json.JSONArray;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Gallery folders are views of user-selected documents, bundled files and voice clips. */
final class Media {
    private static final String LIBRARY = "media.documents";
    private static final String AUDIO = "audio/", IMAGE = "image/", VIDEO = "video/";
    final Ui ui;
    final Handler main = new Handler(Looper.getMainLooper());
    private final IntSupplier selected;
    private final Runnable themes;
    private final Map<Uri, Long> sizes = new HashMap<>();
    private final ExecutorService metadata = Executors.newSingleThreadExecutor();
    private boolean checkingSizes;
    private ExecutorService worker;
    private NokiaMediaPanel active;
    private int selection;

    Media(Ui ui, IntSupplier selected, Runnable themes) {
        this.ui = ui;
        this.selected = selected;
        this.themes = themes;
    }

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

        // The build packages predefmusic and predeftones in the same asset directory.
        boolean bundledSong() {
            return asset() != null && (name.equals("Com voc.aac") || name.equals("O sol.aac")
                    || name.equals("Tropical.aac"));
        }
    }

    void gallery() {
        refreshSizes();
        ui.menu("Gallery", () -> {
            List<Entry> files = library("");
            // RM-362 EJ 03.50 reports allocated space, including the small download bookmarks.
            Folder[] folders = {
                new Folder("Images", () -> folderSize(library(IMAGE), IMAGE, 0),
                        () -> count(library(IMAGE)), () -> documents("Images", IMAGE)),
                new Folder("Video clips", () -> folderSize(library(VIDEO), VIDEO, 1),
                        () -> count(library(VIDEO)), () -> documents("Video clips", VIDEO)),
                new Folder("Music files", () -> folderSize(files, AUDIO, 420),
                        () -> count(songs()), () -> documents("Music files", AUDIO)),
                new Folder("Themes", () -> "1.1 MB",
                        () -> "Active: " + ui.prefs().getString("theme", "Blue Impressions"), themes),
                new Folder("Graphics", () -> "442 kB", () -> count(bundled("pictures", IMAGE)), this::pictures),
                new Folder("Tones", () -> "1.1 MB", () -> count(toneFiles()), this::tones),
                new Folder("Recordings", () -> folderSize(clips(), AUDIO, 0), () -> count(clips()), this::recordings),
                new Folder("Received files", () -> folderSize(files, "", 0),
                        () -> count(files) + "\nIncludes all files added with Browse.", () -> documents("Received files", ""))
            };
            for (Folder folder : folders)
                ui.icon("art/250.png", folder.name, folder.size.get(), folder.open);
            ui.soft("Options", () -> folderOptions(folders[selected.getAsInt()]), "Open");
        });
    }

    private static final class Folder {
        final String name;
        final Supplier<String> size, contents;
        final Runnable open;

        Folder(String name, Supplier<String> size, Supplier<String> contents, Runnable open) {
            this.name = name;
            this.size = size;
            this.contents = contents;
            this.open = open;
        }
    }

    private void folderOptions(Folder folder) {
        ui.menu("Options", () -> {
            ui.item("Open", () -> { ui.back(); folder.open.run(); });
            ui.item("Details", () -> {
                ui.back();
                ui.info("Details", folder.name + "\nSize: " + folder.size.get() + "\n" + folder.contents.get());
            });
            ui.item("Browse files", () -> { ui.back(); pick(""); });
        });
    }

    // Keep the existing three-field library format. Recheck providers when Gallery is opened,
    // since an external editor can change a file and cloud providers may not report a length.
    private void refreshSizes() {
        List<Entry> files = library("");
        if (files.isEmpty() || checkingSizes) return;
        checkingSizes = true;
        sizes.clear();
        ContentResolver resolver = ui.activity().getContentResolver();
        // A slow cloud provider must not block opening a song or picture.
        metadata.execute(() -> {
            Map<Uri, Long> updated = new HashMap<>();
            for (Entry file : files) {
                if (Thread.currentThread().isInterrupted()) return;
                long bytes = -1;
                try (Cursor cursor = resolver.query(file.uri, new String[]{OpenableColumns.SIZE},
                        null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) bytes = readSize(cursor);
                } catch (RuntimeException ignored) { }
                updated.put(file.uri, bytes);
            }
            main.post(() -> {
                checkingSizes = false;
                if (metadata.isShutdown() || ui.activity().isDestroyed()) return;
                // A new pick can supply more recent metadata while this scan is running.
                updated.forEach(sizes::putIfAbsent);
                ui.refresh();
            });
        });
    }

    private static long readSize(Cursor cursor) {
        int col = cursor.getColumnIndex(OpenableColumns.SIZE);
        return col < 0 || cursor.isNull(col) ? -1 : cursor.getLong(col);
    }

    private String folderSize(List<Entry> files, String type, long installedKb) {
        long sectors = installedKb * 2;
        for (Entry file : files) {
            if (!file.type.startsWith(type)) continue;
            Long bytes = "file".equals(file.uri.getScheme()) ? Long.valueOf(new File(file.uri.getPath()).length())
                    : sizes.get(file.uri);
            if (bytes == null) return "...";
            if (bytes < 0) return "Unknown";
            sectors += (bytes + 511) / 512;
        }
        return size((sectors + 1) / 2);
    }

    private static String size(long kb) {
        if (kb < 10) return kb + ".0 kB";
        if (kb < 1024) return kb + " kB";
        if (kb < 1024 * 1024) return String.format(Locale.ROOT, "%.1f MB", kb / 1024.0);
        return String.format(Locale.ROOT, "%.1f GB", kb / 1048576.0);
    }

    void media() {
        ui.menu("Media", () -> {
            ui.item("Camera", this::camera);
            ui.item("Video", () -> capture(true));
            ui.item("Music player", this::player);
            ui.item("Radio", this::radio);
            ui.item("Voice recorder", this::recorder);
        });
    }

    void camera() { capture(false); }

    private void capture(boolean video) {
        ui.launch(new Intent(ui.activity(),CameraActivity.class).putExtra("video",video));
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
            List<Entry> songs = songs();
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

    private List<Entry> clips() {
        File[] files = recordingDir().listFiles((dir, name) -> name.endsWith(".m4a"));
        List<Entry> clips = new ArrayList<>();
        if (files != null) {
            Arrays.sort(files, Comparator.comparing(File::getName).reversed());
            for (File file : files) clips.add(new Entry(Uri.fromFile(file), file.getName(), "audio/mp4"));
        }
        return clips;
    }

    private void recordings() {
        ui.menu("Recordings", () -> {
            List<Entry> clips = clips();
            if (clips.isEmpty()) {
                ui.icon("art/337.png", "Record new clip", "No recordings", this::record);
                ui.soft("", null, "Record");
            } else {
                rows(clips);
                ui.soft("Delete", () -> remove(clips.get(selected.getAsInt()), true), "Play");
            }
        });
    }

    private List<Entry> songs() {
        List<Entry> songs = library(AUDIO);
        for (Entry file : bundled("tones", AUDIO)) if (file.bundledSong()) songs.add(file);
        return songs;
    }

    void previewTone(Entry tone) { open(java.util.Collections.singletonList(tone),0); }

    List<Entry> toneFiles() {
        List<Entry> files = bundled("tones", AUDIO);
        files.removeIf(Entry::bundledSong);
        return files;
    }

    private void tones() {
        List<Entry> ringing = new ArrayList<>(), alerts = new ArrayList<>(), other = new ArrayList<>();
        for (Entry item : toneFiles()) {
            if (item.name.startsWith("Clock alert ") || item.name.startsWith("Message ")) alerts.add(item);
            else if (item.name.endsWith(".aac")) ringing.add(item);
            else other.add(item);
        }
        ui.menu("Tones", () -> {
            assetFolder("Ringing tones", ringing, AUDIO);
            assetFolder("Alert tones", alerts, AUDIO);
            assetFolder("Other tones", other, AUDIO);
            ui.soft("Browse", () -> pick(AUDIO), "Open");
        });
    }

    private void pictures() {
        List<Entry> wallpapers = new ArrayList<>(), clips = new ArrayList<>(), frames = new ArrayList<>();
        for (Entry item : bundled("pictures", IMAGE)) {
            String name = item.name.toLowerCase(Locale.ROOT);
            if (name.startsWith("clip-art")) clips.add(item);
            else if (name.startsWith("frame")) frames.add(item);
            else wallpapers.add(item);
        }
        ui.menu("Graphics", () -> {
            assetFolder("Wallpapers", wallpapers, IMAGE);
            assetFolder("Clip art", clips, IMAGE);
            assetFolder("Frames", frames, IMAGE);
            ui.soft("Browse", () -> pick(IMAGE), "Open");
        });
    }

    private void assetFolder(String title, List<Entry> items, String type) {
        if (!items.isEmpty())
            ui.icon("art/250.png", title, count(items), () -> assets(title, items, type));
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
            List<Entry> items = AUDIO.equals(type) ? songs() : library(type);
            if (items.isEmpty()) {
                ui.icon("art/250.png", "Browse files", "", () -> pick(type));
                ui.soft("", null, "Open");
                return;
            }
            if (IMAGE.equals(type) || VIDEO.equals(type)) {
                ui.layout(Ui.Layout.FOLDERS,"",null);
                for (int i=0;i<items.size();i++) {
                    int index=i;
                    Entry file=items.get(i);
                    boolean local="file".equals(file.uri.getScheme());
                    boolean image=IMAGE.equals(type);
                    String label=file.title(),detail="";
                    if (local) {
                        java.time.LocalDateTime stamp=java.time.Instant.ofEpochMilli(new File(file.uri.getPath()).lastModified())
                                .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
                        label=(image?"Image ":"Video ")+stamp.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss",Locale.ROOT));
                        detail=DisplaySettings.formatDate(stamp.toLocalDate(),ui.prefs().getString("display.order","DD MM YYYY"),
                                ui.prefs().getString("display.separator","-"),false);
                    }
                    ui.icon(image?"art/342.png":"art/435.png",label,detail,()->open(items,index));
                }
            } else rows(items);
            String action = AUDIO.equals(type) || VIDEO.equals(type) ? "Play" : IMAGE.equals(type) ? "View" : "Open";
            ui.soft("Options", () -> {
                Entry item = items.get(selected.getAsInt());
                ui.options(() -> {
                    ui.item("Browse files", () -> { ui.back(); pick(type); });
                    if ("file".equals(item.uri.getScheme()) && item.asset()==null) {
                        ui.item("Save a copy",()->{ ui.back(); export(item); });
                        ui.item("Delete",()->{ ui.back(); remove(item,true); });
                    } else if (item.asset() == null)
                        ui.item("Remove from list", () -> { ui.back(); remove(item, false); });
                });
            }, action);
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

    private void remove(Entry file, boolean owned) {
        String question = owned ? "Delete " + file.name + "?" : "Remove " + file.name + " from Gallery?";
        ui.confirm(question, () -> {
            if (owned) {
                if (!new File(file.uri.getPath()).delete()) {
                    ui.note("Could not delete file");
                    return;
                }
            } else {
                List<Entry> all = library("");
                all.removeIf(entry -> file.uri.equals(entry.uri));
                save(all);
                sizes.remove(file.uri);
                // The wallpaper or another launcher feature may still use the same read grant.
            }
            ui.refresh();
            ui.note(owned ? "Deleted" : "Removed from list");
        });
    }

    private void export(Entry item) {
        if (!(ui instanceof Home home)) return;
        home.createDocument(item.name,item.type,uri->background(()->{
            boolean ok=false;
            try (FileInputStream in=new FileInputStream(new File(item.uri.getPath()));
                 OutputStream out=ui.activity().getContentResolver().openOutputStream(uri,"wt")) {
                if (out==null) throw new IOException("No output");
                byte[] buffer=new byte[65536];
                int n;
                while ((n=in.read(buffer))!=-1) out.write(buffer,0,n);
                ok=true;
            } catch (IOException | RuntimeException failed) { ok=false; }
            String result=ok?"Copy saved":"Copy failed";
            main.post(()->{if (!ui.activity().isDestroyed()) ui.note(result);});
        }));
    }

    private List<Entry> library(String type) {
        List<Entry> items = new ArrayList<>();
        // Received files and the document grant list contain imports only.
        if (IMAGE.equals(type) || VIDEO.equals(type)) {
            boolean video=VIDEO.equals(type);
            File folder=new File(ui.activity().getFilesDir(),"captures");
            File[] files=folder.listFiles((dir,name)->name.endsWith(video?".mp4":".jpg"));
            if (files!=null) {
                Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());
                for (File file:files) if (file.isFile())
                    items.add(new Entry(Uri.fromFile(file),file.getName(),video?"video/mp4":"image/jpeg"));
            }
        }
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
                long bytes = -1;
                try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (col >= 0) name = cursor.getString(col);
                        bytes = readSize(cursor);
                    }
                } catch (RuntimeException ignored) { }
                try { mime = resolver.getType(uri); } catch (RuntimeException ignored) { }
                if (name == null || name.isEmpty()) name = "File";
                if (mime == null || mime.equals("application/octet-stream")) {
                    String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
                    mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
                }
                Entry item = new Entry(uri, name, mime == null ? (type.isEmpty() ? "*/*" : type + "*") : mime);
                boolean persist = retained;
                long length = bytes;
                main.post(() -> {
                    if (token != selection || ui.activity().isFinishing() || ui.activity().isDestroyed()) return;
                    List<Entry> all = library("");
                    all.removeIf(existing -> existing.uri.equals(uri));
                    all.add(0, item);
                    if (persist) {
                        sizes.put(uri, length);
                        save(all);
                    }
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
        if (chosen.type.startsWith(VIDEO)) {
            ui.launch(new Intent(ui.activity(),VideoActivity.class).putExtra("clip",chosen.uri.toString()));
            return;
        }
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
        metadata.shutdownNow();
        if (worker != null) worker.shutdownNow();
    }
}
