package edu.adelaide.ds;
import java.io.*; import java.net.*;
public class ContentServer {
    public static void main(String[] args) throws IOException {
        String host = (args.length>0)? args[0] : "localhost";
        int port = (args.length>1)? Integer.parseInt(args[1]) : 4567;
        String json = "{\"id\":\"IDS60901\",\"name\":\"Adelaide\"}";
        Socket s = null;
        int attempts = 0;
        while (true) {
            try {
                s = new Socket(host, port);
                break;
            } catch (ConnectException ce) {
                attempts++;
                if (attempts > 5) {
                    throw ce;
                }
                System.out.println("Server not ready, retrying in " + attempts + "s...");
                try {
                    Thread.sleep(attempts * 1000L);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while retrying", ie);
                }
            }
        }
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(s.getOutputStream()));
        BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
        out.write("PUT /weather.json HTTP/1.1\r\n");
        out.write("Host: " + host + "\r\n");
        out.write("Content-Type: application/json\r\n");
        out.write("Content-Length: " + json.getBytes().length + "\r\n\r\n");
        out.write(json);
        out.flush();
        String line; while ((line = in.readLine()) != null) System.out.println(line);
        s.close();
    }
}