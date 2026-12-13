package org.retro.nokia.jme.midp.lcdui;

import org.retro.nokia.jme.JmeRuntime;

public final class Alert extends Form {
    private int timeout = 2500;
    private Displayable next;
    private final Command dismiss = new Command("OK", Command.OK, 0);
    private int generation;

    public Alert(String title, String text, Image image, AlertType type) {
        super(title);
        if (image != null) append(new ImageItem("", image, 0, ""));
        if (text != null) append(text);
    }

    public void setTimeout(int millis) { timeout = millis; }

    void open(Displayable after) {
        next = after;
        int token = ++generation;
        JmeRuntime runtime = JmeRuntime.current;
        runtime.show(this);
        if (timeout > 0 && commands.size() < 2) {
            runtime.host.schedule(() -> {
                if (token == generation && isShown()) close();
            }, timeout);
        }
    }

    private void close() {
        generation++;
        if (listener == null) JmeRuntime.current.show(next);
        else listener.commandAction(commands.isEmpty() ? dismiss : commands.get(0), this);
    }

    @Override protected Command command(int key) {
        return key == -6 && commands.isEmpty() ? dismiss : super.command(key);
    }

    @Override public void dispatchKey(int key, int action) {
        if (action == 0 && commands.isEmpty() && (key == -5 || key == -6 || key == -7)) close();
        else super.dispatchKey(key, action);
    }
}
