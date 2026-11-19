package com.example.auth;

public class User {

    private String name;
    private String favoriteBeach;

    // Firebase needs an empty constructor.
    public User() {
    }

    public User(String name, String favoriteBeach) {
        this.name = name;
        this.favoriteBeach = favoriteBeach;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFavoriteBeach() {
        return favoriteBeach;
    }

    public void setFavoriteBeach(String favoriteBeach) {
        this.favoriteBeach = favoriteBeach;
    }
}