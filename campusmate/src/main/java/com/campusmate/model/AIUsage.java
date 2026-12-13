package com.campusmate.model;

import com.campusmate.json.JsonObject;
import java.time.LocalDate;

/** How much one user used the AI on one day (for usage limits and reporting). */
public class AIUsage extends BaseEntity {
    private String userId;
    private LocalDate date;
    private int requests;
    private long inputTokens;
    private long outputTokens;

    @Override public String idPrefix() { return "AIU"; }

    public void record(long in, long out) {
        requests++;
        inputTokens += in;
        outputTokens += out;
        touch();
    }

    @Override
    protected void writeFields(JsonObject o) {
        o.put("userId", userId).put("date", date).put("requests", requests)
         .put("inputTokens", inputTokens).put("outputTokens", outputTokens);
    }

    @Override
    protected void readFields(JsonObject o) {
        userId = o.getString("userId");
        date = o.getDate("date");
        requests = o.getInt("requests", 0);
        inputTokens = (long) o.getDouble("inputTokens", 0);
        outputTokens = (long) o.getDouble("outputTokens", 0);
    }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public int getRequests() { return requests; }
    public long getInputTokens() { return inputTokens; }
    public long getOutputTokens() { return outputTokens; }
}
