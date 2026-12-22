package com.antcolonies.debug;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The stall watch's and the frame watch's reports are put together and written here, on a thread of their own and in
 * order (2026-12-22): written by the thread they watch, a report made the freeze it told of longer, once by 0.9 s when
 * the disk was busy. Not by the watches' looking threads either: those must keep looking while the disk is busy.
 */
public final class WatchLog {
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(work -> {
        Thread thread = new Thread(work, "Ant colonies watch log");
        thread.setDaemon(true);
        return thread;
    });

    private WatchLog() {
    }

    public static void write(Runnable report) {
        WRITER.execute(report);
    }
}
