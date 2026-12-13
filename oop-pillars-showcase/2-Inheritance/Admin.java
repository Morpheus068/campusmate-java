package com.campusmate.model;

import com.campusmate.json.JsonObject;
import com.campusmate.model.enums.Role;

/** An administrator of the system. */
public class Admin extends User {

    private String adminCode;
    private String position;

    @Override
    public Role getRole() { return Role.ADMIN; }

    @Override
    public String getCode() { return adminCode; }

    @Override
    public String getDisplayTitle() { return position == null ? "Administrator" : position; }

    @Override
    protected void writeProfile(JsonObject o) {
        o.put("adminCode", adminCode);
        o.put("position", position);
    }

    @Override
    protected void readProfile(JsonObject o) {
        adminCode = o.getString("adminCode");
        position = o.getString("position");
    }

    public String getAdminCode() { return adminCode; }
    public void setAdminCode(String adminCode) { this.adminCode = adminCode; }
    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }
}
