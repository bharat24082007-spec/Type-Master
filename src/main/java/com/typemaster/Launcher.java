package com.typemaster;

/**
 * Non-Application launcher wrapper for running from IDEs or packaged JARs without module-path issues.
 */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) {
        Main.main(args);
    }
}
