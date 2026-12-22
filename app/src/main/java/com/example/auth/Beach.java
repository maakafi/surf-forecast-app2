package com.example.auth;

// One Beach object represents one surf spot.
public final class Beach {

    // Each beach has four properties.
    private final String id;
    private final String name;
    private final double latitude;
    private final double longitude;

    // Constructor used to create a new beach.
    public Beach(String id, String name,
                 double latitude, double longitude) {

        this.id = id;
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    // Returns the unique beach ID.
    public String getId() {
        return id;
    }

    // Returns the beach name.
    public String getName() {
        return name;
    }

    // Returns the latitude for the forecast API.
    public double getLatitude() {
        return latitude;
    }

    // Returns the longitude for the forecast API.
    public double getLongitude() {
        return longitude;
    }

    // Displays the beach name in Android lists.
    @Override
    public String toString() {
        return name;
    }
}