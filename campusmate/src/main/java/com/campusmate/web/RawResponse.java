package com.campusmate.web;

import java.nio.charset.StandardCharsets;

/** A non-JSON response, e.g. a CSV download or HTTP 302 redirect. */
public class RawResponse {
    private final int status;
    private final String contentType;
    private final byte[] bytes;
    private final String downloadName;
    private final String redirectLocation;

    public RawResponse(String contentType, String text, String downloadName) {
        this.status = 200;
        this.contentType = contentType;
        this.bytes = text.getBytes(StandardCharsets.UTF_8);
        this.downloadName = downloadName;
        this.redirectLocation = null;
    }

    private RawResponse(int status, String redirectLocation) {
        this.status = status;
        this.contentType = "text/plain; charset=utf-8";
        this.bytes = new byte[0];
        this.downloadName = null;
        this.redirectLocation = redirectLocation;
    }

    public static RawResponse redirect(String location) {
        return new RawResponse(302, location);
    }

    public int getStatus() { return status; }
    public String getContentType() { return contentType; }
    public byte[] getBytes() { return bytes; }
    public String getDownloadName() { return downloadName; }
    public String getRedirectLocation() { return redirectLocation; }
}
