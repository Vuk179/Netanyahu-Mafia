
package com.example.mafia;

public class Player {
    private String username;
    private boolean isHost;

    public Player(String username, boolean isHost) {
        this.username = username;
        this.isHost = isHost;
    }

    public String getUsername() {
        return username;
    }

    public boolean isHost() {
        return isHost;
    }
}
