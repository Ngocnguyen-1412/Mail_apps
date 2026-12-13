package com.mailworkspace.client.network;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import com.mailworkspace.config.ServerProperties;

/**
 * Helper mở kết nối TCP Socket UTF-8, gửi 1 lệnh kết thúc bằng \r\n và đọc 1 dòng phản hồi.
 */
public class TcpSocketClient {
    private String host;
    private int port;

    public TcpSocketClient(String host, int port) {
        this.host = (host == null || host.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : host.trim();
        this.port = port;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = (host == null || host.isBlank()) ? ServerProperties.DEFAULT_SERVER_HOST : host.trim();
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String sendSingleCommand(String commandLine) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), ServerProperties.SOCKET_CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(ServerProperties.SOCKET_READ_TIMEOUT_MS);

            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            out.print(commandLine + "\r\n");
            out.flush();

            String response = in.readLine();
            out.print("QUIT\r\n");
            out.flush();
            return response;
        }
    }
}
