package com.campusmate.web;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Starts the JDK's built-in HTTP server with the API and static file handlers. */
public class WebServer {
    private final HttpServer server;
    private final ExecutorService pool = Executors.newFixedThreadPool(16);

    public WebServer(String host, int port, ApiServer api, StaticFileHandler statics) throws IOException {
        server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/api/", api);
        server.createContext("/", statics);
        server.setExecutor(pool);
    }

    public void start() { server.start(); }

    public void stop() {
        server.stop(1);
        pool.shutdown();
    }
}
