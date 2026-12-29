package com.example.mechmate.models;

public class Booking {
    public String bookingId;
    public String userId;
    public String workshopName;
    public String vehicleModel;
    public String issueNotes;
    public String photoUrl;
    public String audioUrl;
    public String status;
    public long createdAt;

    public Booking() {
    }

    public Booking(String bookingId, String userId, String workshopName,
                   String vehicleModel, String issueNotes, String photoUrl,
                   String audioUrl, String status, long createdAt) {
        this.bookingId = bookingId;
        this.userId = userId;
        this.workshopName = workshopName;
        this.vehicleModel = vehicleModel;
        this.issueNotes = issueNotes;
        this.photoUrl = photoUrl;
        this.audioUrl = audioUrl;
        this.status = status;
        this.createdAt = createdAt;
    }
}
