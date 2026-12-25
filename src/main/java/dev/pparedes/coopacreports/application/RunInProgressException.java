package dev.pparedes.coopacreports.application;

public class RunInProgressException extends RuntimeException {
    public RunInProgressException(String period) {
        super("A run for period " + period + " is already in progress");
    }
}
