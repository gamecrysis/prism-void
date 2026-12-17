package dev.prism.player;

/** One song from the phone's library. */
public class Track {
    public final long id;
    public final long albumId;
    public final long duration;
    public final String title;
    public final String artist;
    public final String album;

    public Track(long id, String title, String artist, String album, long duration, long albumId) {
        this.id = id;
        this.title = title == null ? "" : title;
        this.artist = artist == null ? "" : artist;
        this.album = album == null ? "" : album;
        this.duration = duration;
        this.albumId = albumId;
    }
}
