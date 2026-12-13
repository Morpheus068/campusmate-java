package com.campusmate.ai;

/** Checked exception: calling the external AI API failed (network, bad key, quota...). */
public class AIProviderException extends Exception {
    private final int status;

    public AIProviderException(String message, int status) {
        super(message);
        this.status = status;
    }

    public int getStatus() { return status; }
}
