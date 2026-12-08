package com.cmart.billing.api;

import android.content.Context;

import java.io.InputStream;
import java.util.Properties;

public final class ServerConfig {

    private static final String ASSET_FILE = "cmart.properties";
    private static final String DEFAULT_HOST = "192.168.31.155";
    private static final int DEFAULT_PORT = 8085;

    private static volatile Context appContext;
    private static volatile Properties loadedProps;

    private ServerConfig() {}

    public static void init(Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
        }
    }

    private static synchronized Properties getProperties(Context ctx) {
        if (loadedProps != null) {
            return loadedProps;
        }
        Properties props = new Properties();
        Context targetCtx = ctx != null ? ctx.getApplicationContext() : appContext;
        if (targetCtx != null) {
            try (InputStream in = targetCtx.getAssets().open(ASSET_FILE)) {
                props.load(in);
            } catch (Exception ignored) {
            }
        }
        loadedProps = props;
        return props;
    }

    public static String getHost(Context ctx) {
        String host = getProperties(ctx).getProperty("server.host", DEFAULT_HOST).trim();
        return host.isEmpty() ? DEFAULT_HOST : host;
    }

    public static int getPort(Context ctx) {
        String rawPort = getProperties(ctx).getProperty("server.port", String.valueOf(DEFAULT_PORT)).trim();
        try {
            int parsed = Integer.parseInt(rawPort);
            return (parsed > 0 && parsed <= 65535) ? parsed : DEFAULT_PORT;
        } catch (Exception ignored) {
            return DEFAULT_PORT;
        }
    }

    public static String getBaseUrlWithSlash(Context ctx) {
        return "http://" + getHost(ctx) + ":" + getPort(ctx) + "/";
    }

    public static String getBaseUrlWithoutSlash(Context ctx) {
        return "http://" + getHost(ctx) + ":" + getPort(ctx);
    }
}