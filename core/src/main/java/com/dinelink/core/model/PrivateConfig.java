package com.dinelink.core.model;

/** config/private - staff only. Wi-Fi details are copied into a session when a table opens. */
public class PrivateConfig {
    public String wifiSsid;
    public String wifiPassword;
    public boolean requirePin = true;

    public PrivateConfig() { }
}
