package edu.adelaide.ds;

import java.io.*; import java.net.*;
public class GETClient {
    public static void main(String[] args) throws IOException {
        String host = (args.length>0)? args[0] : "localhost";
        int port = (args.length>1)? Integer.parseInt(args[1]) : 4567;
        Socket socket = new Socket(host, port);
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream()));
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        out.write("GET /weather.json HTTP/1.1\r\n");
        out.write("Host: " + host + "\r\n\r\n");
        out.flush();
        String line; while ((line = in.readLine()) != null) System.out.println(line);
        socket.close();
    }
}