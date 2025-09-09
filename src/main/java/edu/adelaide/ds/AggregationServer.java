package edu.adelaide.ds;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AggregationServer {

    // Very small in-memory store to decide 201 vs 200 per source.
    // Key = X-Source-Id (or "default" if absent), Value = last JSON string
    private static final ConcurrentHashMap<String, String> STORE = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        int port = (args.length > 0) ? Integer.parseInt(args[0]) : 4567;
        ServerSocket server = new ServerSocket(port);
        System.out.println("AggregationServer listening on port " + port);
        while (true) {
            Socket s = server.accept();
            new Thread(() -> handle(s)).start();
        }
    }

    private static void handle(Socket s) {
        try (BufferedInputStream bin = new BufferedInputStream(s.getInputStream());
             BufferedOutputStream bout = new BufferedOutputStream(s.getOutputStream());
             InputStreamReader isr = new InputStreamReader(bin, StandardCharsets.UTF_8);
             BufferedReader in = new BufferedReader(isr);
             OutputStreamWriter osw = new OutputStreamWriter(bout, StandardCharsets.UTF_8);
             BufferedWriter out = new BufferedWriter(osw)) {

            // ---- Parse request line
            String reqLine = in.readLine();
            if (reqLine == null || reqLine.isEmpty()) {
                writeStatus(out, 400, "Bad Request");
                return;
            }

            String[] parts = reqLine.split("\\s+");
            String method = parts.length > 0 ? parts[0] : "";
            String path = parts.length > 1 ? parts[1] : "";

            // ---- Parse headers
            Map<String, String> headers = readHeaders(in);

            if ("GET".equalsIgnoreCase(method) && "/weather.json".equals(path)) {
                // Minimal GET: return a simple aggregated snapshot placeholder
                String json = buildAggregatedJson();
                out.write("HTTP/1.1 200 OK\r\n");
                out.write("Content-Type: application/json\r\n");
                out.write("Content-Length: " + json.getBytes(StandardCharsets.UTF_8).length + "\r\n");
                out.write("\r\n");
                out.write(json);
                out.flush();
                return;
            }

            if ("PUT".equalsIgnoreCase(method) && "/weather.json".equals(path)) {
                // Determine content length
                int contentLength = parseInt(headers.getOrDefault("content-length", "0"));
                if (contentLength == 0) {
                    // No body → 204
                    out.write("HTTP/1.1 204 No Content\r\n\r\n");
                    out.flush();
                    return;
                }

                // Read body bytes precisely
                char[] buf = new char[contentLength];
                int read = 0;
                while (read < contentLength) {
                    int r = in.read(buf, read, contentLength - read);
                    if (r == -1) break;
                    read += r;
                }
                String body = new String(buf, 0, read);

                // Validate JSON
                try {
                    JsonElement parsed = JsonParser.parseString(body); // throws if invalid

                    // Enforce object root (reject bare primitives/arrays like 'not-json')
                    if (!parsed.isJsonObject()) {
                        out.write("HTTP/1.1 500 Internal Server Error\r\n\r\n");
                        out.flush();
                        return;
                    }

                    // Identify source (optional header)
                    String sourceId = headers.getOrDefault("x-source-id", "default");

                    boolean firstTime = !STORE.containsKey(sourceId);
                    STORE.put(sourceId, parsed.toString());

                    if (firstTime) {
                        out.write("HTTP/1.1 201 Created\r\n\r\n");
                    } else {
                        out.write("HTTP/1.1 200 OK\r\n\r\n");
                    }
                    out.flush();
                } catch (Exception ex) {
                    // Invalid JSON → 500
                    out.write("HTTP/1.1 500 Internal Server Error\r\n\r\n");
                    out.flush();
                }
                return;
            }

            // Anything else:
            writeStatus(out, 400, "Bad Request");

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static Map<String, String> readHeaders(BufferedReader in) throws IOException {
        Map<String, String> headers = new HashMap<>();
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isEmpty()) break; // blank line = end of headers
            int idx = line.indexOf(':');
            if (idx > 0) {
                String key = line.substring(0, idx).trim().toLowerCase();
                String val = line.substring(idx + 1).trim();
                headers.put(key, val);
            }
        }
        return headers;
    }

    private static void writeStatus(BufferedWriter out, int code, String text) throws IOException {
        out.write("HTTP/1.1 " + code + " " + text + "\r\n\r\n");
        out.flush();
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    // Minimal aggregated JSON (you will replace with real aggregation later)
    private static String buildAggregatedJson() {
        // Merge all stored values into an array
        StringBuilder sb = new StringBuilder();
        sb.append("{\"records\":[");
        boolean first = true;
        for (String v : STORE.values()) {
            if (!first) sb.append(',');
            sb.append(v);
            first = false;
        }
        sb.append("]}");
        return sb.toString();
    }
}