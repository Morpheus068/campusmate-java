package com.campusmate.json;

/** Unchecked exception thrown when JSON text is malformed. */
public class JsonParseException extends RuntimeException {
    private final int position;

    public JsonParseException(String message, int position) {
        super(message + " at position " + position);
        this.position = position;
    }

    public int getPosition() { return position; }
}
