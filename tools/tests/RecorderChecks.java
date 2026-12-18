package org.retro.nokia;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.retro.nokia.RecorderState.Action.*;

/** Plain JDK checks with RecorderState and RecorderFile. No microphone required. */
public final class RecorderChecks {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void transport() {
        RecorderState state = new RecorderState();
        check(!state.active() && !state.takeGrant() && state.selection() == RECORD);
        check(state.timer(5000).equals("00:00:00/ 01:00:00"));
        state.move();
        check(state.stopSelected() && state.selection() == NONE);
        state.move();
        check(state.selection() == RECORD);
        int stale = state.requestPermission();
        state.move();
        state.move();
        state.grant(stale);
        check(!state.takeGrant());
        int pending = state.requestPermission();
        state.cancelRequest(); // panel closed or activity stopped before permission result
        state.grant(pending);
        check(!state.takeGrant());
        int current = state.requestPermission();
        state.grant(current);
        check(state.takeGrant() && !state.takeGrant());
        state.grant(current);
        check(!state.takeGrant());
        state.start(5000);
        check(state.active() && state.selection() == STOP);
        state.move();
        check(state.selection() == PAUSE);
        state.togglePause(6500);
        check(state.paused() && state.selection() == RESUME);
        check(state.duration(30000) == 1500);
        state.togglePause(30000);
        check(state.selection() == PAUSE && state.duration(30500) == 2000);
        check(state.timer(90000).equals("00:01:01/ 01:00:00"));
        check(state.timer(28500 + RecorderState.LIMIT).equals("01:00:00/ 01:00:00"));
        state.move();
        check(state.selection() == STOP);
        state.reset();
        check(state.selection() == RECORD && state.duration(99999) == 0);
    }

    private static void files() throws IOException {
        Path dir = Files.createTempDirectory("recorder-checks-");
        try {
            Path legacy = Files.writeString(dir.resolve("Clip 2026-01-01 10.00.00.m4a"), "old");
            RecorderFile first = new RecorderFile(dir.toFile());
            check(first.target.getName().equals("Voice000.m4a") && !first.target.exists());
            check(first.part.getName().endsWith(".part"));
            try {
                first.save();
                throw new AssertionError("Published empty clip");
            } catch (IOException expected) { check(!first.target.exists()); }
            Files.writeString(first.part.toPath(), "first");
            first.save();
            check(!first.part.exists());
            RecorderFile next = new RecorderFile(dir.toFile());
            check(next.target.getName().equals("Voice001.m4a"));
            Files.writeString(next.part.toPath(), "new");
            Files.writeString(next.target.toPath(), "existing");
            try {
                next.save();
                throw new AssertionError("Replaced existing recording");
            } catch (FileAlreadyExistsException expected) { check(next.part.exists()); }
            check(Files.readString(legacy).equals("old"));
            check(Files.readString(first.target.toPath()).equals("first"));
            check(Files.readString(next.target.toPath()).equals("existing"));
        } finally {
            for (File file : dir.toFile().listFiles()) Files.delete(file.toPath());
            Files.delete(dir);
        }
    }

    public static void main(String[] args) throws IOException {
        transport();
        files();
        System.out.println("Recorder transport, permission lifetime, clock and file checks passed");
    }
}
